package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Version-safe physical vibration controller (API 24+) for the rocket long-press Easter egg.
 * Uses smooth amplitude scaling on devices with [Vibrator.hasAmplitudeControl] and ramps
 * pulse duty cycle on simpler motors so both deliver an unmistakable escalating engine rumble.
 */
object RocketHaptics {
    private fun getVibrator(context: Context): Vibrator? = runCatching {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }?.takeIf { it.hasVibrator() }
    }.getOrNull()

    /**
     * Emits a single charge pulse whose amplitude and duration escalate with [progress] in `[0, 1]`.
     * Returns the recommended delay in milliseconds before scheduling the next pulse.
     */
    fun pulseCharge(context: Context, progress: Float): Long {
        val p = progress.coerceIn(0f, 1f)
        val vibrator = getVibrator(context)
        val nextDelayMs = (118.0 - 90.0 * p.toDouble().pow(1.15)).roundToLong().coerceIn(26L, 120L)
        if (vibrator == null) return nextDelayMs

        val supportsAmp = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            runCatching { vibrator.hasAmplitudeControl() }.getOrDefault(false)

        if (supportsAmp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val durationMs = (14.0 + 18.0 * p).roundToLong().coerceIn(12L, 34L)
            val amplitude = (26.0 + 229.0 * p.toDouble().pow(1.6)).roundToInt().coerceIn(1, 255)
            vibrateEffect(vibrator, VibrationEffect.createOneShot(durationMs, amplitude))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val durationMs = (10.0 + 26.0 * p.toDouble().pow(1.3)).roundToLong().coerceIn(10L, 38L)
            vibrateEffect(vibrator, VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            val durationMs = (10.0 + 26.0 * p.toDouble().pow(1.3)).roundToLong().coerceIn(10L, 38L)
            runCatching {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        }
        return nextDelayMs
    }

    /**
     * Gentle, smoothly escalating micro-vibration for holding a recent record to dissolve.
     * Cadence speeds up and amplitude rises subtly over [progress] in `[0, 1]`, keeping peak
     * motor force soft and refined rather than harsh.
     */
    fun pulseGentleDissolve(context: Context, progress: Float): Long {
        val p = progress.coerceIn(0f, 1f)
        val nextDelayMs = (154.0 - 94.0 * p.toDouble().pow(1.12)).roundToLong().coerceIn(58L, 154L)
        val vibrator = getVibrator(context) ?: return nextDelayMs

        val supportsAmp = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            runCatching { vibrator.hasAmplitudeControl() }.getOrDefault(false)

        if (supportsAmp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val durationMs = (7.0 + 8.0 * p).roundToLong().coerceIn(7L, 15L)
            val amplitude = (12.0 + 60.0 * p.toDouble().pow(1.45)).roundToInt().coerceIn(12, 72)
            vibrateEffect(vibrator, VibrationEffect.createOneShot(durationMs, amplitude))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val durationMs = (5.0 + 7.0 * p.toDouble().pow(1.25)).roundToLong().coerceIn(5L, 12L)
            vibrateEffect(vibrator, VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            val durationMs = (5.0 + 7.0 * p.toDouble().pow(1.25)).roundToLong().coerceIn(5L, 12L)
            runCatching {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        }
        return nextDelayMs
    }

    /** Soft airy tactile double-nudge when the 2-second record dissolve completes. */
    fun playDissolveComplete(context: Context) {
        val vibrator = getVibrator(context) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            runCatching { vibrator.hasAmplitudeControl() }.getOrDefault(false)
        ) {
            val timings = longArrayOf(0, 14, 38, 18)
            val amplitudes = intArrayOf(0, 76, 0, 52)
            vibrateEffect(vibrator, VibrationEffect.createWaveform(timings, amplitudes, -1))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val timings = longArrayOf(0, 12, 40, 14)
            vibrateEffect(vibrator, VibrationEffect.createWaveform(timings, -1))
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                vibrator.vibrate(longArrayOf(0, 12, 40, 14), -1)
            }
        }
    }

    /** Crisp tactile latch-and-settle pulse when folding away the secret badge card. */
    fun playBadgeClose(context: Context) {
        val vibrator = getVibrator(context) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            runCatching { vibrator.hasAmplitudeControl() }.getOrDefault(false)
        ) {
            val timings = longArrayOf(0, 16, 32, 22)
            val amplitudes = intArrayOf(0, 155, 0, 82)
            vibrateEffect(vibrator, VibrationEffect.createWaveform(timings, amplitudes, -1))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val timings = longArrayOf(0, 15, 32, 18)
            vibrateEffect(vibrator, VibrationEffect.createWaveform(timings, -1))
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                vibrator.vibrate(longArrayOf(0, 15, 32, 18), -1)
            }
        }
    }

    /** Crisp accent thump when stepping into T-3, T-2, or T-1. */
    fun playCountdownTick(context: Context, stage: Int) {
        val vibrator = getVibrator(context) ?: return
        val intensity = when (stage) {
            1 -> 115
            2 -> 175
            else -> 235
        }
        val durationMs = when (stage) {
            1 -> 20L
            2 -> 26L
            else -> 34L
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val amp = if (runCatching { vibrator.hasAmplitudeControl() }.getOrDefault(false)) {
                intensity
            } else {
                VibrationEffect.DEFAULT_AMPLITUDE
            }
            vibrateEffect(vibrator, VibrationEffect.createOneShot(durationMs, amp))
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        }
    }

    /** Powerful ignition slam followed by a decaying main-engine liftoff roar (~1.1s). */
    fun playLiftoffRumble(context: Context) {
        val vibrator = getVibrator(context) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            runCatching { vibrator.hasAmplitudeControl() }.getOrDefault(false)
        ) {
            val timings = longArrayOf(0, 62, 22, 115, 110, 110, 115, 125, 140, 155, 170)
            val amplitudes = intArrayOf(0, 255, 0, 248, 224, 192, 156, 118, 80, 44, 18)
            vibrateEffect(vibrator, VibrationEffect.createWaveform(timings, amplitudes, -1))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val timings = longArrayOf(0, 70, 24, 180, 28, 120, 38, 70, 48, 35)
            vibrateEffect(vibrator, VibrationEffect.createWaveform(timings, -1))
        } else {
            val pattern = longArrayOf(0, 70, 24, 180, 28, 120, 38, 70, 48, 35)
            runCatching {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        }
    }

    /** Delicate celebratory double-sparkle pulse when fireworks bloom in orbit. */
    fun playOrbitSparkle(context: Context) {
        val vibrator = getVibrator(context) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            runCatching { vibrator.hasAmplitudeControl() }.getOrDefault(false)
        ) {
            val timings = longArrayOf(0, 22, 68, 34, 62, 20)
            val amplitudes = intArrayOf(0, 110, 0, 165, 0, 90)
            vibrateEffect(vibrator, VibrationEffect.createWaveform(timings, amplitudes, -1))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val timings = longArrayOf(0, 20, 70, 30)
            vibrateEffect(vibrator, VibrationEffect.createWaveform(timings, -1))
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                vibrator.vibrate(longArrayOf(0, 20, 70, 30), -1)
            }
        }
    }

    fun cancel(context: Context) {
        runCatching { getVibrator(context)?.cancel() }
    }

    private fun vibrateEffect(vibrator: Vibrator, effect: VibrationEffect) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_TOUCH)
                    .build()
                vibrator.vibrate(effect, attrs)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, attrs)
            }
        }
    }
}
