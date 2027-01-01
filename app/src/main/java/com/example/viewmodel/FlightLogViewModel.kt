package com.example.viewmodel

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.FlightEntryRepository
import com.example.domain.DashboardSummary
import com.example.domain.DateTimeUtils
import com.example.domain.DayGroup
import com.example.domain.FlightStatsCalculator
import com.example.domain.HeatmapCell
import com.example.domain.TrendReport
import com.example.model.BatchEntryUpdate
import com.example.model.EntryConstraints
import com.example.model.EntryDraft
import com.example.model.FlightEntry
import com.example.model.HistoryRangeFilter
import com.example.model.MoodTag
import com.example.model.StopwatchResult
import com.example.model.TrendPeriodMode
import com.example.model.UiState
import com.example.util.AppDispatchers
import com.example.util.AppLocaleHelper
import com.example.widget.FlightWidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Immutable
data class ShellComputedData(
    val entriesState: UiState<List<FlightEntry>> = UiState.Loading,
    val intervalMap: Map<String, Long?> = emptyMap(),
    val dashboardSummary: DashboardSummary = DashboardSummary(),
    val recentEntries: List<FlightEntry> = emptyList(),
    val hiddenRecentCount: Int = 0
)

@Immutable
data class HistoryComputedData(
    val entriesState: UiState<List<FlightEntry>> = UiState.Loading,
    val nowMillis: Long = 0L,
    val favoriteCount: Int = 0,
    val filteredEntries: List<FlightEntry> = emptyList(),
    val dayGroups: List<DayGroup> = emptyList(),
    val visibleIds: Set<String> = emptySet(),
    val calendarMonthStartMillis: Long = 0L,
    val calendarCells: List<HeatmapCell?> = emptyList()
)

@Immutable
data class TrendComputedData(
    val entriesState: UiState<List<FlightEntry>> = UiState.Loading,
    val mode: TrendPeriodMode = TrendPeriodMode.WEEK,
    val periodOffset: Int = 0,
    val report: TrendReport? = null
)

private data class HistoryFilterParams(
    val rangeFilter: HistoryRangeFilter,
    val moodFilter: Set<MoodTag>,
    val favoritesOnly: Boolean,
    val selectedDayKey: String?,
    val calendarExpanded: Boolean,
    val calendarMonthOffset: Int
)

sealed interface FlightUiEvent {
    data class EntryQuickAdded(val entryId: String) : FlightUiEvent
    data object EntrySaved : FlightUiEvent
    data object EntryDeleted : FlightUiEvent
    data class EntrySwipeDeleted(val deleted: FlightEntry) : FlightUiEvent
    data object EntryRestored : FlightUiEvent
    data object EntryUndone : FlightUiEvent
    data class FavoriteToggled(val isFavorite: Boolean) : FlightUiEvent
    data class RecentVisibilityUpdated(val hidden: Boolean) : FlightUiEvent
    data class RecentAllRestored(val count: Int) : FlightUiEvent
    data class RecentEntriesRestored(val count: Int) : FlightUiEvent
    data class BatchUpdated(val count: Int) : FlightUiEvent
    data class BatchDeleted(val count: Int) : FlightUiEvent
    data object AllCleared : FlightUiEvent
    data object Error : FlightUiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class FlightLogViewModel(
    private val repository: FlightEntryRepository,
    appContext: Context
) : ViewModel() {

    private val appContext: Context = appContext.applicationContext

    private fun localizedContext(): Context =
        AppLocaleHelper.wrapContext(appContext, AppLocaleHelper.currentLanguage)

    private val retryTrigger = MutableStateFlow(0)

    val entriesState: StateFlow<UiState<List<FlightEntry>>> = retryTrigger
        .flatMapLatest {
            repository.observeEntries()
                .map<List<FlightEntry>, UiState<List<FlightEntry>>> { UiState.Success(it) }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(
                        UiState.Error(
                            error.localizedMessage
                                ?: localizedContext().getString(R.string.error_load_encrypted_records)
                        )
                    )
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Lazily,
            initialValue = UiState.Loading
        )

    private val minuteBucketFlow = flow {
        while (true) {
            val now = System.currentTimeMillis()
            emit(now / 60_000L)
            val delayToNextMinute = (60_000L - (now % 60_000L)).coerceAtLeast(1_000L)
            delay(delayToNextMinute)
        }
    }
        .distinctUntilChanged()
        .shareIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            replay = 1
        )

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()
    private val swipeDeleteMutex = Mutex()
    private val favoriteMutex = Mutex()
    private val recentVisibilityMutex = Mutex()

