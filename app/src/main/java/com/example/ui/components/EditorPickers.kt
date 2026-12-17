package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.EntryConstraints
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoReadoutStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DIAL_TRIG_60 = FloatArray(120).also { arr ->
    for (i in 0 until 60) {
        val rad = (i * 6.0 - 90.0) * (PI / 180.0)
        arr[i * 2] = cos(rad).toFloat()
        arr[i * 2 + 1] = sin(rad).toFloat()
    }
}

private val INTENSITY_LABEL_RES = intArrayOf(
    R.string.editor_intensity_1,
    R.string.editor_intensity_2,
    R.string.editor_intensity_3,
    R.string.editor_intensity_4,
    R.string.editor_intensity_5
)

@Composable
fun intensityLabelText(intensity: Int?): String {
    if (intensity == null || intensity !in 1..5) {
        return stringResource(R.string.editor_intensity_unset)
    }
    return stringResource(INTENSITY_LABEL_RES[intensity - 1])
}

private val STAR_TIER_COLORS = arrayOf(
    Color(0xFFFCD34D), // 1★ soft gold
    Color(0xFFFBBF24), // 2★ warm amber-gold
    Color(0xFFF59E0B), // 3★ vivid solar gold
    Color(0xFFFB923C), // 4★ blazing sunset orange-gold
    Color(0xFFFF6B35)  // 5★ supernova coral-gold peak
)

private val STAR_TIER_CORES = arrayOf(
    Color(0xFFFEF3C7),
    Color(0xFFFDE68A),
    Color(0xFFFEF08A),
    Color(0xFFFFEDD5),
    Color(0xFFFFFFFF)
)

private val STAR_CASCADE_DELAYS_MS = longArrayOf(0L, 75L, 68L, 60L, 52L)
private val STAR_BURST_COUNTS = intArrayOf(4, 6, 9, 13, 20)

private data class StarBurstParticle(
    val cosA: Float,
    val sinA: Float,
    val distMul: Float,
    val sizeDp: Float,
    val isDiamond: Boolean,
    val isStreak: Boolean,
    val delayFrac: Float
)

private val STAR_BURST_POOL: Array<Array<StarBurstParticle>> = Array(5) { tier ->
    val count = STAR_BURST_COUNTS[tier]
    Array(count) { i ->
        val angle = (i * (360f / count) + tier * 19f + ((i * 29) % 13) - 6f) * (PI / 180.0)
        StarBurstParticle(
            cosA = cos(angle).toFloat(),
            sinA = sin(angle).toFloat(),
            distMul = 0.62f + ((i * 7 + tier * 3) % 5) * 0.14f,
            sizeDp = 1.7f + tier * 0.34f + (i % 3) * 0.65f,
            isDiamond = (i % 3 == 0) || (tier == 4 && i % 2 == 0),
            isStreak = tier >= 1 && i % 2 == 1,
            delayFrac = (i % 3) * 0.035f
        )
    }
}

private fun starTierColor(level: Int): Color =
    STAR_TIER_COLORS[(level - 1).coerceIn(0, 4)]

private fun starTierCore(level: Int): Color =
    STAR_TIER_CORES[(level - 1).coerceIn(0, 4)]

/**
 * Interactive 5-star intensity selector supporting:
 * - Direct tap: triggers an accelerating cascade from 0 up to the tapped star (saving immediately).
 * - Horizontal drag scrubbing: cancels any cascade, lights crossed stars live, and draws a glowing
 *   comet cursor aura plus expanding gradient energy fill.
 * - Escalating 1★ -> 5★ impact: richer color ramp, bigger spring overshoot/spin/lift, increasing
 *   particle bursts (4 -> 20 sparks) & shockwave rings in an unclipped overlay, micro-shake on
 *   4★/5★, sweeping sheen flash & rotating rays & gentle shimmer on 5★, and escalating haptics.
 */
