package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.SakuraCloudMid
import com.example.ui.theme.SakuraCloudShadow
import com.example.ui.theme.SakuraDaySkyBottom
import com.example.ui.theme.SakuraDaySkyMid
import com.example.ui.theme.SakuraDaySkyTop
import com.example.ui.theme.SakuraNebulaBlush
import com.example.ui.theme.SakuraNebulaPrimary
import com.example.ui.theme.SakuraNebulaRose
import com.example.ui.theme.SakuraNightSkyBottom
import com.example.ui.theme.SakuraNightSkyMid
import com.example.ui.theme.SakuraNightSkyTop
import com.example.ui.theme.SakuraStarBlush
import com.example.ui.theme.SakuraStarPearl
import com.example.ui.theme.SakuraStarRose
import com.example.ui.theme.SakuraSunOuter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.delay

private const val STAR_MIN_BASE_COUNT = 64
private const val STAR_MAX_BASE_COUNT = 114
private const val STAR_MAX_PLACEMENT_ATTEMPTS = 64

private data class PlacedSkyStar(
    val xPx: Float,
    val yPx: Float,
    val baseRadiusPx: Float,
    val footprintPx: Float,
    val baseAlpha: Float,
    val twinkleSpeed: Float,
    val twinklePhase: Float,
    val twinkleDepth: Float,
    val color: Color,
    val isDiamond: Boolean,
    val hasHalo: Boolean,
    val twinkleSpeedB: Float = twinkleSpeed * 0.57f,
    val twinklePhaseB: Float = twinklePhase * 1.73f
)

private data class SkyMeteorSeed(
    val startXFrac: Float,
    val startYFrac: Float,
    val dxFrac: Float,
    val dyFrac: Float,
    val periodSec: Float,
    val phaseOffsetSec: Float,
    val durationSec: Float,
    val trailFrac: Float,
    val tint: Color
)

private data class SkyCloudSeed(
    val baseXFrac: Float,
    val yFrac: Float,
    val widthFrac: Float,
    val heightDp: Float,
    val speedFracPerSec: Float,
    val alpha: Float,
    val shadeAlpha: Float,
    val puffs: Int
)

private data class SkySunbeamSeed(
    val angleOffsetRad: Float,
    val halfWidthRad: Float,
    val lengthFrac: Float,
    val pulseSpeed: Float,
    val pulsePhase: Float,
    val baseAlpha: Float,
    val layer: Int
)

// True black night sky palette
private val NightSkyTop = Color(0xFF000000)
private val NightSkyUpper = Color(0xFF020306)
private val NightSkyMid = Color(0xFF04060B)
private val NightSkyBottom = Color(0xFF000000)
private val NightNebulaBlue = Color(0xFF1D4ED8)
private val NightNebulaIndigo = Color(0xFF4338CA)
private val NightNebulaCyan = Color(0xFF0E7490)

// Star tints (white, ice-blue, cyan, warm champagne)
private val StarWhite = Color(0xFFFFFFFF)
private val StarIce = Color(0xFFDBEAFE)
private val StarCyan = Color(0xFFCFFAFE)
private val StarChampagne = Color(0xFFFEF3C7)

// Pure white daylight palette
private val DaySkyTop = Color(0xFFFFFFFF)
private val DaySkyUpper = Color(0xFFFDFEFF)
private val DaySkyMid = Color(0xFFF8FAFC)
private val DaySkyBottom = Color(0xFFF2F5F9)

// Ultra-subtle ambient light & pearl cloud tones
private val SunCore = Color(0xFFFFFFFF)
private val SunInner = Color(0xFFFEF7E0)
private val SunMid = Color(0xFFFCEBC0)
private val SunOuter = Color(0xFFEBF3FC)
private val CloudTop = Color(0xFFFFFFFF)
private val CloudMid = Color(0xFFF1F5F9)
private val CloudShadow = Color(0xFFE2E8F0)

private val StarPalette = arrayOf(StarWhite, StarWhite, StarIce, StarIce, StarCyan, StarChampagne)
private val FemaleStarPalette = arrayOf(StarWhite, SakuraStarPearl, SakuraStarBlush, SakuraStarBlush, SakuraStarRose, StarChampagne)

/**
 * Generates a starry sky with a random star count and random coordinates in real pixel space,
 * enforcing strict non-overlapping clearance (including each star's peak twinkle glow halo
 * and four-point diamond rays). Larger hero stars are placed first for balanced spacing.
 */
