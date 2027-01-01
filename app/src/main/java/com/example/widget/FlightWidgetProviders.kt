package com.example.widget

import android.app.Activity
import android.app.AlarmManager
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
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.widget.RemoteViews
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.data.CryptoManager
import com.example.data.FlightEntryRepository
import com.example.data.PreferencesRepository
import org.json.JSONArray
import org.json.JSONObject
import com.example.domain.DateTimeUtils
import com.example.model.FlightEntry
import com.example.model.ThemeMode
import com.example.model.UserGender
import com.example.model.WidgetThemeMode
import android.util.Base64
import com.example.util.AppLocaleHelper
import com.example.util.OemCompat
import com.example.util.OemFamily
import java.security.MessageDigest
import java.security.SecureRandom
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

const val ACTION_WIDGET_PLUS_ONE = "${BuildConfig.APPLICATION_ID}.action.WIDGET_PLUS_ONE"
const val ACTION_WIDGET_PINNED = "${BuildConfig.APPLICATION_ID}.action.WIDGET_PINNED"
const val ACTION_WIDGET_TICK = "${BuildConfig.APPLICATION_ID}.action.WIDGET_TICK"
const val ACTION_WIDGET_PAUSE_TOGGLE = "${BuildConfig.APPLICATION_ID}.action.WIDGET_PAUSE_TOGGLE"
private const val EXTRA_WIDGET_TOKEN = "${BuildConfig.APPLICATION_ID}.extra.WIDGET_TOKEN"

enum class PinRequestResult {
    REQUESTED,
    REQUESTED_OEM_MAY_BLOCK,
    UNSUPPORTED
}