    private val _historyRange = MutableStateFlow(HistoryRangeFilter.ALL)
    val historyRange: StateFlow<HistoryRangeFilter> = _historyRange.asStateFlow()

    private val _historyMood = MutableStateFlow<Set<MoodTag>>(emptySet())
    val historyMood: StateFlow<Set<MoodTag>> = _historyMood.asStateFlow()

    private val _historyFavoritesOnly = MutableStateFlow(false)
    val historyFavoritesOnly: StateFlow<Boolean> = _historyFavoritesOnly.asStateFlow()

    private val _historySelectedDayKey = MutableStateFlow<String?>(null)
    val historySelectedDayKey: StateFlow<String?> = _historySelectedDayKey.asStateFlow()

    private val _historySelectedDayMillis = MutableStateFlow<Long?>(null)
    val historySelectedDayMillis: StateFlow<Long?> = _historySelectedDayMillis.asStateFlow()

    private val _historyCalendarExpanded = MutableStateFlow(false)
    val historyCalendarExpanded: StateFlow<Boolean> = _historyCalendarExpanded.asStateFlow()

    private val _historyCalendarMonthOffset = MutableStateFlow(0)
    val historyCalendarMonthOffset: StateFlow<Int> = _historyCalendarMonthOffset.asStateFlow()

    private val _trendMode = MutableStateFlow(TrendPeriodMode.WEEK)
    val trendMode: StateFlow<TrendPeriodMode> = _trendMode.asStateFlow()

    private val _trendPeriodOffset = MutableStateFlow(0)
    val trendPeriodOffset: StateFlow<Int> = _trendPeriodOffset.asStateFlow()

    private val _stopwatchStartMillis = MutableStateFlow(
        FlightWidgetUpdater.getActiveStopwatchStartElapsed(this.appContext)
    )
    val stopwatchStartMillis: StateFlow<Long?> = _stopwatchStartMillis.asStateFlow()

    private val _isStopwatchPaused = MutableStateFlow(
        FlightWidgetUpdater.isTimerPaused(this.appContext)
    )
    val isStopwatchPaused: StateFlow<Boolean> = _isStopwatchPaused.asStateFlow()

