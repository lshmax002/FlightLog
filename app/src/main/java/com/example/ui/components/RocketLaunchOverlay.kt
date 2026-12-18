package com.example.ui.components

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.RocketAccentGold
import com.example.ui.theme.RocketAuroraCyan
import com.example.ui.theme.RocketAuroraRose
import com.example.ui.theme.RocketAuroraViolet
import com.example.ui.theme.RocketCosmosEmber
import com.example.ui.theme.RocketCosmosHorizon
import com.example.ui.theme.RocketCosmosMid
import com.example.ui.theme.RocketCosmosZenith
import com.example.ui.theme.RocketFlameAmber
import com.example.ui.theme.RocketFlameCore
import com.example.ui.theme.RocketFlameCrimson
import com.example.ui.theme.RocketFlameGold
import com.example.ui.theme.RocketSmokeCool
import com.example.ui.theme.RocketSmokeWarm
import com.example.util.RocketHaptics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Single source of truth for the long-press rocket Easter egg.
 * Per-frame values ([chargeAnim], [launchProgress], [shakeXDp], [shakeYDp], [shakeRot],
 * [shakeScale], [phaseSeconds]) are read exclusively in draw/graphicsLayer phases.
 */
@Stable
class RocketEasterEggState {
    companion object {
        const val CHARGE_HOLD_DELAY_MS = 250L
        const val CHARGE_DURATION_MS = 2_200
        const val LAUNCH_DURATION_MS = 3_450
    }

    val chargeAnim = Animatable(0f)
    val launchProgress = Animatable(0f)

    var isCharging by mutableStateOf(false)
        private set
    var isLaunching by mutableStateOf(false)
        private set
    var launchSeq by mutableIntStateOf(0)
        private set

    var phaseSeconds by mutableFloatStateOf(0f)
        private set
    var shakeXDp by mutableFloatStateOf(0f)
        private set
    var shakeYDp by mutableFloatStateOf(0f)
        private set
    var shakeRot by mutableFloatStateOf(0f)
        private set
    var shakeScale by mutableFloatStateOf(1f)
        private set

    var dialCenterInRoot by mutableStateOf(Offset.Unspecified)
    var overlayTopLeftInRoot by mutableStateOf(Offset.Zero)

    val isActive by derivedStateOf {
        isCharging || isLaunching || chargeAnim.value > 0.002f
    }

    val chargeStage by derivedStateOf {
        val c = chargeAnim.value
        when {
            !isCharging || c <= 0.002f -> 0
            c < 0.34f -> 1
            c < 0.67f -> 2
            else -> 3
        }
    }

    private var chargeJob: Job? = null
    private var hapticJob: Job? = null
    private var launchJob: Job? = null
    private var frameJob: Job? = null
    private var sparkleJob: Job? = null