private fun generateNonOverlappingStars(
    widthPx: Float,
    heightPx: Float,
    density: Float,
    seed: Long,
    isFemale: Boolean = false
): List<PlacedSkyStar> {
    if (widthPx <= 16f || heightPx <= 16f || density <= 0f) return emptyList()
    val random = Random(seed)
    val widthDp = widthPx / density
    val heightDp = heightPx / density
    val areaScale = ((widthDp * heightDp) / 330_000f).coerceIn(0.60f, 1.85f)
    val baseTarget = random.nextInt(from = STAR_MIN_BASE_COUNT, until = STAR_MAX_BASE_COUNT + 1)
    val targetCount = (baseTarget * areaScale).roundToInt().coerceIn(38, 175)

    // Place hero diamond stars first, then mid-field, then delicate distant dust
    val heroCount = (targetCount * (0.11f + random.nextFloat() * 0.04f)).roundToInt().coerceIn(5, 22)
    val midCount = (targetCount * (0.28f + random.nextFloat() * 0.06f)).roundToInt().coerceAtLeast(10)

    val placed = ArrayList<PlacedSkyStar>(targetCount)
    val edgePadBasePx = 4f * density

    for (i in 0 until targetCount) {
        val layer = when {
            i < heroCount -> 2
            i < heroCount + midCount -> 1
            else -> 0
        }
        val isDiamond = layer == 2
        val hasHalo = layer == 2 || (layer == 1 && random.nextFloat() < 0.42f)
        val radiusDp = when (layer) {
            2 -> 2.0f + random.nextFloat() * 1.05f
            1 -> 1.15f + random.nextFloat() * 0.65f
            else -> 0.65f + random.nextFloat() * 0.48f
        }
        val baseRadiusPx = radiusDp * density
        // Peak twinkle radius multiplier is 1.14; add generous halo/ray + breathing clearance
        val footprintDp = when {
            isDiamond -> radiusDp * 3.7f + 6.5f
            hasHalo -> radiusDp * 2.9f + 5.0f
            else -> radiusDp * 2.0f + 4.0f
        }
        val footprintPx = footprintDp * density
        val marginX = (footprintPx + edgePadBasePx).coerceAtMost(widthPx * 0.45f)
        val marginY = (footprintPx + edgePadBasePx).coerceAtMost(heightPx * 0.45f)
        val usableW = (widthPx - marginX * 2f).coerceAtLeast(1f)
        val usableH = (heightPx - marginY * 2f).coerceAtLeast(1f)

        var chosenX = -1f
        var chosenY = -1f
        for (attempt in 0 until STAR_MAX_PLACEMENT_ATTEMPTS) {
            val candX = marginX + random.nextFloat() * usableW
            // Slightly richer density across the upper 80% of the sky while keeping full coverage
            val rawY = random.nextFloat()
            val weightedY = rawY * 0.84f + rawY * rawY * 0.16f
            val candY = marginY + weightedY * usableH

            var overlaps = false
            for (j in 0 until placed.size) {
                val other = placed[j]
                val minDist = footprintPx + other.footprintPx
                val dx = candX - other.xPx
                val dy = candY - other.yPx
                if (dx * dx + dy * dy < minDist * minDist) {
                    overlaps = true
                    break
                }
            }
            if (!overlaps) {
                chosenX = candX
                chosenY = candY
                break
            }
        }
        if (chosenX < 0f) continue

        val baseAlpha = when (layer) {
            2 -> 0.78f + random.nextFloat() * 0.20f
            1 -> 0.52f + random.nextFloat() * 0.30f
            else -> 0.30f + random.nextFloat() * 0.30f
        }
        // Slow, serene twinkle angular velocities (~11s to ~35s full cycle)
        val speed = when (layer) {
            2 -> 0.28f + random.nextFloat() * 0.28f
            1 -> 0.22f + random.nextFloat() * 0.26f
            else -> 0.18f + random.nextFloat() * 0.24f
        }
        val depth = when (layer) {
            2 -> 0.58f + random.nextFloat() * 0.18f
            1 -> 0.54f + random.nextFloat() * 0.22f
            else -> 0.50f + random.nextFloat() * 0.26f
        }
        placed.add(
            PlacedSkyStar(
                xPx = chosenX,
                yPx = chosenY,
                baseRadiusPx = baseRadiusPx,
                footprintPx = footprintPx,
                baseAlpha = baseAlpha,
                twinkleSpeed = speed,
                twinklePhase = random.nextFloat() * (2f * PI.toFloat()),
                twinkleDepth = depth,
                color = (if (isFemale) FemaleStarPalette else StarPalette)[random.nextInt(StarPalette.size)],
                isDiamond = isDiamond,
                hasHalo = hasHalo
            )
        )
    }
    return placed
}