    val shellComputedState: StateFlow<ShellComputedData> = combine(
        entriesState,
        minuteBucketFlow
    ) { state, _ ->
        when (state) {
            is UiState.Success -> {
                val sorted = FlightStatsCalculator.ensureSortedDesc(state.data)
                val now = System.currentTimeMillis()
                if (sorted.size < 24) {
                    ShellComputedData(
                        entriesState = state,
                        intervalMap = FlightStatsCalculator.buildIntervalMap(sorted),
                        dashboardSummary = FlightStatsCalculator.computeDashboard(sorted, now),
                        recentEntries = FlightStatsCalculator.recentEntries(sorted, 3, now),
                        hiddenRecentCount = FlightStatsCalculator.hiddenRecentCount(sorted, now)
                    )
                } else {
                    coroutineScope {
                        val intervalDeferred = async(AppDispatchers.cpu) {
                            FlightStatsCalculator.buildIntervalMap(sorted)
                        }
                        val dashboardDeferred = async(AppDispatchers.cpu) {
                            FlightStatsCalculator.computeDashboardParallel(sorted, now)
                        }
                        val recentDeferred = async(AppDispatchers.cpu) {
                            FlightStatsCalculator.recentEntries(sorted, 3, now) to
                                FlightStatsCalculator.hiddenRecentCount(sorted, now)
                        }
                        val (recent, hiddenCount) = recentDeferred.await()
                        ShellComputedData(
                            entriesState = state,
                            intervalMap = intervalDeferred.await(),
                            dashboardSummary = dashboardDeferred.await(),
                            recentEntries = recent,
                            hiddenRecentCount = hiddenCount
                        )
                    }
                }
            }
            else -> ShellComputedData(entriesState = state)
        }
    }
        .flowOn(AppDispatchers.cpu)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            initialValue = ShellComputedData()
        )

    private val historyFilterParamsFlow = combine(
        combine(_historyRange, _historyMood, _historyFavoritesOnly) { range, mood, fav ->
            Triple(range, mood, fav)
        },
        combine(_historySelectedDayKey, _historyCalendarExpanded, _historyCalendarMonthOffset) { dayKey, expanded, monthOffset ->
            Triple(dayKey, expanded, monthOffset)
        }
    ) { left, right ->
        HistoryFilterParams(
            rangeFilter = left.first,
            moodFilter = left.second,
            favoritesOnly = left.third,
            selectedDayKey = right.first,
            calendarExpanded = right.second,
            calendarMonthOffset = right.third
        )
    }

    val historyComputedState: StateFlow<HistoryComputedData> = combine(
        entriesState,
        historyFilterParamsFlow,
        minuteBucketFlow
    ) { state, params, _ ->
        when (state) {
            is UiState.Success -> coroutineScope {
                val allEntries = state.data
                val now = System.currentTimeMillis()
                val weekStart = DateTimeUtils.startOfWeekMonday(now, 0)
                val monthStart = DateTimeUtils.startOfMonth(now, 0)
                val calendarMonthStart = DateTimeUtils.startOfMonth(now, params.calendarMonthOffset)

                val calendarDeferred = if (params.calendarExpanded) {
                    async(AppDispatchers.cpu) {
                        FlightStatsCalculator.buildMonthCalendarCounts(allEntries, calendarMonthStart, now)
                    }
                } else {
                    null
                }

                val (favoriteCount, filteredEntries) = AppDispatchers.parallelAggregateChunked(
                    items = allEntries,
                    parallelThreshold = 64,
                    mapSlice = { list, start, end ->
                        var favCount = 0
                        val filtered = ArrayList<FlightEntry>()
                        for (i in start until end) {
                            val entry = list[i]
                            if (entry.isFavorite) favCount++
                            val t = entry.occurredAtMillis
                            val matchDay = params.selectedDayKey == null || DateTimeUtils.dayKey(t) == params.selectedDayKey
                            val matchRange = when (params.rangeFilter) {
                                HistoryRangeFilter.ALL -> true
                                HistoryRangeFilter.WEEK -> t >= weekStart
                                HistoryRangeFilter.MONTH -> t >= monthStart
                            }
                            val matchMood = params.moodFilter.isEmpty() || params.moodFilter.all { it in entry.moodTags }
                            val matchFav = !params.favoritesOnly || entry.isFavorite
                            if (matchDay && matchRange && matchMood && matchFav) {
                                filtered.add(entry)
                            }
                        }
                        favCount to filtered
                    },
                    combine = { partials ->
                        var totalFavs = 0
                        val totalFilteredSize = partials.sumOf { it.second.size }
                        val merged = ArrayList<FlightEntry>(totalFilteredSize)
                        for (i in partials.indices) {
                            val p = partials[i]
                            totalFavs += p.first
                            merged.addAll(p.second)
                        }
                        totalFavs to merged
                    }
                )

                val dayGroups = FlightStatsCalculator.groupEntriesByDay(filteredEntries)
                val visibleIds = filteredEntries.mapTo(LinkedHashSet(filteredEntries.size * 2)) { it.id }
                val calendarCells = calendarDeferred?.await() ?: emptyList()
                HistoryComputedData(
                    entriesState = state,
                    nowMillis = now,
                    favoriteCount = favoriteCount,
                    filteredEntries = filteredEntries,
                    dayGroups = dayGroups,
                    visibleIds = visibleIds,
                    calendarMonthStartMillis = calendarMonthStart,
                    calendarCells = calendarCells
                )
            }
            else -> HistoryComputedData(entriesState = state)
        }
    }
        .flowOn(AppDispatchers.cpu)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            initialValue = HistoryComputedData()
        )

    val trendComputedState: StateFlow<TrendComputedData> = combine(
        entriesState,
        _trendMode,
        _trendPeriodOffset,
        minuteBucketFlow,
        AppLocaleHelper.languageFlow
    ) { state, mode, offset, _, lang ->
        when (state) {
            is UiState.Success -> {
                DateTimeUtils.setLanguage(lang)
                val locCtx = AppLocaleHelper.wrapContext(appContext, lang)
                val localizedTodLabels = listOf(
                    locCtx.getString(R.string.trends_tod_midnight),
                    locCtx.getString(R.string.trends_tod_late_night),
                    locCtx.getString(R.string.trends_tod_morning),
                    locCtx.getString(R.string.trends_tod_afternoon),
                    locCtx.getString(R.string.trends_tod_evening)
                )
                val localizedMoodLabels = MoodTag.entries.associateWith { tag ->
                    locCtx.getString(tag.labelRes)
                }
                val now = System.currentTimeMillis()
                val report = FlightStatsCalculator.computeTrendReportParallel(
                    entriesDesc = state.data,
                    mode = mode,
                    periodOffset = offset,
                    nowMillis = now,
                    todLabels = localizedTodLabels,
                    moodLabelProvider = { tag -> localizedMoodLabels[tag] ?: locCtx.getString(tag.labelRes) }
                )
                TrendComputedData(
                    entriesState = state,
                    mode = mode,
                    periodOffset = offset,
                    report = report
                )
            }
            else -> TrendComputedData(
                entriesState = state,
                mode = mode,
                periodOffset = offset,
                report = null
            )
        }
    }
        .flowOn(AppDispatchers.cpu)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            initialValue = TrendComputedData()
        )

    init {
        viewModelScope.launch {
            FlightWidgetUpdater.timerSyncVersion.collect {
                syncStopwatchState()
            }
        }
    }

    fun syncStopwatchState() {
        _stopwatchStartMillis.value = FlightWidgetUpdater.getActiveStopwatchStartElapsed(appContext)
        _isStopwatchPaused.value = FlightWidgetUpdater.isTimerPaused(appContext)
    }

    fun toggleStopwatchPause() {
        val paused = FlightWidgetUpdater.toggleTimerPause(appContext, fromWidget = false)
        _isStopwatchPaused.value = paused
        _stopwatchStartMillis.value = FlightWidgetUpdater.getActiveStopwatchStartElapsed(appContext)
    }

    private val _events = MutableSharedFlow<FlightUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<FlightUiEvent> = _events.asSharedFlow()

    fun retryLoad() {
        retryTrigger.value += 1
    }

    fun quickAdd() {
        if (_isMutating.value || _stopwatchStartMillis.value != null) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = try {
                repository.quickAdd()
            } finally {
                _isMutating.value = false
            }
            result.fold(
                onSuccess = { id -> _events.tryEmit(FlightUiEvent.EntryQuickAdded(id)) },
                onFailure = { _events.tryEmit(FlightUiEvent.Error) }
            )
        }
    }

    fun rocketQuickAdd(customNote: String? = null) {
        if (_isMutating.value || _stopwatchStartMillis.value != null) return
        viewModelScope.launch {
            _isMutating.value = true
            val draft = EntryDraft(
                occurredAtMillis = System.currentTimeMillis(),
                useServerTimestamp = true,
                intensity = EntryConstraints.MAX_INTENSITY,
                note = customNote ?: localizedContext().getString(R.string.rocket_launch_entry_note),
                isFavorite = true
            )
            val result = try {
                repository.addDetailed(draft)
            } finally {
                _isMutating.value = false
            }
            result.fold(
                onSuccess = { _events.tryEmit(FlightUiEvent.EntrySaved) },
                onFailure = { _events.tryEmit(FlightUiEvent.Error) }
            )
        }
    }

    fun addDetailed(draft: EntryDraft, onSuccess: () -> Unit = {}) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = try {
                repository.addDetailed(draft)
            } finally {
                _isMutating.value = false
            }
            result.fold(
                onSuccess = {
                    _events.tryEmit(FlightUiEvent.EntrySaved)
                    onSuccess()
                },
                onFailure = { _events.tryEmit(FlightUiEvent.Error) }
            )
        }
    }

    fun updateEntry(
        entryId: String,
        draft: EntryDraft,
        occurredAtChanged: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = try {
                repository.updateEntry(entryId, draft, occurredAtChanged)
            } finally {
                _isMutating.value = false
            }
            result.fold(
                onSuccess = {
                    _events.tryEmit(FlightUiEvent.EntrySaved)
                    onSuccess()
                },
                onFailure = { _events.tryEmit(FlightUiEvent.Error) }
            )
        }
    }

    fun toggleFavorite(entryId: String, notify: Boolean = true) {
        viewModelScope.launch {
            val result = favoriteMutex.withLock {
                repository.toggleFavorite(entryId)
            }
            result.fold(
                onSuccess = { isFav ->
                    if (notify) _events.tryEmit(FlightUiEvent.FavoriteToggled(isFav))
                },
                onFailure = { _events.tryEmit(FlightUiEvent.Error) }
            )
        }
    }

    fun setHiddenFromRecent(entryId: String, hidden: Boolean) {
        viewModelScope.launch {
            val result = recentVisibilityMutex.withLock {
                repository.setHiddenFromRecent(entryId, hidden)
            }
            result.fold(
                onSuccess = { updatedHidden ->
                    _events.tryEmit(FlightUiEvent.RecentVisibilityUpdated(updatedHidden))
                },
                onFailure = { _events.tryEmit(FlightUiEvent.Error) }
            )
        }
    }

    fun unhideAllFromRecent() {
        viewModelScope.launch {
            val result = recentVisibilityMutex.withLock {
                repository.unhideAllFromRecent()
            }
            result.fold(
                onSuccess = { count ->
                    if (count > 0) {
                        _events.tryEmit(FlightUiEvent.RecentAllRestored(count))
                    }
                },
                onFailure = { _events.tryEmit(FlightUiEvent.Error) }
            )
        }
    }

    fun unhideSelectedFromRecent(entryIds: Collection<String>) {
        if (entryIds.isEmpty()) return
        viewModelScope.launch {
            val result = recentVisibilityMutex.withLock {
                repository.unhideFromRecent(entryIds)
            }
            result.fold(
                onSuccess = { count ->
                    if (count > 0) {
                        _events.tryEmit(FlightUiEvent.RecentEntriesRestored(count))
                    }
                },
                onFailure = { _events.tryEmit(FlightUiEvent.Error) }
            )
        }
    }

    fun swipeDeleteEntry(entry: FlightEntry) {
        viewModelScope.launch {
            val result = swipeDeleteMutex.withLock {
                repository.deleteEntry(entry.id)
            }
            result.fold(
                onSuccess = { _events.tryEmit(FlightUiEvent.EntrySwipeDeleted(entry)) },
                onFailure = { _events.tryEmit(FlightUiEvent.Error) }
            )
        }
    }

    fun restoreEntry(entry: FlightEntry) {
        viewModelScope.launch {
            val result = repository.restoreEntry(entry)
            result.fold(
                onSuccess = { _events.tryEmit(FlightUiEvent.EntryRestored) },
                onFailure = { _events.tryEmit(FlightUiEvent.Error) }
            )
        }
    }

    fun batchUpdateEntries(ids: Collection<String>, update: BatchEntryUpdate, onSuccess: () -> Unit = {}) {
        if (_isMutating.value || ids.isEmpty() || !update.hasAnyChange) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = try {
                repository.batchUpdate(ids, update)
            } finally {
                _isMutating.value = false
            }
            result.fold(
                onSuccess = { count ->
                    _events.tryEmit(FlightUiEvent.BatchUpdated(count))
                    onSuccess()
                },
                onFailure = { _events.tryEmit(FlightUiEvent.Error) }
            )
        }
    }

    fun batchDeleteEntries(ids: Collection<String>, onSuccess: () -> Unit = {}) {
        if (_isMutating.value || ids.isEmpty()) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = try {
                repository.deleteEntries(ids)
            } finally {
                _isMutating.value = false
            }
            result.fold(
                onSuccess = { count ->
                    _events.tryEmit(FlightUiEvent.BatchDeleted(count))
                    onSuccess()
                },
                onFailure = { _events.tryEmit(FlightUiEvent.Error) }
            )
        }
    }

    fun deleteEntry(entryId: String, isUndo: Boolean = false, onSuccess: () -> Unit = {}) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = try {
                repository.deleteEntry(entryId)
            } finally {
                _isMutating.value = false
            }
            result.fold(
                onSuccess = {
                    _events.tryEmit(if (isUndo) FlightUiEvent.EntryUndone else FlightUiEvent.EntryDeleted)
                    onSuccess()
                },
                onFailure = { _events.tryEmit(FlightUiEvent.Error) }
            )
        }
    }

    fun clearAllEntries(onSuccess: () -> Unit = {}) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = try {
                repository.deleteAll()
            } finally {
                _isMutating.value = false
            }
            result.fold(
                onSuccess = {
                    _events.tryEmit(FlightUiEvent.AllCleared)
                    onSuccess()
                },
                onFailure = { _events.tryEmit(FlightUiEvent.Error) }
            )
        }
    }

    fun startStopwatch() {
        if (_stopwatchStartMillis.value != null) return
        val startedAt = SystemClock.elapsedRealtime()
        _stopwatchStartMillis.value = startedAt
        _isStopwatchPaused.value = false
        FlightWidgetUpdater.setTimerRunning(appContext, running = true, startElapsedMs = startedAt)
    }

    fun stopStopwatchAndConsume(): StopwatchResult? {
        val isRunning = FlightWidgetUpdater.isTimerRunning(appContext)
        if (!isRunning && _stopwatchStartMillis.value == null) return null
        val totalElapsedMs = FlightWidgetUpdater.getTimerAccumulatedElapsed(appContext)
        _stopwatchStartMillis.value = null
        _isStopwatchPaused.value = false
        FlightWidgetUpdater.setTimerRunning(appContext, running = false)
        val maxElapsedMs = EntryConstraints.MAX_DURATION_MINUTES.toLong() * 60_000L
        val elapsedMs = totalElapsedMs.coerceIn(0L, maxElapsedMs)
        val elapsedSeconds = (elapsedMs / 1_000L).toInt()
        val roundedMinutes = ((elapsedMs + 30_000L) / 60_000L).toInt()
            .coerceIn(EntryConstraints.MIN_DURATION_MINUTES, EntryConstraints.MAX_DURATION_MINUTES)
        return StopwatchResult(
            elapsedSeconds = elapsedSeconds,
            durationMinutes = roundedMinutes,
            elapsedMillis = elapsedMs
        )
    }

    fun setHistoryRange(filter: HistoryRangeFilter) {
        _historyRange.value = filter
        _historySelectedDayKey.value = null
        _historySelectedDayMillis.value = null
    }

    fun toggleHistoryMood(mood: MoodTag) {
        val current = _historyMood.value
        _historyMood.value = if (mood in current) current - mood else current + mood
    }

    fun toggleHistoryFavoritesOnly() {
        _historyFavoritesOnly.value = !_historyFavoritesOnly.value
    }

    fun selectHistoryDay(dayKey: String?, dayStartMillis: Long?) {
        if (_historySelectedDayKey.value == dayKey) {
            _historySelectedDayKey.value = null
            _historySelectedDayMillis.value = null
        } else {
            _historySelectedDayKey.value = dayKey
            _historySelectedDayMillis.value = dayStartMillis
            _historyRange.value = HistoryRangeFilter.ALL
        }
    }

    fun focusHistoryOnDay(dayKey: String, dayStartMillis: Long) {
        _historySelectedDayKey.value = dayKey
        _historySelectedDayMillis.value = dayStartMillis
        _historyRange.value = HistoryRangeFilter.ALL
        _historyMood.value = emptySet()
        _historyFavoritesOnly.value = false
    }

    fun clearHistoryFilters() {
        _historyRange.value = HistoryRangeFilter.ALL
        _historyMood.value = emptySet()
        _historyFavoritesOnly.value = false
        _historySelectedDayKey.value = null
        _historySelectedDayMillis.value = null
    }

    fun toggleHistoryCalendar() {
        _historyCalendarExpanded.value = !_historyCalendarExpanded.value
    }

    fun stepHistoryCalendarMonth(delta: Int) {
        _historyCalendarMonthOffset.value = (_historyCalendarMonthOffset.value + delta).coerceAtMost(0)
    }

    fun setTrendMode(mode: TrendPeriodMode) {
        if (_trendMode.value != mode) {
            _trendMode.value = mode
            _trendPeriodOffset.value = 0
        }
    }

    fun stepTrendPeriod(delta: Int) {
        _trendPeriodOffset.value = (_trendPeriodOffset.value + delta).coerceAtMost(0)
    }

    fun resetTrendPeriod() {
        _trendPeriodOffset.value = 0
    }
}
