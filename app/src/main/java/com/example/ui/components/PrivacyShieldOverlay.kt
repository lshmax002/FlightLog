package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalFlightLogColors
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val HOLD_DURATION_MS = 980
private const val UNLOCK_REVEAL_MS = 860
private const val BACK_UNLOCK_REVEAL_MS = 580
private val HoldChargeEasing = CubicBezierEasing(0.34f, 0.04f, 0.22f, 1.0f)

/**
 * Full-bleed privacy shield featuring a twinkling celestial astrolabe, fingertip energy ripples,
 * converging starfield charge, and an automatic feathered iris-aperture reveal the instant the
 * long-press reaches 100% (no finger release required).
 */
@Composable
fun PrivacyShieldOverlay(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(300, easing = FlightMotion.EmphasizedDecelerate)) +
            scaleIn(tween(320, easing = FlightMotion.EmphasizedDecelerate), initialScale = 0.96f),
        // Short fade-out covers external dismissal (e.g. PIN re-lock); normal unlock already fades to 0.
        exit = fadeOut(tween(140, easing = FlightMotion.EmphasizedAccelerate))
    ) {
        PrivacyShieldContent(
            visible = visible,
            onDismiss = onDismiss
        )
    }
}

@Composable
private fun PrivacyShieldContent(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val currentVisible by rememberUpdatedState(visible)
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    val isDark = LocalFlightLogColors.current.isDark
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val bgTop = MaterialTheme.colorScheme.background
    val bgBottom = MaterialTheme.colorScheme.surface

    val palette = remember(isDark, primary, secondary, tertiary) {
        createShieldPalette(isDark, primary, secondary, tertiary)
    }
    val bgBrush = remember(bgTop, bgBottom) {
        Brush.verticalGradient(listOf(bgTop, bgBottom))
    }
    val scrimBrush = remember(bgTop, bgBottom, isDark) {
        Brush.verticalGradient(
            listOf(
                bgTop.copy(alpha = if (isDark) 0.68f else 0.78f),
                bgBottom.copy(alpha = if (isDark) 0.86f else 0.90f)
            )
        )
    }
    val apertureHoleBrush = remember {
        Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color.Black,
                0.76f to Color.Black,
                0.93f to Color.Black.copy(alpha = 0.46f),
                1.0f to Color.Transparent
            ),
            center = Offset.Zero,
            radius = SHIELD_UNIT_GLOW_RADIUS
        )
    }

    val holdProgress = remember { Animatable(0f) }
    val unlockProgress = remember { Animatable(0f) }
    val eyePopScale = remember { Animatable(1f) }
    var isHolding by remember { mutableStateOf(false) }
    var isUnlocking by remember { mutableStateOf(false) }
    val touchOriginState = remember { mutableStateOf(Offset.Unspecified) }
    val rootOriginState = remember { mutableStateOf(Offset.Zero) }
    val emblemRootCenterState = remember { mutableStateOf(Offset.Unspecified) }
    var unlockJob by remember { mutableStateOf<Job?>(null) }

    // If visibility flips true again while a previous exit is still finishing, reset cleanly.
    LaunchedEffect(visible) {
        if (visible && unlockProgress.value >= 0.99f) {
            unlockJob?.cancel()
            unlockJob = null
            isUnlocking = false
            isHolding = false
            holdProgress.snapTo(0f)
            unlockProgress.snapTo(0f)
            eyePopScale.snapTo(1f)
        }
    }

    fun triggerUnlock(fromBack: Boolean) {
        if (isUnlocking) return
        isUnlocking = true
        isHolding = false
        view.performConfirmHaptic()
        unlockJob?.cancel()
        unlockJob = scope.launch {
            try {
                if (fromBack) {
                    holdProgress.snapTo(1f)
                }
                launch {
                    eyePopScale.snapTo(0.68f)
                    eyePopScale.animateTo(
                        targetValue = 1.18f,
                        animationSpec = spring(
                            dampingRatio = 0.46f,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
                unlockProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = if (fromBack) BACK_UNLOCK_REVEAL_MS else UNLOCK_REVEAL_MS,
                        easing = LinearEasing
                    )
                )
                if (currentVisible && isActive) {
                    currentOnDismiss()
                }
            } catch (e: CancellationException) {
                if (!isActive) throw e
            }
        }
    }

    // Intercept Back both while standing by (plays graceful reveal) and during reveal (prevents double-back exit).
    BackHandler(enabled = visible) {
        if (!isUnlocking) {
            triggerUnlock(fromBack = true)
        }
    }

    val touchGlowAlphaState = animateFloatAsState(
        targetValue = if (isHolding && !isUnlocking) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isHolding) 160 else 280,
            easing = FastOutSlowInEasing
        ),
        label = "shield_touch_glow"
    )

    val infinite = rememberInfiniteTransition(label = "shield_ambient")
    val sweepAngleState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(16_000, easing = LinearEasing), RepeatMode.Restart),
        label = "shield_sweep"
    )
    val counterAngleState = infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
        label = "shield_counter_sweep"
    )
    val breatheState = infinite.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(3_200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "shield_breathe"
    )
    val twinklePhaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(tween(7_200, easing = LinearEasing), RepeatMode.Restart),
        label = "shield_twinkle"
    )
    val shimmerState = infinite.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(tween(2_800, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "shield_pill_shimmer"
    )

    val starPath = remember { Path() }
    val ringStarPath = remember { Path() }
    val fxStarPath = remember { Path() }
    val tetherPath = remember { Path() }
    val shieldStars = remember { generateShieldStars(seed = System.nanoTime()) }

    val progressPercent by remember {
        derivedStateOf { (holdProgress.value * 100f).roundToInt().coerceIn(0, 100) }
    }
    val isHighCharge by remember {
        derivedStateOf { holdProgress.value >= 0.72f || isUnlocking }
    }

    fun resolveEmblemCenter(canvasSize: Size): Offset {
        val raw = emblemRootCenterState.value
        return if (raw != Offset.Unspecified) {
            raw - rootOriginState.value
        } else {
            Offset(canvasSize.width * 0.5f, canvasSize.height * 0.44f)
        }
    }

    fun computeAperture(canvasSize: Size, origin: Offset, unlockT: Float): Pair<Float, Float> {
        val maxR = maxOf(
            hypot(origin.x, origin.y),
            hypot(canvasSize.width - origin.x, origin.y),
            hypot(origin.x, canvasSize.height - origin.y),
            hypot(canvasSize.width - origin.x, canvasSize.height - origin.y)
        ) * 1.12f
        val openT = ((unlockT - 0.05f) / 0.80f).coerceIn(0f, 1f)
        val eased = if (openT < 0.35f) {
            val k = openT / 0.35f
            0.16f * k * k
        } else {
            val k = (openT - 0.35f) / 0.65f
            0.16f + 0.84f * (1f - (1f - k).pow(2.4f))
        }
        return (maxR * eased) to maxR
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootOriginState.value = coords.positionInRoot()
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    if (isUnlocking) {
                        awaitPointerUp(down.id)
                        return@awaitEachGesture
                    }
                    touchOriginState.value = down.position
                    isHolding = true
                    view.performTickHaptic()

                    var triggeredByHold = false
                    val holdJob = scope.launch {
                        val remainingMs = ((1f - holdProgress.value) * HOLD_DURATION_MS)
                            .roundToInt()
                            .coerceAtLeast(16)
                        var lastQuartile = (holdProgress.value * 4f).toInt().coerceAtMost(3)
                        val result = holdProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = remainingMs, easing = HoldChargeEasing)
                        ) {
                            val q = (value * 4f).toInt().coerceAtMost(3)
                            if (q > lastQuartile) {
                                lastQuartile = q
                                view.performTickHaptic()
                            }
                        }
                        if (result.endReason == AnimationEndReason.Finished && isActive) {
                            // Auto-dismiss immediately when reaching 100% without waiting for release.
                            triggeredByHold = true
                            triggerUnlock(fromBack = false)
                        }
                    }

                    awaitPointerUp(down.id) { pos ->
                        if (!isUnlocking) {
                            touchOriginState.value = pos
                        }
                    }

                    holdJob.cancel()
                    if (!triggeredByHold && !isUnlocking) {
                        isHolding = false
                        scope.launch {
                            if (!isHolding && !isUnlocking) {
                                holdProgress.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                                )
                            }
                        }
                    }
                }
            }
            .testTag("privacy_shield_overlay"),
        contentAlignment = Alignment.Center
    ) {
        // Layer 1: Full-bleed atmospheric veil punched open by a feathered circular iris during unlock.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val t = unlockProgress.value
                    compositingStrategy = if (isUnlocking || t > 0.001f) {
                        CompositingStrategy.Offscreen
                    } else {
                        CompositingStrategy.Auto
                    }
                    alpha = (1f - ((t - 0.72f) / 0.22f).coerceIn(0f, 1f))
                }
                .drawWithContent {
                    drawContent()
                    val t = unlockProgress.value
                    if (t > 0.05f) {
                        val origin = resolveEmblemCenter(size)
                        val (apertureR, _) = computeAperture(size, origin, t)
                        if (apertureR > 0.5f) {
                            val factor = apertureR / SHIELD_UNIT_GLOW_RADIUS
                            translate(origin.x, origin.y) {
                                scale(factor, factor, pivot = Offset.Zero) {
                                    drawCircle(
                                        brush = apertureHoleBrush,
                                        radius = SHIELD_UNIT_GLOW_RADIUS,
                                        center = Offset.Zero,
                                        blendMode = BlendMode.DstOut
                                    )
                                }
                            }
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgBrush)
            )
            Image(
                painter = painterResource(
                    id = if (isDark) {
                        R.drawable.img_auth_horizon_1797411347955
                    } else {
                        R.drawable.img_auth_horizon_light
                    }
                ),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1.02f + holdProgress.value * 0.06f
                        scaleX = s
                        scaleY = s
                    },
                contentScale = ContentScale.Crop,
                alpha = if (isDark) 0.28f else 0.42f
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimBrush)
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawShieldVeilAtmosphere(
                    palette = palette,
                    stars = shieldStars,
                    emblemCenter = resolveEmblemCenter(size),
                    hold = holdProgress.value,
                    sweepDeg = sweepAngleState.value,
                    counterDeg = counterAngleState.value,
                    breathe = breatheState.value,
                    twinklePhase = twinklePhaseState.value,
                    touchOrigin = touchOriginState.value,
                    touchAlpha = touchGlowAlphaState.value,
                    starPath = starPath,
                    tetherPath = tetherPath
                )
            }
        }

        // Layer 2: Centered emblem, typography & luminous progress pill (inset-safe).
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(128.dp)
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        emblemRootCenterState.value = Offset(
                            pos.x + coords.size.width * 0.5f,
                            pos.y + coords.size.height * 0.5f
                        )
                    }
                    .graphicsLayer {
                        val t = unlockProgress.value
                        val h = holdProgress.value
                        val idleFloat = sin(twinklePhaseState.value) * 2.5.dp.toPx() * (1f - h) * (1f - t)
                        val exitRise = -18.dp.toPx() * (t / 0.42f).coerceIn(0f, 1f)
                        translationY = idleFloat + exitRise
                        val exitScale = 1f + 0.34f * (t / 0.42f).coerceIn(0f, 1f)
                        scaleX = exitScale
                        scaleY = exitScale
                        alpha = (1f - ((t - 0.08f) / 0.34f).coerceIn(0f, 1f)).pow(1.4f)
                    }
                    .drawWithCache {
                        onDrawBehind {
                            drawShieldProgressRing(
                                palette = palette,
                                progress = holdProgress.value,
                                unlockT = unlockProgress.value,
                                starPath = ringStarPath
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .graphicsLayer {
                            val chargeScale = 1f + 0.13f * holdProgress.value
                            val s = chargeScale * eyePopScale.value
                            scaleX = s
                            scaleY = s
                        }
                        .liquidGlass(
                            shape = CircleShape,
                            tier = LiquidGlassTier.KEY,
                            tint = primaryContainer.copy(alpha = if (isHighCharge) 0.74f else 0.46f),
                            borderColor = (if (isHighCharge) tertiary else primary).copy(
                                alpha = if (isHighCharge) 0.86f else 0.52f
                            )
                        )
                        .clip(CircleShape)
                        .drawWithCache {
                            val radius = size.minDimension * 0.5f
                            val innerBloom = Brush.radialGradient(
                                0.0f to palette.starlight.copy(alpha = 0.88f),
                                0.45f to palette.tertiary.copy(alpha = 0.42f),
                                1.0f to Color.Transparent,
                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                radius = radius
                            )
                            onDrawBehind {
                                val light = (holdProgress.value.pow(1.45f) * 0.85f +
                                    if (isUnlocking) 0.35f else 0f).coerceIn(0f, 1f)
                                if (light > 0.01f) {
                                    drawCircle(brush = innerBloom, radius = radius, alpha = light)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isUnlocking) AppIcons.Visibility else AppIcons.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(34.dp),
                        tint = if (isUnlocking) {
                            lerp(tertiary, palette.starlight, 0.48f)
                        } else if (isHighCharge) {
                            lerp(tertiary, palette.starlight, 0.24f)
                        } else {
                            primary
                        }
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    val t = unlockProgress.value
                    val h = holdProgress.value
                    val depart = (t / 0.32f).coerceIn(0f, 1f)
                    alpha = (1f - depart).pow(1.5f) * (1f - h * 0.08f)
                    translationY = depart * 18.dp.toPx() + h * 4.dp.toPx()
                    val s = 1f + depart * 0.05f
                    scaleX = s
                    scaleY = s
                }
            ) {
                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = stringResource(R.string.shield_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.shield_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(30.dp))
                ShieldUnlockPill(
                    progressProvider = { holdProgress.value },
                    shimmerProvider = { shimmerState.value },
                    percent = progressPercent,
                    isHolding = isHolding,
                    isUnlocking = isUnlocking,
                    palette = palette
                )
            }
        }

        // Layer 3: Foreground celestial unlock FX (rim glow, shutter petals, shockwaves, starbursts).
        if (isUnlocking || unlockProgress.value > 0.001f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val t = unlockProgress.value
                val origin = resolveEmblemCenter(size)
                val (apertureR, maxR) = computeAperture(size, origin, t)
                drawShieldUnlockForegroundFx(
                    palette = palette,
                    origin = origin,
                    apertureRadius = apertureR,
                    maxRadius = maxR,
                    t = t,
                    starPath = fxStarPath
                )
            }
        }
    }
}