private val SkyMeteorSeeds: List<SkyMeteorSeed> = listOf(
    SkyMeteorSeed(
        startXFrac = 0.08f,
        startYFrac = 0.04f,
        dxFrac = 0.64f,
        dyFrac = 0.32f,
        periodSec = 8.8f,
        phaseOffsetSec = 1.2f,
        durationSec = 1.20f,
        trailFrac = 0.36f,
        tint = Color(0xFFE0F2FE)
    ),
    SkyMeteorSeed(
        startXFrac = 0.42f,
        startYFrac = 0.02f,
        dxFrac = 0.52f,
        dyFrac = 0.28f,
        periodSec = 12.4f,
        phaseOffsetSec = 5.1f,
        durationSec = 1.10f,
        trailFrac = 0.30f,
        tint = Color(0xFFF8FAFC)
    ),
    SkyMeteorSeed(
        startXFrac = 0.18f,
        startYFrac = 0.28f,
        dxFrac = 0.60f,
        dyFrac = 0.30f,
        periodSec = 15.6f,
        phaseOffsetSec = 9.8f,
        durationSec = 1.35f,
        trailFrac = 0.32f,
        tint = Color(0xFFBAE6FD)
    ),
    SkyMeteorSeed(
        startXFrac = 0.62f,
        startYFrac = 0.12f,
        dxFrac = 0.55f,
        dyFrac = 0.27f,
        periodSec = 18.2f,
        phaseOffsetSec = 14.3f,
        durationSec = 1.15f,
        trailFrac = 0.28f,
        tint = Color(0xFFFEF3C7)
    ),
    SkyMeteorSeed(
        startXFrac = 0.02f,
        startYFrac = 0.14f,
        dxFrac = 0.68f,
        dyFrac = 0.34f,
        periodSec = 22.0f,
        phaseOffsetSec = 4.6f,
        durationSec = 1.40f,
        trailFrac = 0.38f,
        tint = Color(0xFFE0F2FE)
    )
)

private val FemaleSkyMeteorSeeds: List<SkyMeteorSeed> = listOf(
    SkyMeteorSeed(0.08f, 0.04f, 0.64f, 0.32f, 8.8f, 1.2f, 1.20f, 0.36f, SakuraStarBlush),
    SkyMeteorSeed(0.42f, 0.02f, 0.52f, 0.28f, 12.4f, 5.1f, 1.10f, 0.30f, SakuraStarPearl),
    SkyMeteorSeed(0.18f, 0.28f, 0.60f, 0.30f, 15.6f, 9.8f, 1.35f, 0.32f, SakuraStarRose),
    SkyMeteorSeed(0.62f, 0.12f, 0.55f, 0.27f, 18.2f, 14.3f, 1.15f, 0.28f, StarChampagne),
    SkyMeteorSeed(0.02f, 0.14f, 0.68f, 0.34f, 22.0f, 4.6f, 1.40f, 0.38f, SakuraStarBlush)
)

private val SkyCloudSeeds: List<SkyCloudSeed> = listOf(
    // Far slow translucent clouds
    SkyCloudSeed(0.12f, 0.16f, 0.52f, 52f, 0.0052f, 0.52f, 0.28f, 4),
    SkyCloudSeed(0.68f, 0.28f, 0.60f, 58f, 0.0044f, 0.44f, 0.24f, 5),
    SkyCloudSeed(0.32f, 0.62f, 0.58f, 54f, 0.0038f, 0.34f, 0.20f, 4),
    // Nearer slightly faster fluffy clouds
    SkyCloudSeed(0.46f, 0.21f, 0.48f, 56f, 0.0092f, 0.72f, 0.38f, 5),
    SkyCloudSeed(0.05f, 0.43f, 0.54f, 60f, 0.0078f, 0.58f, 0.32f, 5),
    SkyCloudSeed(0.76f, 0.79f, 0.64f, 64f, 0.0068f, 0.48f, 0.28f, 5)
)

private val SkySunbeamSeeds: List<SkySunbeamSeed> = listOf(
    // Slow sweeping layer 0 (wide volumetric rays radiating down-left from upper-right sun)
    SkySunbeamSeed(angleOffsetRad = 2.02f, halfWidthRad = 0.095f, lengthFrac = 1.05f, pulseSpeed = 0.52f, pulsePhase = 0.0f, baseAlpha = 0.13f, layer = 0),
    SkySunbeamSeed(angleOffsetRad = 2.34f, halfWidthRad = 0.080f, lengthFrac = 1.18f, pulseSpeed = 0.41f, pulsePhase = 1.4f, baseAlpha = 0.15f, layer = 0),
    SkySunbeamSeed(angleOffsetRad = 2.68f, halfWidthRad = 0.105f, lengthFrac = 1.10f, pulseSpeed = 0.48f, pulsePhase = 2.7f, baseAlpha = 0.12f, layer = 0),
    SkySunbeamSeed(angleOffsetRad = 3.00f, halfWidthRad = 0.085f, lengthFrac = 0.96f, pulseSpeed = 0.56f, pulsePhase = 4.1f, baseAlpha = 0.11f, layer = 0),
    // Counter-drifting layer 1 (crisp narrow shimmer shafts)
    SkySunbeamSeed(angleOffsetRad = 1.88f, halfWidthRad = 0.042f, lengthFrac = 0.92f, pulseSpeed = 0.74f, pulsePhase = 0.8f, baseAlpha = 0.12f, layer = 1),
    SkySunbeamSeed(angleOffsetRad = 2.20f, halfWidthRad = 0.036f, lengthFrac = 1.24f, pulseSpeed = 0.66f, pulsePhase = 2.2f, baseAlpha = 0.14f, layer = 1),
    SkySunbeamSeed(angleOffsetRad = 2.52f, halfWidthRad = 0.045f, lengthFrac = 1.20f, pulseSpeed = 0.79f, pulsePhase = 3.6f, baseAlpha = 0.13f, layer = 1),
    SkySunbeamSeed(angleOffsetRad = 2.86f, halfWidthRad = 0.038f, lengthFrac = 1.02f, pulseSpeed = 0.62f, pulsePhase = 5.0f, baseAlpha = 0.11f, layer = 1)
)

