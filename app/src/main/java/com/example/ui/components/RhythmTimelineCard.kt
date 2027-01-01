package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.FlightDebriefEngine
import com.example.model.DurationReferenceGroup
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoReadoutStyle
import com.example.util.AppLocaleHelper
import kotlin.math.abs
import kotlin.math.exp

private val RHYTHM_GRID_FRACS = floatArrayOf(0.25f, 0.55f, 0.85f)

private enum class TimelineTier {
    UNSET, SPRINT, SHORT, MEDIAN, RELAXED, LONG, MARATHON
}

@Immutable
private data class TimelineScale(
    val maxMinutes: Int,
    val ticks: List<Int>,
    val showPlusOnLast: Boolean
)

private fun computeTimelineScale(durationMinutes: Int?, typicalMaxMinutes: Int): TimelineScale {
    val minBase = maxOf(25, ((typicalMaxMinutes + 11) / 5) * 5)
    val needed = if (durationMinutes != null) maxOf(minBase, durationMinutes + 4) else minBase
    val (maxVal, step) = when {
        needed <= 25 -> 25 to 5
        needed <= 30 -> 30 to 5
        needed <= 40 -> 40 to 10
        needed <= 50 -> 50 to 10
        needed <= 60 -> 60 to 15
        needed <= 80 -> 80 to 20
        needed <= 100 -> 100 to 20
        else -> 120 to 30
    }
    val ticks = (0..maxVal step step).toList()
    val showPlus = (maxVal == minBase && (durationMinutes == null || durationMinutes < maxVal)) ||
        (durationMinutes != null && durationMinutes > maxVal)
    return TimelineScale(maxMinutes = maxVal, ticks = ticks, showPlusOnLast = showPlus)
}

private fun classifyTier(
    durationMinutes: Int?,
    range: com.example.model.ReferenceRange
): TimelineTier = when {
    durationMinutes == null -> TimelineTier.UNSET
    durationMinutes < 1 -> TimelineTier.SPRINT
    durationMinutes < range.medianMinMinutes -> TimelineTier.SHORT
    durationMinutes <= range.medianMaxMinutes -> TimelineTier.MEDIAN
    durationMinutes <= range.typicalMaxMinutes -> TimelineTier.RELAXED
    durationMinutes < 30 -> TimelineTier.LONG
    else -> TimelineTier.MARATHON
}

@StringRes
private fun TimelineTier.statusLabelRes(): Int = when (this) {
    TimelineTier.UNSET -> R.string.timeline_status_unset
    TimelineTier.SPRINT -> R.string.timeline_status_sprint
    TimelineTier.SHORT -> R.string.timeline_status_short
    TimelineTier.MEDIAN -> R.string.timeline_status_median
    TimelineTier.RELAXED -> R.string.timeline_status_relaxed
    TimelineTier.LONG -> R.string.timeline_status_long
    TimelineTier.MARATHON -> R.string.timeline_status_marathon
}

private fun splitNormalDensity(
    xMinutes: Float,
    mean: Float,
    leftSigma: Float,
    rightSigma: Float
): Float {
    val sigma = if (xMinutes <= mean) leftSigma else rightSigma
    val z = (xMinutes - mean) / sigma
    return exp(-0.5f * z * z)
}

/**
 * Aviation-instrument reference population rhythm chart featuring a smooth split-normal
 * distribution curve, luminous median crown band, recessed glass runway track, vernier ticks,
 * spring-gliding marker bead with breathing radar ripples, and a 3-tile frosted legend.
 */
