package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Lightweight, zero-permission UI sonification synthesizer for takeoff, landing,
 * rocket countdown, and rocket liftoff cues.
 *
 * Synthesizes 44.1 kHz 16-bit mono PCM lazily in memory and streams via [AudioTrack.MODE_STREAM]
 * (avoiding [AudioTrack.MODE_STATIC]'s `STATE_NO_STATIC_DATA` and `reloadStaticData` pitfalls
 * across Android OEMs and emulators). Playback follows the device media volume (`STREAM_MUSIC`)
 * without requesting audio focus so background music is never paused.
 */
object FlightSoundEffects {
    private const val TAG = "FlightSoundEffects"
    private const val SAMPLE_RATE = 44_100
    private const val TWO_PI = 2.0 * PI
    private const val DEBOUNCE_MS = 85L
    private const val ROCKET_DEBOUNCE_MS = 350L
    private const val CHUNK_SAMPLES = 1_024
    private const val TAIL_SILENCE_SAMPLES = 5_292 // ~120 ms drain padding

    private const val TAKEOFF_DURATION_MS = 350
    private const val LANDING_DURATION_MS = 370
    private const val COUNTDOWN_DURATION_MS = 180
    private const val ROCKET_DURATION_MS = 1_550

    private const val LOGO_ORBIT_DURATION_MS = 320
    private const val STAR_BADGE_DURATION_MS = 680
    private const val DIG_DURATION_MS = 360
    private const val DIG_FINISH_DURATION_MS = 400
    private const val GEYSER_DURATION_MS = 1_650

    private const val TARGET_PEAK_TAKEOFF = 0.80
    private const val TARGET_PEAK_LANDING = 0.76
    private const val TARGET_PEAK_COUNTDOWN = 0.58
    private const val TARGET_PEAK_ROCKET = 0.90
    private const val TARGET_PEAK_LOGO_ORBIT = 0.46
    private const val TARGET_PEAK_STAR_BADGE = 0.56
    private const val TARGET_PEAK_DIG = 0.64
    private const val TARGET_PEAK_DIG_FINISH = 0.62
    private const val TARGET_PEAK_GEYSER = 0.72

    private enum class Cue {
        TAKEOFF,
        LANDING,
        ROCKET,
        COUNTDOWN_1,
        COUNTDOWN_2,
        COUNTDOWN_3,
        LOGO_ORBIT,
        STAR_BADGE,
        DIG,
        DIG_FINISH,
        GEYSER_COUNTDOWN_1,
        GEYSER_COUNTDOWN_2,
        GEYSER_COUNTDOWN_3,
        CRYSTAL_GEYSER
    }

    private val ioScope = CoroutineScope(SupervisorJob() + AppDispatchers.io)
    private val synthScope = CoroutineScope(SupervisorJob() + AppDispatchers.cpu)
    private val playbackMutex = Mutex()
    private val activeJob = AtomicReference<Job?>(null)
    private val prewarmStarted = AtomicBoolean(false)
    private val tailSilence = ShortArray(TAIL_SILENCE_SAMPLES)

