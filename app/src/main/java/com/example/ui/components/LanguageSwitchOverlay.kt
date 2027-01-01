package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppLanguage
import com.example.util.AppLocaleHelper
import com.example.util.LanguageTransitionPhase
import com.example.util.LanguageTransitionState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

private data class StarMote(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val twinklePhase: Float,
    val driftAmp: Float,
    val colorMix: Float
)

private val TRANSITION_MOTES: List<StarMote> = List(34) { idx ->
    val f = idx.toFloat()
    StarMote(
        xFrac = ((f * 0.6180339f + 0.13f) % 1f),
        yFrac = ((f * 0.3819660f + 0.27f) % 1f),
        radiusDp = 1.1f + ((idx * 17) % 10) * 0.26f,
        twinklePhase = f * 0.91f,
        driftAmp = 0.012f + ((idx * 7) % 5) * 0.004f,
        colorMix = ((idx * 23) % 10) / 10f
    )
}

/**
 * Full-screen cinematic curtain masking in-place runtime language switching.
 * Features distinct, rich visual identities for Dark (cosmic aurora & golden-cyan compass)
 * and Light (sunlit pearl skyglass & iridescent champagne blooms), while honoring Male/Female accents.
 */
@Composable
fun LanguageSwitchOverlay(
    state: LanguageTransitionState,
    onExitComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.phase == LanguageTransitionPhase.IDLE) return

    val isDark = state.isDark
    val isFemale = state.isFemale

    val coverAlpha = remember(state.startedAtMillis) {
        Animatable(if (state.phase == LanguageTransitionPhase.ENTERING) 0f else 1f)
    }
    // Reveal burst progress during EXITING (0 -> 1)
    val exitProgress = remember(state.startedAtMillis) { Animatable(0f) }
    // Sweeping emblem arc (0 -> 1)
    val ringProgress = remember(state.startedAtMillis) {
        Animatable(if (state.phase == LanguageTransitionPhase.ENTERING) 0f else 0.72f)
    }

    LaunchedEffect(state.phase, state.startedAtMillis) {
        when (state.phase) {
            LanguageTransitionPhase.ENTERING -> {
                coverAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
            }
            LanguageTransitionPhase.HOLDING -> {
                if (coverAlpha.value < 1f) coverAlpha.snapTo(1f)
                ringProgress.animateTo(
                    targetValue = 0.92f,
                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                )
            }
            LanguageTransitionPhase.EXITING -> {
                if (coverAlpha.value < 1f) coverAlpha.snapTo(1f)
                ringProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                )
                exitProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
                )
                onExitComplete()
            }
            LanguageTransitionPhase.IDLE -> Unit
        }
    }

    // Smooth entry progress for emblem arc when entering
    LaunchedEffect(state.startedAtMillis) {
        if (state.phase == LanguageTransitionPhase.ENTERING) {
            ringProgress.animateTo(
                targetValue = 0.68f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
    }

    // Safety fallback so overlay can never get stuck if Activity recreation stalls on an OEM ROM
    LaunchedEffect(state.phase, state.startedAtMillis) {
        if (state.phase == LanguageTransitionPhase.HOLDING) {
            delay(1_800L)
            AppLocaleHelper.beginLanguageTransitionExit()
        }
    }

    val infinite = rememberInfiniteTransition(label = "lang_switch_aura")
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9_000, easing = LinearEasing)),
        label = "lang_switch_orbit"
    )
    val shimmer by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2_400, easing = LinearEasing), RepeatMode.Restart),
        label = "lang_switch_shimmer"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "lang_switch_breathe"
    )

    // Curated dual-theme palettes (Dark Cosmos vs. Light Pearl Skyglass)
    val bgTop = when {
        isDark && isFemale -> Color(0xFF150A24)
        isDark -> Color(0xFF050A17)
        isFemale -> Color(0xFFFFF8FB)
        else -> Color(0xFFF6FAFF)
    }
    val bgMid = when {
        isDark && isFemale -> Color(0xFF28123F)
        isDark -> Color(0xFF0C1833)
        isFemale -> Color(0xFFFDECF4)
        else -> Color(0xFFE7F1FD)
    }
    val bgBottom = when {
        isDark && isFemale -> Color(0xFF120B21)
        isDark -> Color(0xFF071022)
        isFemale -> Color(0xFFF6E2EE)
        else -> Color(0xFFD9E9FB)
    }
    val primaryGlow = when {
        isDark && isFemale -> Color(0xFFFF88C2)
        isDark -> Color(0xFF60C8FF)
        isFemale -> Color(0xFFE866A0)
        else -> Color(0xFF3A82F6)
    }
    val secondaryGlow = when {
        isDark && isFemale -> Color(0xFFC084FC)
        isDark -> Color(0xFFF7C96B)
        isFemale -> Color(0xFFA78BFA)
        else -> Color(0xFF38BDF8)
    }
    val tertiaryGlow = when {
        isDark && isFemale -> Color(0xFFFDE68A)
        isDark -> Color(0xFF818CF8)
        isFemale -> Color(0xFFFDBA74)
        else -> Color(0xFF6366F1)
    }
    val textPrimary = if (isDark) Color(0xFFF8FAFF) else Color(0xFF12233F)
    val textSecondary = if (isDark) Color(0xFF9EB4D8) else Color(0xFF4F6688)
    val pillBg = if (isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.80f)
    val pillBorder = if (isDark) Color.White.copy(alpha = 0.22f) else primaryGlow.copy(alpha = 0.26f)

    val fromBadge = if (state.fromLanguage == AppLanguage.ZH_CN) "中" else "EN"
    val toBadge = if (state.toLanguage == AppLanguage.ZH_CN) "中" else "EN"
    val headingText = when (state.toLanguage) {
        AppLanguage.EN -> {
            if (state.phase == LanguageTransitionPhase.EXITING) "English · Ready"
            else "Switching to English"
        }
        AppLanguage.ZH_CN -> {
            if (state.phase == LanguageTransitionPhase.EXITING) "简体中文 · 已就绪"
            else "正在切换至简体中文"
        }
    }
    val subText = if (state.toLanguage == AppLanguage.EN) "Global interface updating…" else "全局界面同步中…"

    val exitT = exitProgress.value
    val masterAlpha = (coverAlpha.value * (1f - exitT * exitT)).coerceIn(0f, 1f)
    val contentScale = if (exitT > 0f) 1f + exitT * 0.08f else 0.94f + 0.06f * coverAlpha.value
    val ribbonPath = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("language_switch_overlay")
            .graphicsLayer {
                alpha = masterAlpha
                scaleX = 1f + exitT * 0.04f
                scaleY = 1f + exitT * 0.04f
            }
            // Swallow all touches while the curtain is active so rapid double-taps cannot race
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    while (true) {
                        val ev = awaitPointerEvent()
                        ev.changes.forEach { it.consume() }
                        if (ev.changes.none { it.pressed }) break
                    }
                }
            }
    ) {
        // Full-bleed Canvas backdrop: Dark Cosmos Aurora / Light Pearl Skyglass
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val minDim = minOf(w, h)
            val maxDim = maxOf(w, h)

            // 1. Base vertical atmosphere gradient
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(bgTop, bgMid, bgBottom)
                )
            )

            // 2. Soft drifting nebula / iridescent pearl aura blooms
            val bloom1Offset = Offset(
                cx + cos((orbitAngle * 0.5f) * PI / 180.0).toFloat() * minDim * 0.24f,
                cy - h * 0.16f + sin((orbitAngle * 0.7f) * PI / 180.0).toFloat() * minDim * 0.08f
            )
            val bloom2Offset = Offset(
                cx - cos((orbitAngle * 0.6f) * PI / 180.0).toFloat() * minDim * 0.26f,
                cy + h * 0.18f + cos((orbitAngle * 0.45f) * PI / 180.0).toFloat() * minDim * 0.09f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryGlow.copy(alpha = if (isDark) 0.34f else 0.24f), Color.Transparent),
                    center = bloom1Offset,
                    radius = maxDim * 0.52f
                ),
                center = bloom1Offset,
                radius = maxDim * 0.52f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryGlow.copy(alpha = if (isDark) 0.24f else 0.20f), Color.Transparent),
                    center = bloom2Offset,
                    radius = maxDim * 0.48f
                ),
                center = bloom2Offset,
                radius = maxDim * 0.48f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tertiaryGlow.copy(alpha = if (isDark) 0.20f else 0.15f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = minDim * (0.62f + 0.10f * breathe)
                ),
                center = Offset(cx, cy),
                radius = minDim * (0.62f + 0.10f * breathe)
            )

            // 3. Sweeping aurora silk ribbon (Dark) / diagonal prismatic glass sheen (Light)
            val sheenX = -w * 0.4f + shimmer * w * 1.8f
            ribbonPath.rewind()
            ribbonPath.moveTo(0f, h * 0.38f)
            ribbonPath.cubicTo(
                w * 0.30f, h * (0.28f + 0.06f * breathe),
                w * 0.65f, h * (0.58f - 0.05f * breathe),
                w, h * 0.42f
            )
            drawPath(
                path = ribbonPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        primaryGlow.copy(alpha = if (isDark) 0.28f else 0.18f),
                        secondaryGlow.copy(alpha = if (isDark) 0.24f else 0.16f),
                        Color.Transparent
                    ),
                    start = Offset(sheenX - w * 0.35f, 0f),
                    end = Offset(sheenX + w * 0.35f, h)
                ),
                style = Stroke(width = if (isDark) 46.dp.toPx() else 64.dp.toPx(), cap = StrokeCap.Round)
            )

            // 4. Diagonal prism light beam sweeping silently
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        (if (isDark) Color.White else Color.White).copy(alpha = if (isDark) 0.09f else 0.42f),
                        Color.Transparent
                    ),
                    start = Offset(sheenX - w * 0.28f, -h * 0.1f),
                    end = Offset(sheenX + w * 0.22f, h * 1.1f)
                ),
                start = Offset(sheenX - w * 0.28f, -h * 0.1f),
                end = Offset(sheenX + w * 0.22f, h * 1.1f),
                strokeWidth = if (isDark) 88.dp.toPx() else 120.dp.toPx()
            )

            // 5. Starfield / sunlit pearl bokeh motes
            TRANSITION_MOTES.forEach { mote ->
                val driftY = sin((shimmer * 2f * PI + mote.twinklePhase).toDouble()).toFloat() * mote.driftAmp * h
                val twinkle = 0.35f + 0.65f * ((sin((shimmer * 2f * PI * 1.5 + mote.twinklePhase * 2.1).toDouble()).toFloat() + 1f) * 0.5f)
                val mx = mote.xFrac * w
                val my = (mote.yFrac * h + driftY).coerceIn(0f, h)
                val moteColor = when {
                    mote.colorMix < 0.45f -> if (isDark) Color.White else Color.White
                    mote.colorMix < 0.78f -> primaryGlow
                    else -> secondaryGlow
                }
                val r = mote.radiusDp.dp.toPx() * (0.85f + 0.30f * twinkle)
                if (isDark) {
                    drawCircle(
                        color = moteColor.copy(alpha = twinkle * 0.85f),
                        radius = r,
                        center = Offset(mx, my)
                    )
                } else {
                    drawCircle(
                        color = moteColor.copy(alpha = twinkle * 0.46f),
                        radius = r * 2.4f,
                        center = Offset(mx, my)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = twinkle * 0.75f),
                        radius = r * 0.85f,
                        center = Offset(mx, my)
                    )
                }
            }

            // 6. Concentric celestial compass / orbital rings centered behind the emblem
            val baseR = minDim * 0.30f
            val expandScale = 1f + exitT * 0.65f
            val outerR = baseR * 1.38f * expandScale
            val innerR = baseR * 1.05f * expandScale

            drawCircle(
                color = (if (isDark) Color.White else primaryGlow).copy(alpha = if (isDark) 0.08f else 0.12f),
                radius = outerR,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx())
            )
            rotate(degrees = orbitAngle, pivot = Offset(cx, cy)) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            primaryGlow.copy(alpha = if (isDark) 0.85f else 0.65f),
                            secondaryGlow.copy(alpha = if (isDark) 0.90f else 0.55f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy)
                    ),
                    startAngle = -60f,
                    sweepAngle = 210f * ringProgress.value.coerceIn(0.15f, 1f),
                    useCenter = false,
                    topLeft = Offset(cx - innerR, cy - innerR),
                    size = Size(innerR * 2f, innerR * 2f),
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            // Counter-rotating fine outer ticks / arc
            rotate(degrees = -orbitAngle * 0.7f, pivot = Offset(cx, cy)) {
                drawArc(
                    color = secondaryGlow.copy(alpha = if (isDark) 0.48f else 0.36f),
                    startAngle = 110f,
                    sweepAngle = 115f,
                    useCenter = false,
                    topLeft = Offset(cx - outerR, cy - outerR),
                    size = Size(outerR * 2f, outerR * 2f),
                    style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // 7. Expanding shockwave ring on exit reveal
            if (exitT > 0.01f) {
                val shockR = minDim * (0.18f + exitT * 0.98f)
                drawCircle(
                    color = primaryGlow.copy(alpha = (1f - exitT) * (if (isDark) 0.58f else 0.42f)),
                    radius = shockR,
                    center = Offset(cx, cy),
                    style = Stroke(width = (3.5.dp.toPx() * (1f - exitT * 0.65f)).coerceAtLeast(0.8f))
                )
            }
        }

        // Center frosted glass bilingual emblem capsule
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    scaleX = contentScale
                    scaleY = contentScale
                }
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(pillBg)
                    .border(1.dp, pillBorder, RoundedCornerShape(999.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background((if (isDark) Color.White else primaryGlow).copy(alpha = if (isDark) 0.12f else 0.10f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = fromBadge,
                            color = textSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    // Animated directional beam dot
                    Canvas(modifier = Modifier.width(34.dp).height(14.dp)) {
                        val y = size.height * 0.5f
                        drawLine(
                            color = textSecondary.copy(alpha = 0.35f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        val dotX = size.width * ringProgress.value.coerceIn(0f, 1f)
                        drawCircle(
                            color = primaryGlow,
                            radius = 3.4.dp.toPx(),
                            center = Offset(dotX, y)
                        )
                        drawCircle(
                            color = secondaryGlow.copy(alpha = 0.45f),
                            radius = 6.2.dp.toPx(),
                            center = Offset(dotX, y)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(primaryGlow, secondaryGlow)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = toBadge,
                            color = if (isDark) Color(0xFF071122) else Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = headingText,
                color = textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = subText,
                color = textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.15.sp,
                maxLines = 1
            )
        }
    }
}