private fun hasActiveSkyMeteor(elapsedSec: Float): Boolean {
    for (i in SkyMeteorSeeds.indices) {
        val m = SkyMeteorSeeds[i]
        val phase = (elapsedSec + m.phaseOffsetSec) % m.periodSec
        if (phase in 0f..m.durationSec) return true
    }
    return false
}

/**
 * Full-screen atmospheric backdrop that smoothly cross-fades between:
 * - Dark mode: deep black starry night with slow organic twinkle and periodic meteors.
 * - Light mode: sky-blue gradient with a radiant sun, flowing sunbeams, and drifting clouds.
 *
 * The animation clock advances strictly while the host lifecycle is [Lifecycle.State.RESUMED]
 * and elapsed time is read exclusively inside [drawWithCache]'s draw phase to achieve zero
 * recompositions per frame and zero background wakeups.
 */
@Composable
fun AtmosphericSkyBackground(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    isFemale: Boolean = LocalFlightLogColors.current.isFemale,
    paused: Boolean = false
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var elapsedSeconds by remember { mutableFloatStateOf(0f) }
    var starFieldSeed by remember { mutableLongStateOf(Random.nextLong()) }
    var previousIsDark by remember { mutableStateOf(isDark) }
    val latestPaused by rememberUpdatedState(paused)

    val darkMixState = animateFloatAsState(
        targetValue = if (isDark) 1f else 0f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "sky_theme_mix"
    )

    // Refresh random star layout when transitioning freshly from day into night
    LaunchedEffect(isDark) {
        if (isDark && !previousIsDark && darkMixState.value < 0.05f) {
            starFieldSeed = Random.nextLong()
        }
        previousIsDark = isDark
    }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastCommitNanos = SystemClock.elapsedRealtimeNanos()
            while (true) {
                if (latestPaused) {
                    delay(32L)
                    lastCommitNanos = SystemClock.elapsedRealtimeNanos()
                    continue
                }
                val mix = darkMixState.value
                val needsFullRate = (mix > 0.001f && mix < 0.999f) ||
                    (mix >= 0.05f && hasActiveSkyMeteor(elapsedSeconds))
                if (needsFullRate) {
                    withFrameNanos {
                        val nowNanos = SystemClock.elapsedRealtimeNanos()
                        val dt = ((nowNanos - lastCommitNanos) * 1e-9).toFloat().coerceIn(0f, 0.08f)
                        elapsedSeconds += dt
                        lastCommitNanos = nowNanos
                    }
                } else {
                    // Stars twinkle over 11–35s cycles and daylight mist clouds drift slowly, so ~12Hz
                    // looks indistinguishable while cutting idle VSync & backdrop re-blur load by ~40%.
                    delay(83L)
                    val nowNanos = SystemClock.elapsedRealtimeNanos()
                    val dt = ((nowNanos - lastCommitNanos) * 1e-9).toFloat().coerceIn(0f, 0.08f)
                    elapsedSeconds += dt
                    lastCommitNanos = nowNanos
                }
            }
        }
    }

    Box(modifier = modifier) {
        key(isFemale) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        if (w <= 16f || h <= 16f) {
                            return@drawWithCache onDrawBehind {}
                        }
                        val minDim = minOf(w, h)
                        val diag = sqrt(w * w + h * h)
                        val reusablePath = Path()
                        val placedStars = generateNonOverlappingStars(
                            widthPx = w,
                            heightPx = h,
                            density = density,
                            seed = starFieldSeed,
                            isFemale = isFemale
                        )

                        // Night sky cached brushes
                        val skyTop = if (isFemale) SakuraNightSkyTop else NightSkyTop
                        val skyUpper = if (isFemale) SakuraNightSkyMid else NightSkyUpper
                        val skyMid = if (isFemale) SakuraNightSkyBottom else NightSkyMid
                        val skyBottom = if (isFemale) SakuraNightSkyTop else NightSkyBottom
                        val neb1 = if (isFemale) SakuraNebulaPrimary else NightNebulaIndigo
                        val neb2 = if (isFemale) SakuraNebulaBlush else NightNebulaBlue
                        val neb3 = if (isFemale) SakuraNebulaRose else NightNebulaCyan

                        val nightSkyBrush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to skyTop,
                                0.34f to skyUpper,
                                0.70f to skyMid,
                                1.00f to skyBottom
                            ),
                            startY = 0f,
                            endY = h
                        )
                        val nebula1Center = Offset(w * 0.22f, h * 0.24f)
                        val nebula1Radius = diag * 0.42f
                        val nebula1Brush = Brush.radialGradient(
                            colors = listOf(neb1.copy(alpha = if (isFemale) 0.13f else 0.055f), Color.Transparent),
                            center = nebula1Center,
                            radius = nebula1Radius
                        )
                        val nebula2Center = Offset(w * 0.80f, h * 0.56f)
                        val nebula2Radius = diag * 0.46f
                        val nebula2Brush = Brush.radialGradient(
                            colors = listOf(neb2.copy(alpha = if (isFemale) 0.10f else 0.05f), Color.Transparent),
                            center = nebula2Center,
                            radius = nebula2Radius
                        )
                        val nebula3Center = Offset(w * 0.45f, h * 0.86f)
                        val nebula3Radius = diag * 0.38f
                        val nebula3Brush = Brush.radialGradient(
                            colors = listOf(neb3.copy(alpha = if (isFemale) 0.075f else 0.04f), Color.Transparent),
                            center = nebula3Center,
                            radius = nebula3Radius
                        )

                        // Day sky cached brushes
                        val dayTop = if (isFemale) SakuraDaySkyTop else DaySkyTop
                        val dayUpper = if (isFemale) SakuraDaySkyMid else DaySkyUpper
                        val dayMid = if (isFemale) SakuraDaySkyMid else DaySkyMid
                        val dayBottom = if (isFemale) SakuraDaySkyBottom else DaySkyBottom
                        val sunOuterTint = if (isFemale) SakuraSunOuter else SunOuter
                        val sunInnerTint = if (isFemale) SakuraSunOuter else SunInner
                        val sunMidTint = if (isFemale) SakuraStarRose else SunMid
                        val cloudMidTint = if (isFemale) SakuraCloudMid else CloudMid
                        val cloudShadowTint = if (isFemale) SakuraCloudShadow else CloudShadow

                        val daySkyBrush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to dayTop,
                                0.30f to dayUpper,
                                0.66f to dayMid,
                                1.00f to dayBottom
                            ),
                            startY = 0f,
                            endY = h
                        )
                        val sunCenter = Offset(w * 0.84f, h * 0.11f)
                        val sunCoronaOuterR = minDim * 0.62f
                        val sunCoronaMidR = minDim * 0.30f
                        val sunDiscR = minDim * 0.105f
                        val sunCoronaOuterBrush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to sunInnerTint.copy(alpha = if (isFemale) 0.24f else 0.24f),
                                0.36f to sunOuterTint.copy(alpha = if (isFemale) 0.16f else 0.14f),
                                0.72f to sunOuterTint.copy(alpha = if (isFemale) 0.06f else 0.04f),
                                1.00f to Color.Transparent
                            ),
                            center = sunCenter,
                            radius = sunCoronaOuterR
                        )
                        val sunCoronaMidBrush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to SunCore.copy(alpha = 0.56f),
                                0.42f to sunInnerTint.copy(alpha = 0.28f),
                                0.78f to sunMidTint.copy(alpha = 0.10f),
                                1.00f to Color.Transparent
                            ),
                            center = sunCenter,
                            radius = sunCoronaMidR
                        )
                        val sunDiscBrush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to SunCore,
                                0.68f to sunInnerTint.copy(alpha = 0.55f),
                                1.00f to sunMidTint.copy(alpha = 0.20f)
                            ),
                            center = sunCenter,
                            radius = sunDiscR
                        )
                        val sunbeamGradientBrush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to sunInnerTint.copy(alpha = 0.34f),
                                0.26f to sunOuterTint.copy(alpha = 0.22f),
                                0.66f to sunOuterTint.copy(alpha = 0.08f),
                                1.00f to Color.Transparent
                            ),
                            center = sunCenter,
                            radius = diag * 0.95f
                        )

                        val meteorOuterPx = 3.8.dp.toPx()
                        val meteorMidPx = 2.0.dp.toPx()
                        val meteorCorePx = 1.25.dp.toPx()
                        val meteorHeadGlowPx = 6.5.dp.toPx()
                        val meteorHeadCorePx = 1.8.dp.toPx()
                        val meteorFlarePx = 6.0.dp.toPx()
                        val cloudBobPx = 3.dp.toPx()
                        val cloudHeightsPx = FloatArray(SkyCloudSeeds.size) { i -> SkyCloudSeeds[i].heightDp.dp.toPx() }
                        val activeMeteors = if (isFemale) FemaleSkyMeteorSeeds else SkyMeteorSeeds

                        onDrawBehind {
                            val t = elapsedSeconds
                            val darkMix = darkMixState.value.coerceIn(0f, 1f)
                            val lightMix = 1f - darkMix

                            if (lightMix > 0.001f) {
                                drawDaySky(
                                    t = t,
                                    alpha = lightMix,
                                    skyBrush = daySkyBrush,
                                    sunCenter = sunCenter,
                                    sunCoronaOuterBrush = sunCoronaOuterBrush,
                                    sunCoronaOuterR = sunCoronaOuterR,
                                    sunCoronaMidBrush = sunCoronaMidBrush,
                                    sunCoronaMidR = sunCoronaMidR,
                                    sunDiscBrush = sunDiscBrush,
                                    sunDiscR = sunDiscR,
                                    sunbeamBrush = sunbeamGradientBrush,
                                    diag = diag,
                                    cloudHeightsPx = cloudHeightsPx,
                                    cloudBobPx = cloudBobPx,
                                    cloudMidTint = cloudMidTint,
                                    cloudShadowTint = cloudShadowTint,
                                    reusablePath = reusablePath
                                )
                            }

                            if (darkMix > 0.001f) {
                                drawNightSky(
                                    t = t,
                                    alpha = darkMix,
                                    stars = placedStars,
                                    meteors = activeMeteors,
                                    skyBrush = nightSkyBrush,
                                    nebula1Brush = nebula1Brush,
                                    nebula1Center = nebula1Center,
                                    nebula1Radius = nebula1Radius,
                                    nebula2Brush = nebula2Brush,
                                    nebula2Center = nebula2Center,
                                    nebula2Radius = nebula2Radius,
                                    nebula3Brush = nebula3Brush,
                                    nebula3Center = nebula3Center,
                                    nebula3Radius = nebula3Radius,
                                    meteorOuterPx = meteorOuterPx,
                                    meteorMidPx = meteorMidPx,
                                    meteorCorePx = meteorCorePx,
                                    meteorHeadGlowPx = meteorHeadGlowPx,
                                    meteorHeadCorePx = meteorHeadCorePx,
                                    meteorFlarePx = meteorFlarePx,
                                    reusablePath = reusablePath
                                )
                            }
                        }
                    }
            )
        }
    }
}