    private val takeoffPcm: ShortArray by lazy(LazyThreadSafetyMode.PUBLICATION) { synthesizeTakeoff() }
    private val landingPcm: ShortArray by lazy(LazyThreadSafetyMode.PUBLICATION) { synthesizeLanding() }
    private val rocketPcm: ShortArray by lazy(LazyThreadSafetyMode.PUBLICATION) { synthesizeRocketLaunch() }
    private val countdown1Pcm: ShortArray by lazy(LazyThreadSafetyMode.PUBLICATION) { synthesizeCountdownTick(587.33) }
    private val countdown2Pcm: ShortArray by lazy(LazyThreadSafetyMode.PUBLICATION) { synthesizeCountdownTick(739.99) }
    private val countdown3Pcm: ShortArray by lazy(LazyThreadSafetyMode.PUBLICATION) { synthesizeCountdownTick(880.00) }
    private val logoOrbitPcm: ShortArray by lazy(LazyThreadSafetyMode.PUBLICATION) { synthesizeLogoOrbit() }
    private val starBadgePcm: ShortArray by lazy(LazyThreadSafetyMode.PUBLICATION) { synthesizeStarBadge() }
    private val digPcm: ShortArray by lazy(LazyThreadSafetyMode.PUBLICATION) { synthesizeDig() }
    private val digFinishPcm: ShortArray by lazy(LazyThreadSafetyMode.PUBLICATION) { synthesizeDigFinish() }
    private val geyserCountdown1Pcm: ShortArray by lazy(LazyThreadSafetyMode.PUBLICATION) { synthesizeWaterDrop(659.25) }
    private val geyserCountdown2Pcm: ShortArray by lazy(LazyThreadSafetyMode.PUBLICATION) { synthesizeWaterDrop(830.61) }
    private val geyserCountdown3Pcm: ShortArray by lazy(LazyThreadSafetyMode.PUBLICATION) { synthesizeWaterDrop(987.77) }
    private val crystalGeyserPcm: ShortArray by lazy(LazyThreadSafetyMode.PUBLICATION) { synthesizeCrystalGeyser() }

    @Volatile
    private var lastTakeoffElapsedMs: Long = 0L

    @Volatile
    private var lastLandingElapsedMs: Long = 0L

    @Volatile
    private var lastRocketElapsedMs: Long = 0L

    @Volatile
    private var lastLogoOrbitElapsedMs: Long = 0L

    @Volatile
    private var lastStarBadgeElapsedMs: Long = 0L

    @Volatile
    private var lastDigElapsedMs: Long = 0L

    @Volatile
    private var lastDigFinishElapsedMs: Long = 0L

    @Volatile
    private var lastGeyserElapsedMs: Long = 0L

    fun isMediaVolumeMuted(context: Context): Boolean = runCatching {
        val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return false
        am.getStreamVolume(AudioManager.STREAM_MUSIC) <= 0
    }.getOrDefault(false)