@Composable
fun RhythmTimelineCard(
    durationMinutes: Int?,
    referenceGroup: DurationReferenceGroup,
    modifier: Modifier = Modifier,
    gender: com.example.model.UserGender = com.example.model.UserGender.MALE
) {
    val isFemale = gender == com.example.model.UserGender.FEMALE
    val isDark = LocalFlightLogColors.current.isDark
    val mutedText = LocalFlightLogColors.current.mutedText
    val scheme = MaterialTheme.colorScheme
    val range = remember(referenceGroup, gender) { referenceGroup.rangeFor(gender) }

    val tier = remember(durationMinutes, range) {
        classifyTier(durationMinutes, range)
    }
    val accent = when (tier) {
        TimelineTier.UNSET -> scheme.onSurfaceVariant
        TimelineTier.SPRINT, TimelineTier.SHORT -> scheme.primary
        TimelineTier.MEDIAN, TimelineTier.RELAXED -> scheme.secondary
        TimelineTier.LONG, TimelineTier.MARATHON -> scheme.tertiary
    }
    val medianColor = scheme.secondary
    val groupLabel = stringResource(referenceGroup.labelRes)
    val scale = remember(durationMinutes, range) {
        computeTimelineScale(durationMinutes, range.typicalMaxMinutes)
    }
    val activeLanguage by AppLocaleHelper.languageFlow.collectAsStateWithLifecycle()
    val insightText = remember(durationMinutes, referenceGroup, gender, activeLanguage) {
        if (durationMinutes == null) ""
        else FlightDebriefEngine.evaluateEntry(durationMinutes, referenceGroup, "", 0, gender).groupInsight
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val ambientSeconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNanos = 0L
            var lastEmitNanos = 0L
            while (true) {
                withFrameNanos { nowNanos ->
                    if (lastNanos != 0L && (nowNanos - lastEmitNanos) >= 32_000_000L) {
                        val dt = ((nowNanos - lastNanos) * 1e-9).toFloat().coerceIn(0f, 0.08f)
                        ambientSeconds.floatValue += dt
                        lastNanos = nowNanos
                        lastEmitNanos = nowNanos
                    } else if (lastNanos == 0L) {
                        lastNanos = nowNanos
                        lastEmitNanos = nowNanos
                    }
                }
            }
        }
    }
    val ripplePhaseProvider = remember {
        { (ambientSeconds.floatValue / 2.6f) % 1f }
    }
    val sheenPhaseProvider = remember {
        {
            val t = (ambientSeconds.floatValue / 3.8f) % 1f
            -0.35f + 1.70f * FastOutSlowInEasing.transform(t)
        }
    }
    val dotPulseProvider = remember {
        {
            val raw = (ambientSeconds.floatValue / 1.8f) % 2f
            val pingPong = if (raw <= 1f) raw else 2f - raw
            0.45f + 0.55f * FastOutSlowInEasing.transform(pingPong)
        }
    }

    val reveal = remember(referenceGroup, gender) { Animatable(0f) }
    LaunchedEffect(referenceGroup, gender) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(760, easing = FlightMotion.EmphasizedDecelerate))
    }

    val targetRatio = remember(durationMinutes, scale) {
        if (durationMinutes == null) 0f
        else (durationMinutes.toFloat() / scale.maxMinutes.toFloat()).coerceIn(0f, 1f)
    }
    val animatedRatio = animateFloatAsState(
        targetValue = targetRatio,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 240f),
        label = "rhythm_marker_ratio"
    )

    AvionicsCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("detail_rhythm_timeline"),
        cornerRadius = 24.dp,
        glassTier = LiquidGlassTier.BAR
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val topRightGlow = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = if (isDark) 0.16f else 0.11f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.08f),
                        radius = size.maxDimension * 0.62f
                    )
                    val topLeftGlow = Brush.radialGradient(
                        colors = listOf(
                            medianColor.copy(alpha = if (isDark) 0.09f else 0.07f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.08f, size.height * 0.06f),
                        radius = size.maxDimension * 0.48f
                    )
                    onDrawBehind {
                        drawRect(brush = topRightGlow)
                        drawRect(brush = topLeftGlow)
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header: glowing radar medallion + title/subtitle + breathing status pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(36.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = if (isDark) 0.22f else 0.13f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = AppIcons.Radar,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.detail_timeline_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.timeline_subtitle_fmt, groupLabel),
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = if (isDark) 0.20f else 0.13f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .drawBehind {
                                        drawCircle(
                                            color = accent,
                                            alpha = if (tier == TimelineTier.UNSET) 0.65f else dotPulseProvider()
                                        )
                                    }
                            )
                            Text(
                                text = stringResource(tier.statusLabelRes()),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Hero readout + concise comparative insight
                if (durationMinutes != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = durationMinutes.toString(),
                                style = MonoReadoutStyle.copy(
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.8).sp
                                ),
                                color = scheme.onSurface,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = stringResource(R.string.timeline_unit_min),
                                style = MaterialTheme.typography.labelMedium,
                                color = mutedText,
                                modifier = Modifier.padding(bottom = 5.dp)
                            )
                        }
                        Text(
                            text = insightText,
                            style = MaterialTheme.typography.labelSmall,
                            lineHeight = 16.sp,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = 4.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.timeline_headline_unset),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(if (isFemale) R.string.timeline_hint_unset_female else R.string.timeline_hint_unset),
                            style = MaterialTheme.typography.labelSmall,
                            lineHeight = 16.sp,
                            color = mutedText
                        )
                    }
                }

                // Distribution bell curve + recessed glass runway + floating overlays
                val padX = 10.dp
                Column(modifier = Modifier.fillMaxWidth()) {
                    DistributionCurveStage(
                        durationMinutes = durationMinutes,
                        range = range,
                        scale = scale,
                        accent = accent,
                        medianColor = medianColor,
                        onSurface = scheme.onSurface,
                        onSurfaceVariant = scheme.onSurfaceVariant,
                        calloutBg = if (isDark) scheme.surfaceContainerHigh.copy(alpha = 0.94f)
                        else Color.White.copy(alpha = 0.95f),
                        isDark = isDark,
                        padX = padX,
                        revealProvider = { reveal.value },
                        animatedRatioProvider = { animatedRatio.value },
                        targetRatio = targetRatio,
                        ripplePhaseProvider = ripplePhaseProvider,
                        sheenPhaseProvider = sheenPhaseProvider
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    // Pixel-aligned scale labels row
                    ScaleLabelsRow(
                        scale = scale,
                        padX = padX,
                        labelColor = mutedText
                    )
                }

                // Bottom 3-tile frosted legend
                val deltaValue = when {
                    durationMinutes == null -> stringResource(R.string.timeline_delta_unset)
                    durationMinutes < range.medianMinMinutes ->
                        stringResource(R.string.timeline_delta_fast, range.medianMinMinutes - durationMinutes)
                    durationMinutes <= range.medianMaxMinutes ->
                        stringResource(R.string.timeline_delta_hit)
                    else ->
                        stringResource(R.string.timeline_delta_more, durationMinutes - range.medianMaxMinutes)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimelineLegendTile(
                        dotColor = medianColor,
                        label = stringResource(R.string.timeline_legend_median),
                        value = stringResource(
                            R.string.timeline_range_fmt,
                            range.medianMinMinutes,
                            range.medianMaxMinutes
                        ),
                        valueColor = scheme.onSurface,
                        isDark = isDark,
                        modifier = Modifier.weight(1f)
                    )
                    TimelineLegendTile(
                        dotColor = medianColor.copy(alpha = 0.45f),
                        label = stringResource(R.string.timeline_legend_typical),
                        value = stringResource(
                            R.string.timeline_range_fmt,
                            range.typicalMinMinutes,
                            range.typicalMaxMinutes
                        ),
                        valueColor = scheme.onSurface,
                        isDark = isDark,
                        modifier = Modifier.weight(1f)
                    )
                    TimelineLegendTile(
                        dotColor = accent,
                        label = stringResource(R.string.timeline_legend_delta),
                        value = deltaValue,
                        valueColor = if (durationMinutes != null) accent else scheme.onSurfaceVariant,
                        isDark = isDark,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DistributionCurveStage(
    durationMinutes: Int?,
    range: com.example.model.ReferenceRange,
    scale: TimelineScale,
    accent: Color,
    medianColor: Color,
    onSurface: Color,
    onSurfaceVariant: Color,
    calloutBg: Color,
    isDark: Boolean,
    padX: androidx.compose.ui.unit.Dp,
    revealProvider: () -> Float,
    animatedRatioProvider: () -> Float,
    targetRatio: Float,
    ripplePhaseProvider: () -> Float,
    sheenPhaseProvider: () -> Float
) {
    val density = LocalDensity.current
    val maxScaleF = scale.maxMinutes.toFloat()
    val medianMin = range.medianMinMinutes.toFloat()
    val medianMax = range.medianMaxMinutes.toFloat()
    val typicalMin = range.typicalMinMinutes.toFloat()
    val typicalMax = range.typicalMaxMinutes.toFloat()
    val mean = (medianMin + medianMax) / 2f
    val rawLeftSigma = maxOf((mean - typicalMin) * 0.72f, (medianMax - medianMin) * 0.45f, 1.35f)
    val leftSigma = minOf(rawLeftSigma, maxOf(mean * 0.38f, 1.35f))
    val rightSigma = maxOf((typicalMax - mean) * 0.68f, (medianMax - medianMin) * 0.65f, 2.2f)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
    ) {
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val padPx = with(density) { padX.toPx() }
        val usableWPx = (totalWidthPx - padPx * 2f).coerceAtLeast(1f)
        val medianCenterRatio = (mean / maxScaleF).coerceIn(0f, 1f)
        val medianCenterXPx = padPx + usableWPx * medianCenterRatio
        val targetMarkerXPx = padPx + usableWPx * targetRatio
        val collisionPx = with(density) { 58.dp.toPx() }

        val crownAlpha by animateFloatAsState(
            targetValue = if (durationMinutes != null && abs(targetMarkerXPx - medianCenterXPx) < collisionPx) 0f else 1f,
            animationSpec = tween(220),
            label = "rhythm_crown_label_alpha"
        )

        var crownWidthPx by remember { mutableIntStateOf(0) }
        var pillWidthPx by remember { mutableIntStateOf(0) }

        // Main pre-cached Canvas layer (zero per-frame Path allocations)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    if (w <= 1f || h <= 1f) return@drawWithCache onDrawBehind {}

                    val pX = padX.toPx()
                    val usableW = (w - pX * 2f).coerceAtLeast(1f)
                    val curveTop = 36.dp.toPx()
                    val curveBase = 108.dp.toPx()
                    val curveH = (curveBase - curveTop).coerceAtLeast(1f)
                    val trackCenterY = 120.dp.toPx()
                    val trackH = 10.dp.toPx()
                    val trackTop = trackCenterY - trackH / 2f
                    val trackCorner = CornerRadius(trackH / 2f, trackH / 2f)
                    val tickTop = 131.dp.toPx()
                    val majorTickH = 8.dp.toPx()
                    val minorTickH = 4.dp.toPx()
                    val calloutBottomY = 27.dp.toPx()

                    val steps = 72
                    val curvePath = Path()
                    val fillPath = Path()
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps.toFloat()
                        val x = pX + usableW * t
                        val y = curveBase - splitNormalDensity(t * maxScaleF, mean, leftSigma, rightSigma) * curveH
                        if (i == 0) {
                            curvePath.moveTo(x, y)
                            fillPath.moveTo(x, curveBase)
                            fillPath.lineTo(x, y)
                        } else {
                            curvePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }
                    fillPath.lineTo(pX + usableW, curveBase)
                    fillPath.close()

                    val typLeftX = pX + usableW * (typicalMin / maxScaleF).coerceIn(0f, 1f)
                    val typRightX = pX + usableW * (typicalMax / maxScaleF).coerceIn(0f, 1f)
                    val medLeftX = pX + usableW * (medianMin / maxScaleF).coerceIn(0f, 1f)
                    val medRightX = pX + usableW * (medianMax / maxScaleF).coerceIn(0f, 1f)
                    val medLeftY = curveBase - splitNormalDensity(medianMin, mean, leftSigma, rightSigma) * curveH
                    val medRightY = curveBase - splitNormalDensity(medianMax, mean, leftSigma, rightSigma) * curveH

                    val gridDash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
                    val guideDash = PathEffect.dashPathEffect(floatArrayOf(2.5.dp.toPx(), 3.dp.toPx()))
                    val gridColor = onSurface.copy(alpha = if (isDark) 0.065f else 0.07f)

                    val ambientFill = Brush.verticalGradient(
                        colors = listOf(
                            onSurfaceVariant.copy(alpha = if (isDark) 0.16f else 0.10f),
                            Color.Transparent
                        ),
                        startY = curveTop,
                        endY = curveBase
                    )
                    val typicalFill = Brush.verticalGradient(
                        colors = listOf(
                            medianColor.copy(alpha = if (isDark) 0.20f else 0.13f),
                            Color.Transparent
                        ),
                        startY = curveTop,
                        endY = curveBase
                    )
                    val medianFill = Brush.verticalGradient(
                        colors = listOf(
                            medianColor.copy(alpha = if (isDark) 0.46f else 0.30f),
                            medianColor.copy(alpha = 0.04f)
                        ),
                        startY = curveTop,
                        endY = curveBase
                    )
                    val ambientStroke = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val medianGlowStroke = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val medianRimStroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val ambientStrokeColor = onSurfaceVariant.copy(alpha = if (isDark) 0.36f else 0.28f)
                    val sheenHalfW = 26.dp.toPx()
                    val sheenBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (isDark) 0.24f else 0.36f),
                            Color.Transparent
                        ),
                        startX = -sheenHalfW,
                        endX = sheenHalfW
                    )
                    val dropBrush = Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = 0.92f), accent.copy(alpha = 0.35f)),
                        startY = curveTop,
                        endY = trackCenterY
                    )
                    val progressBrush = Brush.horizontalGradient(
                        colors = listOf(accent.copy(alpha = 0.24f), accent),
                        startX = pX,
                        endX = pX + usableW
                    )
                    val trackBg = onSurface.copy(alpha = if (isDark) 0.14f else 0.09f)
                    val trackBorder = onSurface.copy(alpha = if (isDark) 0.16f else 0.10f)
                    val trackBorderStroke = Stroke(width = 0.8.dp.toPx())
                    val diamondSize = 5.dp.toPx()
                    val gridStrokePx = 0.8.dp.toPx()
                    val guideStrokePx = 1.dp.toPx()
                    val upperGuideStrokePx = 1.1.dp.toPx()
                    val dropStrokePx = 1.8.dp.toPx()
                    val capHighlightOffsetPx = 1.4.dp.toPx()
                    val capHighlightStrokePx = 1.2.dp.toPx()
                    val progGlowPadPx = 2.dp.toPx()
                    val progGlowCorner = CornerRadius((trackH + progGlowPadPx * 2f) / 2f)
                    val jewelOuterR = 6.dp.toPx()
                    val jewelMidR = 3.6.dp.toPx()
                    val jewelCoreR = 2.1.dp.toPx()
                    val majorTickStrokePx = 1.2.dp.toPx()
                    val minorTickStrokePx = 0.9.dp.toPx()

                    onDrawBehind {
                        val rev = revealProvider().coerceIn(0f, 1f)
                        val revScaleY = 0.18f + 0.82f * rev

                        // 1. Faint horizontal radar gridlines
                        for (frac in RHYTHM_GRID_FRACS) {
                            val gy = curveBase - curveH * frac
                            drawLine(
                                color = gridColor,
                                start = Offset(pX, gy),
                                end = Offset(pX + usableW, gy),
                                strokeWidth = gridStrokePx,
                                pathEffect = gridDash
                            )
                        }

                        // 2. Bell curve layers with smooth vertical emergence
                        withTransform({
                            scale(scaleX = 1f, scaleY = revScaleY, pivot = Offset(0f, curveBase))
                        }) {
                            drawPath(path = fillPath, brush = ambientFill, alpha = rev)

                            clipRect(left = typLeftX, right = typRightX) {
                                drawPath(path = fillPath, brush = typicalFill, alpha = rev)
                            }

                            clipRect(left = medLeftX, right = medRightX) {
                                drawPath(path = fillPath, brush = medianFill, alpha = rev)
                                clipPath(path = fillPath) {
                                    val sx = medLeftX + (medRightX - medLeftX) * sheenPhaseProvider()
                                    drawContext.transform.translate(left = sx, top = 0f)
                                    try {
                                        drawRect(
                                            brush = sheenBrush,
                                            topLeft = Offset(-sheenHalfW, curveTop),
                                            size = Size(sheenHalfW * 2f, curveH),
                                            alpha = rev
                                        )
                                    } finally {
                                        drawContext.transform.translate(left = -sx, top = 0f)
                                    }
                                }
                            }

                            drawPath(
                                path = curvePath,
                                color = ambientStrokeColor,
                                alpha = rev,
                                style = ambientStroke
                            )

                            clipRect(left = medLeftX, right = medRightX) {
                                drawPath(
                                    path = curvePath,
                                    color = medianColor.copy(alpha = if (isDark) 0.30f else 0.22f),
                                    alpha = rev,
                                    style = medianGlowStroke
                                )
                                drawPath(
                                    path = curvePath,
                                    color = medianColor,
                                    alpha = rev,
                                    style = medianRimStroke
                                )
                            }
                        }

                        // 3. Delicate dashed median boundary lines & diamond nodes
                        if (rev > 0.25f) {
                            val boundaryAlpha = ((rev - 0.25f) / 0.75f).coerceIn(0f, 1f)
                            val adjLeftY = curveBase - (curveBase - medLeftY) * revScaleY
                            val adjRightY = curveBase - (curveBase - medRightY) * revScaleY
                            val guideLineColor = medianColor.copy(alpha = 0.42f * boundaryAlpha)
                            val halfDiamond = diamondSize * 0.5f
                            for (side in 0..1) {
                                val bx = if (side == 0) medLeftX else medRightX
                                val by = if (side == 0) adjLeftY else adjRightY
                                drawLine(
                                    color = guideLineColor,
                                    start = Offset(bx, by),
                                    end = Offset(bx, curveBase),
                                    strokeWidth = guideStrokePx,
                                    pathEffect = guideDash
                                )
                                rotate(degrees = 45f, pivot = Offset(bx, by)) {
                                    drawRect(
                                        color = medianColor,
                                        topLeft = Offset(bx - halfDiamond, by - halfDiamond),
                                        size = Size(diamondSize, diamondSize),
                                        alpha = boundaryAlpha
                                    )
                                }
                            }
                        }

                        // 4. Recessed frosted glass runway track
                        drawRoundRect(
                            color = trackBg,
                            topLeft = Offset(pX, trackTop),
                            size = Size(usableW, trackH),
                            cornerRadius = trackCorner
                        )
                        // Typical tint strip inside track
                        drawRoundRect(
                            color = medianColor.copy(alpha = if (isDark) 0.24f else 0.18f),
                            topLeft = Offset(typLeftX, trackTop),
                            size = Size((typRightX - typLeftX).coerceAtLeast(trackH), trackH),
                            cornerRadius = trackCorner
                        )
                        // Luminous raised median capsule inside track
                        val medW = (medRightX - medLeftX).coerceAtLeast(trackH)
                        drawRoundRect(
                            color = medianColor.copy(alpha = if (isDark) 0.62f else 0.56f),
                            topLeft = Offset(medLeftX, trackTop),
                            size = Size(medW, trackH),
                            cornerRadius = trackCorner
                        )
                        drawLine(
                            color = Color.White.copy(alpha = if (isDark) 0.55f else 0.72f),
                            start = Offset(medLeftX + trackH * 0.4f, trackTop + capHighlightOffsetPx),
                            end = Offset((medLeftX + medW - trackH * 0.4f).coerceAtLeast(medLeftX + trackH * 0.4f), trackTop + capHighlightOffsetPx),
                            strokeWidth = capHighlightStrokePx,
                            cap = StrokeCap.Round
                        )

                        // Glowing flight progress trace & crystal pearl marker assembly
                        if (durationMinutes != null) {
                            val ratio = animatedRatioProvider().coerceIn(0f, 1f)
                            val markerX = pX + usableW * ratio
                            val progW = (markerX - pX).coerceAtLeast(0f)
                            if (progW > 1f) {
                                drawRoundRect(
                                    color = accent.copy(alpha = if (isDark) 0.22f else 0.14f),
                                    topLeft = Offset(pX, trackTop - progGlowPadPx),
                                    size = Size(progW, trackH + progGlowPadPx * 2f),
                                    cornerRadius = progGlowCorner
                                )
                                drawRoundRect(
                                    brush = progressBrush,
                                    topLeft = Offset(pX, trackTop),
                                    size = Size(progW, trackH),
                                    cornerRadius = trackCorner
                                )
                            }

                            drawRoundRect(
                                color = trackBorder,
                                topLeft = Offset(pX, trackTop),
                                size = Size(usableW, trackH),
                                cornerRadius = trackCorner,
                                style = trackBorderStroke
                            )

                            val markerMin = ratio * maxScaleF
                            val curveY = curveBase - splitNormalDensity(markerMin, mean, leftSigma, rightSigma) * curveH * revScaleY

                            // Upper dashed connector from floating callout pill to curve intersection
                            drawLine(
                                color = accent.copy(alpha = 0.52f),
                                start = Offset(markerX, calloutBottomY),
                                end = Offset(markerX, curveY),
                                strokeWidth = upperGuideStrokePx,
                                pathEffect = guideDash
                            )
                            // Lower luminous vertical drop guide from curve to runway bead
                            drawLine(
                                brush = dropBrush,
                                start = Offset(markerX, curveY),
                                end = Offset(markerX, trackCenterY),
                                strokeWidth = dropStrokePx,
                                cap = StrokeCap.Round
                            )

                            // Curve intersection jewel
                            drawCircle(
                                color = accent.copy(alpha = 0.28f),
                                radius = jewelOuterR,
                                center = Offset(markerX, curveY)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = jewelMidR,
                                center = Offset(markerX, curveY)
                            )
                            drawCircle(
                                color = accent,
                                radius = jewelCoreR,
                                center = Offset(markerX, curveY)
                            )

                            // Crystal pearl bead + breathing concentric radar ripples
                            drawMarkerBead(
                                center = Offset(markerX, trackCenterY),
                                accent = accent,
                                phase = ripplePhaseProvider()
                            )
                        } else {
                            drawRoundRect(
                                color = trackBorder,
                                topLeft = Offset(pX, trackTop),
                                size = Size(usableW, trackH),
                                cornerRadius = trackCorner,
                                style = trackBorderStroke
                            )
                        }

                        // 5. Precision aviation vernier ticks
                        val tickList = scale.ticks
                        for (idx in tickList.indices) {
                            val t = tickList[idx].toFloat() / maxScaleF
                            val tx = pX + usableW * t
                            drawLine(
                                color = onSurfaceVariant.copy(alpha = if (isDark) 0.48f else 0.40f),
                                start = Offset(tx, tickTop),
                                end = Offset(tx, tickTop + majorTickH),
                                strokeWidth = majorTickStrokePx,
                                cap = StrokeCap.Round
                            )
                            if (idx < tickList.lastIndex) {
                                val nextT = tickList[idx + 1].toFloat() / maxScaleF
                                for (sub in 1..3) {
                                    val st = t + (nextT - t) * (sub / 4f)
                                    val sx = pX + usableW * st
                                    drawLine(
                                        color = onSurfaceVariant.copy(alpha = if (isDark) 0.20f else 0.16f),
                                        start = Offset(sx, tickTop),
                                        end = Offset(sx, tickTop + minorTickH),
                                        strokeWidth = minorTickStrokePx,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }
                }
        )

        // Subtle "中位带" crown label centered above the median peak (hides when callout is nearby)
        if (crownAlpha > 0.02f) {
            Text(
                text = stringResource(R.string.timeline_median_crown),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = medianColor,
                maxLines = 1,
                modifier = Modifier
                    .onSizeChanged { crownWidthPx = it.width }
                    .graphicsLayer {
                        val half = crownWidthPx / 2f
                        translationX = (medianCenterXPx - half).coerceIn(0f, (totalWidthPx - crownWidthPx).coerceAtLeast(0f))
                        translationY = 14.dp.toPx()
                        alpha = crownAlpha * 0.92f
                    }
            )
        }

        // Floating frosted callout pill tracking the marker in GPU transform space
        if (durationMinutes != null) {
            Surface(
                shape = CircleShape,
                color = calloutBg,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .onSizeChanged { pillWidthPx = it.width }
                    .graphicsLayer {
                        val liveX = padPx + usableWPx * animatedRatioProvider().coerceIn(0f, 1f)
                        translationX = (liveX - pillWidthPx / 2f)
                            .coerceIn(0f, (totalWidthPx - pillWidthPx).coerceAtLeast(0f))
                        translationY = 1.dp.toPx()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(accent, CircleShape)
                    )
                    Text(
                        text = stringResource(R.string.timeline_callout_fmt, durationMinutes),
                        style = MonoReadoutStyle.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawMarkerBead(
    center: Offset,
    accent: Color,
    phase: Float
) {
    val minR = 7.dp.toPx()
    val maxR = 22.dp.toPx()
    for (offset in floatArrayOf(0f, 0.5f)) {
        val p = (phase + offset) % 1f
        val r = minR + (maxR - minR) * p
        val a = (1f - p) * (1f - p) * 0.44f
        drawCircle(
            color = accent.copy(alpha = a),
            radius = r,
            center = center,
            style = Stroke(width = 1.3.dp.toPx())
        )
    }
    drawCircle(
        color = accent.copy(alpha = 0.28f),
        radius = 12.dp.toPx(),
        center = center
    )
    drawCircle(
        color = Color.White,
        radius = 7.dp.toPx(),
        center = center
    )
    drawCircle(
        color = accent,
        radius = 4.6.dp.toPx(),
        center = center
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.85f),
        radius = 1.4.dp.toPx(),
        center = Offset(center.x - 1.5.dp.toPx(), center.y - 1.5.dp.toPx())
    )
}

@Composable
private fun ScaleLabelsRow(
    scale: TimelineScale,
    padX: androidx.compose.ui.unit.Dp,
    labelColor: Color
) {
    val density = LocalDensity.current
    val maxScaleF = scale.maxMinutes.toFloat()
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(16.dp)
    ) {
        val totalW = with(density) { maxWidth.toPx() }
        val padPx = with(density) { padX.toPx() }
        val usableW = (totalW - padPx * 2f).coerceAtLeast(1f)
        scale.ticks.forEachIndexed { idx, value ->
            val text = if (idx == scale.ticks.lastIndex && scale.showPlusOnLast) "${value}+" else value.toString()
            val anchorX = padPx + usableW * (value.toFloat() / maxScaleF)
            var labelW by remember(text) { mutableIntStateOf(0) }
            Text(
                text = text,
                style = MonoReadoutStyle.copy(fontSize = 10.sp),
                color = labelColor,
                maxLines = 1,
                modifier = Modifier
                    .onSizeChanged { labelW = it.width }
                    .graphicsLayer {
                        val rawX = when (idx) {
                            0 -> (anchorX - labelW * 0.25f).coerceAtLeast(0f)
                            scale.ticks.lastIndex -> (anchorX - labelW * 0.75f).coerceAtMost((totalW - labelW).coerceAtLeast(0f))
                            else -> (anchorX - labelW / 2f).coerceIn(0f, (totalW - labelW).coerceAtLeast(0f))
                        }
                        translationX = rawX
                    }
            )
        }
    }
}

@Composable
private fun TimelineLegendTile(
    dotColor: Color,
    label: String,
    value: String,
    valueColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = scheme.onSurface.copy(alpha = if (isDark) 0.065f else 0.045f),
        border = BorderStroke(0.8.dp, scheme.onSurface.copy(alpha = if (isDark) 0.11f else 0.08f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(dotColor, CircleShape)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = LocalFlightLogColors.current.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MonoReadoutStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
