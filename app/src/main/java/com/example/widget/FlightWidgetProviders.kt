package com.example.widget

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.widget.RemoteViews
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.data.FlightEntryRepository
import com.example.data.PreferencesRepository
import com.example.domain.DateTimeUtils
import com.example.model.FlightEntry
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

const val ACTION_WIDGET_PLUS_ONE = "${BuildConfig.APPLICATION_ID}.action.WIDGET_PLUS_ONE"
const val ACTION_WIDGET_PINNED = "${BuildConfig.APPLICATION_ID}.action.WIDGET_PINNED"

enum class PinRequestResult {
    REQUESTED,
    REQUESTED_OEM_MAY_BLOCK,
    UNSUPPORTED
}

enum class WidgetSize(
    val layoutRes: Int,
    val isCircularButton: Boolean,
    val providerClass: Class<out AppWidgetProvider>
) {
    W2X1(R.layout.widget_flight_2x1, false, FlightWidget2x1Provider::class.java),
    W4X1(R.layout.widget_flight_4x1, false, FlightWidget4x1Provider::class.java),
    W2X2(R.layout.widget_flight_2x2, true, FlightWidget2x2Provider::class.java),
    W4X2(R.layout.widget_flight_4x2, true, FlightWidget4x2Provider::class.java)
}

/**
 * Zero-bitmap, low-latency AppWidget controller.
 * - Uses native RenderThread AnimatedVectorDrawable inside ProgressBar for 60/120/144Hz takeoff FX
 *   (2 tiny Binder IPCs per tap instead of streaming bitmaps).
 * - Uses native vertical ProgressBar columns for the 4x2 7-day mini chart (zero bitmap parceling).
 * - Maintains a compact persisted snapshot (scrubbed when privacy masking is enabled) so +1 taps
 *   update counts and start the animation immediately without waiting for Room/KeyStore decrypts.
 * - Serializes DB writes independently from the animation settle timer so rapid taps are never lost.
 */
object FlightWidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private val snapshotLock = Any()
    private val refreshLock = Any()

    private val lastTapByWidgetId = ConcurrentHashMap<Int, Long>()
    private val settleJobs = ConcurrentHashMap<Int, Job>()
    private val cachedIdsBySize = ConcurrentHashMap<WidgetSize, IntArray>()

    private val _pinConfirmedEvents = MutableSharedFlow<WidgetSize>(extraBufferCapacity = 4)
    val pinConfirmedEvents: SharedFlow<WidgetSize> = _pinConfirmedEvents.asSharedFlow()

    private val singleCharWeekdays = arrayOf("一", "二", "三", "四", "五", "六", "日")
    private val barViewIds = intArrayOf(
        R.id.widget_bar_0, R.id.widget_bar_1, R.id.widget_bar_2,
        R.id.widget_bar_3, R.id.widget_bar_4, R.id.widget_bar_5, R.id.widget_bar_6
    )
    private val barValIds = intArrayOf(
        R.id.widget_bar_val_0, R.id.widget_bar_val_1, R.id.widget_bar_val_2,
        R.id.widget_bar_val_3, R.id.widget_bar_val_4, R.id.widget_bar_val_5, R.id.widget_bar_val_6
    )
    private val barDayIds = intArrayOf(
        R.id.widget_bar_day_0, R.id.widget_bar_day_1, R.id.widget_bar_day_2,
        R.id.widget_bar_day_3, R.id.widget_bar_day_4, R.id.widget_bar_day_5, R.id.widget_bar_day_6
    )

    @Volatile
    private var entryRepo: FlightEntryRepository? = null

    @Volatile
    private var prefsRepo: PreferencesRepository? = null

    @Volatile
    private var snapshotPrefs: SharedPreferences? = null

    @Volatile
    private var memSnapshot: WidgetSnapshot? = null

    @Volatile
    private var snapshotEpoch: Long = 0L

    @Volatile
    private var lastRefreshElapsedMs: Long = 0L

    private var pendingRefreshJob: Job? = null

    private const val SNAPSHOT_PREFS_NAME = "flight_widget_snapshot"
    private const val LAYOUT_VERSION = 2
    private const val DEBOUNCE_MS = 160L
    private const val ANIM_SETTLE_DELAY_MS = 540L

    private const val KEY_VALID = "valid"
    private const val KEY_LAYOUT_VER = "layout_ver"
    private const val KEY_DAY_KEY = "day_key"
    private const val KEY_WEEK_START = "week_start"
    private const val KEY_TODAY = "today"
    private const val KEY_WEEK = "week"
    private const val KEY_LAST = "last"
    private const val KEY_BARS = "bars"
    private const val KEY_HIDE = "hide"

    private class WidgetSnapshot(
        val layoutVersion: Int,
        val dayKey: String,
        val weekStartMillis: Long,
        val todayCount: Int,
        val weekCount: Int,
        val lastOccurredAtMillis: Long?,
        val sevenDayCounts: IntArray,
        val hideNumbers: Boolean
    ) {
        fun withIncrement(nowMillis: Long): WidgetSnapshot {
            if (hideNumbers) return this
            val nextBars = sevenDayCounts.copyOf(7)
            nextBars[6] = nextBars[6] + 1
            return WidgetSnapshot(
                layoutVersion = layoutVersion,
                dayKey = dayKey,
                weekStartMillis = weekStartMillis,
                todayCount = todayCount + 1,
                weekCount = weekCount + 1,
                lastOccurredAtMillis = nowMillis,
                sevenDayCounts = nextBars,
                hideNumbers = false
            )
        }
    }

    private fun getEntryRepo(appContext: Context): FlightEntryRepository =
        entryRepo ?: synchronized(this) {
            entryRepo ?: FlightEntryRepository(appContext).also { entryRepo = it }
        }

    private fun getPrefsRepo(appContext: Context): PreferencesRepository =
        prefsRepo ?: synchronized(this) {
            prefsRepo ?: PreferencesRepository(appContext).also { prefsRepo = it }
        }

    private fun getSnapshotPrefs(appContext: Context): SharedPreferences =
        snapshotPrefs ?: synchronized(this) {
            snapshotPrefs ?: appContext.getSharedPreferences(SNAPSHOT_PREFS_NAME, Context.MODE_PRIVATE)
                .also { snapshotPrefs = it }
        }

    private fun invalidateSnapshot(appContext: Context) {
        synchronized(snapshotLock) {
            snapshotEpoch += 1L
            memSnapshot = null
            getSnapshotPrefs(appContext).edit().putBoolean(KEY_VALID, false).apply()
        }
    }

    private fun loadSnapshotLocked(appContext: Context): WidgetSnapshot? {
        memSnapshot?.let { return it }
        val sp = getSnapshotPrefs(appContext)
        if (!sp.getBoolean(KEY_VALID, false)) return null
        val layoutVer = sp.getInt(KEY_LAYOUT_VER, 0)
        val dayKey = sp.getString(KEY_DAY_KEY, null) ?: return null
        val weekStart = sp.getLong(KEY_WEEK_START, 0L)
        val hide = sp.getBoolean(KEY_HIDE, false)
        val bars = IntArray(7)
        if (!hide) {
            val rawBars = sp.getString(KEY_BARS, null)
            if (rawBars != null) {
                val parts = rawBars.split(',')
                for (i in 0 until minOf(7, parts.size)) {
                    bars[i] = parts[i].toIntOrNull()?.coerceAtLeast(0) ?: 0
                }
            }
        }
        val lastRaw = sp.getLong(KEY_LAST, -1L)
        return WidgetSnapshot(
            layoutVersion = layoutVer,
            dayKey = dayKey,
            weekStartMillis = weekStart,
            todayCount = if (hide) 0 else sp.getInt(KEY_TODAY, 0).coerceAtLeast(0),
            weekCount = if (hide) 0 else sp.getInt(KEY_WEEK, 0).coerceAtLeast(0),
            lastOccurredAtMillis = if (hide || lastRaw < 0L) null else lastRaw,
            sevenDayCounts = bars,
            hideNumbers = hide
        ).also { memSnapshot = it }
    }

    private fun saveSnapshotLocked(appContext: Context, snapshot: WidgetSnapshot) {
        memSnapshot = snapshot
        val editor = getSnapshotPrefs(appContext).edit()
            .putBoolean(KEY_VALID, true)
            .putInt(KEY_LAYOUT_VER, snapshot.layoutVersion)
            .putString(KEY_DAY_KEY, snapshot.dayKey)
            .putLong(KEY_WEEK_START, snapshot.weekStartMillis)
            .putBoolean(KEY_HIDE, snapshot.hideNumbers)
        if (snapshot.hideNumbers) {
            // Scrub numeric counts from disk whenever privacy masking is enabled
            editor.putInt(KEY_TODAY, 0)
                .putInt(KEY_WEEK, 0)
                .putLong(KEY_LAST, -1L)
                .putString(KEY_BARS, "0,0,0,0,0,0,0")
        } else {
            val barsCsv = buildString(16) {
                for (i in 0 until 7) {
                    if (i > 0) append(',')
                    append(snapshot.sevenDayCounts[i])
                }
            }
            editor.putInt(KEY_TODAY, snapshot.todayCount)
                .putInt(KEY_WEEK, snapshot.weekCount)
                .putLong(KEY_LAST, snapshot.lastOccurredAtMillis ?: -1L)
                .putString(KEY_BARS, barsCsv)
        }
        editor.apply()
    }

    private fun getWidgetIds(
        appContext: Context,
        manager: AppWidgetManager,
        size: WidgetSize,
        forceRefresh: Boolean = false
    ): IntArray {
        if (!forceRefresh) {
            cachedIdsBySize[size]?.let { return it }
        }
        val ids = manager.getAppWidgetIds(ComponentName(appContext, size.providerClass))
        cachedIdsBySize[size] = ids
        return ids
    }

    /** Refreshes widgets only when idle and at least [minIntervalMs] has elapsed since last refresh. */
    fun refreshIfStale(context: Context, minIntervalMs: Long = 60_000L) {
        if (settleJobs.isNotEmpty()) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastRefreshElapsedMs < minIntervalMs) return
        val appContext = context.applicationContext
        synchronized(refreshLock) {
            if (pendingRefreshJob?.isActive == true) return
            pendingRefreshJob = scope.launch {
                runCatching { writeMutex.withLock { refreshAllNowLocked(appContext, forceFull = false) } }
            }
        }
    }

    /** Invalidates cached snapshot and schedules a coalesced refresh of every placed widget. */
    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        invalidateSnapshot(appContext)
        synchronized(refreshLock) {
            pendingRefreshJob?.cancel()
            pendingRefreshJob = scope.launch {
                runCatching { writeMutex.withLock { refreshAllNowLocked(appContext, forceFull = true) } }
            }
        }
    }

    /** Suspends until all placed widgets across all 4 sizes are updated. */
    suspend fun refreshAllNow(context: Context) {
        val appContext = context.applicationContext
        invalidateSnapshot(appContext)
        writeMutex.withLock { refreshAllNowLocked(appContext, forceFull = true) }
    }

    private suspend fun refreshAllNowLocked(appContext: Context, forceFull: Boolean) {
        val manager = AppWidgetManager.getInstance(appContext)
        val idsBySize = ArrayList<Pair<WidgetSize, IntArray>>(4)
        for (size in WidgetSize.entries) {
            val ids = getWidgetIds(appContext, manager, size, forceRefresh = true)
            if (ids.isNotEmpty()) {
                idsBySize.add(size to ids)
            }
        }
        if (idsBySize.isEmpty()) return

        val prevLayoutVer = synchronized(snapshotLock) { loadSnapshotLocked(appContext)?.layoutVersion ?: 0 }
        val needsFullInflate = forceFull || prevLayoutVer != LAYOUT_VERSION
        val now = System.currentTimeMillis()
        val snapshot = computeSnapshotFromDb(appContext, now)
        synchronized(snapshotLock) {
            snapshotEpoch += 1L
            saveSnapshotLocked(appContext, snapshot)
        }

        for ((size, ids) in idsBySize) {
            for (id in ids) {
                if (needsFullInflate && !settleJobs.containsKey(id)) {
                    manager.updateAppWidget(id, buildRestingViews(appContext, size, id, snapshot, now))
                } else {
                    val partial = RemoteViews(appContext.packageName, size.layoutRes)
                    bindDataViews(appContext, partial, size, snapshot, now)
                    manager.partiallyUpdateAppWidget(id, partial)
                }
            }
        }
        lastRefreshElapsedMs = SystemClock.elapsedRealtime()
    }

    internal suspend fun updateIdsNow(context: Context, size: WidgetSize, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        getWidgetIds(appContext, manager, size, forceRefresh = true)

        writeMutex.withLock {
            val now = System.currentTimeMillis()
            val snapshot = computeSnapshotFromDb(appContext, now)
            synchronized(snapshotLock) {
                snapshotEpoch += 1L
                saveSnapshotLocked(appContext, snapshot)
            }
            for (id in appWidgetIds) {
                settleJobs.remove(id)?.cancel()
                manager.updateAppWidget(id, buildRestingViews(appContext, size, id, snapshot, now))
            }
            lastRefreshElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    internal fun handlePlusOne(
        context: Context,
        size: WidgetSize,
        appWidgetId: Int,
        pendingResult: BroadcastReceiver.PendingResult
    ) {
        val nowElapsed = SystemClock.elapsedRealtime()
        val prev = lastTapByWidgetId[appWidgetId] ?: 0L
        if (nowElapsed - prev < DEBOUNCE_MS) {
            runCatching { pendingResult.finish() }
            return
        }
        lastTapByWidgetId[appWidgetId] = nowElapsed

        val appContext = context.applicationContext
        // Each tap runs its DB write in an uncancelled serialized coroutine so rapid taps never drop entries
        scope.launch {
            var settleJob: Job? = null
            try {
                val manager = AppWidgetManager.getInstance(appContext)
                if (!isValidWidgetId(appContext, manager, size, appWidgetId)) return@launch

                val now = System.currentTimeMillis()
                val todayKey = DateTimeUtils.dayKey(now)
                val weekStart = DateTimeUtils.startOfWeekMonday(now, 0)

                val isFreshLayout: Boolean
                val optimistic: WidgetSnapshot?
                val tapEpoch: Long
                synchronized(snapshotLock) {
                    val current = loadSnapshotLocked(appContext)
                    isFreshLayout = current != null && current.layoutVersion == LAYOUT_VERSION
                    val canOptimistic = isFreshLayout &&
                        (current!!.hideNumbers || (current.dayKey == todayKey && current.weekStartMillis == weekStart))
                    if (canOptimistic) {
                        optimistic = current!!.withIncrement(now)
                        saveSnapshotLocked(appContext, optimistic)
                    } else {
                        optimistic = null
                    }
                    tapEpoch = snapshotEpoch
                }

                if (optimistic != null) {
                    // Fast path: 1 tiny zero-bitmap partial update (counts + active button + 120Hz AVD trigger)
                    val launchViews = RemoteViews(appContext.packageName, size.layoutRes).apply {
                        bindDataViews(appContext, this, size, optimistic, now)
                        applyLaunchVisuals(this, size)
                    }
                    runCatching { manager.partiallyUpdateAppWidget(appWidgetId, launchViews) }
                    settleJob = scheduleSettle(appContext, manager, size, appWidgetId)

                    // Update any other placed sibling widgets using the same in-memory snapshot (no DB read)
                    syncSiblingWidgets(appContext, manager, size, appWidgetId, optimistic, now)

                    val addOk = writeMutex.withLock {
                        val ok = getEntryRepo(appContext).quickAdd(refreshWidgets = false).isSuccess
                        if (!ok) {
                            invalidateSnapshot(appContext)
                            refreshAllNowLocked(appContext, forceFull = false)
                        } else if (snapshotEpoch != tapEpoch) {
                            // A concurrent app-side edit invalidated the snapshot while our write waited
                            refreshAllNowLocked(appContext, forceFull = false)
                        }
                        ok
                    }
                    if (addOk) {
                        lastRefreshElapsedMs = SystemClock.elapsedRealtime()
                    }
                } else {
                    // Cold / midnight-rollover / post-upgrade path
                    if (isFreshLayout) {
                        val launchViews = RemoteViews(appContext.packageName, size.layoutRes).apply {
                            applyLaunchVisuals(this, size)
                        }
                        runCatching { manager.partiallyUpdateAppWidget(appWidgetId, launchViews) }
                        settleJob = scheduleSettle(appContext, manager, size, appWidgetId)
                    } else {
                        pushButtonState(appContext, manager, size, appWidgetId, active = true)
                    }

                    writeMutex.withLock {
                        val addResult = getEntryRepo(appContext).quickAdd(refreshWidgets = false)
                        if (addResult.isFailure) {
                            if (!isFreshLayout) {
                                pushButtonState(appContext, manager, size, appWidgetId, active = false)
                            }
                            return@withLock
                        }

                        val freshNow = System.currentTimeMillis()
                        val snapshot = computeSnapshotFromDb(appContext, freshNow)
                        synchronized(snapshotLock) {
                            snapshotEpoch += 1L
                            saveSnapshotLocked(appContext, snapshot)
                        }

                        if (!isFreshLayout) {
                            // First tap after upgrading to the new layout before onUpdate ran: full re-inflate
                            settleJob?.cancel()
                            settleJob = null
                            for (otherSize in WidgetSize.entries) {
                                val ids = getWidgetIds(appContext, manager, otherSize, forceRefresh = true)
                                for (id in ids) {
                                    manager.updateAppWidget(
                                        id,
                                        buildRestingViews(appContext, otherSize, id, snapshot, freshNow)
                                    )
                                }
                            }
                        } else {
                            val dataViews = RemoteViews(appContext.packageName, size.layoutRes)
                            bindDataViews(appContext, dataViews, size, snapshot, freshNow)
                            runCatching { manager.partiallyUpdateAppWidget(appWidgetId, dataViews) }
                            syncSiblingWidgets(appContext, manager, size, appWidgetId, snapshot, freshNow)
                        }
                        lastRefreshElapsedMs = SystemClock.elapsedRealtime()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                runCatching { writeMutex.withLock { refreshAllNowLocked(appContext, forceFull = true) } }
            } finally {
                // Keep BroadcastReceiver alive until settle finishes (returns immediately if superseded by a newer tap)
                runCatching { settleJob?.join() }
                runCatching { pendingResult.finish() }
            }
        }
    }

    private fun isValidWidgetId(
        appContext: Context,
        manager: AppWidgetManager,
        size: WidgetSize,
        appWidgetId: Int
    ): Boolean {
        cachedIdsBySize[size]?.let { cached ->
            if (appWidgetId in cached) return true
        }
        val fresh = getWidgetIds(appContext, manager, size, forceRefresh = true)
        return appWidgetId in fresh
    }

    private fun syncSiblingWidgets(
        appContext: Context,
        manager: AppWidgetManager,
        tappedSize: WidgetSize,
        tappedId: Int,
        snapshot: WidgetSnapshot,
        nowMillis: Long
    ) {
        for (otherSize in WidgetSize.entries) {
            val ids = getWidgetIds(appContext, manager, otherSize, forceRefresh = false)
            for (id in ids) {
                if (otherSize == tappedSize && id == tappedId) continue
                val partial = RemoteViews(appContext.packageName, otherSize.layoutRes)
                bindDataViews(appContext, partial, otherSize, snapshot, nowMillis)
                runCatching { manager.partiallyUpdateAppWidget(id, partial) }
            }
        }
    }

    private fun scheduleSettle(
        appContext: Context,
        manager: AppWidgetManager,
        size: WidgetSize,
        appWidgetId: Int
    ): Job {
        settleJobs[appWidgetId]?.cancel()
        lateinit var job: Job
        job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                delay(ANIM_SETTLE_DELAY_MS)
                val settle = RemoteViews(appContext.packageName, size.layoutRes).apply {
                    setInt(R.id.widget_btn_plus_one, "setBackgroundResource", restingButtonBg(size))
                    setViewVisibility(R.id.widget_btn_icon, View.VISIBLE)
                    setViewVisibility(R.id.widget_fx_anim, View.GONE)
                }
                runCatching { manager.partiallyUpdateAppWidget(appWidgetId, settle) }
            } finally {
                settleJobs.remove(appWidgetId, job)
            }
        }
        settleJobs[appWidgetId] = job
        job.start()
        return job
    }

    private suspend fun computeSnapshotFromDb(appContext: Context, nowMillis: Long): WidgetSnapshot {
        val prefs = getPrefsRepo(appContext).getOnce()
        val dayKey = DateTimeUtils.dayKey(nowMillis)
        val weekStart = DateTimeUtils.startOfWeekMonday(nowMillis, 0)
        if (prefs.widgetHideNumbers) {
            return WidgetSnapshot(
                layoutVersion = LAYOUT_VERSION,
                dayKey = dayKey,
                weekStartMillis = weekStart,
                todayCount = 0,
                weekCount = 0,
                lastOccurredAtMillis = null,
                sevenDayCounts = IntArray(7),
                hideNumbers = true
            )
        }
        val entries = getEntryRepo(appContext).getAllOnce()
        return buildSnapshotFromEntries(entries, nowMillis, dayKey, weekStart)
    }

    private fun buildSnapshotFromEntries(
        entries: List<FlightEntry>,
        nowMillis: Long,
        dayKey: String,
        weekStart: Long
    ): WidgetSnapshot {
        val todayStart = DateTimeUtils.startOfDay(nowMillis)
        val firstBarStart = DateTimeUtils.addDays(todayStart, -6)
        val barCounts = IntArray(7)
        var todayCount = 0
        var weekCount = 0
        var lastMillis: Long? = null

        val barDayKeys = Array(7) { offset ->
            DateTimeUtils.dayKey(DateTimeUtils.addDays(firstBarStart, offset))
        }

        for (entry in entries) {
            val t = entry.occurredAtMillis
            if (lastMillis == null || t > lastMillis) lastMillis = t
            if (t >= todayStart) todayCount++
            if (t >= weekStart) weekCount++
            if (t >= firstBarStart) {
                val k = DateTimeUtils.dayKey(t)
                for (i in 0 until 7) {
                    if (barDayKeys[i] == k) {
                        barCounts[i]++
                        break
                    }
                }
            }
        }

        return WidgetSnapshot(
            layoutVersion = LAYOUT_VERSION,
            dayKey = dayKey,
            weekStartMillis = weekStart,
            todayCount = todayCount,
            weekCount = weekCount,
            lastOccurredAtMillis = lastMillis,
            sevenDayCounts = barCounts,
            hideNumbers = false
        )
    }

    internal fun launchUpdate(
        context: Context,
        size: WidgetSize,
        appWidgetIds: IntArray,
        pendingResult: BroadcastReceiver.PendingResult
    ) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                updateIdsNow(appContext, size, appWidgetIds)
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    internal fun onWidgetsDeleted(size: WidgetSize, appWidgetIds: IntArray) {
        cachedIdsBySize.remove(size)
        for (id in appWidgetIds) {
            lastTapByWidgetId.remove(id)
            settleJobs.remove(id)?.cancel()
        }
    }

    internal fun onWidgetSetChanged(size: WidgetSize) {
        cachedIdsBySize.remove(size)
    }

    internal fun onWidgetPinned(size: WidgetSize) {
        cachedIdsBySize.remove(size)
        _pinConfirmedEvents.tryEmit(size)
    }

    fun isVivoOrIqoo(): Boolean {
        val manufacturer = Build.MANUFACTURER?.lowercase(Locale.ROOT).orEmpty()
        val brand = Build.BRAND?.lowercase(Locale.ROOT).orEmpty()
        return manufacturer.contains("vivo") || manufacturer.contains("iqoo") ||
            brand.contains("vivo") || brand.contains("iqoo")
    }

    fun openAppDetailsSettings(context: Context): Boolean = runCatching {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun requestPin(context: Context, size: WidgetSize, hideNumbers: Boolean = false): PinRequestResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return PinRequestResult.UNSUPPORTED
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val supported = runCatching { manager.isRequestPinAppWidgetSupported }.getOrDefault(false)
        if (!supported) return PinRequestResult.UNSUPPORTED

        val now = System.currentTimeMillis()
        val cached = synchronized(snapshotLock) { loadSnapshotLocked(appContext) }
        val effectiveHide = hideNumbers || (cached?.hideNumbers == true)
        val previewSnapshot = if (cached != null && !effectiveHide) {
            cached
        } else {
            WidgetSnapshot(
                layoutVersion = LAYOUT_VERSION,
                dayKey = DateTimeUtils.dayKey(now),
                weekStartMillis = DateTimeUtils.startOfWeekMonday(now, 0),
                todayCount = 0,
                weekCount = 0,
                lastOccurredAtMillis = null,
                sevenDayCounts = IntArray(7),
                hideNumbers = effectiveHide
            )
        }

        val previewViews = RemoteViews(appContext.packageName, size.layoutRes).apply {
            bindDataViews(appContext, this, size, previewSnapshot, now)
            setInt(R.id.widget_btn_plus_one, "setBackgroundResource", restingButtonBg(size))
            setViewVisibility(R.id.widget_btn_icon, View.VISIBLE)
            setViewVisibility(R.id.widget_fx_anim, View.GONE)
        }
        val extras = Bundle().apply {
            putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, previewViews)
        }
        val callbackIntent = Intent(ACTION_WIDGET_PINNED).apply {
            component = ComponentName(appContext, size.providerClass)
            setPackage(appContext.packageName)
        }
        val successCallback = PendingIntent.getBroadcast(
            appContext,
            200_000 + size.ordinal,
            callbackIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val provider = ComponentName(appContext, size.providerClass)
        val accepted = runCatching {
            manager.requestPinAppWidget(provider, extras, successCallback)
        }.getOrDefault(false)
        if (!accepted) return PinRequestResult.UNSUPPORTED
        return if (isVivoOrIqoo()) PinRequestResult.REQUESTED_OEM_MAY_BLOCK else PinRequestResult.REQUESTED
    }

    fun isPinSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching { AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported }
            .getOrDefault(false)
    }

    private fun restingButtonBg(size: WidgetSize): Int =
        if (size.isCircularButton) R.drawable.widget_btn_circle else R.drawable.widget_btn_launch

    private fun activeButtonBg(size: WidgetSize): Int =
        if (size.isCircularButton) R.drawable.widget_btn_circle_active else R.drawable.widget_btn_launch_active

    private fun applyLaunchVisuals(views: RemoteViews, size: WidgetSize) {
        views.setInt(R.id.widget_btn_plus_one, "setBackgroundResource", activeButtonBg(size))
        views.setViewVisibility(R.id.widget_btn_icon, View.INVISIBLE)
        // Toggle GONE -> VISIBLE so rapid taps cleanly restart the RenderThread AVD
        views.setViewVisibility(R.id.widget_fx_anim, View.GONE)
        views.setViewVisibility(R.id.widget_fx_anim, View.VISIBLE)
    }

    private fun pushButtonState(
        context: Context,
        manager: AppWidgetManager,
        size: WidgetSize,
        appWidgetId: Int,
        active: Boolean
    ) {
        val partial = RemoteViews(context.packageName, size.layoutRes).apply {
            setInt(
                R.id.widget_btn_plus_one,
                "setBackgroundResource",
                if (active) activeButtonBg(size) else restingButtonBg(size)
            )
            setViewVisibility(R.id.widget_btn_icon, if (active) View.INVISIBLE else View.VISIBLE)
        }
        runCatching { manager.partiallyUpdateAppWidget(appWidgetId, partial) }
    }

    private fun bindDataViews(
        context: Context,
        views: RemoteViews,
        size: WidgetSize,
        snapshot: WidgetSnapshot,
        nowMillis: Long
    ) {
        val hideNumbers = snapshot.hideNumbers
        val mask = "••"
        val todayText = if (hideNumbers) mask else snapshot.todayCount.toString()
        val weekText = if (hideNumbers) mask else snapshot.weekCount.toString()
        val lastMillis = snapshot.lastOccurredAtMillis
        val streakText = when {
            hideNumbers -> mask
            lastMillis == null -> "—"
            else -> {
                val calmDays = DateTimeUtils.daysBetween(lastMillis, nowMillis).coerceAtLeast(0)
                "$calmDays${context.getString(R.string.counter_unit_days)}"
            }
        }

        views.setTextViewText(R.id.widget_today_count, todayText)

        when (size) {
            WidgetSize.W2X1 -> {
                views.setTextViewText(R.id.widget_btn_text, "+1")
            }
            WidgetSize.W4X1 -> {
                views.setTextViewText(R.id.widget_week_count, weekText)
                views.setTextViewText(R.id.widget_streak_text, streakText)
                views.setTextViewText(R.id.widget_btn_text, context.getString(R.string.widget_launch_short))
            }
            WidgetSize.W2X2 -> {
                val badge = if (hideNumbers) "周 ••" else context.getString(R.string.widget_week_badge_fmt, snapshot.weekCount)
                views.setTextViewText(R.id.widget_week_badge, badge)
                views.setTextViewText(R.id.widget_footer_text, formatElapsedLabel(context, lastMillis, nowMillis, hideNumbers))
            }
            WidgetSize.W4X2 -> {
                views.setTextViewText(R.id.widget_week_count, weekText)
                views.setTextViewText(R.id.widget_streak_text, streakText)
                views.setTextViewText(R.id.widget_last_elapsed, formatElapsedLabel(context, lastMillis, nowMillis, hideNumbers))
                bindSevenDayBars(views, snapshot.sevenDayCounts, nowMillis, hideNumbers)
            }
        }
    }

    private fun bindSevenDayBars(
        views: RemoteViews,
        counts: IntArray,
        nowMillis: Long,
        hideNumbers: Boolean
    ) {
        var maxCount = 1
        if (!hideNumbers) {
            for (i in 0 until 7) {
                val c = counts[i]
                if (c > maxCount) maxCount = c
            }
        }
        val todayDow = (DateTimeUtils.dayOfWeekMon1Sun7(nowMillis) - 1).coerceIn(0, 6)
        for (i in 0 until 7) {
            val c = counts[i]
            val progress = when {
                hideNumbers -> 26
                c <= 0 -> 0
                else -> ((c * 100) / maxCount).coerceIn(16, 100)
            }
            views.setProgressBar(barViewIds[i], 100, progress, false)
            if (!hideNumbers && c > 0) {
                views.setTextViewText(barValIds[i], c.toString())
                views.setViewVisibility(barValIds[i], View.VISIBLE)
            } else {
                views.setViewVisibility(barValIds[i], View.INVISIBLE)
            }
            if (i < 6) {
                val dowIdx = (todayDow - (6 - i) + 7) % 7
                views.setTextViewText(barDayIds[i], singleCharWeekdays[dowIdx])
            }
        }
    }

    private fun formatElapsedLabel(
        context: Context,
        lastMillis: Long?,
        nowMillis: Long,
        hideNumbers: Boolean
    ): String {
        if (hideNumbers) return context.getString(R.string.widget_privacy_masked)
        if (lastMillis == null) return context.getString(R.string.counter_no_record_yet)
        return context.getString(
            R.string.widget_elapsed_fmt,
            DateTimeUtils.formatIntervalCompact((nowMillis - lastMillis).coerceAtLeast(0L))
        )
    }

    private fun buildRestingViews(
        context: Context,
        size: WidgetSize,
        appWidgetId: Int,
        snapshot: WidgetSnapshot,
        nowMillis: Long
    ): RemoteViews {
        val views = RemoteViews(context.packageName, size.layoutRes)
        bindDataViews(context, views, size, snapshot, nowMillis)

        views.setInt(R.id.widget_btn_plus_one, "setBackgroundResource", restingButtonBg(size))
        views.setViewVisibility(R.id.widget_btn_icon, View.VISIBLE)
        views.setViewVisibility(R.id.widget_fx_anim, View.GONE)

        // Click on widget body -> open app
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            appWidgetId * 10 + size.ordinal,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, openPending)

        // Click on +1 button -> high-priority foreground broadcast to this provider
        val plusIntent = Intent(ACTION_WIDGET_PLUS_ONE).apply {
            component = ComponentName(context, size.providerClass)
            setPackage(context.packageName)
            addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        val plusPending = PendingIntent.getBroadcast(
            context,
            100_000 + appWidgetId * 10 + size.ordinal,
            plusIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_btn_plus_one, plusPending)

        return views
    }
}

abstract class BaseFlightWidgetProvider(
    private val size: WidgetSize
) : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        FlightWidgetUpdater.onWidgetSetChanged(size)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        FlightWidgetUpdater.onWidgetSetChanged(size)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        FlightWidgetUpdater.launchUpdate(context, size, appWidgetIds, pendingResult)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        FlightWidgetUpdater.onWidgetsDeleted(size, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_WIDGET_PINNED -> {
                FlightWidgetUpdater.onWidgetPinned(size)
                return
            }
            ACTION_WIDGET_PLUS_ONE -> {
                val appWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

                // Move ID validation and all IPC off the main thread immediately
                val pendingResult = goAsync()
                FlightWidgetUpdater.handlePlusOne(context, size, appWidgetId, pendingResult)
            }
        }
    }
}

class FlightWidget2x1Provider : BaseFlightWidgetProvider(WidgetSize.W2X1)
class FlightWidget4x1Provider : BaseFlightWidgetProvider(WidgetSize.W4X1)
class FlightWidget2x2Provider : BaseFlightWidgetProvider(WidgetSize.W2X2)
class FlightWidget4x2Provider : BaseFlightWidgetProvider(WidgetSize.W4X2)