private fun DrawScope.drawNightSky(
    t: Float,
    alpha: Float,
    stars: List<PlacedSkyStar>,
    meteors: List<SkyMeteorSeed>,
    skyBrush: Brush,
    nebula1Brush: Brush,
    nebula1Center: Offset,
    nebula1Radius: Float,
    nebula2Brush: Brush,
    nebula2Center: Offset,
    nebula2Radius: Float,
    nebula3Brush: Brush,
    nebula3Center: Offset,
    nebula3Radius: Float,
    meteorOuterPx: Float,
    meteorMidPx: Float,
    meteorCorePx: Float,
    meteorHeadGlowPx: Float,
    meteorHeadCorePx: Float,
    meteorFlarePx: Float,
    reusablePath: Path
) {
    val w = size.width
    val h = size.height

    drawRect(brush = skyBrush, alpha = alpha)
    drawCircle(brush = nebula1Brush, radius = nebula1Radius, center = nebula1Center, alpha = alpha)
    drawCircle(brush = nebula2Brush, radius = nebula2Radius, center = nebula2Center, alpha = alpha)
    drawCircle(brush = nebula3Brush, radius = nebula3Radius, center = nebula3Center, alpha = alpha)

    // Slowly twinkling, strictly non-overlapping stars
    for (i in 0 until stars.size) {
        val star = stars[i]
        // Slow dual-harmonic breathing with gentle easing curve
        val waveA = sin(t * star.twinkleSpeed + star.twinklePhase)
        val waveB = sin(t * star.twinkleSpeedB + star.twinklePhaseB)
        val rawTwinkle = ((waveA * 0.68f + waveB * 0.32f) * 0.5f + 0.5f).coerceIn(0f, 1f)
        val twinkle = rawTwinkle * (0.68f + 0.32f * rawTwinkle)
        val starAlpha = (star.baseAlpha * (1f - star.twinkleDepth + star.twinkleDepth * twinkle) * alpha)
            .coerceIn(0f, 1f)
        if (starAlpha <= 0.01f) continue
        val radiusPx = star.baseRadiusPx * (0.86f + 0.28f * twinkle)
        val center = Offset(star.xPx, star.yPx)

        if (star.hasHalo) {
            drawCircle(
                color = star.color.copy(alpha = starAlpha * (if (star.isDiamond) 0.22f else 0.18f)),
                radius = radiusPx * (if (star.isDiamond) 3.0f else 2.35f),
                center = center
            )
        }
        if (star.isDiamond) {
            drawFourPointStar(
                path = reusablePath,
                center = center,
                outerRadius = radiusPx * 1.9f,
                color = star.color.copy(alpha = starAlpha),
                innerRatio = 0.22f
            )
            drawCircle(
                color = StarWhite.copy(alpha = (starAlpha * 0.96f).coerceIn(0f, 1f)),
                radius = radiusPx * 0.46f,
                center = center
            )
        } else {
            drawCircle(
                color = star.color.copy(alpha = starAlpha),
                radius = radiusPx,
                center = center
            )
        }
    }

    // Periodic staggered meteors (at most 1 typically active at a time)
    for (i in meteors.indices) {
        val m = meteors[i]
        val local = (t + m.phaseOffsetSec) % m.periodSec
        if (local > m.durationSec) continue
        val p = (local / m.durationSec).coerceIn(0f, 1f)
        // Smooth ease-out flight with bright mid-arc fade
        val headT = 1f - (1f - p).pow(1.45f)
        val tailLen = m.trailFrac * (0.55f + 0.45f * sin(p * PI.toFloat()))
        val tailT = (headT - tailLen).coerceAtLeast(0f)
        val envelope = sin(p * PI.toFloat()).pow(0.75f) * alpha
        if (envelope <= 0.01f) continue

        val startX = w * m.startXFrac
        val startY = h * m.startYFrac
        val spanX = w * m.dxFrac
        val spanY = h * m.dyFrac

        val head = Offset(startX + spanX * headT, startY + spanY * headT)
        val tail = Offset(startX + spanX * tailT, startY + spanY * tailT)
        val mid = Offset((head.x + tail.x) * 0.5f, (head.y + tail.y) * 0.5f)

        // Outer luminous wake (tail -> head)
        drawLine(
            color = m.tint.copy(alpha = 0.14f * envelope),
            start = tail,
            end = head,
            strokeWidth = meteorOuterPx,
            cap = StrokeCap.Round
        )
        // Mid tapered trail
        drawLine(
            color = m.tint.copy(alpha = 0.42f * envelope),
            start = mid,
            end = head,
            strokeWidth = meteorMidPx,
            cap = StrokeCap.Round
        )
        // Crisp hot streak core
        val hotStart = Offset(head.x - (head.x - tail.x) * 0.30f, head.y - (head.y - tail.y) * 0.30f)
        drawLine(
            color = StarWhite.copy(alpha = 0.90f * envelope),
            start = hotStart,
            end = head,
            strokeWidth = meteorCorePx,
            cap = StrokeCap.Round
        )

        // Glowing meteor head + peak flare
        drawCircle(
            color = m.tint.copy(alpha = 0.32f * envelope),
            radius = meteorHeadGlowPx,
            center = head
        )
        drawCircle(
            color = StarWhite.copy(alpha = 0.95f * envelope),
            radius = meteorHeadCorePx,
            center = head
        )
        val flare = sin(p * PI.toFloat()).pow(2f)
        if (flare > 0.25f) {
            drawFourPointStar(
                path = reusablePath,
                center = head,
                outerRadius = meteorFlarePx * flare,
                color = StarWhite.copy(alpha = 0.72f * flare * alpha),
                innerRatio = 0.18f
            )
        }
    }
}