@Composable
fun IntensityStarBar(
    selectedIntensity: Int?,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    allowToggleOff: Boolean = true,
    showCaption: Boolean = true,
    testTagPrefix: String = "editor_intensity_"
) {
    val view = LocalView.current
    val extended = LocalFlightLogColors.current
    val scope = rememberCoroutineScope()
    val currentIntensity by rememberUpdatedState(selectedIntensity)
    val currentOnSelect by rememberUpdatedState(onSelect)

    var rowWidthPx by remember { mutableIntStateOf(0) }
    var lastDraggedStar by remember { mutableIntStateOf(0) }
    var isDragging by remember { mutableStateOf(false) }
    var dragPointerX by remember { mutableFloatStateOf(0f) }

    // Visual fill level is decoupled so direct taps can cascade 0 -> N smoothly while onSelect fires immediately
    var visualLevel by remember { mutableIntStateOf((selectedIntensity ?: 0).coerceIn(0, 5)) }
    var cascadeJob by remember { mutableStateOf<Job?>(null) }
    var internalSelection by remember { mutableStateOf(selectedIntensity) }
    var hasMounted by remember { mutableStateOf(false) }

    // Per-star GPU-only animatables (scale, rotation, vertical lift, burst progress [0..1])
    val starScales = remember { Array(5) { Animatable(1f) } }
    val starRots = remember { Array(5) { Animatable(0f) } }
    val starLifts = remember { Array(5) { Animatable(0f) } }
    val starBursts = remember { Array(5) { Animatable(1f) } }
    val barShakeX = remember { Animatable(0f) }
    val sheenProgress = remember { Animatable(1f) }
    val energyFillState = animateFloatAsState(
        targetValue = visualLevel / 5f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "star_energy_fill"
    )
    val dragAuraAlphaState = animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = tween(160),
        label = "star_drag_aura"
    )

    // Keep subtle idle shimmer running only when 5★ is reached
    val isFiveStar = visualLevel == 5
    val (fiveStarAngleState, fiveStarPulseState) = if (isFiveStar) {
        val ambientTransition = rememberInfiniteTransition(label = "star_five_ambient")
        val angle = ambientTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(9_000, easing = LinearEasing), RepeatMode.Restart),
            label = "five_star_rot"
        )
        val pulse = ambientTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1_800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "five_star_pulse"
        )
        angle to pulse
    } else {
        remember {
            val zero = mutableStateOf(0f)
            zero to zero
        }
    }

    fun fireHapticForTier(level: Int, isFinal: Boolean) {
        when {
            level >= 5 -> view.performConfirmHaptic()
            level == 4 && isFinal -> view.performConfirmHaptic()
            level >= 3 -> view.performTapHaptic()
            else -> view.performTickHaptic()
        }
    }

    fun triggerStarImpact(level: Int, isTip: Boolean) {
        val idx = (level - 1).coerceIn(0, 4)
        val tier = level.toFloat()
        val startScale = (0.64f - idx * 0.04f).coerceAtLeast(0.46f)
        val targetScale = if (isTip) 1.08f + idx * 0.045f else 1.02f + idx * 0.015f
        val damping = (0.48f - idx * 0.055f).coerceAtLeast(0.24f)
        val stiffness = Spring.StiffnessMedium + idx * 70f
        val spinKick = if (idx % 2 == 0) -(14f + idx * 9f) else (14f + idx * 9f)
        val liftPeak = -(3f + idx * 2.4f)

        scope.launch {
            starScales[idx].snapTo(startScale)
            starScales[idx].animateTo(targetScale, spring(dampingRatio = damping, stiffness = stiffness))
        }
        scope.launch {
            starRots[idx].snapTo(spinKick)
            starRots[idx].animateTo(0f, spring(dampingRatio = (damping + 0.08f).coerceAtMost(0.55f), stiffness = Spring.StiffnessMedium))
        }
        scope.launch {
            starLifts[idx].snapTo(0f)
            starLifts[idx].animateTo(liftPeak, tween(durationMillis = (90 + idx * 14), easing = FastOutSlowInEasing))
            starLifts[idx].animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
        }
        scope.launch {
            starBursts[idx].snapTo(0f)
            starBursts[idx].animateTo(1f, tween(durationMillis = 360 + idx * 75, easing = LinearEasing))
        }

        // Whole-bar micro-shake on 4★ and 5★
        if (tier >= 4f && isTip) {
            val amp = if (level == 5) 5.5f else 2.8f
            scope.launch {
                val offsets = if (level == 5) {
                    floatArrayOf(amp, -amp * 0.9f, amp * 0.65f, -amp * 0.42f, amp * 0.2f, 0f)
                } else {
                    floatArrayOf(amp, -amp * 0.65f, amp * 0.3f, 0f)
                }
                for (dx in offsets) {
                    barShakeX.animateTo(dx, tween(durationMillis = 36, easing = LinearEasing))
                }
            }
        }

        // Sweeping supernova sheen flash on 5★
        if (level == 5 && isTip) {
            scope.launch {
                sheenProgress.snapTo(0f)
                sheenProgress.animateTo(1f, tween(durationMillis = 560, easing = FastOutSlowInEasing))
            }
        }
    }

    fun settleUnfilled(fromLevel: Int) {
        for (i in fromLevel until 5) {
            scope.launch { starScales[i].animateTo(1f, FlightMotion.snappySpring()) }
            scope.launch { starRots[i].animateTo(0f, FlightMotion.snappySpring()) }
            scope.launch { starLifts[i].animateTo(0f, FlightMotion.snappySpring()) }
        }
    }

    fun updateFilledRestingScales(upTo: Int) {
        for (i in 0 until upTo) {
            val isTip = (i + 1) == upTo
            val target = if (isTip) 1.08f + i * 0.045f else 1.02f + i * 0.015f
            scope.launch { starScales[i].animateTo(target, FlightMotion.snappySpring()) }
        }
    }

    // Sync initial/external changes without replaying a splash cascade on mount
    LaunchedEffect(selectedIntensity) {
        if (!hasMounted) {
            hasMounted = true
            val initial = (selectedIntensity ?: 0).coerceIn(0, 5)
            visualLevel = initial
            for (i in 0 until initial) {
                val isTip = (i + 1) == initial
                starScales[i].snapTo(if (isTip) 1.08f + i * 0.045f else 1.02f + i * 0.015f)
            }
            return@LaunchedEffect
        }
        if (selectedIntensity != internalSelection) {
            cascadeJob?.cancel()
            val target = (selectedIntensity ?: 0).coerceIn(0, 5)
            internalSelection = selectedIntensity
            visualLevel = target
            updateFilledRestingScales(target)
            settleUnfilled(target)
        }
    }

    fun handleDirectTap(tappedLevel: Int) {
        cascadeJob?.cancel()
        isDragging = false
        val next = if (allowToggleOff && currentIntensity == tappedLevel) null else tappedLevel
        internalSelection = next
        currentOnSelect(next)
        if (next == null) {
            view.performTickHaptic()
            val old = visualLevel
            visualLevel = 0
            for (i in 0 until old) {
                scope.launch {
                    starScales[i].animateTo(0.76f, tween(80))
                    starScales[i].animateTo(1f, FlightMotion.snappySpring())
                }
            }
            return
        }
        // Reset visual fill to 0 and cascade smoothly up to tapped star
        visualLevel = 0
        for (i in 0 until 5) {
            scope.launch { starScales[i].snapTo(0.92f) }
        }
        cascadeJob = scope.launch {
            for (step in 1..next) {
                if (step > 1) delay(STAR_CASCADE_DELAYS_MS[step - 1])
                visualLevel = step
                val isFinal = step == next
                fireHapticForTier(step, isFinal)
                triggerStarImpact(step, isTip = isFinal)
            }
            settleUnfilled(next)
        }
    }

    fun handleDragTo(star: Int) {
        cascadeJob?.cancel()
        if (star == visualLevel && currentIntensity == star) return
        val prev = visualLevel
        internalSelection = star
        visualLevel = star
        if (currentIntensity != star) {
            currentOnSelect(star)
        }
        if (star > prev) {
            for (step in (prev + 1)..star) {
                triggerStarImpact(step, isTip = step == star)
            }
            fireHapticForTier(star, isFinal = true)
        } else {
            view.performTickHaptic()
            updateFilledRestingScales(star)
            settleUnfilled(star)
        }
    }

    val active = visualLevel in 1..5
    val leadColor = if (active) starTierColor(visualLevel) else MaterialTheme.colorScheme.tertiary
    val containerBg by animateColorAsState(
        targetValue = if (active) {
            leadColor.copy(alpha = if (extended.isDark) 0.14f + visualLevel * 0.025f else 0.12f + visualLevel * 0.02f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        },
        animationSpec = tween(220, easing = FlightMotion.StandardEasing),
        label = "star_bar_bg"
    )
    val containerBorder by animateColorAsState(
        targetValue = if (active) leadColor.copy(alpha = 0.36f + visualLevel * 0.10f) else extended.hairlineBorder,
        animationSpec = tween(220, easing = FlightMotion.StandardEasing),
        label = "star_bar_border"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { clip = false },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    clip = false
                    translationX = barShakeX.value.dp.toPx()
                },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = containerBg,
                border = BorderStroke(if (isFiveStar) 1.5.dp else 1.dp, containerBorder)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawWithCache {
                            val cornerPx = 17.dp.toPx()
                            val fillBrush = Brush.horizontalGradient(
                                colors = listOf(
                                    STAR_TIER_COLORS[0].copy(alpha = if (extended.isDark) 0.22f else 0.18f),
                                    STAR_TIER_COLORS[2].copy(alpha = if (extended.isDark) 0.28f else 0.24f),
                                    STAR_TIER_COLORS[4].copy(alpha = if (extended.isDark) 0.38f else 0.30f)
                                )
                            )
                            onDrawBehind {
                                val fillFrac = energyFillState.value.coerceIn(0f, 1f)
                                if (fillFrac > 0.005f) {
                                    val pulse = if (isFiveStar) 0.88f + 0.22f * fiveStarPulseState.value else 1f
                                    drawRoundRect(
                                        brush = fillBrush,
                                        topLeft = Offset.Zero,
                                        size = Size(size.width * fillFrac, size.height),
                                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                                        alpha = pulse.coerceIn(0f, 1f)
                                    )
                                }
                                // Sweeping sheen flash when hitting 5★
                                val sp = sheenProgress.value
                                if (sp < 0.995f) {
                                    val bandW = size.width * 0.36f
                                    val x = -bandW + (size.width + bandW * 2f) * sp
                                    val a = sin(sp * PI.toFloat()).pow(0.7f) * 0.55f
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(Color.Transparent, Color.White.copy(alpha = a), Color.Transparent),
                                            startX = x,
                                            endX = x + bandW
                                        ),
                                        topLeft = Offset(x, 0f),
                                        size = Size(bandW, size.height)
                                    )
                                }
                                // Comet cursor aura while dragging horizontally
                                val dragA = dragAuraAlphaState.value
                                if (dragA > 0.01f && size.width > 0f) {
                                    val cx = dragPointerX.coerceIn(0f, size.width)
                                    val cy = size.height / 2f
                                    val auraR = 44.dp.toPx()
                                    val activeCol = starTierColor(visualLevel.coerceAtLeast(1))
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                Color.White.copy(alpha = 0.42f * dragA),
                                                activeCol.copy(alpha = 0.36f * dragA),
                                                Color.Transparent
                                            ),
                                            center = Offset(cx, cy),
                                            radius = auraR
                                        ),
                                        radius = auraR,
                                        center = Offset(cx, cy)
                                    )
                                }
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .onSizeChanged { rowWidthPx = it.width }
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        val w = rowWidthPx.coerceAtLeast(1)
                                        isDragging = true
                                        dragPointerX = offset.x + 8.dp.toPx()
                                        val star = ((offset.x / w.toFloat()) * 5f).toInt().coerceIn(0, 4) + 1
                                        lastDraggedStar = star
                                        handleDragTo(star)
                                    },
                                    onDragEnd = {
                                        lastDraggedStar = 0
                                        isDragging = false
                                    },
                                    onDragCancel = {
                                        lastDraggedStar = 0
                                        isDragging = false
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        val w = rowWidthPx.coerceAtLeast(1)
                                        dragPointerX = change.position.x + 8.dp.toPx()
                                        val star = ((change.position.x / w.toFloat()) * 5f).toInt().coerceIn(0, 4) + 1
                                        if (star != lastDraggedStar) {
                                            lastDraggedStar = star
                                            handleDragTo(star)
                                        }
                                    }
                                )
                            },
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val inactiveColor = extended.mutedText.copy(alpha = 0.52f)

                        for (level in 1..5) {
                            val idx = level - 1
                            val filled = visualLevel >= level
                            val isSelectedTip = visualLevel == level
                            val starCd = stringResource(R.string.editor_intensity_star_cd, level)
                            val interactionSource = remember { MutableInteractionSource() }
                            val tierColor = starTierColor(level)
                            val starTint by animateColorAsState(
                                targetValue = when {
                                    filled && isFiveStar -> lerp(tierColor, Color(0xFFFFD166), 0.35f)
                                    filled -> tierColor
                                    else -> inactiveColor
                                },
                                animationSpec = tween(160, easing = FlightMotion.StandardEasing),
                                label = "star_tint_$level"
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .pressScale(interactionSource, pressedScale = 0.84f)
                                    .semantics { contentDescription = starCd }
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = ripple(bounded = false, radius = 28.dp, color = tierColor),
                                        role = Role.RadioButton
                                    ) {
                                        handleDirectTap(level)
                                    }
                                    .testTag("$testTagPrefix$level"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (filled) {
                                    val haloSize = (28f + idx * 3f + if (isSelectedTip) 6f else 0f).dp
                                    Box(
                                        modifier = Modifier
                                            .size(haloSize)
                                            .graphicsLayer {
                                                val shimmer = if (isFiveStar) 0.92f + 0.16f * fiveStarPulseState.value else 1f
                                                scaleX = shimmer
                                                scaleY = shimmer
                                            }
                                            .clip(CircleShape)
                                            .background(tierColor.copy(alpha = if (isSelectedTip) 0.26f else 0.14f))
                                    )
                                }
                                Icon(
                                    imageVector = if (filled) AppIcons.Star else AppIcons.StarOutline,
                                    contentDescription = null,
                                    tint = starTint,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .graphicsLayer {
                                            val s = starScales[idx].value *
                                                if (filled && isFiveStar && level == 5) {
                                                    1f + 0.06f * fiveStarPulseState.value
                                                } else 1f
                                            scaleX = s
                                            scaleY = s
                                            rotationZ = starRots[idx].value
                                            translationY = starLifts[idx].value.dp.toPx()
                                        }
                                )
                            }
                        }
                    }
                }
            }

            // Unclipped foreground particle burst, shockwave rings & 5★ rotating supernova rays
            val starPath = remember { Path() }
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { clip = false }
            ) {
                val padX = 8.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val slotW = usableW / 5f
                val cy = size.height / 2f

                // Rotating supernova rays behind the 5th star while 5★ is active
                if (isFiveStar) {
                    val fifthCenter = Offset(padX + slotW * 4.5f, cy)
                    val rayCount = 8
                    val rayLen = 28.dp.toPx() + 5.dp.toPx() * fiveStarPulseState.value
                    val rayAlpha = 0.28f + 0.16f * fiveStarPulseState.value
                    rotate(fiveStarAngleState.value, pivot = fifthCenter) {
                        for (r in 0 until rayCount) {
                            val a = r * (2.0 * PI / rayCount)
                            val inner = 11.dp.toPx()
                            drawLine(
                                color = STAR_TIER_CORES[4].copy(alpha = rayAlpha),
                                start = Offset(fifthCenter.x + (cos(a) * inner).toFloat(), fifthCenter.y + (sin(a) * inner).toFloat()),
                                end = Offset(fifthCenter.x + (cos(a) * rayLen).toFloat(), fifthCenter.y + (sin(a) * rayLen).toFloat()),
                                strokeWidth = if (r % 2 == 0) 2.dp.toPx() else 1.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                // Escalating shockwave rings + sparks for each recently triggered star
                for (tier in 0 until 5) {
                    val bt = starBursts[tier].value
                    if (bt >= 0.999f) continue
                    val cx = padX + slotW * (tier + 0.5f)
                    val center = Offset(cx, cy)
                    val primaryCol = STAR_TIER_COLORS[tier]
                    val coreCol = STAR_TIER_CORES[tier]
                    val maxRadius = (24f + tier * 10.5f).dp.toPx()

                    // Primary shockwave ring
                    val ringEased = 1f - (1f - bt).pow(2.2f)
                    val ringAlpha = (1f - bt).pow(1.6f) * (0.45f + tier * 0.12f)
                    if (ringAlpha > 0.01f) {
                        drawCircle(
                            color = primaryCol.copy(alpha = ringAlpha.coerceIn(0f, 1f)),
                            radius = maxRadius * (0.28f + 0.78f * ringEased),
                            center = center,
                            style = Stroke(width = (1.6f + tier * 0.45f).dp.toPx() * (1f - bt * 0.65f))
                        )
                    }
                    // Secondary delayed shockwave ring on 3★–5★
                    if (tier >= 2) {
                        val bt2 = ((bt - 0.14f) / 0.86f).coerceIn(0f, 1f)
                        if (bt2 > 0f && bt2 < 1f) {
                            val r2 = 1f - (1f - bt2).pow(2.0f)
                            val a2 = (1f - bt2).pow(1.5f) * (0.38f + (tier - 2) * 0.16f)
                            drawCircle(
                                color = coreCol.copy(alpha = a2.coerceIn(0f, 1f)),
                                radius = maxRadius * (0.34f + 0.96f * r2),
                                center = center,
                                style = Stroke(width = (1.3f + (tier - 2) * 0.35f).dp.toPx() * (1f - bt2 * 0.6f))
                            )
                        }
                    }

                    // Particle sparks
                    val particles = STAR_BURST_POOL[tier]
                    for (p in particles) {
                        val pt = ((bt - p.delayFrac) / (1f - p.delayFrac)).coerceIn(0f, 1f)
                        if (pt <= 0f || pt >= 1f) continue
                        val pe = 1f - (1f - pt).pow(2.3f)
                        val dist = maxRadius * 1.15f * p.distMul * pe
                        val px = cx + p.cosA * dist
                        val py = cy + p.sinA * dist
                        val pa = ((1f - pt).pow(1.4f) * (0.78f + tier * 0.055f)).coerceIn(0f, 1f)
                        val sizePx = p.sizeDp.dp.toPx() * (1f - pt * 0.45f)

                        if (p.isDiamond) {
                            drawFourPointStar(
                                path = starPath,
                                center = Offset(px, py),
                                outerRadius = sizePx * 1.9f,
                                color = (if (tier >= 4) coreCol else primaryCol).copy(alpha = pa),
                                innerRatio = 0.25f
                            )
                        } else if (p.isStreak) {
                            val tailLen = sizePx * 3.4f * (1f - pt * 0.65f)
                            val tx = cx + p.cosA * (dist - tailLen).coerceAtLeast(0f)
                            val ty = cy + p.sinA * (dist - tailLen).coerceAtLeast(0f)
                            drawLine(
                                color = primaryCol.copy(alpha = pa),
                                start = Offset(tx, ty),
                                end = Offset(px, py),
                                strokeWidth = sizePx * 0.85f,
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = coreCol.copy(alpha = (pa * 0.9f).coerceIn(0f, 1f)),
                                radius = sizePx * 0.42f,
                                center = Offset(px, py)
                            )
                        } else {
                            drawCircle(
                                color = primaryCol.copy(alpha = pa),
                                radius = sizePx,
                                center = Offset(px, py)
                            )
                        }
                    }
                }
            }
        }

        if (showCaption) {
            Spacer(modifier = Modifier.height(6.dp))
            AnimatedContent(
                targetState = if (visualLevel > 0) visualLevel else null,
                transitionSpec = {
                    (fadeIn(tween(150)) + scaleIn(
                        spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
                        initialScale = 0.84f
                    )) togetherWith (fadeOut(tween(100)) + scaleOut(tween(100), targetScale = 0.90f)) using
                        SizeTransform(clip = false)
                },
                label = "intensity_caption"
            ) { value ->
                Text(
                    text = intensityLabelText(value),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (value != null && value >= 4) FontWeight.ExtraBold
                    else if (value != null) FontWeight.SemiBold
                    else FontWeight.Normal,
                    color = if (value != null) starTierColor(value)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Analog avionics chronometer dial for quick duration selection (0–1440 min, 60 min per lap).
 * - Tap or drag the hand smoothly with 1:1 tracking and continuous multi-lap support across 12 o'clock.
 * - Consumes touch gestures inside the circular face so ModalBottomSheet scroll/dismiss will not steal them.
 * - Whenever [minutes] changes externally (e.g., typing in the text field or tapping a preset),
 *   the hand animates smoothly to the exact new minute position with spring physics.
 */
@Composable
fun ClockDurationPicker(
    minutes: Int?,
    onMinutesChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    dialSize: Dp = 216.dp
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val extended = LocalFlightLogColors.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surface = MaterialTheme.colorScheme.surface
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    val clampedMinutes = (minutes ?: 0).coerceIn(EntryConstraints.MIN_DURATION_MINUTES, EntryConstraints.MAX_DURATION_MINUTES)
    val hasValue = minutes != null
    val currentHasValue by rememberUpdatedState(hasValue)
    val currentMinutesState by rememberUpdatedState(clampedMinutes)
    val currentOnChange by rememberUpdatedState(onMinutesChange)

    var isDragging by remember { mutableStateOf(false) }
    val visualMinutes = remember { Animatable(clampedMinutes.toFloat()) }

    LaunchedEffect(clampedMinutes, isDragging) {
        if (!isDragging) {
            val target = clampedMinutes.toFloat()
            val diff = target - visualMinutes.value
            if (abs(diff) > 0.02f) {
                // Keep large manual jumps snappy instead of spinning many revolutions
                if (abs(diff) > 120f) {
                    val sign = if (diff > 0f) 1f else -1f
                    visualMinutes.snapTo((target - sign * 60f).coerceAtLeast(0f))
                }
                visualMinutes.animateTo(
                    targetValue = target,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
                )
            }
        }
    }

    val knobScaleState = animateFloatAsState(
        targetValue = if (isDragging) 1.24f else 1f,
        animationSpec = FlightMotion.snappySpring(),
        label = "clock_knob_scale"
    )
    val activeArcAlphaState = animateFloatAsState(
        targetValue = if (hasValue && clampedMinutes > 0) 1f else 0f,
        animationSpec = tween(220),
        label = "clock_arc_alpha"
    )

    val lapNumber = if (clampedMinutes <= 60) 1 else ((clampedMinutes - 1) / 60) + 1
    val readoutText = when {
        !hasValue -> stringResource(R.string.editor_clock_unset)
        clampedMinutes < 60 -> stringResource(R.string.editor_clock_minutes_fmt, clampedMinutes)
        clampedMinutes % 60 == 0 -> stringResource(R.string.editor_clock_hours_only_fmt, clampedMinutes / 60)
        else -> stringResource(R.string.editor_clock_hours_mins_fmt, clampedMinutes / 60, clampedMinutes % 60)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = surfaceVariant.copy(alpha = if (extended.isDark) 0.34f else 0.45f),
            border = BorderStroke(
                1.dp,
                if (isDragging) primary.copy(alpha = 0.55f) else extended.hairlineBorder
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Live readout & optional multi-lap chip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = readoutText,
                        style = MonoReadoutStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        color = if (hasValue) primary else onSurfaceVariant
                    )
                    AnimatedVisibility(
                        visible = lapNumber > 1,
                        enter = fadeIn(tween(180)) + scaleIn(FlightMotion.snappySpring(), initialScale = 0.8f),
                        exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.8f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
                            border = BorderStroke(1.dp, secondary.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = stringResource(R.string.editor_clock_lap_fmt, lapNumber),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .size(dialSize)
                        .testTag("editor_duration_clock")
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val maxTouchR = minOf(size.width, size.height) * 0.50f
                                val dist = hypot(down.position.x - cx, down.position.y - cy)
                                if (dist > maxTouchR) return@awaitEachGesture

                                down.consume()
                                isDragging = true

                                fun posToDialMin(pos: Offset): Int {
                                    val deg = Math.toDegrees(
                                        atan2((pos.y - cy).toDouble(), (pos.x - cx).toDouble())
                                    ).toFloat() + 90f
                                    val norm = ((deg % 360f) + 360f) % 360f
                                    return (norm / 6f).roundToInt() % 60
                                }

                                var total = currentMinutesState
                                var prevDialMin = posToDialMin(down.position)
                                if (dist >= 10f) {
                                    val baseLap = if (total <= 60) 0 else (total / 60)
                                    val snapped = when {
                                        baseLap == 0 && prevDialMin == 0 && total >= 45 -> 60
                                        else -> baseLap * 60 + prevDialMin
                                    }.coerceIn(EntryConstraints.MIN_DURATION_MINUTES, EntryConstraints.MAX_DURATION_MINUTES)
                                    if (snapped != total || !currentHasValue) {
                                        total = snapped
                                        view.performTickHaptic()
                                        currentOnChange(total)
                                    }
                                    scope.launch { visualMinutes.snapTo(total.toFloat()) }
                                }

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    change.consume()
                                    val moveDist = hypot(change.position.x - cx, change.position.y - cy)
                                    if (moveDist < 10f) continue
                                    val dialMin = posToDialMin(change.position)
                                    var delta = dialMin - prevDialMin
                                    if (delta > 30) delta -= 60
                                    if (delta < -30) delta += 60
                                    if (delta != 0) {
                                        val next = (total + delta).coerceIn(
                                            EntryConstraints.MIN_DURATION_MINUTES,
                                            EntryConstraints.MAX_DURATION_MINUTES
                                        )
                                        prevDialMin = dialMin
                                        if (next != total) {
                                            total = next
                                            view.performTickHaptic()
                                            currentOnChange(total)
                                            scope.launch { visualMinutes.snapTo(total.toFloat()) }
                                        }
                                    }
                                }
                                isDragging = false
                            }
                        }
                        .drawWithCache {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = size.minDimension / 2f - 6.dp.toPx()
                            if (radius <= 20.dp.toPx()) return@drawWithCache onDrawBehind {}
                            val trackR = radius - 10.dp.toPx()
                            val outerLapR = radius - 1.5.dp.toPx()
                            val labelR = trackR - 26.dp.toPx()
                            val handLen = trackR - 4.dp.toPx()
                            val tailLen = 18.dp.toPx()

                            val trackStroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                            val glowTrackStroke = Stroke(width = 13.dp.toPx(), cap = StrokeCap.Round)
                            val outerLapStroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                            val rimStroke = Stroke(width = 1.2.dp.toPx())
                            val trackArcTopLeft = Offset(center.x - trackR, center.y - trackR)
                            val trackArcSize = Size(trackR * 2f, trackR * 2f)
                            val outerLapTopLeft = Offset(center.x - outerLapR, center.y - outerLapR)
                            val outerLapSize = Size(outerLapR * 2f, outerLapR * 2f)

                            val faceBrush = Brush.radialGradient(
                                colors = listOf(
                                    lerp(surface, primary, if (extended.isDark) 0.08f else 0.03f),
                                    surface
                                ),
                                center = center,
                                radius = radius.coerceAtLeast(1f)
                            )
                            val knobGlowR = 19.dp.toPx().coerceAtLeast(1f)
                            val knobGlowBrush = Brush.radialGradient(
                                colors = listOf(primary.copy(alpha = 0.42f), Color.Transparent),
                                center = Offset.Zero,
                                radius = knobGlowR
                            )
                            val majorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = onSurface.toArgb()
                                textSize = 11.5.sp.toPx()
                                textAlign = Paint.Align.CENTER
                                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                            }
                            val minorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = onSurfaceVariant.copy(alpha = 0.78f).toArgb()
                                textSize = 9.5.sp.toPx()
                                textAlign = Paint.Align.CENTER
                                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                            }
                            val majorBaselineOffset = -(majorPaint.descent() + majorPaint.ascent()) / 2f
                            val minorBaselineOffset = -(minorPaint.descent() + minorPaint.ascent()) / 2f

                            val majorTickColor = onSurface.copy(alpha = 0.62f)
                            val minorTickColor = extended.mutedText.copy(alpha = 0.36f)
                            val trackBgColor = extended.hairlineBorder.copy(alpha = if (extended.isDark) 0.72f else 0.58f)
                            val rimColor = extended.hairlineBorder
                            val knobCoreColor = surface

                            onDrawBehind {
                                val vMin = visualMinutes.value.coerceAtLeast(0f)
                                val completedLaps = (vMin / 60f).toInt()
                                val modMin = vMin % 60f
                                val sweepMin = when {
                                    vMin <= 0.001f -> 0f
                                    modMin <= 0.001f -> 60f
                                    else -> modMin
                                }
                                val angleDeg = (vMin % 60f) * 6f
                                val angleRad = (angleDeg - 90f) * (PI / 180.0)
                                val cosA = cos(angleRad).toFloat()
                                val sinA = sin(angleRad).toFloat()
                                val arcAlpha = activeArcAlphaState.value
                                val knobScale = knobScaleState.value

                                // Clock face background + rim
                                drawCircle(brush = faceBrush, radius = radius, center = center)
                                drawCircle(color = rimColor, radius = radius, center = center, style = rimStroke)

                                // Subtle completed-hour outer ring when >= 60 min
                                if (vMin > 60f && arcAlpha > 0.01f) {
                                    val lapFrac = (completedLaps.coerceAtMost(24) / 12f).coerceIn(0.08f, 1f)
                                    drawArc(
                                        color = secondary.copy(alpha = 0.25f * arcAlpha),
                                        startAngle = -90f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        topLeft = outerLapTopLeft,
                                        size = outerLapSize,
                                        style = outerLapStroke
                                    )
                                    drawArc(
                                        color = secondary.copy(alpha = 0.85f * arcAlpha),
                                        startAngle = -90f,
                                        sweepAngle = 360f * lapFrac,
                                        useCenter = false,
                                        topLeft = outerLapTopLeft,
                                        size = outerLapSize,
                                        style = outerLapStroke
                                    )
                                }

                                // Base 60-minute circular track
                                drawArc(
                                    color = trackBgColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = trackArcTopLeft,
                                    size = trackArcSize,
                                    style = trackStroke
                                )

                                // Active elapsed arc
                                if (arcAlpha > 0.01f && sweepMin > 0.05f) {
                                    val sweepAngle = sweepMin * 6f
                                    val arcColor = when {
                                        vMin > 60f -> secondary
                                        vMin > 30f -> tertiary
                                        else -> primary
                                    }
                                    drawArc(
                                        color = arcColor.copy(alpha = 0.22f * arcAlpha),
                                        startAngle = -90f,
                                        sweepAngle = sweepAngle,
                                        useCenter = false,
                                        topLeft = trackArcTopLeft,
                                        size = trackArcSize,
                                        style = glowTrackStroke
                                    )
                                    drawArc(
                                        color = arcColor.copy(alpha = 0.94f * arcAlpha),
                                        startAngle = -90f,
                                        sweepAngle = sweepAngle,
                                        useCenter = false,
                                        topLeft = trackArcTopLeft,
                                        size = trackArcSize,
                                        style = trackStroke
                                    )
                                }

                                // 60 crisp minute tick marks + 12 numerals
                                val native = drawContext.canvas.nativeCanvas
                                for (i in 0 until 60) {
                                    val cxTrig = DIAL_TRIG_60[i * 2]
                                    val cyTrig = DIAL_TRIG_60[i * 2 + 1]
                                    val isQuarter = i % 15 == 0
                                    val isFive = i % 5 == 0
                                    val outer = trackR - 7.dp.toPx()
                                    val inner = outer - when {
                                        isQuarter -> 9.dp.toPx()
                                        isFive -> 6.5.dp.toPx()
                                        else -> 3.5.dp.toPx()
                                    }
                                    drawLine(
                                        color = if (isFive) majorTickColor else minorTickColor,
                                        start = Offset(center.x + cxTrig * inner, center.y + cyTrig * inner),
                                        end = Offset(center.x + cxTrig * outer, center.y + cyTrig * outer),
                                        strokeWidth = when {
                                            isQuarter -> 2.dp.toPx()
                                            isFive -> 1.4.dp.toPx()
                                            else -> 0.9.dp.toPx()
                                        },
                                        cap = StrokeCap.Round
                                    )
                                    if (isFive) {
                                        val label = if (i == 0) {
                                            if (vMin > 0f && vMin % 60f == 0f) "60" else "0"
                                        } else {
                                            i.toString()
                                        }
                                        val lx = center.x + cxTrig * labelR
                                        val ly = center.y + cyTrig * labelR +
                                            if (isQuarter) majorBaselineOffset else minorBaselineOffset
                                        native.drawText(label, lx, ly, if (isQuarter) majorPaint else minorPaint)
                                    }
                                }

                                // Clock hand (with counterweight tail)
                                val handColor = when {
                                    vMin > 60f && arcAlpha > 0.01f -> secondary
                                    vMin > 30f && arcAlpha > 0.01f -> tertiary
                                    else -> primary
                                }
                                val tip = Offset(center.x + cosA * handLen, center.y + sinA * handLen)
                                val tail = Offset(center.x - cosA * tailLen, center.y - sinA * tailLen)
                                drawLine(
                                    color = handColor.copy(alpha = if (arcAlpha > 0.01f) 0.96f else 0.55f),
                                    start = tail,
                                    end = tip,
                                    strokeWidth = 3.2.dp.toPx(),
                                    cap = StrokeCap.Round
                                )

                                // Draggable handle knob on track
                                val knobCenter = Offset(center.x + cosA * trackR, center.y + sinA * trackR)
                                drawContext.transform.translate(knobCenter.x, knobCenter.y)
                                drawCircle(
                                    brush = knobGlowBrush,
                                    radius = knobGlowR * knobScale,
                                    center = Offset.Zero,
                                    alpha = if (isDragging) 0.95f else 0.55f
                                )
                                drawContext.transform.translate(-knobCenter.x, -knobCenter.y)
                                val knobR = 8.5.dp.toPx() * knobScale
                                drawCircle(color = handColor, radius = knobR, center = knobCenter)
                                drawCircle(color = knobCoreColor, radius = knobR * 0.44f, center = knobCenter)

                                // Center avionics pivot hub
                                drawCircle(color = handColor.copy(alpha = 0.24f), radius = 9.dp.toPx(), center = center)
                                drawCircle(color = handColor, radius = 5.dp.toPx(), center = center)
                                drawCircle(color = knobCoreColor, radius = 2.dp.toPx(), center = center)
                            }
                        }
                )

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.editor_clock_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