enum class WidgetSize(
    val layoutRes: Int,
    val isCircularButton: Boolean,
    val settleDelayMs: Long,
    val providerClass: Class<out AppWidgetProvider>
) {
    W2X1(R.layout.widget_flight_2x1, true, 560L, FlightWidget2x1Provider::class.java),
    W4X1(R.layout.widget_flight_4x1, true, 680L, FlightWidget4x1Provider::class.java),
    W2X2(R.layout.widget_flight_2x2, true, 560L, FlightWidget2x2Provider::class.java),
    W4X2(R.layout.widget_flight_4x2, true, 560L, FlightWidget4x2Provider::class.java)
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

    private val _timerSyncVersion = MutableStateFlow(0L)
    val timerSyncVersion: StateFlow<Long> = _timerSyncVersion.asStateFlow()

    private val weekdayTinyResIds = intArrayOf(
        R.string.widget_wd_mon, R.string.widget_wd_tue, R.string.widget_wd_wed,
        R.string.widget_wd_thu, R.string.widget_wd_fri, R.string.widget_wd_sat,
        R.string.widget_wd_sun
    )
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

    @Volatile
    private var lastRenderedThemeKey: String? = null

    @Volatile
    private var timerStateLoaded: Boolean = false

    @Volatile
    private var cachedTimerRunning: Boolean = false

    @Volatile
    private var cachedTimerPaused: Boolean = false

    @Volatile
    private var cachedTimerStartElapsed: Long = -1L

    @Volatile
    private var cachedTimerAccumulatedMs: Long = 0L

    @Volatile
    private var cachedTimerBootCount: Int = -1

    private var pendingRefreshJob: Job? = null
    private var silentTickJob: Job? = null
    private var silentTickLastMillis: Long = -1L

    @Volatile
    private var msTickJob: Job? = null

    private const val SNAPSHOT_PREFS_NAME = "flight_widget_snapshot"
    private const val LAYOUT_VERSION = 7
    private const val MS_TICK_INTERVAL_MS = 125L
    private const val DEBOUNCE_MS = 160L
    private const val BLOCKED_OVERLAY_DELAY_MS = 2_600L
    private const val TICK_ALARM_REQUEST_CODE = 300_001

    private const val KEY_VALID = "valid"
    private const val KEY_LAYOUT_VER = "layout_ver"
    private const val KEY_HIDE = "hide"
    private const val KEY_DARK_OVERRIDE = "dark_override"
    private const val KEY_IS_FEMALE = "is_female"
    private const val KEY_SNAPSHOT_SEALED_V3 = "snapshot_sealed_v3"
    private const val WIDGET_SNAPSHOT_AAD = "widget:snapshot"
    // Legacy plaintext keys (read once for migration, then scrubbed on save)
    private const val KEY_DAY_KEY = "day_key"
    private const val KEY_WEEK_START = "week_start"
    private const val KEY_TODAY = "today"
    private const val KEY_WEEK = "week"
    private const val KEY_LAST = "last"
    private const val KEY_BARS = "bars"
    private const val KEY_TIMER_RUNNING = "timer_running"
    private const val KEY_TIMER_PAUSED = "timer_paused"
    private const val KEY_TIMER_START_ELAPSED = "timer_start_elapsed"
    private const val KEY_TIMER_ACCUMULATED_MS = "timer_accumulated_ms"
    private const val KEY_TIMER_BOOT_COUNT = "timer_boot_count"
    @Volatile
    private var cachedCurrentBootCount: Int = Int.MIN_VALUE

    @Volatile
    private var cachedActionToken: String? = null

    private const val KEY_WIDGET_ACTION_TOKEN = "widget_action_token"
    private const val KEY_WIDGET_TAKEOFF_SEQ = "widget_takeoff_seq"
    private const val KEY_PENDING_STOP_ENTRY_ID = "pending_widget_stop_entry_id"
    private const val KEY_PENDING_STOP_DURATION_MIN = "pending_widget_stop_duration_min"
    private const val KEY_PENDING_STOP_ELAPSED_MS = "pending_widget_stop_elapsed_ms"
    private const val KEY_PENDING_STOP_SAVED_AT_MS = "pending_widget_stop_saved_at_ms"

    data class PendingWidgetStop(
        val entryId: String,
        val durationMinutes: Int,
        val elapsedMillis: Long,
        val savedAtMillis: Long
    )

    private class WidgetSnapshot(
        val layoutVersion: Int,
        val dayKey: String,
        val weekStartMillis: Long,
        val todayCount: Int,
        val weekCount: Int,
        val lastOccurredAtMillis: Long?,
        val sevenDayCounts: IntArray,
        val hideNumbers: Boolean,
        val darkOverride: Boolean? = null,
        val isFemale: Boolean = false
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
                hideNumbers = false,
                darkOverride = darkOverride,
                isFemale = isFemale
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

    private fun currentBootCount(appContext: Context): Int {
        val cached = cachedCurrentBootCount
        if (cached != Int.MIN_VALUE) return cached
        val resolved = runCatching {
            Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, -1)
        }.getOrDefault(-1)
        cachedCurrentBootCount = resolved
        return resolved
    }

    internal fun getOrCreateActionToken(context: Context): String {
        cachedActionToken?.let { return it }
        val appContext = context.applicationContext
        synchronized(snapshotLock) {
            cachedActionToken?.let { return it }
            val sp = getSnapshotPrefs(appContext)
            val existing = sp.getString(KEY_WIDGET_ACTION_TOKEN, null)?.takeIf { it.length >= 32 }
            if (existing != null) {
                cachedActionToken = existing
                return existing
            }
            val raw = ByteArray(32)
            SecureRandom().nextBytes(raw)
            val generated = Base64.encodeToString(raw, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            sp.edit().putString(KEY_WIDGET_ACTION_TOKEN, generated).commit()
            cachedActionToken = generated
            return generated
        }
    }

    internal fun isValidActionToken(context: Context, intent: Intent): Boolean {
        val provided = intent.getStringExtra(EXTRA_WIDGET_TOKEN) ?: return false
        val expected = getOrCreateActionToken(context)
        return MessageDigest.isEqual(
            provided.toByteArray(Charsets.UTF_8),
            expected.toByteArray(Charsets.UTF_8)
        )
    }

    private fun ensureTimerStateLoaded(appContext: Context) {
        if (timerStateLoaded) return
        synchronized(snapshotLock) {
            if (timerStateLoaded) return
            val sp = getSnapshotPrefs(appContext)
            cachedTimerRunning = sp.getBoolean(KEY_TIMER_RUNNING, false)
            cachedTimerPaused = sp.getBoolean(KEY_TIMER_PAUSED, false)
            cachedTimerStartElapsed = sp.getLong(KEY_TIMER_START_ELAPSED, -1L)
            cachedTimerAccumulatedMs = sp.getLong(KEY_TIMER_ACCUMULATED_MS, 0L)
            cachedTimerBootCount = sp.getInt(KEY_TIMER_BOOT_COUNT, -1)
            timerStateLoaded = true
        }
    }

    /** Returns the active stopwatch elapsedRealtime start timestamp if valid in the current boot. */
    fun getActiveStopwatchStartElapsed(context: Context): Long? {
        val appContext = context.applicationContext
        ensureTimerStateLoaded(appContext)
        if (!cachedTimerRunning) return null
        val savedStart = cachedTimerStartElapsed
        val savedBoot = cachedTimerBootCount
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowBoot = currentBootCount(appContext)
        val rebooted = (nowBoot != -1 && savedBoot != -1 && nowBoot != savedBoot) || (savedStart > 0L && nowElapsed < savedStart)
        if (rebooted || (savedStart < 0L && !cachedTimerPaused)) {
            synchronized(snapshotLock) {
                cachedTimerRunning = false
                cachedTimerPaused = false
                cachedTimerStartElapsed = -1L
                cachedTimerAccumulatedMs = 0L
                cachedTimerBootCount = -1
                getSnapshotPrefs(appContext).edit()
                    .putBoolean(KEY_TIMER_RUNNING, false)
                    .putBoolean(KEY_TIMER_PAUSED, false)
                    .putLong(KEY_TIMER_START_ELAPSED, -1L)
                    .putLong(KEY_TIMER_ACCUMULATED_MS, 0L)
                    .putInt(KEY_TIMER_BOOT_COUNT, -1)
                    .apply()
            }
            return null
        }
        return savedStart
    }

    fun isTimerRunning(context: Context): Boolean = getActiveStopwatchStartElapsed(context) != null

    fun isTimerPaused(context: Context): Boolean {
        val appContext = context.applicationContext
        ensureTimerStateLoaded(appContext)
        return isTimerRunning(context) && cachedTimerPaused
    }

    internal data class TimerSnapshot(
        val running: Boolean,
        val paused: Boolean,
        val startElapsed: Long?,
        val accumulatedMs: Long
    )

    internal fun readTimerState(context: Context): TimerSnapshot {
        val appContext = context.applicationContext
        ensureTimerStateLoaded(appContext)
        val start = getActiveStopwatchStartElapsed(appContext)
            ?: return TimerSnapshot(running = false, paused = false, startElapsed = null, accumulatedMs = 0L)
        val paused: Boolean
        val accumulated: Long
        val latestStart: Long
        synchronized(snapshotLock) {
            if (!cachedTimerRunning) {
                return TimerSnapshot(running = false, paused = false, startElapsed = null, accumulatedMs = 0L)
            }
            paused = cachedTimerPaused
            accumulated = cachedTimerAccumulatedMs
            latestStart = cachedTimerStartElapsed
        }
        val effectiveStart = if (latestStart > 0L) latestStart else start
        val totalElapsed = if (paused || effectiveStart <= 0L) {
            accumulated
        } else {
            accumulated + (SystemClock.elapsedRealtime() - effectiveStart).coerceAtLeast(0L)
        }
        return TimerSnapshot(
            running = true,
            paused = paused,
            startElapsed = effectiveStart,
            accumulatedMs = totalElapsed
        )
    }

    fun getTimerAccumulatedElapsed(context: Context): Long {
        val appContext = context.applicationContext
        ensureTimerStateLoaded(appContext)
        if (!cachedTimerRunning) return 0L
        val accumulated = cachedTimerAccumulatedMs
        return if (cachedTimerPaused || cachedTimerStartElapsed <= 0L) {
            accumulated
        } else {
            val run = (SystemClock.elapsedRealtime() - cachedTimerStartElapsed).coerceAtLeast(0L)
            accumulated + run
        }
    }

    private fun savePendingWidgetStop(
        appContext: Context,
        entryId: String,
        durationMinutes: Int,
        elapsedMillis: Long,
        savedAtMillis: Long
    ) {
        synchronized(snapshotLock) {
            getSnapshotPrefs(appContext).edit()
                .putString(KEY_PENDING_STOP_ENTRY_ID, entryId)
                .putInt(KEY_PENDING_STOP_DURATION_MIN, durationMinutes)
                .putLong(KEY_PENDING_STOP_ELAPSED_MS, elapsedMillis)
                .putLong(KEY_PENDING_STOP_SAVED_AT_MS, savedAtMillis)
                .commit()
        }
    }

    fun getPendingWidgetStop(context: Context): PendingWidgetStop? {
        val sp = getSnapshotPrefs(context.applicationContext)
        val entryId = sp.getString(KEY_PENDING_STOP_ENTRY_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        val durationMinutes = sp.getInt(KEY_PENDING_STOP_DURATION_MIN, 0)
        val elapsedMillis = sp.getLong(KEY_PENDING_STOP_ELAPSED_MS, 0L)
        val savedAtMillis = sp.getLong(KEY_PENDING_STOP_SAVED_AT_MS, 0L)
        if (durationMinutes <= 0 || elapsedMillis < 0L) return null
        return PendingWidgetStop(
            entryId = entryId,
            durationMinutes = durationMinutes,
            elapsedMillis = elapsedMillis,
            savedAtMillis = savedAtMillis
        )
    }

    fun clearPendingWidgetStop(context: Context) {
        val appContext = context.applicationContext
        synchronized(snapshotLock) {
            getSnapshotPrefs(appContext).edit()
                .remove(KEY_PENDING_STOP_ENTRY_ID)
                .remove(KEY_PENDING_STOP_DURATION_MIN)
                .remove(KEY_PENDING_STOP_ELAPSED_MS)
                .remove(KEY_PENDING_STOP_SAVED_AT_MS)
                .apply()
        }
    }

    fun toggleTimerPause(
        context: Context,
        fromWidget: Boolean = false,
        refreshAsync: Boolean = true
    ): Boolean {
        val appContext = context.applicationContext
        ensureTimerStateLoaded(appContext)
        if (!cachedTimerRunning) return false
        val nowElapsed = SystemClock.elapsedRealtime()
        val wasPaused = cachedTimerPaused
        val nowPaused: Boolean
        val accumulatedSnapshot: Long
        val startSnapshot: Long?
        synchronized(snapshotLock) {
            if (wasPaused) {
                // Resume timer
                cachedTimerPaused = false
                cachedTimerStartElapsed = nowElapsed
                nowPaused = false
            } else {
                // Pause timer
                val currentRun = if (cachedTimerStartElapsed > 0L) {
                    (nowElapsed - cachedTimerStartElapsed).coerceAtLeast(0L)
                } else 0L
                cachedTimerAccumulatedMs += currentRun
                cachedTimerPaused = true
                cachedTimerStartElapsed = -1L
                nowPaused = true
            }
            accumulatedSnapshot = cachedTimerAccumulatedMs
            startSnapshot = if (nowPaused) null else cachedTimerStartElapsed
            val editor = getSnapshotPrefs(appContext).edit()
                .putBoolean(KEY_TIMER_PAUSED, cachedTimerPaused)
                .putLong(KEY_TIMER_START_ELAPSED, cachedTimerStartElapsed)
                .putLong(KEY_TIMER_ACCUMULATED_MS, cachedTimerAccumulatedMs)
            if (fromWidget) editor.commit() else editor.apply()
        }
        if (nowPaused) {
            cancelMsTicker()
        }
        // Push an instant timer-only partial update so launchers freeze/resume the clock with zero DB latency
        pushTimerStateImmediate(
            appContext = appContext,
            timerRunning = true,
            isPaused = nowPaused,
            timerStartElapsed = startSnapshot,
            accumulatedMs = accumulatedSnapshot
        )
        _timerSyncVersion.update { it + 1L }
        if (refreshAsync) {
            refreshAll(appContext)
        }
        return nowPaused
    }

    fun handlePauseToggle(
        context: Context,
        size: WidgetSize,
        appWidgetId: Int,
        pendingResult: BroadcastReceiver.PendingResult
    ) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                val manager = runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull() ?: return@launch
                if (!isValidWidgetId(appContext, manager, size, appWidgetId)) return@launch
                toggleTimerPause(appContext, fromWidget = true, refreshAsync = false)
                writeMutex.withLock {
                    refreshAllNowLocked(appContext, forceFull = true)
                }
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    /** Persists active stopwatch state (keyed to current boot) and updates all placed widgets. */
    fun setTimerRunning(
        context: Context,
        running: Boolean,
        startElapsedMs: Long? = null,
        isPaused: Boolean = false,
        accumulatedMs: Long = 0L,
        persistSync: Boolean = false,
        refreshWidgets: Boolean = true,
        emitSync: Boolean = true
    ) {
        val appContext = context.applicationContext
        val start = if (running && !isPaused) (startElapsedMs ?: SystemClock.elapsedRealtime()) else -1L
        val boot = if (running) currentBootCount(appContext) else -1
        if (!running || isPaused) {
            cancelMsTicker()
        }
        synchronized(snapshotLock) {
            cachedTimerRunning = running
            cachedTimerPaused = running && isPaused
            cachedTimerStartElapsed = start
            cachedTimerAccumulatedMs = if (running) accumulatedMs else 0L
            cachedTimerBootCount = boot
            timerStateLoaded = true
            if (persistSync) {
                val editor = getSnapshotPrefs(appContext).edit()
                    .putBoolean(KEY_TIMER_RUNNING, cachedTimerRunning)
                    .putBoolean(KEY_TIMER_PAUSED, cachedTimerPaused)
                    .putLong(KEY_TIMER_START_ELAPSED, cachedTimerStartElapsed)
                    .putLong(KEY_TIMER_ACCUMULATED_MS, cachedTimerAccumulatedMs)
                    .putInt(KEY_TIMER_BOOT_COUNT, cachedTimerBootCount)
                if (running) {
                    editor.remove(KEY_PENDING_STOP_ENTRY_ID)
                        .remove(KEY_PENDING_STOP_DURATION_MIN)
                        .remove(KEY_PENDING_STOP_ELAPSED_MS)
                        .remove(KEY_PENDING_STOP_SAVED_AT_MS)
                }
                editor.commit()
            }
        }
        if (!persistSync) {
            scope.launch {
                runCatching {
                    synchronized(snapshotLock) {
                        val editor = getSnapshotPrefs(appContext).edit()
                            .putBoolean(KEY_TIMER_RUNNING, cachedTimerRunning)
                            .putBoolean(KEY_TIMER_PAUSED, cachedTimerPaused)
                            .putLong(KEY_TIMER_START_ELAPSED, cachedTimerStartElapsed)
                            .putLong(KEY_TIMER_ACCUMULATED_MS, cachedTimerAccumulatedMs)
                            .putInt(KEY_TIMER_BOOT_COUNT, cachedTimerBootCount)
                        if (running) {
                            editor.remove(KEY_PENDING_STOP_ENTRY_ID)
                                .remove(KEY_PENDING_STOP_DURATION_MIN)
                                .remove(KEY_PENDING_STOP_ELAPSED_MS)
                                .remove(KEY_PENDING_STOP_SAVED_AT_MS)
                        }
                        editor.commit()
                    }
                }
            }
        }
        if (!running) {
            for (job in settleJobs.values) {
                job.cancel()
            }
            settleJobs.clear()
        }
        if (emitSync) {
            _timerSyncVersion.update { it + 1L }
        }
        if (refreshWidgets) {
            refreshAll(appContext)
        }
    }

    fun getWidgetTakeoffSeq(context: Context): Long =
        getSnapshotPrefs(context.applicationContext).getLong(KEY_WIDGET_TAKEOFF_SEQ, 0L)

    private fun bumpWidgetTakeoffSeq(appContext: Context) {
        synchronized(snapshotLock) {
            val sp = getSnapshotPrefs(appContext)
            val next = sp.getLong(KEY_WIDGET_TAKEOFF_SEQ, 0L) + 1L
            sp.edit().putLong(KEY_WIDGET_TAKEOFF_SEQ, next).apply()
        }
    }

    private fun invalidateSnapshot(appContext: Context) {
        synchronized(snapshotLock) {
            snapshotEpoch += 1L
            memSnapshot = null
            getSnapshotPrefs(appContext).edit().putBoolean(KEY_VALID, false).apply()
        }
    }

    /**
     * Re-encrypts the double-encrypted widget snapshot after the Layer 1 key commits during PIN rotation.
     * Safe against concurrent snapshot writes: if already encrypted with [newKey], leaves it intact.
     */
    internal fun reencryptSnapshotForRotation(context: Context, oldKey: ByteArray?, newKey: ByteArray) {
        val appContext = context.applicationContext
        synchronized(snapshotLock) {
            val sp = getSnapshotPrefs(appContext)
            val sealed = sp.getString(KEY_SNAPSHOT_SEALED_V3, null)
            val plainJson = when {
                !sealed.isNullOrBlank() -> {
                    // If a concurrent write already sealed with newKey after commit, nothing to do.
                    if (CryptoManager.decryptWithKey(appContext, newKey, sealed, WIDGET_SNAPSHOT_AAD) != null) {
                        return
                    }
                    CryptoManager.decryptWithKey(appContext, oldKey, sealed, WIDGET_SNAPSHOT_AAD)
                }
                else -> {
                    val legacy = loadLegacyPlaintextSnapshot(sp) ?: return
                    encodeSnapshotJson(legacy)
                }
            } ?: return
            val reencrypted = CryptoManager.encryptWithKey(appContext, newKey, plainJson, WIDGET_SNAPSHOT_AAD)
            sp.edit()
                .putString(KEY_SNAPSHOT_SEALED_V3, reencrypted)
                .remove(KEY_DAY_KEY)
                .remove(KEY_WEEK_START)
                .remove(KEY_TODAY)
                .remove(KEY_WEEK)
                .remove(KEY_LAST)
                .remove(KEY_BARS)
                .commit()
        }
    }

    private fun loadSnapshotLocked(appContext: Context): WidgetSnapshot? {
        memSnapshot?.let { return it }
        val sp = getSnapshotPrefs(appContext)
        if (!sp.getBoolean(KEY_VALID, false)) return null
        val sealed = sp.getString(KEY_SNAPSHOT_SEALED_V3, null)
        if (!sealed.isNullOrBlank()) {
            val plain = runCatching { CryptoManager.decrypt(appContext, sealed, WIDGET_SNAPSHOT_AAD) }.getOrNull()
            if (plain != null) {
                val layoutVer = sp.getInt(KEY_LAYOUT_VER, 0)
                val hide = sp.getBoolean(KEY_HIDE, false)
                val darkOverride = decodeDarkOverride(sp.getInt(KEY_DARK_OVERRIDE, -1))
                val isFemale = sp.getBoolean(KEY_IS_FEMALE, false)
                return decodeSnapshotJson(plain, layoutVer, hide, darkOverride, isFemale)?.also { memSnapshot = it }
            }
        }
        return loadLegacyPlaintextSnapshot(sp)?.also { memSnapshot = it }
    }

    private fun decodeDarkOverride(raw: Int): Boolean? = when (raw) {
        0 -> false
        1 -> true
        else -> null
    }

    private fun encodeDarkOverride(darkOverride: Boolean?): Int = when (darkOverride) {
        false -> 0
        true -> 1
        null -> -1
    }

    private fun getCachedDarkOverride(appContext: Context): Boolean? {
        memSnapshot?.let { return it.darkOverride }
        return decodeDarkOverride(getSnapshotPrefs(appContext).getInt(KEY_DARK_OVERRIDE, -1))
    }

    private fun getCachedIsFemale(appContext: Context): Boolean {
        memSnapshot?.let { return it.isFemale }
        return getSnapshotPrefs(appContext).getBoolean(KEY_IS_FEMALE, false)
    }

    private fun loadLegacyPlaintextSnapshot(sp: SharedPreferences): WidgetSnapshot? {
        if (!sp.getBoolean(KEY_VALID, false)) return null
        val layoutVer = sp.getInt(KEY_LAYOUT_VER, 0)
        val dayKey = sp.getString(KEY_DAY_KEY, null) ?: return null
        val weekStart = sp.getLong(KEY_WEEK_START, 0L)
        val hide = sp.getBoolean(KEY_HIDE, false)
        val darkOverride = decodeDarkOverride(sp.getInt(KEY_DARK_OVERRIDE, -1))
        val isFemale = sp.getBoolean(KEY_IS_FEMALE, false)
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
            hideNumbers = hide,
            darkOverride = darkOverride,
            isFemale = isFemale
        )
    }

    private fun encodeSnapshotJson(snapshot: WidgetSnapshot): String {
        val scrubbed = snapshot.hideNumbers
        val barsArr = JSONArray()
        for (i in 0 until 7) {
            barsArr.put(if (scrubbed) 0 else snapshot.sevenDayCounts[i].coerceAtLeast(0))
        }
        return JSONObject().apply {
            put("dayKey", snapshot.dayKey)
            put("weekStartMillis", snapshot.weekStartMillis)
            put("todayCount", if (scrubbed) 0 else snapshot.todayCount.coerceAtLeast(0))
            put("weekCount", if (scrubbed) 0 else snapshot.weekCount.coerceAtLeast(0))
            put("lastOccurredAtMillis", if (scrubbed) -1L else (snapshot.lastOccurredAtMillis ?: -1L))
            put("bars", barsArr)
        }.toString()
    }

    private fun decodeSnapshotJson(
        raw: String,
        layoutVer: Int,
        hide: Boolean,
        darkOverride: Boolean? = null,
        isFemale: Boolean = false
    ): WidgetSnapshot? =
        runCatching {
            val json = JSONObject(raw)
            val dayKey = json.getString("dayKey")
            val weekStart = json.optLong("weekStartMillis", 0L)
            val lastRaw = json.optLong("lastOccurredAtMillis", -1L)
            val bars = IntArray(7)
            if (!hide) {
                val arr = json.optJSONArray("bars")
                if (arr != null) {
                    for (i in 0 until minOf(7, arr.length())) {
                        bars[i] = arr.optInt(i, 0).coerceAtLeast(0)
                    }
                }
            }
            WidgetSnapshot(
                layoutVersion = layoutVer,
                dayKey = dayKey,
                weekStartMillis = weekStart,
                todayCount = if (hide) 0 else json.optInt("todayCount", 0).coerceAtLeast(0),
                weekCount = if (hide) 0 else json.optInt("weekCount", 0).coerceAtLeast(0),
                lastOccurredAtMillis = if (hide || lastRaw < 0L) null else lastRaw,
                sevenDayCounts = bars,
                hideNumbers = hide,
                darkOverride = darkOverride,
                isFemale = isFemale
            )
        }.getOrNull()

    private fun saveSnapshotLocked(appContext: Context, snapshot: WidgetSnapshot) {
        memSnapshot = snapshot
        val sealed = runCatching {
            CryptoManager.encrypt(appContext, encodeSnapshotJson(snapshot), WIDGET_SNAPSHOT_AAD)
        }.getOrNull()
        val editor = getSnapshotPrefs(appContext).edit()
            .putBoolean(KEY_VALID, sealed != null)
            .putInt(KEY_LAYOUT_VER, snapshot.layoutVersion)
            .putBoolean(KEY_HIDE, snapshot.hideNumbers)
            .putInt(KEY_DARK_OVERRIDE, encodeDarkOverride(snapshot.darkOverride))
            .putBoolean(KEY_IS_FEMALE, snapshot.isFemale)
            // Always scrub plaintext snapshot fields from disk.
            .remove(KEY_DAY_KEY)
            .remove(KEY_WEEK_START)
            .remove(KEY_TODAY)
            .remove(KEY_WEEK)
            .remove(KEY_LAST)
            .remove(KEY_BARS)
        if (sealed != null) {
            editor.putString(KEY_SNAPSHOT_SEALED_V3, sealed)
        } else {
            editor.remove(KEY_SNAPSHOT_SEALED_V3)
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
        val cached = memSnapshot
        val effectiveInterval = if (cached != null && !cached.hideNumbers && cached.lastOccurredAtMillis != null) {
            val elapsed = (System.currentTimeMillis() - cached.lastOccurredAtMillis).coerceAtLeast(0L)
            when {
                elapsed < 60_000L -> minOf(minIntervalMs, 1_000L)
                elapsed < 3_600_000L -> minOf(minIntervalMs, 15_000L)
                else -> minIntervalMs
            }
        } else {
            minIntervalMs
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastRefreshElapsedMs < effectiveInterval) return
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

    /** Immediately updates cached gender flag and forces full widget re-inflate across all sizes. */
    fun onGenderChanged(context: Context, gender: UserGender) {
        val appContext = context.applicationContext
        val isFemale = gender == UserGender.FEMALE
        synchronized(snapshotLock) {
            snapshotEpoch += 1L
            memSnapshot = null
            getSnapshotPrefs(appContext).edit()
                .putBoolean(KEY_VALID, false)
                .putBoolean(KEY_IS_FEMALE, isFemale)
                .apply()
        }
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
        if (idsBySize.isEmpty()) {
            cancelSilentRefresh(appContext)
            cancelMsTicker()
            return
        }

        val prevSnap = synchronized(snapshotLock) { loadSnapshotLocked(appContext) }
        val now = System.currentTimeMillis()
        val snapshot = computeSnapshotFromDb(appContext, now)
        val timer = readTimerState(appContext)
        val effectiveDark = WidgetThemeHelper.effectiveDark(appContext, snapshot.darkOverride, snapshot.isFemale)
        val locCtx = AppLocaleHelper.localizedContext(appContext)
        val actionToken = getOrCreateActionToken(appContext)
        val themeKey = buildString(56) {
            append(LAYOUT_VERSION).append('|')
            append(AppLocaleHelper.currentLanguage.code).append('|')
            append(if (snapshot.isFemale) 'F' else 'M').append('|')
            append(encodeDarkOverride(snapshot.darkOverride)).append('|')
            append(encodeDarkOverride(effectiveDark)).append('|')
            append(if (timer.running) 'T' else 'I')
        }
        val prevThemeKey = lastRenderedThemeKey
        val needsFullInflate = forceFull ||
            prevThemeKey == null ||
            prevThemeKey != themeKey ||
            (prevSnap != null && prevSnap.layoutVersion != LAYOUT_VERSION)
        synchronized(snapshotLock) {
            snapshotEpoch += 1L
            saveSnapshotLocked(appContext, snapshot)
        }

        val timerStartElapsed = timer.startElapsed
        val timerRunning = timer.running
        val isPaused = timer.paused
        val accumulatedMs = timer.accumulatedMs
        var allFullInflated = needsFullInflate
        for ((size, ids) in idsBySize) {
            for (id in ids) {
                if (needsFullInflate && !settleJobs.containsKey(id)) {
                    runCatching {
                        manager.updateAppWidget(
                            id,
                            buildRestingViews(
                                context = appContext,
                                size = size,
                                appWidgetId = id,
                                snapshot = snapshot,
                                nowMillis = now,
                                timerRunning = timerRunning,
                                timerStartElapsed = timerStartElapsed,
                                isPaused = isPaused,
                                accumulatedMs = accumulatedMs,
                                precomputedLocCtx = locCtx,
                                precomputedActionToken = actionToken
                            )
                        )
                    }.onFailure { allFullInflated = false }
                } else {
                    if (needsFullInflate) {
                        allFullInflated = false
                    }
                    val partial = RemoteViews(appContext.packageName, size.layoutRes)
                    bindDataViews(
                        locCtx,
                        partial,
                        size,
                        snapshot,
                        now,
                        timerRunning,
                        timerStartElapsed,
                        isPaused,
                        accumulatedMs,
                        includeButtonText = false
                    )
                    applyRestingButtonVisuals(locCtx, partial, size, timerRunning, isPaused, effectiveDark, snapshot.isFemale)
                    WidgetThemeHelper.applyButtonIconTint(locCtx, partial, timerRunning, isPaused, effectiveDark, snapshot.isFemale)
                    if (!settleJobs.containsKey(id)) {
                        partial.setViewVisibility(R.id.widget_blocked_overlay, View.GONE)
                    }
                    runCatching { manager.partiallyUpdateAppWidget(id, partial) }
                }
            }
        }
        if (allFullInflated) {
            lastRenderedThemeKey = themeKey
        }
        lastRefreshElapsedMs = SystemClock.elapsedRealtime()
        val ids4x1 = idsBySize.firstOrNull { it.first == WidgetSize.W4X1 }?.second
        syncMsTicker(appContext, ids4x1, timerRunning, isPaused)
        scheduleSilentRefresh(appContext, snapshot, now)
    }

    internal suspend fun updateIdsNow(context: Context, size: WidgetSize, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        getWidgetIds(appContext, manager, size, forceRefresh = true)

        writeMutex.withLock {
            val now = System.currentTimeMillis()
            val snapshot = computeSnapshotFromDb(appContext, now)
            val timer = readTimerState(appContext)
            synchronized(snapshotLock) {
                snapshotEpoch += 1L
                saveSnapshotLocked(appContext, snapshot)
            }
            val timerStartElapsed = timer.startElapsed
            val timerRunning = timer.running
            val isPaused = timer.paused
            val accumulatedMs = timer.accumulatedMs
            val locCtx = AppLocaleHelper.localizedContext(appContext)
            val actionToken = getOrCreateActionToken(appContext)
            for (id in appWidgetIds) {
                settleJobs.remove(id)?.cancel()
                runCatching {
                    manager.updateAppWidget(
                        id,
                        buildRestingViews(
                            context = appContext,
                            size = size,
                            appWidgetId = id,
                            snapshot = snapshot,
                            nowMillis = now,
                            timerRunning = timerRunning,
                            timerStartElapsed = timerStartElapsed,
                            isPaused = isPaused,
                            accumulatedMs = accumulatedMs,
                            precomputedLocCtx = locCtx,
                            precomputedActionToken = actionToken
                        )
                    )
                }
            }
            lastRefreshElapsedMs = SystemClock.elapsedRealtime()
            val ids4x1 = getWidgetIds(appContext, manager, WidgetSize.W4X1, forceRefresh = false)
            syncMsTicker(appContext, ids4x1, timerRunning, isPaused)
            scheduleSilentRefresh(appContext, snapshot, now)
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

                val activeStartElapsed = getActiveStopwatchStartElapsed(appContext)
                if (activeStartElapsed != null) {
                    cancelMsTicker()
                    val maxElapsedMs = com.example.model.EntryConstraints.MAX_DURATION_MINUTES.toLong() * 60_000L
                    val totalMillis = getTimerAccumulatedElapsed(appContext).coerceIn(1_000L, maxElapsedMs)
                    val totalMinutes = ((totalMillis + 30_000L) / 60_000L).toInt()
                        .coerceIn(
                            com.example.model.EntryConstraints.MIN_DURATION_MINUTES,
                            com.example.model.EntryConstraints.MAX_DURATION_MINUTES
                        )

                    setTimerRunning(
                        context = appContext,
                        running = false,
                        persistSync = true,
                        refreshWidgets = false,
                        emitSync = false
                    )

                    val soundEnabled = runCatching { getPrefsRepo(appContext).getOnce().soundEffectsEnabled }.getOrDefault(true)
                    if (soundEnabled) {
                        runCatching { com.example.util.FlightSoundEffects.playLanding(appContext) }
                    }

                    val now = System.currentTimeMillis()
                    val draft = com.example.model.EntryDraft(
                        occurredAtMillis = now,
                        durationMinutes = totalMinutes,
                        durationMillis = totalMillis,
                        note = null
                    )
                    val addResult = writeMutex.withLock {
                        getEntryRepo(appContext).addDetailed(draft, refreshWidgets = false)
                    }
                    addResult.getOrNull()?.let { savedEntryId ->
                        savePendingWidgetStop(
                            appContext = appContext,
                            entryId = savedEntryId,
                            durationMinutes = totalMinutes,
                            elapsedMillis = totalMillis,
                            savedAtMillis = now
                        )
                    }

                    bumpWidgetTakeoffSeq(appContext)
                    _timerSyncVersion.update { it + 1L }
                    writeMutex.withLock {
                        refreshAllNowLocked(appContext, forceFull = true)
                    }
                    return@launch
                }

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
                        memSnapshot = optimistic
                    } else {
                        optimistic = null
                    }
                    tapEpoch = snapshotEpoch
                }

                if (optimistic != null) {
                    // Fast path: dispatch instant IPC (counts + active button + 120Hz AVD trigger)
                    // BEFORE sealed disk encryption so tap-to-frame latency stays minimal.
                    val effectiveDark = WidgetThemeHelper.effectiveDark(appContext, optimistic.darkOverride, optimistic.isFemale)
                    val launchViews = RemoteViews(appContext.packageName, size.layoutRes).apply {
                        bindDataViews(appContext, this, size, optimistic, now, includeButtonText = false)
                        applyLaunchVisuals(this, size, effectiveDark, optimistic.isFemale)
                    }
                    runCatching { manager.partiallyUpdateAppWidget(appWidgetId, launchViews) }
                    settleJob = scheduleSettle(appContext, manager, size, appWidgetId)

                    // Update any other placed sibling widgets using the same in-memory snapshot (no DB read)
                    syncSiblingWidgets(appContext, manager, size, appWidgetId, optimistic, now)
                    scheduleSilentRefresh(appContext, optimistic, now)

                    val addOk = writeMutex.withLock {
                        synchronized(snapshotLock) {
                            if (snapshotEpoch == tapEpoch && memSnapshot === optimistic) {
                                saveSnapshotLocked(appContext, optimistic)
                            }
                        }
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
                        bumpWidgetTakeoffSeq(appContext)
                        lastRefreshElapsedMs = SystemClock.elapsedRealtime()
                    }
                } else {
                    // Cold / midnight-rollover / post-upgrade path
                    val isFemaleCached = getCachedIsFemale(appContext)
                    val darkOverride = WidgetThemeHelper.effectiveDark(appContext, getCachedDarkOverride(appContext), isFemaleCached)
                    if (isFreshLayout) {
                        val launchViews = RemoteViews(appContext.packageName, size.layoutRes).apply {
                            applyLaunchVisuals(this, size, darkOverride, isFemaleCached)
                        }
                        runCatching { manager.partiallyUpdateAppWidget(appWidgetId, launchViews) }
                        settleJob = scheduleSettle(appContext, manager, size, appWidgetId)
                    } else {
                        pushButtonState(appContext, manager, size, appWidgetId, active = true, isDarkOverride = darkOverride, isFemale = isFemaleCached)
                    }

                    writeMutex.withLock {
                        val addResult = getEntryRepo(appContext).quickAdd(refreshWidgets = false)
                        if (addResult.isFailure) {
                            if (!isFreshLayout) {
                                pushButtonState(
                                    appContext,
                                    manager,
                                    size,
                                    appWidgetId,
                                    active = false,
                                    isDarkOverride = darkOverride,
                                    isFemale = isFemaleCached
                                )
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
                                    runCatching {
                                        manager.updateAppWidget(
                                            id,
                                            buildRestingViews(appContext, otherSize, id, snapshot, freshNow)
                                        )
                                    }
                                }
                            }
                        } else {
                            val dataViews = RemoteViews(appContext.packageName, size.layoutRes)
                            bindDataViews(appContext, dataViews, size, snapshot, freshNow)
                            runCatching { manager.partiallyUpdateAppWidget(appWidgetId, dataViews) }
                            syncSiblingWidgets(appContext, manager, size, appWidgetId, snapshot, freshNow)
                        }
                        bumpWidgetTakeoffSeq(appContext)
                        lastRefreshElapsedMs = SystemClock.elapsedRealtime()
                        scheduleSilentRefresh(appContext, snapshot, freshNow)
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
        appWidgetId: Int,
        delayMs: Long = size.settleDelayMs
    ): Job {
        settleJobs[appWidgetId]?.cancel()
        lateinit var job: Job
        job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                delay(delayMs)
                val timer = readTimerState(appContext)
                val isFemaleCached = getCachedIsFemale(appContext)
                val darkOverride = WidgetThemeHelper.effectiveDark(appContext, getCachedDarkOverride(appContext), isFemaleCached)
                val settle = RemoteViews(appContext.packageName, size.layoutRes).apply {
                    applyRestingButtonVisuals(appContext, this, size, timer.running, timer.paused, darkOverride, isFemaleCached)
                    bindTimerGauge(this, size, timer.running, timer.paused, timer.startElapsed, timer.accumulatedMs)
                    setViewVisibility(R.id.widget_fx_anim, View.GONE)
                    setViewVisibility(R.id.widget_fx_anim_female, View.GONE)
                    setViewVisibility(R.id.widget_blocked_overlay, View.GONE)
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
        val darkOverride = WidgetThemeHelper.resolveDarkOverride(prefs.widgetThemeMode, prefs.themeMode)
        val isFemale = prefs.gender == UserGender.FEMALE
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
                hideNumbers = true,
                darkOverride = darkOverride,
                isFemale = isFemale
            )
        }
        val entries = getEntryRepo(appContext).getAllOnce()
        return buildSnapshotFromEntries(entries, nowMillis, dayKey, weekStart, darkOverride, isFemale)
    }

    private fun buildSnapshotFromEntries(
        entries: List<FlightEntry>,
        nowMillis: Long,
        dayKey: String,
        weekStart: Long,
        darkOverride: Boolean? = null,
        isFemale: Boolean = false
    ): WidgetSnapshot {
        val todayStart = DateTimeUtils.startOfDay(nowMillis)
        val firstBarStart = DateTimeUtils.addDays(todayStart, -6)
        val barCounts = IntArray(7)
        var todayCount = 0
        var weekCount = 0
        var lastMillis: Long? = null

        val barDayStarts = LongArray(7) { offset ->
            DateTimeUtils.addDays(firstBarStart, offset)
        }
        val tomorrowStart = DateTimeUtils.addDays(todayStart, 1)

        for (entry in entries) {
            val t = entry.occurredAtMillis
            val end = entry.endedAtMillis
            if (lastMillis == null || end > lastMillis) lastMillis = end
            if (t >= todayStart) todayCount++
            if (t >= weekStart) weekCount++
            if (t >= firstBarStart && t < tomorrowStart) {
                for (i in 6 downTo 0) {
                    if (t >= barDayStarts[i]) {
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
            hideNumbers = false,
            darkOverride = darkOverride,
            isFemale = isFemale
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

    internal fun handleSilentTick(context: Context, pendingResult: BroadcastReceiver.PendingResult) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                writeMutex.withLock {
                    refreshAllNowLocked(appContext, forceFull = false)
                }
            } catch (_: Exception) {
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    internal fun onWidgetsDeleted(context: Context, size: WidgetSize, appWidgetIds: IntArray) {
        cachedIdsBySize.remove(size)
        for (id in appWidgetIds) {
            lastTapByWidgetId.remove(id)
            settleJobs.remove(id)?.cancel()
        }
        if (size == WidgetSize.W4X1) {
            cancelMsTickerIfNo4x1(context.applicationContext)
        }
        cancelRefreshIfNoWidgets(context.applicationContext)
    }

    internal fun onWidgetSetChanged(context: Context, size: WidgetSize) {
        cachedIdsBySize.remove(size)
        cancelRefreshIfNoWidgets(context.applicationContext)
    }

    internal fun onWidgetPinned(size: WidgetSize) {
        cachedIdsBySize.remove(size)
        _pinConfirmedEvents.tryEmit(size)
    }

    private fun hasAnyPlacedWidgets(appContext: Context, manager: AppWidgetManager): Boolean {
        for (size in WidgetSize.entries) {
            if (getWidgetIds(appContext, manager, size, forceRefresh = true).isNotEmpty()) return true
        }
        return false
    }

    private fun cancelRefreshIfNoWidgets(appContext: Context) {
        scope.launch {
            runCatching {
                val manager = AppWidgetManager.getInstance(appContext)
                if (!hasAnyPlacedWidgets(appContext, manager)) {
                    cancelSilentRefresh(appContext)
                }
            }
        }
    }

    private fun tickPendingIntent(appContext: Context): PendingIntent {
        val intent = Intent(ACTION_WIDGET_TICK).apply {
            component = ComponentName(appContext, FlightWidget4x1Provider::class.java)
            setPackage(appContext.packageName)
            putExtra(EXTRA_WIDGET_TOKEN, getOrCreateActionToken(appContext))
        }
        return PendingIntent.getBroadcast(
            appContext,
            TICK_ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun cancelSilentRefresh(appContext: Context) {
        synchronized(refreshLock) {
            silentTickJob?.cancel()
            silentTickJob = null
            silentTickLastMillis = -1L
        }
        runCatching {
            val am = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            am.cancel(tickPendingIntent(appContext))
        }
    }

    private fun cancelMsTicker() {
        synchronized(refreshLock) {
            msTickJob?.cancel()
            msTickJob = null
        }
    }

    private fun cancelMsTickerIfNo4x1(appContext: Context) {
        scope.launch {
            runCatching {
                val manager = AppWidgetManager.getInstance(appContext)
                if (getWidgetIds(appContext, manager, WidgetSize.W4X1, forceRefresh = true).isEmpty()) {
                    cancelMsTicker()
                }
            }
        }
    }

    private fun isScreenInteractive(appContext: Context): Boolean {
        val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isInteractive
    }

    private fun syncMsTicker(
        appContext: Context,
        ids4x1: IntArray?,
        timerRunning: Boolean,
        isPaused: Boolean
    ) {
        if (!timerRunning || isPaused || ids4x1 == null || ids4x1.isEmpty()) {
            cancelMsTicker()
            return
        }
        synchronized(refreshLock) {
            if (msTickJob?.isActive == true) return
            msTickJob = scope.launch {
                val msBuf = CharArray(4)
                val manager = runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull() ?: return@launch
                try {
                    while (true) {
                        if (!cachedTimerRunning || cachedTimerPaused || cachedTimerStartElapsed <= 0L) break
                        val ids = getWidgetIds(appContext, manager, WidgetSize.W4X1, forceRefresh = false)
                        if (ids.isEmpty()) break
                        if (!isScreenInteractive(appContext)) {
                            delay(1_200L)
                            continue
                        }
                        val elapsed = (cachedTimerAccumulatedMs + (SystemClock.elapsedRealtime() - cachedTimerStartElapsed))
                            .coerceAtLeast(0L)
                        val partial = RemoteViews(appContext.packageName, WidgetSize.W4X1.layoutRes)
                        partial.setTextViewText(R.id.widget_timer_ms_text, formatMsSuffix(elapsed, msBuf))
                        for (id in ids) {
                            if (settleJobs.containsKey(id)) continue
                            runCatching { manager.partiallyUpdateAppWidget(id, partial) }
                        }
                        delay(MS_TICK_INTERVAL_MS)
                    }
                } finally {
                    synchronized(refreshLock) {
                        msTickJob = null
                    }
                }
            }
        }
    }

    private fun pushTimerStateImmediate(
        appContext: Context,
        timerRunning: Boolean,
        isPaused: Boolean,
        timerStartElapsed: Long?,
        accumulatedMs: Long
    ) {
        val manager = runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull() ?: return
        val isFemaleCached = getCachedIsFemale(appContext)
        val darkOverride = WidgetThemeHelper.effectiveDark(appContext, getCachedDarkOverride(appContext), isFemaleCached)
        for (size in WidgetSize.entries) {
            val ids = getWidgetIds(appContext, manager, size, forceRefresh = false)
            if (ids.isEmpty()) continue
            val partial = RemoteViews(appContext.packageName, size.layoutRes)
            bindTimerGauge(partial, size, timerRunning, isPaused, timerStartElapsed, accumulatedMs)
            applyRestingButtonVisuals(appContext, partial, size, timerRunning, isPaused, darkOverride, isFemaleCached)
            for (id in ids) {
                runCatching { manager.partiallyUpdateAppWidget(id, partial) }
            }
        }
    }

    private fun formatMsSuffix(elapsedMs: Long, buf: CharArray = CharArray(4)): String {
        val ms = (elapsedMs.coerceAtLeast(0L) % 1_000L).toInt()
        buf[0] = '.'
        buf[1] = ('0' + (ms / 100))
        buf[2] = ('0' + ((ms / 10) % 10))
        buf[3] = ('0' + (ms % 10))
        return String(buf)
    }

    private fun formatTimerBase(elapsedMs: Long): String {
        val totalSec = (elapsedMs.coerceAtLeast(0L) / 1_000L)
        val hours = totalSec / 3_600L
        val mins = (totalSec % 3_600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    /**
     * Keeps the precise silent-time readout fresh using:
     * 1. A short-lived in-process 1-second coroutine while elapsed < 60s (never holds BroadcastReceiver awake).
     * 2. A single inexact, non-wakeup AlarmManager.set targeting the next minute/hour boundary (zero permissions).
     */
    private fun scheduleSilentRefresh(appContext: Context, snapshot: WidgetSnapshot, nowMillis: Long) {
        val lastMillis = snapshot.lastOccurredAtMillis
        if (snapshot.hideNumbers || lastMillis == null) {
            cancelSilentRefresh(appContext)
            return
        }
        val elapsedMs = (nowMillis - lastMillis).coerceAtLeast(0L)
        val delayToBoundaryMs = when {
            elapsedMs < 60_000L -> (60_000L - elapsedMs).coerceAtLeast(1_000L) + 150L
            elapsedMs < 3_600_000L -> (60_000L - (elapsedMs % 60_000L)) + 200L
            else -> (3_600_000L - (elapsedMs % 3_600_000L)) + 500L
        }
        runCatching {
            val am = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            am?.set(
                AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + delayToBoundaryMs,
                tickPendingIntent(appContext)
            )
        }

        synchronized(refreshLock) {
            if (elapsedMs >= 60_000L) {
                silentTickJob?.cancel()
                silentTickJob = null
                silentTickLastMillis = -1L
                return
            }
            if (silentTickJob?.isActive == true && silentTickLastMillis == lastMillis) return
            silentTickJob?.cancel()
            silentTickLastMillis = lastMillis
            silentTickJob = scope.launch {
                try {
                    while (true) {
                        val currentNow = System.currentTimeMillis()
                        val elapsed = (currentNow - lastMillis).coerceAtLeast(0L)
                        val waitMs = (1_000L - (elapsed % 1_000L)) + 30L
                        delay(waitMs)
                        val snap = memSnapshot
                        if (snap == null || snap.hideNumbers || snap.lastOccurredAtMillis != lastMillis) break
                        val tickNow = System.currentTimeMillis()
                        val tickElapsed = (tickNow - lastMillis).coerceAtLeast(0L)
                        pushSilentTimeOnlyTick(appContext, lastMillis, tickNow)
                        if (tickElapsed >= 60_000L) break
                    }
                } finally {
                    synchronized(refreshLock) {
                        if (silentTickLastMillis == lastMillis) {
                            silentTickLastMillis = -1L
                            silentTickJob = null
                        }
                    }
                }
            }
        }
    }

    private fun pushSilentTimeOnlyTick(appContext: Context, lastMillis: Long, nowMillis: Long) {
        // Normal content is hidden behind the stopwatch panel while a timer is active
        if (cachedTimerRunning) return
        val manager = runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull() ?: return
        val locCtx = AppLocaleHelper.localizedContext(appContext)
        val isFemaleCached = getCachedIsFemale(appContext)
        val streakValue = formatStreakValue(locCtx, lastMillis, nowMillis, hideNumbers = false)
        val quietInline = locCtx.getString(R.string.widget_quiet_inline_fmt, streakValue)
        val elapsedLabel = formatElapsedLabel(locCtx, lastMillis, nowMillis, hideNumbers = false, isFemale = isFemaleCached)
        for (size in WidgetSize.entries) {
            val ids = getWidgetIds(appContext, manager, size, forceRefresh = false)
            if (ids.isEmpty()) continue
            val partial = RemoteViews(appContext.packageName, size.layoutRes)
            when (size) {
                WidgetSize.W2X1 -> partial.setTextViewText(R.id.widget_streak_text, quietInline)
                WidgetSize.W4X1 -> partial.setTextViewText(R.id.widget_streak_text, streakValue)
                WidgetSize.W2X2 -> partial.setTextViewText(R.id.widget_footer_text, quietInline)
                WidgetSize.W4X2 -> {
                    partial.setTextViewText(R.id.widget_streak_text, streakValue)
                    partial.setTextViewText(R.id.widget_last_elapsed, elapsedLabel)
                }
            }
            for (id in ids) {
                if (settleJobs.containsKey(id)) continue
                runCatching { manager.partiallyUpdateAppWidget(id, partial) }
            }
        }
        lastRefreshElapsedMs = SystemClock.elapsedRealtime()
    }

    fun isVivoOrIqoo(): Boolean = OemCompat.detectOemFamily() == OemFamily.VIVO

    fun openAppDetailsSettings(context: Context): Boolean = OemCompat.openAppSettings(context)

    fun requestPin(
        context: Context,
        size: WidgetSize,
        hideNumbers: Boolean = false,
        widgetThemeMode: WidgetThemeMode = WidgetThemeMode.FOLLOW_APP,
        appThemeMode: ThemeMode = ThemeMode.SYSTEM,
        gender: UserGender = UserGender.MALE
    ): PinRequestResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return PinRequestResult.UNSUPPORTED
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val supported = runCatching { manager.isRequestPinAppWidgetSupported }.getOrDefault(false)
        if (!supported) return PinRequestResult.UNSUPPORTED

        val now = System.currentTimeMillis()
        val isFemale = gender == UserGender.FEMALE
        val darkOverride = WidgetThemeHelper.effectiveDark(
            appContext,
            WidgetThemeHelper.resolveDarkOverride(widgetThemeMode, appThemeMode),
            isFemale
        )
        val cached = synchronized(snapshotLock) { loadSnapshotLocked(appContext) }
        val effectiveHide = hideNumbers || (cached?.hideNumbers == true)
        val previewSnapshot = if (cached != null && !effectiveHide) {
            WidgetSnapshot(
                layoutVersion = cached.layoutVersion,
                dayKey = cached.dayKey,
                weekStartMillis = cached.weekStartMillis,
                todayCount = cached.todayCount,
                weekCount = cached.weekCount,
                lastOccurredAtMillis = cached.lastOccurredAtMillis,
                sevenDayCounts = cached.sevenDayCounts,
                hideNumbers = false,
                darkOverride = darkOverride,
                isFemale = isFemale
            )
        } else {
            WidgetSnapshot(
                layoutVersion = LAYOUT_VERSION,
                dayKey = DateTimeUtils.dayKey(now),
                weekStartMillis = DateTimeUtils.startOfWeekMonday(now, 0),
                todayCount = 0,
                weekCount = 0,
                lastOccurredAtMillis = null,
                sevenDayCounts = IntArray(7),
                hideNumbers = effectiveHide,
                darkOverride = darkOverride,
                isFemale = isFemale
            )
        }

        val timerStartElapsed = getActiveStopwatchStartElapsed(appContext)
        val timerRunning = timerStartElapsed != null
        val isPaused = if (timerRunning) isTimerPaused(appContext) else false
        val previewViews = RemoteViews(appContext.packageName, size.layoutRes).apply {
            bindDataViews(appContext, this, size, previewSnapshot, now, timerRunning, timerStartElapsed, isPaused)
            applyRestingButtonVisuals(appContext, this, size, timerRunning, isPaused, darkOverride, isFemale)
            WidgetThemeHelper.applyWidgetTheme(
                context = appContext,
                views = this,
                size = size,
                isDarkOverride = darkOverride,
                timerRunning = timerRunning,
                isPaused = isPaused,
                barViewIds = barViewIds,
                barValIds = barValIds,
                barDayIds = barDayIds,
                isFemale = isFemale
            )
            setViewVisibility(R.id.widget_fx_anim, View.GONE)
            setViewVisibility(R.id.widget_fx_anim_female, View.GONE)
            setViewVisibility(R.id.widget_blocked_overlay, View.GONE)
        }
        val extras = Bundle().apply {
            putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, previewViews)
        }
        val callbackIntent = Intent(ACTION_WIDGET_PINNED).apply {
            component = ComponentName(appContext, size.providerClass)
            setPackage(appContext.packageName)
            putExtra(EXTRA_WIDGET_TOKEN, getOrCreateActionToken(appContext))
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
        return if (OemCompat.detectOemFamily().mayBlockPinWidget) {
            PinRequestResult.REQUESTED_OEM_MAY_BLOCK
        } else {
            PinRequestResult.REQUESTED
        }
    }

    @Volatile
    private var cachedPinSupported: Boolean? = null

    fun peekPinSupported(): Boolean? = cachedPinSupported

    fun isPinSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            AppWidgetManager.getInstance(context.applicationContext).isRequestPinAppWidgetSupported
        }.getOrDefault(false).also { cachedPinSupported = it }
    }

    private fun restingButtonBg(size: WidgetSize, timerRunning: Boolean = false): Int = when {
        timerRunning && size == WidgetSize.W2X2 -> R.drawable.widget_bg_gauge_circle
        timerRunning -> R.drawable.widget_btn_circle_blocked
        else -> R.drawable.widget_btn_circle
    }

    private fun activeButtonBg(@Suppress("UNUSED_PARAMETER") size: WidgetSize): Int =
        R.drawable.widget_btn_circle_active

    private fun restingButtonLabel(
        context: Context,
        size: WidgetSize,
        timerRunning: Boolean,
        isFemale: Boolean = false
    ): String {
        if (timerRunning) {
            return when (size) {
                WidgetSize.W2X1, WidgetSize.W4X1 -> context.getString(R.string.widget_timer_running_circle_short)
                WidgetSize.W2X2, WidgetSize.W4X2 -> context.getString(R.string.widget_timer_running_btn)
            }
        }
        return when (size) {
            WidgetSize.W2X1 -> "+1"
            WidgetSize.W4X1 -> context.getString(if (isFemale) R.string.widget_dig_circle else R.string.widget_launch_circle)
            WidgetSize.W4X2 -> context.getString(if (isFemale) R.string.widget_dig_short else R.string.widget_launch_short)
            WidgetSize.W2X2 -> context.getString(if (isFemale) R.string.widget_tap_dig_plus_one else R.string.widget_tap_plus_one)
        }
    }

    private fun applyRestingButtonVisuals(
        context: Context,
        views: RemoteViews,
        size: WidgetSize,
        timerRunning: Boolean,
        isPaused: Boolean = isTimerPaused(context),
        isDarkOverride: Boolean? = null,
        isFemale: Boolean = false
    ) {
        if (timerRunning) {
            if (size == WidgetSize.W2X1) {
                views.setViewVisibility(R.id.widget_btn_pause, View.GONE)
                views.setViewVisibility(R.id.widget_btn_plus_one, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_btn_pause, View.VISIBLE)
                views.setInt(
                    R.id.widget_btn_pause,
                    "setBackgroundResource",
                    if (isPaused) {
                        WidgetThemeHelper.resumeButtonBgRes(isDarkOverride)
                    } else {
                        WidgetThemeHelper.pauseButtonBgRes(isDarkOverride)
                    }
                )
                views.setImageViewResource(
                    R.id.widget_btn_pause_icon,
                    if (isPaused) R.drawable.ic_widget_play else R.drawable.ic_widget_pause
                )
                views.setTextViewText(
                    R.id.widget_btn_pause_text,
                    if (isPaused) context.getString(R.string.widget_timer_resume) else context.getString(R.string.widget_timer_pause)
                )
                views.setTextColor(
                    R.id.widget_btn_pause_text,
                    WidgetThemeHelper.pauseTextColor(context, isPaused, isDarkOverride)
                )

                if (size == WidgetSize.W2X2) {
                    views.setInt(
                        R.id.widget_btn_plus_one,
                        "setBackgroundResource",
                        WidgetThemeHelper.gaugeCircleBgRes(isDarkOverride)
                    )
                    views.setViewVisibility(R.id.widget_btn_icon, View.GONE)
                    views.setViewVisibility(R.id.widget_btn_text, View.GONE)
                } else {
                    views.setViewVisibility(R.id.widget_btn_plus_one, View.VISIBLE)
                    views.setInt(
                        R.id.widget_btn_plus_one,
                        "setBackgroundResource",
                        WidgetThemeHelper.blockedButtonBgRes(isDarkOverride)
                    )
                    views.setImageViewResource(R.id.widget_btn_icon, R.drawable.ic_widget_stop)
                    views.setViewVisibility(R.id.widget_btn_icon, View.VISIBLE)
                    views.setTextViewText(R.id.widget_btn_text, context.getString(R.string.widget_timer_stop))
                    views.setTextColor(
                        R.id.widget_btn_text,
                        WidgetThemeHelper.stopTextColor(context, isDarkOverride)
                    )
                }
            }
        } else {
            views.setViewVisibility(R.id.widget_btn_pause, View.GONE)
            views.setViewVisibility(R.id.widget_btn_plus_one, View.VISIBLE)
            views.setInt(
                R.id.widget_btn_plus_one,
                "setBackgroundResource",
                WidgetThemeHelper.launchButtonBgRes(isDarkOverride, isFemale)
            )
            views.setImageViewResource(
                R.id.widget_btn_icon,
                if (isFemale) R.drawable.ic_widget_excavator else R.drawable.ic_widget_plane
            )
            views.setViewVisibility(R.id.widget_btn_icon, View.VISIBLE)
            views.setTextViewText(R.id.widget_btn_text, restingButtonLabel(context, size, false, isFemale))
            views.setTextColor(
                R.id.widget_btn_text,
                WidgetThemeHelper.launchTextColor(context, size == WidgetSize.W2X2, isDarkOverride, isFemale)
            )
        }
        WidgetThemeHelper.applyButtonIconTint(context, views, timerRunning, isPaused, isDarkOverride, isFemale)
    }

    private fun applyLaunchVisuals(
        views: RemoteViews,
        @Suppress("UNUSED_PARAMETER") size: WidgetSize,
        isDarkOverride: Boolean? = null,
        isFemale: Boolean = false
    ) {
        views.setInt(
            R.id.widget_btn_plus_one,
            "setBackgroundResource",
            WidgetThemeHelper.activeButtonBgRes(isDarkOverride)
        )
        views.setViewVisibility(R.id.widget_btn_icon, View.INVISIBLE)
        // Toggle GONE -> VISIBLE so rapid taps cleanly restart the RenderThread AVD
        if (isFemale) {
            views.setViewVisibility(R.id.widget_fx_anim, View.GONE)
            views.setViewVisibility(R.id.widget_fx_anim_female, View.GONE)
            views.setViewVisibility(R.id.widget_fx_anim_female, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.widget_fx_anim_female, View.GONE)
            views.setViewVisibility(R.id.widget_fx_anim, View.GONE)
            views.setViewVisibility(R.id.widget_fx_anim, View.VISIBLE)
        }
    }

    private fun pushButtonState(
        context: Context,
        manager: AppWidgetManager,
        size: WidgetSize,
        appWidgetId: Int,
        active: Boolean,
        isDarkOverride: Boolean? = null,
        isFemale: Boolean = false
    ) {
        val partial = RemoteViews(context.packageName, size.layoutRes).apply {
            setInt(
                R.id.widget_btn_plus_one,
                "setBackgroundResource",
                if (active) {
                    WidgetThemeHelper.activeButtonBgRes(isDarkOverride)
                } else {
                    WidgetThemeHelper.launchButtonBgRes(isDarkOverride, isFemale)
                }
            )
            setViewVisibility(R.id.widget_btn_icon, if (active) View.INVISIBLE else View.VISIBLE)
            if (!active) {
                WidgetThemeHelper.applyButtonIconTint(
                    context = context,
                    views = this,
                    timerRunning = false,
                    isPaused = false,
                    isDarkOverride = isDarkOverride,
                    isFemale = isFemale
                )
            }
        }
        runCatching { manager.partiallyUpdateAppWidget(appWidgetId, partial) }
    }

    private fun bindTimerGauge(
        views: RemoteViews,
        size: WidgetSize,
        timerRunning: Boolean,
        isPaused: Boolean,
        timerStartElapsed: Long?,
        accumulatedMs: Long
    ) {
        if (timerRunning) {
            views.setViewVisibility(R.id.widget_normal_content, View.GONE)
            views.setViewVisibility(R.id.widget_timer_panel, View.VISIBLE)
            views.setChronometerCountDown(R.id.widget_timer_chronometer, false)
            if (isPaused) {
                // Stop chronometer AND swap to a static frozen TextView so no launcher can keep ticking
                val pausedBase = SystemClock.elapsedRealtime() - accumulatedMs
                views.setChronometer(R.id.widget_timer_chronometer, pausedBase, null, false)
                views.setViewVisibility(R.id.widget_timer_chronometer, View.GONE)
                views.setTextViewText(R.id.widget_timer_paused_text, formatTimerBase(accumulatedMs))
                views.setViewVisibility(R.id.widget_timer_paused_text, View.VISIBLE)
                if (size == WidgetSize.W4X1) {
                    views.setTextViewText(R.id.widget_timer_ms_text, formatMsSuffix(accumulatedMs))
                }
            } else {
                val base = (timerStartElapsed ?: SystemClock.elapsedRealtime()) - accumulatedMs
                views.setViewVisibility(R.id.widget_timer_paused_text, View.GONE)
                views.setChronometer(R.id.widget_timer_chronometer, base, null, true)
                views.setViewVisibility(R.id.widget_timer_chronometer, View.VISIBLE)
                if (size == WidgetSize.W4X1) {
                    val liveElapsed = (SystemClock.elapsedRealtime() - base).coerceAtLeast(0L)
                    views.setTextViewText(R.id.widget_timer_ms_text, formatMsSuffix(liveElapsed))
                }
            }
        } else {
            views.setChronometer(R.id.widget_timer_chronometer, SystemClock.elapsedRealtime(), null, false)
            views.setViewVisibility(R.id.widget_timer_chronometer, View.GONE)
            views.setViewVisibility(R.id.widget_timer_paused_text, View.GONE)
            if (size == WidgetSize.W4X1) {
                views.setTextViewText(R.id.widget_timer_ms_text, ".000")
            }
            views.setViewVisibility(R.id.widget_timer_panel, View.GONE)
            views.setViewVisibility(R.id.widget_normal_content, View.VISIBLE)
        }
    }

    private fun bindDataViews(
        context: Context,
        views: RemoteViews,
        size: WidgetSize,
        snapshot: WidgetSnapshot,
        nowMillis: Long,
        timerRunning: Boolean = isTimerRunning(context),
        timerStartElapsed: Long? = if (timerRunning) getActiveStopwatchStartElapsed(context) else null,
        isPaused: Boolean = if (timerRunning) isTimerPaused(context) else false,
        accumulatedMs: Long = if (timerRunning) getTimerAccumulatedElapsed(context) else 0L,
        includeButtonText: Boolean = true
    ) {
        val hideNumbers = snapshot.hideNumbers
        val mask = "••"
        val todayText = if (hideNumbers) mask else snapshot.todayCount.toString()
        val weekText = if (hideNumbers) mask else snapshot.weekCount.toString()
        val lastMillis = snapshot.lastOccurredAtMillis
        val streakText = formatStreakValue(context, lastMillis, nowMillis, hideNumbers)
        val quietInline = context.getString(R.string.widget_quiet_inline_fmt, streakText)

        views.setTextViewText(R.id.widget_today_count, todayText)
        if (includeButtonText) {
            views.setTextViewText(R.id.widget_btn_text, restingButtonLabel(context, size, timerRunning, snapshot.isFemale))
        }
        bindTimerGauge(views, size, timerRunning, isPaused, timerStartElapsed, accumulatedMs)

        when (size) {
            WidgetSize.W2X1 -> {
                views.setTextViewText(R.id.widget_streak_text, quietInline)
            }
            WidgetSize.W4X1 -> {
                views.setTextViewText(R.id.widget_week_count, weekText)
                views.setTextViewText(R.id.widget_streak_text, streakText)
            }
            WidgetSize.W2X2 -> {
                val badge = if (hideNumbers) {
                    context.getString(R.string.widget_week_badge_masked)
                } else {
                    context.getString(R.string.widget_week_badge_fmt, snapshot.weekCount)
                }
                views.setTextViewText(R.id.widget_week_badge, badge)
                val footer = when {
                    hideNumbers -> context.getString(R.string.widget_privacy_masked)
                    lastMillis == null -> context.getString(
                        if (snapshot.isFemale) R.string.counter_no_record_yet_female else R.string.counter_no_record_yet
                    )
                    else -> quietInline
                }
                views.setTextViewText(R.id.widget_footer_text, footer)
            }
            WidgetSize.W4X2 -> {
                views.setTextViewText(R.id.widget_week_count, weekText)
                views.setTextViewText(R.id.widget_streak_text, streakText)
                views.setTextViewText(R.id.widget_last_elapsed, formatElapsedLabel(context, lastMillis, nowMillis, hideNumbers, snapshot.isFemale))
                bindSevenDayBars(context, views, snapshot.sevenDayCounts, nowMillis, hideNumbers)
            }
        }
    }

    private fun bindSevenDayBars(
        context: Context,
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
                views.setTextViewText(barDayIds[i], context.getString(weekdayTinyResIds[dowIdx]))
            } else {
                views.setTextViewText(barDayIds[i], context.getString(R.string.widget_today_char))
            }
        }
    }

    /** Formats quiet/silent duration starting in seconds, switching to minutes at 60s and hours at 60m (hours max). */
    internal fun formatSilentTime(
        elapsedMs: Long,
        secUnit: String = "秒",
        minUnit: String = "分钟",
        hourUnit: String = "小时"
    ): String {
        val totalSeconds = elapsedMs.coerceAtLeast(0L) / 1_000L
        if (totalSeconds < 60L) return "$totalSeconds$secUnit"
        val totalMinutes = totalSeconds / 60L
        if (totalMinutes < 60L) return "$totalMinutes$minUnit"
        val totalHours = totalMinutes / 60L
        return "$totalHours$hourUnit"
    }

    private fun formatStreakValue(
        context: Context,
        lastMillis: Long?,
        nowMillis: Long,
        hideNumbers: Boolean
    ): String = when {
        hideNumbers -> "••"
        lastMillis == null -> "—"
        else -> formatSilentTime(
            elapsedMs = (nowMillis - lastMillis).coerceAtLeast(0L),
            secUnit = context.getString(R.string.widget_unit_sec),
            minUnit = context.getString(R.string.widget_unit_min),
            hourUnit = context.getString(R.string.widget_unit_hour)
        )
    }

    private fun formatElapsedLabel(
        context: Context,
        lastMillis: Long?,
        nowMillis: Long,
        hideNumbers: Boolean,
        isFemale: Boolean = false
    ): String {
        if (hideNumbers) return context.getString(R.string.widget_privacy_masked)
        if (lastMillis == null) {
            return context.getString(
                if (isFemale) R.string.counter_no_record_yet_female else R.string.counter_no_record_yet
            )
        }
        val formatted = formatSilentTime(
            elapsedMs = (nowMillis - lastMillis).coerceAtLeast(0L),
            secUnit = context.getString(R.string.widget_unit_sec),
            minUnit = context.getString(R.string.widget_unit_min),
            hourUnit = context.getString(R.string.widget_unit_hour)
        )
        return context.getString(R.string.widget_elapsed_fmt, formatted)
    }

    private fun buildRestingViews(
        context: Context,
        size: WidgetSize,
        appWidgetId: Int,
        snapshot: WidgetSnapshot,
        nowMillis: Long,
        timerRunning: Boolean = isTimerRunning(context),
        timerStartElapsed: Long? = if (timerRunning) getActiveStopwatchStartElapsed(context) else null,
        isPaused: Boolean = if (timerRunning) isTimerPaused(context) else false,
        accumulatedMs: Long = if (timerRunning) getTimerAccumulatedElapsed(context) else 0L,
        precomputedLocCtx: Context? = null,
        precomputedActionToken: String? = null
    ): RemoteViews {
        val locCtx = precomputedLocCtx ?: AppLocaleHelper.localizedContext(context)
        val views = RemoteViews(context.packageName, size.layoutRes)
        bindStaticLocalizedLabels(locCtx, views, size, snapshot.isFemale)
        bindDataViews(
            locCtx,
            views,
            size,
            snapshot,
            nowMillis,
            timerRunning,
            timerStartElapsed,
            isPaused,
            accumulatedMs,
            includeButtonText = false
        )
        val effectiveDark = WidgetThemeHelper.effectiveDark(context, snapshot.darkOverride, snapshot.isFemale)
        applyRestingButtonVisuals(locCtx, views, size, timerRunning, isPaused, effectiveDark, snapshot.isFemale)
        WidgetThemeHelper.applyWidgetTheme(
            context = context,
            views = views,
            size = size,
            isDarkOverride = effectiveDark,
            timerRunning = timerRunning,
            isPaused = isPaused,
            barViewIds = barViewIds,
            barValIds = barValIds,
            barDayIds = barDayIds,
            isFemale = snapshot.isFemale
        )
        views.setViewVisibility(R.id.widget_fx_anim, View.GONE)
        views.setViewVisibility(R.id.widget_fx_anim_female, View.GONE)
        views.setViewVisibility(R.id.widget_blocked_overlay, View.GONE)

        // Click on +1 button -> high-priority foreground broadcast to this provider
        val actionToken = precomputedActionToken ?: getOrCreateActionToken(context)
        val plusIntent = Intent(ACTION_WIDGET_PLUS_ONE).apply {
            component = ComponentName(context, size.providerClass)
            setPackage(context.packageName)
            addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(EXTRA_WIDGET_TOKEN, actionToken)
        }
        val plusPending = PendingIntent.getBroadcast(
            context,
            100_000 + appWidgetId * 10 + size.ordinal,
            plusIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_btn_plus_one, plusPending)

        // Click on widget body (or blocked overlay) -> open app
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            appWidgetId * 10 + size.ordinal,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (timerRunning && size == WidgetSize.W2X1) {
            views.setOnClickPendingIntent(R.id.widget_root, plusPending)
            views.setOnClickPendingIntent(R.id.widget_timer_panel, plusPending)
        } else {
            views.setOnClickPendingIntent(R.id.widget_root, openPending)
            views.setOnClickPendingIntent(R.id.widget_blocked_overlay, openPending)
            if (size != WidgetSize.W2X2) {
                views.setOnClickPendingIntent(R.id.widget_timer_panel, openPending)
            }
        }

        // Click on pause/resume button -> high-priority foreground broadcast
        val pauseIntent = Intent(ACTION_WIDGET_PAUSE_TOGGLE).apply {
            component = ComponentName(context, size.providerClass)
            setPackage(context.packageName)
            addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(EXTRA_WIDGET_TOKEN, actionToken)
        }
        val pausePending = PendingIntent.getBroadcast(
            context,
            200_000 + appWidgetId * 10 + size.ordinal,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_btn_pause, pausePending)

        return views
    }

    private fun bindStaticLocalizedLabels(
        locCtx: Context,
        views: RemoteViews,
        size: WidgetSize,
        isFemale: Boolean
    ) {
        views.setTextViewText(R.id.widget_blocked_title, locCtx.getString(R.string.widget_blocked_title))
        when (size) {
            WidgetSize.W2X1 -> {
                views.setTextViewText(R.id.widget_label_today, locCtx.getString(R.string.counter_stat_today))
                views.setTextViewText(R.id.widget_today_unit, locCtx.getString(R.string.counter_unit_times))
                views.setTextViewText(R.id.widget_gauge_tag, locCtx.getString(R.string.widget_timer_gauge_tag_compact))
                views.setTextViewText(R.id.widget_blocked_reason, locCtx.getString(R.string.widget_blocked_reason_short))
            }
            WidgetSize.W4X1 -> {
                views.setTextViewText(R.id.widget_label_today, locCtx.getString(R.string.counter_stat_today))
                views.setTextViewText(R.id.widget_label_week, locCtx.getString(R.string.counter_stat_week))
                views.setTextViewText(R.id.widget_label_streak, locCtx.getString(R.string.widget_streak_short))
                views.setTextViewText(R.id.widget_gauge_tag, locCtx.getString(R.string.widget_timer_gauge_tag_wide))
                views.setTextViewText(
                    R.id.widget_gauge_sub,
                    locCtx.getString(if (isFemale) R.string.widget_timer_gauge_sub_female else R.string.widget_timer_gauge_sub)
                )
                views.setTextViewText(R.id.widget_blocked_reason, locCtx.getString(R.string.widget_blocked_reason))
            }
            WidgetSize.W2X2 -> {
                views.setTextViewText(R.id.widget_app_title, locCtx.getString(R.string.app_name))
                views.setTextViewText(R.id.widget_blocked_reason, locCtx.getString(R.string.widget_blocked_reason))
            }
            WidgetSize.W4X2 -> {
                views.setTextViewText(R.id.widget_app_title, locCtx.getString(R.string.app_name))
                views.setTextViewText(R.id.widget_label_today, locCtx.getString(R.string.counter_stat_today))
                views.setTextViewText(R.id.widget_label_week, locCtx.getString(R.string.counter_stat_week))
                views.setTextViewText(R.id.widget_label_streak, locCtx.getString(R.string.widget_streak_short))
                views.setTextViewText(R.id.widget_label_last_7_days, locCtx.getString(R.string.widget_last_7_days))
                views.setTextViewText(R.id.widget_gauge_tag, locCtx.getString(R.string.widget_timer_gauge_tag_full))
                views.setTextViewText(R.id.widget_gauge_sub, locCtx.getString(R.string.widget_timer_gauge_hint))
                views.setTextViewText(R.id.widget_blocked_reason, locCtx.getString(R.string.widget_blocked_reason))
            }
        }
    }
}

abstract class BaseFlightWidgetProvider(
    private val size: WidgetSize
) : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        FlightWidgetUpdater.onWidgetSetChanged(context, size)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        FlightWidgetUpdater.onWidgetSetChanged(context, size)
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
        FlightWidgetUpdater.onWidgetsDeleted(context, size, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_WIDGET_PINNED -> {
                if (!FlightWidgetUpdater.isValidActionToken(context, intent)) return
                FlightWidgetUpdater.onWidgetPinned(size)
                return
            }
            ACTION_WIDGET_TICK -> {
                if (!FlightWidgetUpdater.isValidActionToken(context, intent)) return
                val pendingResult = goAsync()
                FlightWidgetUpdater.handleSilentTick(context, pendingResult)
                return
            }
            ACTION_WIDGET_PAUSE_TOGGLE -> {
                if (!FlightWidgetUpdater.isValidActionToken(context, intent)) return
                val appWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
                val pendingResult = goAsync()
                FlightWidgetUpdater.handlePauseToggle(context, size, appWidgetId, pendingResult)
                return
            }
            ACTION_WIDGET_PLUS_ONE -> {
                if (!FlightWidgetUpdater.isValidActionToken(context, intent)) return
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