private fun DrawScope.drawDaySky(
    t: Float,
    alpha: Float,
    skyBrush: Brush,
    sunCenter: Offset,
    sunCoronaOuterBrush: Brush,
    sunCoronaOuterR: Float,
    sunCoronaMidBrush: Brush,
    sunCoronaMidR: Float,
    sunDiscBrush: Brush,
    sunDiscR: Float,
    sunbeamBrush: Brush,
    diag: Float,
    cloudHeightsPx: FloatArray,
    cloudBobPx: Float,
    cloudMidTint: Color,
    cloudShadowTint: Color,
    reusablePath: Path
) {
    val w = size.width
    val h = size.height

    drawRect(brush = skyBrush, alpha = alpha)

    // Flowing volumetric sunbeams (2 gently counter-sweeping layers)
    val sweepLayer0 = sin(t * 0.14f) * 0.085f
    val sweepLayer1 = -sin(t * 0.19f + 1.1f) * 0.095f
    for (i in SkySunbeamSeeds.indices) {
        val beam = SkySunbeamSeeds[i]
        val pulse = 0.62f + 0.38f * sin(t * beam.pulseSpeed + beam.pulsePhase)
        val beamAlpha = (beam.baseAlpha * pulse * alpha).coerceIn(0f, 1f)
        if (beamAlpha <= 0.004f) continue

        val sweep = if (beam.layer == 0) sweepLayer0 else sweepLayer1
        val centerAngle = beam.angleOffsetRad + sweep
        val a1 = centerAngle - beam.halfWidthRad
        val a2 = centerAngle + beam.halfWidthRad
        val rayLen = diag * beam.lengthFrac * (0.90f + 0.10f * pulse)

        reusablePath.rewind()
        reusablePath.moveTo(sunCenter.x, sunCenter.y)
        reusablePath.lineTo(
            sunCenter.x + cos(a1) * rayLen,
            sunCenter.y + sin(a1) * rayLen
        )
        reusablePath.lineTo(
            sunCenter.x + cos(a2) * rayLen,
            sunCenter.y + sin(a2) * rayLen
        )
        reusablePath.close()
        drawPath(path = reusablePath, brush = sunbeamBrush, alpha = beamAlpha)
    }

    // Far layer clouds (behind the brightest sun core glow for airy depth)
    for (i in 0 until 3) {
        drawDriftingCloud(SkyCloudSeeds[i], t, w, h, cloudHeightsPx[i], cloudBobPx, alpha, cloudMidTint, cloudShadowTint)
    }

    // Multi-layer breathing sun glow + glowing disc
    val sunPulse = 1f + 0.045f * sin(t * 0.65f)
    drawCircle(
        brush = sunCoronaOuterBrush,
        radius = sunCoronaOuterR * sunPulse,
        center = sunCenter,
        alpha = alpha
    )
    drawCircle(
        brush = sunCoronaMidBrush,
        radius = sunCoronaMidR * (0.98f + 0.03f * sin(t * 0.95f + 0.9f)),
        center = sunCenter,
        alpha = alpha
    )
    drawCircle(
        brush = sunDiscBrush,
        radius = sunDiscR,
        center = sunCenter,
        alpha = alpha
    )

    // Near layer drifting fluffy clouds
    for (i in 3 until SkyCloudSeeds.size) {
        drawDriftingCloud(SkyCloudSeeds[i], t, w, h, cloudHeightsPx[i], cloudBobPx, alpha, cloudMidTint, cloudShadowTint)
    }
}