    fun startCharge(
        scope: CoroutineScope,
        appContext: Context,
        onCountdownStage: (Int) -> Unit = {},
        onLiftoff: () -> Unit
    ) {
        if (isLaunching || isCharging) return
        chargeJob?.cancel()
        hapticJob?.cancel()
        isCharging = true
        ensureFrameLoop(scope)

        hapticJob = scope.launch {
            var lastStage = 0
            try {
                while (isCharging) {
                    val p = chargeAnim.value
                    val stage = when {
                        p < 0.34f -> 1
                        p < 0.67f -> 2
                        else -> 3
                    }
                    if (stage != lastStage) {
                        lastStage = stage
                        RocketHaptics.playCountdownTick(appContext, stage)
                        onCountdownStage(stage)
                        delay(70L)
                    } else {
                        val waitMs = RocketHaptics.pulseCharge(appContext, p)
                        delay(waitMs)
                    }
                }
            } finally {
                if (!isLaunching) {
                    RocketHaptics.cancel(appContext)
                }
            }
        }

        chargeJob = scope.launch {
            try {
                val remainingMs = ((1f - chargeAnim.value) * CHARGE_DURATION_MS)
                    .toInt()
                    .coerceAtLeast(180)
                val result = chargeAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing)
                )
                if (result.endReason == AnimationEndReason.Finished && isCharging) {
                    triggerLiftoff(scope, appContext, onLiftoff)
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun cancelCharge(scope: CoroutineScope, appContext: Context) {
        if (!isCharging) return
        isCharging = false
        chargeJob?.cancel()
        chargeJob = null
        hapticJob?.cancel()
        hapticJob = null
        RocketHaptics.cancel(appContext)
        chargeJob = scope.launch {
            val rewindMs = (chargeAnim.value * 260f).toInt().coerceAtLeast(80)
            chargeAnim.animateTo(0f, animationSpec = tween(durationMillis = rewindMs, easing = LinearEasing))
            if (!isCharging && !isLaunching) {
                stopFrameLoopAndResetShake()
            }
        }
    }

    fun abortAll(scope: CoroutineScope, appContext: Context) {
        isCharging = false
        chargeJob?.cancel()
        chargeJob = null
        hapticJob?.cancel()
        hapticJob = null
        sparkleJob?.cancel()
        sparkleJob = null
        RocketHaptics.cancel(appContext)
        if (!isLaunching) {
            stopFrameLoopAndResetShake()
            scope.launch { chargeAnim.snapTo(0f) }
        }
    }

    fun cancelEverythingImmediate(appContext: Context) {
        isCharging = false
        isLaunching = false
        chargeJob?.cancel()
        hapticJob?.cancel()
        launchJob?.cancel()
        sparkleJob?.cancel()
        chargeJob = null
        hapticJob = null
        launchJob = null
        sparkleJob = null
        RocketHaptics.cancel(appContext)
        stopFrameLoopAndResetShake()
    }

    private fun triggerLiftoff(
        scope: CoroutineScope,
        appContext: Context,
        onLiftoff: () -> Unit
    ) {
        isCharging = false
        hapticJob?.cancel()
        hapticJob = null
        isLaunching = true
        launchSeq += 1
        RocketHaptics.playLiftoffRumble(appContext)
        onLiftoff()

        sparkleJob?.cancel()
        sparkleJob = scope.launch {
            delay(1_440L)
            if (isLaunching) {
                RocketHaptics.playOrbitSparkle(appContext)
            }
        }

        launchJob?.cancel()
        launchJob = scope.launch {
            try {
                chargeAnim.snapTo(0f)
                launchProgress.snapTo(0f)
                ensureFrameLoop(scope)
                launchProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = LAUNCH_DURATION_MS, easing = LinearEasing)
                )
            } finally {
                isLaunching = false
                launchProgress.snapTo(0f)
                sparkleJob?.cancel()
                sparkleJob = null
                stopFrameLoopAndResetShake()
            }
        }
    }

    private fun ensureFrameLoop(scope: CoroutineScope) {
        if (frameJob?.isActive == true) return
        frameJob = scope.launch {
            var lastNanos = 0L
            while (isCharging || isLaunching || chargeAnim.value > 0.002f) {
                withFrameNanos { nanos ->
                    if (lastNanos == 0L) {
                        lastNanos = nanos
                    }
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    lastNanos = nanos
                    phaseSeconds += dt
                    updateShake(phaseSeconds)
                }
            }
            resetShake()
        }
    }

    private fun updateShake(tSec: Float) {
        val amp = when {
            isLaunching -> {
                val lt = launchProgress.value
                val boostRecoil = if (lt < 0.38f) {
                    1.45f * (1f - lt / 0.38f).pow(1.55f)
                } else 0f
                val burstPulse = if (lt in 0.41f..0.49f) {
                    0.18f * sin(((lt - 0.41f) / 0.08f) * PI).toFloat()
                } else 0f
                boostRecoil + burstPulse
            }
            chargeAnim.value > 0.002f -> chargeAnim.value.pow(1.85f)
            else -> 0f
        }
        if (amp <= 0.001f) {
            resetShake()
            return
        }
        val waveX = sin(tSec * 57f) + 0.52f * sin(tSec * 97f + 1.4f)
        val waveY = cos(tSec * 63f + 0.7f) + 0.48f * sin(tSec * 109f + 2.3f)
        val waveR = sin(tSec * 49f + 0.9f)
        shakeXDp = waveX * 6.8f * amp
        shakeYDp = waveY * 5.8f * amp
        shakeRot = waveR * 1.15f * amp
        shakeScale = 1f + 0.026f * amp.coerceAtMost(1.35f)
    }

