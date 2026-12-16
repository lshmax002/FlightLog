package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.roundToInt
import kotlin.math.sin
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

/**
 * Interactive 5-star intensity selector supporting both individual star taps (with optional
 * toggle-off) and smooth horizontal slide-to-rate scrubbing with spring overshoot & tick haptics.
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
    val currentIntensity by rememberUpdatedState(selectedIntensity)
    val currentOnSelect by rememberUpdatedState(onSelect)
    var rowWidthPx by remember { mutableIntStateOf(0) }
    var lastDraggedStar by remember { mutableIntStateOf(0) }

    val active = selectedIntensity != null && selectedIntensity in 1..5
    val containerBg by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.28f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        animationSpec = tween(220, easing = FlightMotion.StandardEasing),
        label = "star_bar_bg"
    )
    val containerBorder by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.48f)
        else extended.hairlineBorder,
        animationSpec = tween(220, easing = FlightMotion.StandardEasing),
        label = "star_bar_border"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = containerBg,
            border = BorderStroke(1.dp, containerBorder)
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
                                val star = ((offset.x / w.toFloat()) * 5f).toInt().coerceIn(0, 4) + 1
                                lastDraggedStar = star
                                if (currentIntensity != star) {
                                    view.performTickHaptic()
                                    currentOnSelect(star)
                                }
                            },
                            onDragEnd = { lastDraggedStar = 0 },
                            onDragCancel = { lastDraggedStar = 0 },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val w = rowWidthPx.coerceAtLeast(1)
                                val star = ((change.position.x / w.toFloat()) * 5f).toInt().coerceIn(0, 4) + 1
                                if (star != lastDraggedStar) {
                                    lastDraggedStar = star
                                    if (currentIntensity != star) {
                                        view.performTickHaptic()
                                        currentOnSelect(star)
                                    }
                                }
                            }
                        )
                    },
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val activeColor = MaterialTheme.colorScheme.tertiary
                val peakColor = lerp(activeColor, MaterialTheme.colorScheme.primary, 0.14f)
                val inactiveColor = extended.mutedText.copy(alpha = 0.52f)

                for (level in 1..5) {
                    val filled = (selectedIntensity ?: 0) >= level
                    val isSelectedTip = selectedIntensity == level
                    val starCd = stringResource(R.string.editor_intensity_star_cd, level)
                    val interactionSource = remember { MutableInteractionSource() }
                    val starTint by animateColorAsState(
                        targetValue = when {
                            isSelectedTip && level == 5 -> peakColor
                            filled -> activeColor
                            else -> inactiveColor
                        },
                        animationSpec = tween(180, easing = FlightMotion.StandardEasing),
                        label = "star_tint_$level"
                    )
                    val scaleAnim = remember { Animatable(1f) }
                    val rotAnim = remember { Animatable(0f) }
                    var wasFilled by remember { mutableStateOf(filled) }
                    LaunchedEffect(filled, isSelectedTip) {
                        if (filled && !wasFilled) {
                            scaleAnim.snapTo(0.72f)
                            rotAnim.snapTo(-18f)
                            launch {
                                rotAnim.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessMedium)
                                )
                            }
                            scaleAnim.animateTo(
                                if (isSelectedTip) 1.16f else 1.04f,
                                spring(dampingRatio = 0.38f, stiffness = Spring.StiffnessMedium)
                            )
                        } else if (filled) {
                            scaleAnim.animateTo(
                                if (isSelectedTip) 1.16f else 1.04f,
                                FlightMotion.snappySpring()
                            )
                        } else if (wasFilled) {
                            scaleAnim.animateTo(1f, FlightMotion.snappySpring())
                        }
                        wasFilled = filled
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .pressScale(interactionSource, pressedScale = 0.86f)
                            .clip(CircleShape)
                            .semantics { contentDescription = starCd }
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = false, radius = 26.dp, color = activeColor),
                                role = Role.RadioButton
                            ) {
                                view.performTickHaptic()
                                val next = if (allowToggleOff && selectedIntensity == level) null else level
                                onSelect(next)
                            }
                            .testTag("$testTagPrefix$level"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (filled) {
                            Box(
                                modifier = Modifier
                                    .size(if (isSelectedTip) 38.dp else 30.dp)
                                    .clip(CircleShape)
                                    .background(activeColor.copy(alpha = if (isSelectedTip) 0.18f else 0.10f))
                            )
                        }
                        Icon(
                            imageVector = if (filled) AppIcons.Star else AppIcons.StarOutline,
                            contentDescription = null,
                            tint = starTint,
                            modifier = Modifier
                                .size(30.dp)
                                .graphicsLayer {
                                    val s = scaleAnim.value
                                    scaleX = s
                                    scaleY = s
                                    rotationZ = rotAnim.value
                                }
                        )
                    }
                }
            }
        }

        if (showCaption) {
            Spacer(modifier = Modifier.height(6.dp))
            AnimatedContent(
                targetState = selectedIntensity,
                transitionSpec = {
                    fadeIn(tween(160)) togetherWith fadeOut(tween(120)) using SizeTransform(clip = false)
                },
                label = "intensity_caption"
            ) { value ->
                Text(
                    text = intensityLabelText(value),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (value != null) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (value != null) MaterialTheme.colorScheme.tertiary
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