private fun DrawScope.drawDriftingCloud(
    cloud: SkyCloudSeed,
    t: Float,
    w: Float,
    h: Float,
    cloudH: Float,
    cloudBobPx: Float,
    globalAlpha: Float,
    cloudMidTint: Color,
    cloudShadowTint: Color
) {
    val cloudW = w * cloud.widthFrac
    val wrapSpan = w + cloudW * 1.45f
    val rawX = (cloud.baseXFrac * wrapSpan + t * cloud.speedFracPerSec * w) % wrapSpan
    val cx = rawX - cloudW * 0.72f
    val cy = h * cloud.yFrac + sin(t * 0.32f + cloud.baseXFrac * 9f) * cloudBobPx

    val aMain = (cloud.alpha * globalAlpha).coerceIn(0f, 1f)
    val aShade = (cloud.shadeAlpha * globalAlpha).coerceIn(0f, 1f)
    val rBase = cloudH * 0.44f

    // Soft sky-tinted underside shadow
    val shadeColor = cloudShadowTint.copy(alpha = aShade)
    drawCircle(shadeColor, rBase * 0.92f, Offset(cx - cloudW * 0.24f, cy + rBase * 0.30f))
    drawCircle(shadeColor, rBase * 1.12f, Offset(cx, cy + rBase * 0.26f))
    drawCircle(shadeColor, rBase * 0.90f, Offset(cx + cloudW * 0.24f, cy + rBase * 0.30f))

    // Main mid-body puffs
    val midColor = cloudMidTint.copy(alpha = aMain)
    drawCircle(midColor, rBase * 0.86f, Offset(cx - cloudW * 0.29f, cy + rBase * 0.14f))
    drawCircle(midColor, rBase * 1.18f, Offset(cx - cloudW * 0.10f, cy - rBase * 0.08f))
    drawCircle(midColor, rBase * 1.08f, Offset(cx + cloudW * 0.12f, cy - rBase * 0.02f))
    drawCircle(midColor, rBase * 0.80f, Offset(cx + cloudW * 0.29f, cy + rBase * 0.16f))
    if (cloud.puffs >= 5) {
        drawCircle(midColor, rBase * 0.92f, Offset(cx + cloudW * 0.02f, cy + rBase * 0.18f))
    }

    // Bright sunlit crown highlights (slightly shifted toward upper-right sun)
    val topColor = CloudTop.copy(alpha = (aMain * 0.92f).coerceIn(0f, 1f))
    drawCircle(topColor, rBase * 0.72f, Offset(cx - cloudW * 0.25f, cy + rBase * 0.04f))
    drawCircle(topColor, rBase * 1.02f, Offset(cx - cloudW * 0.08f, cy - rBase * 0.18f))
    drawCircle(topColor, rBase * 0.96f, Offset(cx + cloudW * 0.13f, cy - rBase * 0.12f))
    drawCircle(topColor, rBase * 0.68f, Offset(cx + cloudW * 0.28f, cy + rBase * 0.06f))
}