    private fun stopFrameLoopAndResetShake() {
        frameJob?.cancel()
        frameJob = null
        resetShake()
    }

    private fun resetShake() {
        shakeXDp = 0f
        shakeYDp = 0f
        shakeRot = 0f
        shakeScale = 1f
    }
}

@Composable
fun rememberRocketEasterEggState(): RocketEasterEggState = remember { RocketEasterEggState() }

@Composable
fun RocketLaunchOverlay(
    state: RocketEasterEggState,
    modifier: Modifier = Modifier
) {
    val isDark = LocalFlightLogColors.current.isDark
    val launchCd = stringResource(R.string.rocket_launch_cd)
    val paths = remember { RocketScratchPaths() }

    val blockInputModifier = if (state.isLaunching) {
        Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (state.launchProgress.value < 0.84f) {
                        event.changes.forEach { it.consume() }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(blockInputModifier)
            .semantics {
                if (state.isLaunching) {
                    contentDescription = launchCd
                }
            }
            .testTag("rocket_launch_overlay")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val unitR = 100f
                    val cosmosBrush = Brush.verticalGradient(
                        0.00f to RocketCosmosZenith,
                        0.46f to RocketCosmosMid,
                        0.80f to RocketCosmosHorizon,
                        1.00f to RocketCosmosEmber
                    )
                    val vignetteBrush = Brush.radialGradient(
                        0.00f to Color.Transparent,
                        0.30f to Color.Transparent,
                        0.72f to RocketCosmosMid.copy(alpha = 0.52f),
                        1.00f to RocketCosmosZenith.copy(alpha = 0.86f),
                        center = Offset(size.width * 0.5f, size.height * 0.46f),
                        radius = maxOf(size.width, size.height) * 0.76f
                    )
                    val brushes = RocketCachedBrushes(
                        unitRadius = unitR,
                        cosmosBrush = cosmosBrush,
                        vignetteBrush = vignetteBrush,
                        unitGoldGlow = Brush.radialGradient(
                            colors = listOf(RocketFlameGold, RocketAccentGold.copy(alpha = 0.42f), Color.Transparent),
                            center = Offset.Zero,
                            radius = unitR
                        ),
                        unitFlameGlow = Brush.radialGradient(
                            colors = listOf(RocketFlameGold, RocketFlameAmber.copy(alpha = 0.62f), RocketFlameCrimson.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset.Zero,
                            radius = unitR
                        ),
                        unitWhiteGlow = Brush.radialGradient(
                            colors = listOf(RocketFlameCore, RocketFlameGold.copy(alpha = 0.55f), Color.Transparent),
                            center = Offset.Zero,
                            radius = unitR
                        ),
                        unitCyanGlow = Brush.radialGradient(
                            colors = listOf(RocketAuroraCyan, RocketAuroraCyan.copy(alpha = 0.35f), Color.Transparent),
                            center = Offset.Zero,
                            radius = unitR
                        ),
                        unitRoseGlow = Brush.radialGradient(
                            colors = listOf(RocketAuroraRose, RocketAuroraRose.copy(alpha = 0.35f), Color.Transparent),
                            center = Offset.Zero,
                            radius = unitR
                        ),
                        unitVioletGlow = Brush.radialGradient(
                            colors = listOf(RocketAuroraViolet, RocketAuroraViolet.copy(alpha = 0.35f), Color.Transparent),
                            center = Offset.Zero,
                            radius = unitR
                        ),
                        unitSmokeWarm = Brush.radialGradient(
                            colors = listOf(RocketSmokeWarm.copy(alpha = 0.85f), RocketFlameAmber.copy(alpha = 0.30f), Color.Transparent),
                            center = Offset.Zero,
                            radius = unitR
                        ),
                        unitSmokeCool = Brush.radialGradient(
                            colors = listOf(RocketSmokeCool.copy(alpha = 0.55f), RocketCosmosMid.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset.Zero,
                            radius = unitR
                        )
                    )
                    onDrawBehind {
                        val origin = if (state.dialCenterInRoot != Offset.Unspecified) {
                            state.dialCenterInRoot - state.overlayTopLeftInRoot
                        } else {
                            Offset(size.width * 0.5f, size.height * 0.44f)
                        }
                        if (state.isLaunching) {
                            drawRocketLaunchScene(
                                t = state.launchProgress.value,
                                phase = state.phaseSeconds,
                                origin = origin,
                                brushes = brushes,
                                paths = paths
                            )
                        } else {
                            drawChargeAtmosphere(
                                charge = state.chargeAnim.value,
                                phase = state.phaseSeconds,
                                origin = origin,
                                isDark = isDark,
                                brushes = brushes,
                                paths = paths
                            )
                        }
                    }
                }
        )

        if (state.isLaunching) {
            RocketCelebrationBanner(
                state = state,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            )
        }
    }
}

@Composable
private fun RocketCelebrationBanner(
    state: RocketEasterEggState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.graphicsLayer {
            val t = state.launchProgress.value
            val bannerT = ((t - 0.38f) / 0.48f).coerceIn(0f, 1f)
            val a = when {
                bannerT <= 0f || bannerT >= 1f -> 0f
                bannerT < 0.18f -> (bannerT / 0.18f).pow(0.85f)
                bannerT > 0.72f -> (1f - (bannerT - 0.72f) / 0.28f).pow(1.45f)
                else -> 1f
            }
            val s = when {
                bannerT < 0.22f -> {
                    val u = bannerT / 0.22f
                    0.62f + 0.48f * (1f - (1f - u).pow(3))
                }
                bannerT < 0.38f -> {
                    val u = (bannerT - 0.22f) / 0.16f
                    1.10f - 0.10f * (1f - (1f - u).pow(2))
                }
                else -> 1f
            }
            alpha = a
            scaleX = s
            scaleY = s
            translationY = (18f * (1f - (bannerT / 0.24f).coerceIn(0f, 1f)) - 26f).dp.toPx()
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.rocket_launch_title),
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.sp,
                shadow = Shadow(
                    color = RocketAccentGold.copy(alpha = 0.78f),
                    offset = Offset.Zero,
                    blurRadius = 26f
                )
            ),
            color = RocketFlameCore,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (index in 0 until 5) {
                Icon(
                    imageVector = AppIcons.Star,
                    contentDescription = null,
                    tint = RocketFlameGold,
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer {
                            val t = state.launchProgress.value
                            val start = 0.43f + index * 0.036f
                            val st = ((t - start) / 0.14f).coerceIn(0f, 1f)
                            val pop = if (st < 0.6f) {
                                val u = st / 0.6f
                                1.36f * (1f - (1f - u).pow(3))
                            } else {
                                val u = (st - 0.6f) / 0.4f
                                1.36f - 0.36f * u
                            }
                            alpha = (st * 1.4f).coerceIn(0f, 1f)
                            scaleX = pop
                            scaleY = pop
                            rotationZ = (1f - st) * -28f
                        }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = RocketCosmosMid.copy(alpha = 0.78f),
            border = BorderStroke(1.dp, RocketAccentGold.copy(alpha = 0.68f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = AppIcons.Star,
                    contentDescription = null,
                    tint = RocketAccentGold,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = stringResource(R.string.rocket_launch_badge),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    ),
                    color = RocketFlameCore
                )
            }
        }
    }
}