@Composable
private fun ShieldUnlockPill(
    progressProvider: () -> Float,
    shimmerProvider: () -> Float,
    percent: Int,
    isHolding: Boolean,
    isUnlocking: Boolean,
    palette: ShieldPalette
) {
    val active = isHolding || percent > 0 || isUnlocking
    val pillShape = remember { RoundedCornerShape(999.dp) }
    val fillBrush = remember(palette.primary, palette.secondary, palette.tertiary) {
        Brush.horizontalGradient(
            listOf(
                palette.primary.copy(alpha = 0.28f),
                palette.secondary.copy(alpha = 0.34f),
                palette.tertiary.copy(alpha = 0.38f)
            )
        )
    }
    val edgeBrush = remember(palette.primary, palette.secondary, palette.tertiary) {
        Brush.horizontalGradient(listOf(palette.primary, palette.secondary, palette.tertiary))
    }

    Box(
        modifier = Modifier
            .graphicsLayer {
                val p = progressProvider()
                val s = if (isUnlocking) 1.05f else 1f - 0.02f * p
                scaleX = s
                scaleY = s
            }
            .clip(pillShape)
            .liquidGlass(
                shape = pillShape,
                tier = LiquidGlassTier.BUTTON,
                tint = if (active) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
                } else {
                    Color.Unspecified
                },
                borderColor = when {
                    isUnlocking -> palette.tertiary.copy(alpha = 0.88f)
                    active -> palette.primary.copy(alpha = 0.72f)
                    else -> Color.Unspecified
                }
            )
            .drawWithCache {
                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                val barH = 2.6.dp.toPx()
                val barCorner = CornerRadius(barH / 2f, barH / 2f)
                val bandW = (size.width * 0.34f).coerceAtLeast(1f)
                val shimmerBrush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        palette.starlight.copy(alpha = if (palette.isDark) 0.14f else 0.28f),
                        Color.Transparent
                    ),
                    startX = -bandW,
                    endX = bandW
                )
                onDrawBehind {
                    val p = if (isUnlocking) 1f else progressProvider().coerceIn(0f, 1f)
                    if (p > 0.008f) {
                        val fillW = (size.width * p).coerceAtLeast(size.height * 0.45f)
                        drawRoundRect(
                            brush = fillBrush,
                            size = Size(fillW, size.height),
                            cornerRadius = corner
                        )
                        // Luminous bottom hairline progress edge + glowing bead
                        val inset = 12.dp.toPx()
                        val trackW = (size.width - inset * 2f).coerceAtLeast(1f)
                        val lineW = trackW * p
                        val lineY = size.height - barH - 2.dp.toPx()
                        drawRoundRect(
                            brush = edgeBrush,
                            topLeft = Offset(inset, lineY),
                            size = Size(lineW, barH),
                            cornerRadius = barCorner
                        )
                        drawCircle(
                            color = palette.starlight.copy(alpha = 0.92f),
                            radius = barH * 1.05f,
                            center = Offset(inset + lineW, lineY + barH * 0.5f)
                        )
                    } else {
                        // Gentle idle starlight glint sweeping across the pill
                        val sx = size.width * shimmerProvider()
                        translate(sx, 0f) {
                            drawRect(
                                brush = shimmerBrush,
                                topLeft = Offset(-bandW, 0f),
                                size = Size(bandW * 2f, size.height)
                            )
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val label = when {
            isUnlocking || percent >= 100 -> stringResource(R.string.shield_unlocked_label)
            active -> stringResource(R.string.shield_unlocking_fmt, percent)
            else -> stringResource(R.string.shield_tap_unlock)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (isUnlocking || percent >= 72) palette.tertiary else palette.primary,
            modifier = Modifier.padding(horizontal = 26.dp, vertical = 13.dp)
        )
    }
}

private suspend fun AwaitPointerEventScope.awaitPointerUp(
    pointerId: PointerId,
    onMove: (Offset) -> Unit = {}
) {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Main)
        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
        if (!change.pressed || change.isConsumed) {
            break
        }
        onMove(change.position)
        change.consume()
    }
}