    fun playTakeoff(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastTakeoffElapsedMs < DEBOUNCE_MS) return
        lastTakeoffElapsedMs = now
        enqueueCue(context.applicationContext, Cue.TAKEOFF)
    }

    fun playLanding(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastLandingElapsedMs < DEBOUNCE_MS) return
        lastLandingElapsedMs = now
        enqueueCue(context.applicationContext, Cue.LANDING)
    }

    fun playRocketCountdown(context: Context, stage: Int) {
        val cue = when {
            stage <= 1 -> Cue.COUNTDOWN_1
            stage == 2 -> Cue.COUNTDOWN_2
            else -> Cue.COUNTDOWN_3
        }
        enqueueCue(context.applicationContext, cue)
    }

    fun playRocketLaunch(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRocketElapsedMs < ROCKET_DEBOUNCE_MS) return
        lastRocketElapsedMs = now
        enqueueCue(context.applicationContext, Cue.ROCKET)
    }

    fun playLogoOrbit(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastLogoOrbitElapsedMs < DEBOUNCE_MS) return
        lastLogoOrbitElapsedMs = now
        enqueueCue(context.applicationContext, Cue.LOGO_ORBIT)
    }

    fun playStarBadge(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastStarBadgeElapsedMs < 240L) return
        lastStarBadgeElapsedMs = now
        enqueueCue(context.applicationContext, Cue.STAR_BADGE)
    }

    fun playDig(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastDigElapsedMs < DEBOUNCE_MS) return
        lastDigElapsedMs = now
        enqueueCue(context.applicationContext, Cue.DIG)
    }

    fun playDigFinish(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastDigFinishElapsedMs < DEBOUNCE_MS) return
        lastDigFinishElapsedMs = now
        enqueueCue(context.applicationContext, Cue.DIG_FINISH)
    }

    fun playGeyserCountdown(context: Context, stage: Int) {
        val cue = when {
            stage <= 1 -> Cue.GEYSER_COUNTDOWN_1
            stage == 2 -> Cue.GEYSER_COUNTDOWN_2
            else -> Cue.GEYSER_COUNTDOWN_3
        }
        enqueueCue(context.applicationContext, cue)
    }

    fun playCrystalGeyser(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastGeyserElapsedMs < ROCKET_DEBOUNCE_MS) return
        lastGeyserElapsedMs = now
        enqueueCue(context.applicationContext, Cue.CRYSTAL_GEYSER)
    }

    /**
     * Pre-synthesizes all UI sound effect PCM buffers in parallel across multi-core CPU workers
     * so first playback triggers with zero synthesis latency.
     */
    fun prewarmAsync() {
        if (!prewarmStarted.compareAndSet(false, true)) return
        synthScope.launch {
            for (cue in Cue.entries) {
                launch(AppDispatchers.cpu) {
                    pcmFor(cue)
                }
            }
        }
    }

    fun release() {
        activeJob.getAndSet(null)?.cancel()
    }

    private fun pcmFor(cue: Cue): ShortArray = when (cue) {
        Cue.TAKEOFF -> takeoffPcm
        Cue.LANDING -> landingPcm
        Cue.ROCKET -> rocketPcm
        Cue.COUNTDOWN_1 -> countdown1Pcm
        Cue.COUNTDOWN_2 -> countdown2Pcm
        Cue.COUNTDOWN_3 -> countdown3Pcm
        Cue.LOGO_ORBIT -> logoOrbitPcm
        Cue.STAR_BADGE -> starBadgePcm
        Cue.DIG -> digPcm
        Cue.DIG_FINISH -> digFinishPcm
        Cue.GEYSER_COUNTDOWN_1 -> geyserCountdown1Pcm
        Cue.GEYSER_COUNTDOWN_2 -> geyserCountdown2Pcm
        Cue.GEYSER_COUNTDOWN_3 -> geyserCountdown3Pcm
        Cue.CRYSTAL_GEYSER -> crystalGeyserPcm
    }

    private fun enqueueCue(appContext: Context, cue: Cue) {
        if (isMediaVolumeMuted(appContext)) return
        val newJob = ioScope.launch {
            val pcm = withContext(AppDispatchers.cpu) { pcmFor(cue) }
            if (pcm.isEmpty()) return@launch
            playbackMutex.withLock {
                if (!isActive) return@withLock
                streamPcm(pcm)
            }
        }
        activeJob.getAndSet(newJob)?.cancel()
    }

    private suspend fun kotlinx.coroutines.CoroutineScope.streamPcm(pcm: ShortArray) {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) {
            Log.w(TAG, "Invalid AudioTrack minBufferSize: $minBuf")
            return
        }
        val bufferBytes = maxOf(minBuf * 2, 8_192)
        val track = runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val format = AudioFormat.Builder()
                .setSampleRate(SAMPLE_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes)
                .build()
        }.onFailure { err ->
            Log.w(TAG, "Failed to build AudioTrack", err)
        }.getOrNull() ?: return

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            Log.w(TAG, "AudioTrack not initialized, state=${track.state}")
            runCatching { track.release() }
            return
        }

        var completedNaturally = false
        try {
            track.setVolume(AudioTrack.getMaxVolume())
            track.play()

            if (!writeChunked(track, pcm)) return
            if (!writeChunked(track, tailSilence)) return

            track.stop()
            val targetFrames = pcm.size.toLong()
            val maxDrainMs = ((bufferBytes.toLong() * 1_000L) / (SAMPLE_RATE * Short.SIZE_BYTES)) + 260L
            val deadline = SystemClock.elapsedRealtime() + maxDrainMs.coerceIn(180L, 650L)
            while (isActive && SystemClock.elapsedRealtime() < deadline) {
                val played = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                if (played >= targetFrames) break
                delay(20L)
            }
            completedNaturally = isActive
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "AudioTrack playback failed", e)
        } finally {
            if (!completedNaturally) {
                runCatching { track.pause() }
                runCatching { track.flush() }
            }
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    private fun kotlinx.coroutines.CoroutineScope.writeChunked(
        track: AudioTrack,
        data: ShortArray
    ): Boolean {
        var offset = 0
        while (offset < data.size) {
            if (!isActive) return false
            val count = minOf(CHUNK_SAMPLES, data.size - offset)
            val written = track.write(data, offset, count, AudioTrack.WRITE_BLOCKING)
            if (written <= 0) return false
            offset += written
        }
        return true
    }

    internal fun synthesizeTakeoff(): ShortArray {
        val totalSamples = (SAMPLE_RATE * TAKEOFF_DURATION_MS) / 1_000
        val buffer = DoubleArray(totalSamples)
        // D5 crisp rising lift-off chime
        addGlassyNote(
            buffer = buffer,
            startSec = 0.000,
            startHz = 554.0,
            endHz = 587.33,
            glideTauSec = 0.015,
            amp = 0.62,
            attackSec = 0.006,
            decayTauSec = 0.082,
            harmonic2 = 0.22,
            harmonic3 = 0.06
        )
        // A5 bright, buoyant fifth bloom
        addGlassyNote(
            buffer = buffer,
            startSec = 0.062,
            startHz = 838.0,
            endHz = 880.00,
            glideTauSec = 0.014,
            amp = 0.88,
            attackSec = 0.007,
            decayTauSec = 0.098,
            harmonic2 = 0.18,
            harmonic3 = 0.05
        )
        // Delicate D6 shimmer overtone
        addGlassyNote(
            buffer = buffer,
            startSec = 0.105,
            startHz = 1148.0,
            endHz = 1174.66,
            glideTauSec = 0.012,
            amp = 0.32,
            attackSec = 0.008,
            decayTauSec = 0.078,
            harmonic2 = 0.08,
            harmonic3 = 0.0
        )
        // Crisp airy upward breeze
        addAirSweep(
            buffer = buffer,
            startSec = 0.000,
            durationSec = 0.190,
            startHz = 680.0,
            endHz = 2_050.0,
            q = 1.9,
            amp = 0.22,
            seed = 0x51A7F3C1
        )
        return finalizeToPcm16(buffer, targetPeak = TARGET_PEAK_TAKEOFF, fadeOutMs = 28, warmthDrive = 1.15)
    }

    internal fun synthesizeLanding(): ShortArray {
        val totalSamples = (SAMPLE_RATE * LANDING_DURATION_MS) / 1_000
        val buffer = DoubleArray(totalSamples)
        // A5 gentle descending approach chime
        addGlassyNote(
            buffer = buffer,
            startSec = 0.000,
            startHz = 906.0,
            endHz = 880.00,
            glideTauSec = 0.012,
            amp = 0.62,
            attackSec = 0.007,
            decayTauSec = 0.074,
            harmonic2 = 0.16,
            harmonic3 = 0.03
        )
        // D5 warm resolving tonic chime
        addGlassyNote(
            buffer = buffer,
            startSec = 0.068,
            startHz = 608.0,
            endHz = 587.33,
            glideTauSec = 0.016,
            amp = 0.86,
            attackSec = 0.009,
            decayTauSec = 0.108,
            harmonic2 = 0.14,
            harmonic3 = 0.03
        )
        // Warm cushioned touchdown body (D4 -> A3, clearly audible on phone speakers)
        addGlassyNote(
            buffer = buffer,
            startSec = 0.068,
            startHz = 293.66,
            endHz = 220.00,
            glideTauSec = 0.022,
            amp = 0.34,
            attackSec = 0.007,
            decayTauSec = 0.058,
            harmonic2 = 0.24,
            harmonic3 = 0.06
        )
        // Soft downward air settle
        addAirSweep(
            buffer = buffer,
            startSec = 0.000,
            durationSec = 0.185,
            startHz = 1_520.0,
            endHz = 520.0,
            q = 1.9,
            amp = 0.18,
            seed = 0x2C91B4E7
        )
        return finalizeToPcm16(buffer, targetPeak = TARGET_PEAK_LANDING, fadeOutMs = 30, warmthDrive = 1.12)
    }

    internal fun synthesizeCountdownTick(freqHz: Double): ShortArray {
        val totalSamples = (SAMPLE_RATE * COUNTDOWN_DURATION_MS) / 1_000
        val buffer = DoubleArray(totalSamples)
        addGlassyNote(
            buffer = buffer,
            startSec = 0.000,
            startHz = freqHz * 0.96,
            endHz = freqHz,
            glideTauSec = 0.009,
            amp = 0.78,
            attackSec = 0.004,
            decayTauSec = 0.048,
            harmonic2 = 0.20,
            harmonic3 = 0.06
        )
        return finalizeToPcm16(buffer, targetPeak = TARGET_PEAK_COUNTDOWN, fadeOutMs = 18, warmthDrive = 1.08)
    }

    internal fun synthesizeRocketLaunch(): ShortArray {
        val totalSamples = (SAMPLE_RATE * ROCKET_DURATION_MS) / 1_000
        val buffer = DoubleArray(totalSamples)
        // Punchy ignition thump with strong harmonics so small phone speakers feel the weight
        addGlassyNote(
            buffer = buffer,
            startSec = 0.000,
            startHz = 148.0,
            endHz = 62.0,
            glideTauSec = 0.155,
            amp = 0.86,
            attackSec = 0.009,
            decayTauSec = 0.310,
            harmonic2 = 0.44,
            harmonic3 = 0.22
        )
        // Crisp ignition crackle burst at T-0
        addAirSweep(
            buffer = buffer,
            startSec = 0.000,
            durationSec = 0.140,
            startHz = 1_150.0,
            endHz = 2_900.0,
            q = 1.1,
            amp = 0.56,
            seed = 0x19C4E8B1
        )
        // Thick roaring main-engine booster whoosh sweeping skyward
        addAirSweep(
            buffer = buffer,
            startSec = 0.015,
            durationSec = 1.240,
            startHz = 200.0,
            endHz = 1_260.0,
            q = 0.80,
            amp = 0.88,
            seed = 0x7A4E19D3
        )
        // Mid-high supersonic afterburner rush
        addAirSweep(
            buffer = buffer,
            startSec = 0.090,
            durationSec = 1.180,
            startHz = 860.0,
            endHz = 3_450.0,
            q = 1.32,
            amp = 0.48,
            seed = 0x3F8B62A5
        )
        // Triumphant ascending D-major arpeggio soaring through the launch roar
        addGlassyNote(buffer, 0.020, 562.0, 587.33, 0.014, 0.46, 0.008, 0.220, 0.20, 0.05)
        addGlassyNote(buffer, 0.120, 848.0, 880.00, 0.014, 0.52, 0.008, 0.240, 0.18, 0.04)
        addGlassyNote(buffer, 0.230, 1_138.0, 1_174.66, 0.015, 0.58, 0.009, 0.280, 0.14, 0.04)
        addGlassyNote(buffer, 0.350, 1_442.0, 1_479.98, 0.016, 0.56, 0.010, 0.320, 0.12, 0.02)
        addGlassyNote(buffer, 0.480, 1_720.0, 1_760.00, 0.016, 0.50, 0.010, 0.360, 0.10, 0.0)
        // Twin sparkling orbital starlight chimes
        addGlassyNote(buffer, 0.840, 2_310.0, 2_349.32, 0.012, 0.40, 0.009, 0.300, 0.08, 0.0)
        addGlassyNote(buffer, 0.960, 2_920.0, 2_959.96, 0.012, 0.34, 0.009, 0.320, 0.06, 0.0)
        return finalizeToPcm16(buffer, targetPeak = TARGET_PEAK_ROCKET, fadeOutMs = 85, warmthDrive = 1.28)
    }

    internal fun synthesizeLogoOrbit(): ShortArray {
        val totalSamples = (SAMPLE_RATE * LOGO_ORBIT_DURATION_MS) / 1_000
        val buffer = DoubleArray(totalSamples)
        // Soft airy loop breeze
        addAirSweep(
            buffer = buffer,
            startSec = 0.000,
            durationSec = 0.220,
            startHz = 920.0,
            endHz = 2_480.0,
            q = 2.4,
            amp = 0.14,
            seed = 0x4E82C119
        )
        // Delicate sparkling stardust flip (F#5 -> A5 -> D6)
        addGlassyNote(buffer, 0.000, 720.0, 739.99, 0.012, 0.44, 0.005, 0.072, 0.12, 0.0)
        addGlassyNote(buffer, 0.055, 862.0, 880.00, 0.012, 0.56, 0.006, 0.085, 0.10, 0.0)
        addGlassyNote(buffer, 0.115, 1_158.0, 1_174.66, 0.010, 0.42, 0.006, 0.095, 0.06, 0.0)
        return finalizeToPcm16(buffer, targetPeak = TARGET_PEAK_LOGO_ORBIT, fadeOutMs = 28, warmthDrive = 1.06)
    }

    internal fun synthesizeStarBadge(): ShortArray {
        val totalSamples = (SAMPLE_RATE * STAR_BADGE_DURATION_MS) / 1_000
        val buffer = DoubleArray(totalSamples)
        // Ethereal ascending Dmaj9 celestial shimmer chord
        addGlassyNote(buffer, 0.000, 578.0, 587.33, 0.016, 0.44, 0.014, 0.260, 0.14, 0.02)
        addGlassyNote(buffer, 0.070, 730.0, 739.99, 0.015, 0.48, 0.012, 0.240, 0.12, 0.02)
        addGlassyNote(buffer, 0.140, 868.0, 880.00, 0.014, 0.52, 0.010, 0.230, 0.10, 0.0)
        addGlassyNote(buffer, 0.215, 1_096.0, 1_108.73, 0.014, 0.46, 0.010, 0.220, 0.08, 0.0)
        addGlassyNote(buffer, 0.290, 1_306.0, 1_318.51, 0.012, 0.36, 0.009, 0.210, 0.06, 0.0)
        addGlassyNote(buffer, 0.370, 1_742.0, 1_760.00, 0.010, 0.24, 0.008, 0.180, 0.04, 0.0)
        return finalizeToPcm16(buffer, targetPeak = TARGET_PEAK_STAR_BADGE, fadeOutMs = 64, warmthDrive = 1.08)
    }

    internal fun synthesizeDig(): ShortArray {
        val totalSamples = (SAMPLE_RATE * DIG_DURATION_MS) / 1_000
        val buffer = DoubleArray(totalSamples)
        // Soft sandy scoop swish followed by a bright crystal-gem ping
        addAirSweep(
            buffer = buffer,
            startSec = 0.000,
            durationSec = 0.160,
            startHz = 280.0,
            endHz = 1_120.0,
            q = 1.4,
            amp = 0.34,
            seed = 0x5B2E9011
        )
        addGlassyNote(buffer, 0.075, 523.25, 659.25, 0.018, 0.42, 0.006, 0.090, 0.10, 0.0)
        addGlassyNote(buffer, 0.130, 783.99, 1_046.50, 0.016, 0.48, 0.006, 0.125, 0.08, 0.0)
        return finalizeToPcm16(buffer, targetPeak = TARGET_PEAK_DIG, fadeOutMs = 34, warmthDrive = 1.08)
    }

    internal fun synthesizeDigFinish(): ShortArray {
        val totalSamples = (SAMPLE_RATE * DIG_FINISH_DURATION_MS) / 1_000
        val buffer = DoubleArray(totalSamples)
        // Warm settling water chime chord (G5 -> E5 -> C5)
        addGlassyNote(buffer, 0.000, 783.99, 783.99, 0.012, 0.40, 0.008, 0.145, 0.10, 0.0)
        addGlassyNote(buffer, 0.068, 659.25, 659.25, 0.012, 0.44, 0.009, 0.165, 0.12, 0.0)
        addGlassyNote(buffer, 0.140, 523.25, 523.25, 0.012, 0.48, 0.010, 0.210, 0.14, 0.0)
        return finalizeToPcm16(buffer, targetPeak = TARGET_PEAK_DIG_FINISH, fadeOutMs = 42, warmthDrive = 1.05)
    }

    internal fun synthesizeWaterDrop(baseHz: Double): ShortArray {
        val totalSamples = (SAMPLE_RATE * COUNTDOWN_DURATION_MS) / 1_000
        val buffer = DoubleArray(totalSamples)
        // Classic gentle rising water-droplet plink
        addGlassyNote(buffer, 0.000, baseHz * 0.68, baseHz * 1.18, 0.022, 0.64, 0.004, 0.078, 0.06, 0.0)
        addGlassyNote(buffer, 0.022, baseHz * 1.50, baseHz * 1.52, 0.012, 0.22, 0.004, 0.070, 0.04, 0.0)
        return finalizeToPcm16(buffer, targetPeak = TARGET_PEAK_COUNTDOWN * 0.88, fadeOutMs = 24, warmthDrive = 1.04)
    }

    internal fun synthesizeCrystalGeyser(): ShortArray {
        val totalSamples = (SAMPLE_RATE * GEYSER_DURATION_MS) / 1_000
        val buffer = DoubleArray(totalSamples)
        // Silky rushing groundwater spring plume sweeping gently upward then shimmering into mist
        addAirSweep(
            buffer = buffer,
            startSec = 0.000,
            durationSec = 1.480,
            startHz = 420.0,
            endHz = 2_650.0,
            q = 0.95,
            amp = 0.56,
            seed = 0x2A9C4417
        )
        addAirSweep(
            buffer = buffer,
            startSec = 0.080,
            durationSec = 1.380,
            startHz = 1_150.0,
            endHz = 4_200.0,
            q = 1.65,
            amp = 0.34,
            seed = 0x6F103D85
        )
        // Dreamy cascading harp / water-crystal arpeggio (pentatonic Cmaj9 shimmer)
        addGlassyNote(buffer, 0.020, 523.25, 523.25, 0.014, 0.38, 0.010, 0.290, 0.14, 0.02)
        addGlassyNote(buffer, 0.115, 659.25, 659.25, 0.014, 0.42, 0.010, 0.300, 0.12, 0.02)
        addGlassyNote(buffer, 0.215, 783.99, 783.99, 0.014, 0.46, 0.010, 0.310, 0.10, 0.0)
        addGlassyNote(buffer, 0.320, 987.77, 987.77, 0.014, 0.44, 0.010, 0.340, 0.08, 0.0)
        addGlassyNote(buffer, 0.435, 1_174.66, 1_174.66, 0.012, 0.42, 0.010, 0.360, 0.06, 0.0)
        addGlassyNote(buffer, 0.560, 1_567.98, 1_567.98, 0.012, 0.36, 0.009, 0.380, 0.06, 0.0)
        // Sparkling falling dewdrop twinkles
        addGlassyNote(buffer, 0.860, 2_093.00, 2_093.00, 0.010, 0.30, 0.008, 0.260, 0.04, 0.0)
        addGlassyNote(buffer, 1.020, 2_637.02, 2_637.02, 0.010, 0.26, 0.008, 0.280, 0.04, 0.0)
        addGlassyNote(buffer, 1.180, 2_349.32, 2_349.32, 0.010, 0.22, 0.008, 0.260, 0.04, 0.0)
        return finalizeToPcm16(buffer, targetPeak = TARGET_PEAK_GEYSER, fadeOutMs = 110, warmthDrive = 1.08)
    }

    private fun addGlassyNote(
        buffer: DoubleArray,
        startSec: Double,
        startHz: Double,
        endHz: Double,
        glideTauSec: Double,
        amp: Double,
        attackSec: Double,
        decayTauSec: Double,
        harmonic2: Double,
        harmonic3: Double
    ) {
        val startIdx = (startSec * SAMPLE_RATE).roundToInt().coerceAtLeast(0)
        var phase = 0.0
        val invSr = 1.0 / SAMPLE_RATE
        for (i in startIdx until buffer.size) {
            val localT = (i - startIdx) * invSr
            val env = if (localT < attackSec) {
                0.5 - 0.5 * cos(PI * localT / attackSec)
            } else {
                exp(-(localT - attackSec) / decayTauSec)
            }
            if (localT >= attackSec && env < 1e-4) break

            val freq = endHz + (startHz - endHz) * exp(-localT / glideTauSec)
            phase += TWO_PI * freq * invSr
            var sample = sin(phase)
            if (harmonic2 > 0.0) {
                val h2Env = exp(-localT / (decayTauSec * 0.42))
                sample += harmonic2 * h2Env * sin(2.0 * phase)
            }
            if (harmonic3 > 0.0) {
                val h3Env = exp(-localT / (decayTauSec * 0.22))
                sample += harmonic3 * h3Env * sin(3.0 * phase)
            }
            buffer[i] += amp * env * sample
        }
    }

    private fun addAirSweep(
        buffer: DoubleArray,
        startSec: Double,
        durationSec: Double,
        startHz: Double,
        endHz: Double,
        q: Double,
        amp: Double,
        seed: Int
    ) {
        val startIdx = (startSec * SAMPLE_RATE).roundToInt().coerceAtLeast(0)
        val count = (durationSec * SAMPLE_RATE).roundToInt().coerceAtLeast(1)
        val endIdx = (startIdx + count).coerceAtMost(buffer.size)
        var state = seed
        var z1 = 0.0
        var z2 = 0.0
        val invCount = 1.0 / count.toDouble()
        for (i in startIdx until endIdx) {
            val frac = (i - startIdx) * invCount
            val eased = 0.5 - 0.5 * cos(PI * frac)
            val centerHz = startHz + (endHz - startHz) * eased
            val w0 = TWO_PI * centerHz / SAMPLE_RATE
            val sinW = sin(w0)
            val cosW = cos(w0)
            val alpha = sinW / (2.0 * q)
            val invA0 = 1.0 / (1.0 + alpha)
            val b0 = alpha * invA0
            val b2 = -alpha * invA0
            val a1 = -2.0 * cosW * invA0
            val a2 = (1.0 - alpha) * invA0

            // Deterministic xorshift32 white noise in [-1, 1]
            state = state xor (state shl 13)
            state = state xor (state ushr 17)
            state = state xor (state shl 5)
            val noise = (state.toDouble() / Int.MAX_VALUE.toDouble())

            // Transposed Direct Form II biquad (stable under smooth per-sample sweep)
            val y = b0 * noise + z1
            z1 = -a1 * y + z2
            z2 = b2 * noise - a2 * y

            val env = sin(PI * frac).pow(1.25)
            buffer[i] += amp * env * y
        }
    }

    private fun finalizeToPcm16(
        buffer: DoubleArray,
        targetPeak: Double,
        fadeOutMs: Int,
        warmthDrive: Double
    ): ShortArray {
        val n = buffer.size
        if (n == 0) return ShortArray(0)

        var mean = 0.0
        for (v in buffer) mean += v
        mean /= n.toDouble()

        val fadeInSamples = ((SAMPLE_RATE * 2) / 1_000).coerceAtMost(n / 4)
        val fadeOutSamples = ((SAMPLE_RATE * fadeOutMs) / 1_000).coerceAtMost(n / 2)
        var peak = 0.0
        for (i in 0 until n) {
            var v = buffer[i] - mean
            if (warmthDrive > 1.0) {
                v = tanh(v * warmthDrive)
            }
            if (i < fadeInSamples) {
                v *= 0.5 - 0.5 * cos(PI * i.toDouble() / fadeInSamples.toDouble())
            }
            val fromEnd = n - 1 - i
            if (fromEnd < fadeOutSamples) {
                v *= 0.5 - 0.5 * cos(PI * fromEnd.toDouble() / fadeOutSamples.toDouble())
            }
            buffer[i] = v
            val av = abs(v)
            if (av > peak) peak = av
        }

        val scale = if (peak > 1e-9) (targetPeak / peak) * Short.MAX_VALUE else 0.0
        val out = ShortArray(n)
        for (i in 0 until n) {
            val s = (buffer[i] * scale).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = s.toShort()
        }
        return out
    }
}
