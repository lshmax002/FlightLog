package com.example.ui.components

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import com.example.ui.theme.MonoReadoutStyle
import com.example.ui.theme.RocketAuroraCyan
import com.example.ui.theme.RocketAuroraViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Visual phase of the encryption vault seal animation.
 */
enum class EncryptionVisualPhase {
    ENCRYPTING,
    COMPLETED
}

private data class CipherMote(
    val orbitRadiusFrac: Float,
    val baseAngleRad: Float,
    val angularSpeed: Float,
    val wobbleAmpFrac: Float,
    val wobbleFreq: Float,
    val wobblePhase: Float,
    val sizeDp: Float,
    val isStar: Boolean,
    val tintIndex: Int,
    val ellipticalRatio: Float,
    val tiltRad: Float,
    val tiltCos: Float,
    val tiltSin: Float,
    val spiralTwistRad: Float,
    val tailRad: Float
)

private const val CIPHER_MOTE_COUNT = 26
private const val HEX_TICK_COUNT = 48
private const val BURST_RAY_COUNT = 12
private const val GOLDEN_ANGLE_RAD = 2.39996323f

// Precomputed unit vectors for starburst rays, dual hexagons, and outer dial ticks (zero draw-phase allocs)
private val BURST_COS = FloatArray(BURST_RAY_COUNT) { i ->
    cos((i * (2.0 * PI / BURST_RAY_COUNT)) - PI / 2.0).toFloat()
}
private val BURST_SIN = FloatArray(BURST_RAY_COUNT) { i ->
    sin((i * (2.0 * PI / BURST_RAY_COUNT)) - PI / 2.0).toFloat()
}
private val HEX_COS = FloatArray(6) { i -> cos((i * 60.0 - 90.0) * (PI / 180.0)).toFloat() }
private val HEX_SIN = FloatArray(6) { i -> sin((i * 60.0 - 90.0) * (PI / 180.0)).toFloat() }
private val TICK_COS = FloatArray(HEX_TICK_COUNT) { i ->
    cos((i * (2.0 * PI / HEX_TICK_COUNT)) - PI / 2.0).toFloat()
}
private val TICK_SIN = FloatArray(HEX_TICK_COUNT) { i ->
    sin((i * (2.0 * PI / HEX_TICK_COUNT)) - PI / 2.0).toFloat()
}

private val CIPHER_MOTES: List<CipherMote> = List(CIPHER_MOTE_COUNT) { idx ->
    val t = idx.toFloat() / CIPHER_MOTE_COUNT.toFloat()
    val angle = (idx * GOLDEN_ANGLE_RAD) % (2f * PI.toFloat())
    val direction = if (idx % 2 == 0) 1f else -1f
    val tilt = ((idx % 6) - 2.5f) * 0.28f
    CipherMote(
        orbitRadiusFrac = 0.56f + (idx % 6) * 0.072f,
        baseAngleRad = angle,
        angularSpeed = direction * (0.44f + (idx % 4) * 0.16f),
        wobbleAmpFrac = 0.022f + (idx % 3) * 0.015f,
        wobbleFreq = 1.4f + (idx % 4) * 0.42f,
        wobblePhase = t * 6.283f,
        sizeDp = if (idx % 3 == 0) 4.6f else 2.5f,
        isStar = idx % 3 == 0,
        tintIndex = idx % 4,
        ellipticalRatio = 0.72f + (idx % 4) * 0.085f,
        tiltRad = tilt,
        tiltCos = cos(tilt),
        tiltSin = sin(tilt),
        spiralTwistRad = direction * (1.05f + (idx % 3) * 0.42f),
        tailRad = direction * -(0.22f + (idx % 3) * 0.09f)
    )
}

private fun formatPseudoHexStream(step: Int): String {
    val chars = "0123456789ABCDEF"
    val sb = StringBuilder(19)
    var x = (step * 0x45D9F3B) xor 0x27D4EB2D
    for (i in 0 until 16) {
        if (i == 4 || i == 8 || i == 12) sb.append(' ')
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        sb.append(chars[(x ushr (i and 7)) and 0x0F])
    }
    return sb.toString()
}

/**
 * Gorgeous, 60/120Hz zero-allocation Quantum Vault Seal encryption animation.
 * - Plays for at least 2 seconds and continues smoothly until real background encryption finishes.
 * - Features dual counter-rotating hexagonal lattices, aurora sweep rings, 26 orbiting ribbon-trail
 *   light motes, a traveling sheen progress bar, and a converging starburst seal on completion.
 * - Adapts with crisp contrast to both pure-black Dark and pure-white Light themes.
 */
@Composable
fun EncryptionVaultAnimationPanel(
    phase: EncryptionVisualPhase,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val extended = LocalFlightLogColors.current
    val isDark = extended.isDark
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    val prismCyan = remember(isDark, secondary) {
        if (isDark) RocketAuroraCyan else lerp(primary, RocketAuroraCyan, 0.38f)
    }
    val prismViolet = remember(isDark, primary) {
        if (isDark) RocketAuroraViolet else lerp(primary, RocketAuroraViolet, 0.48f)
    }

    val isCompleted = phase == EncryptionVisualPhase.COMPLETED

    // Stage cadence aligned to >= 2000ms minimum duration:
    // 0 (0–680ms): derive master key
    // 1 (680–1380ms): double-layer envelope seal
    // 2 (1380ms–real finish): hardware key verification (runs smoothly however long crypto takes)
    var activeStage by remember { mutableIntStateOf(0) }
    var hexTick by remember { mutableIntStateOf(0) }
    var timeSec by remember { mutableFloatStateOf(0f) }

    // Continuous smooth animation clock read strictly inside draw lambdas (0 recompositions/frame)
    val infinite = rememberInfiniteTransition(label = "encrypt_vault_ambient")
    val outerSpinState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6_400, easing = LinearEasing)),
        label = "encrypt_outer_spin"
    )
    val midSpinState = infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(4_800, easing = LinearEasing)),
        label = "encrypt_mid_spin"
    )
    val pulseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_450, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "encrypt_pulse"
    )
    val sweepShiningState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_950, easing = LinearEasing)),
        label = "encrypt_sweep"
    )
    val barShimmerState = infinite.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(tween(1_500, easing = LinearEasing)),
        label = "encrypt_bar_shimmer"
    )

    // Smooth completion choreography: ribbons spiral in -> soft flash -> dual shockwave -> spring pop
    val sealProgress = remember { Animatable(0f) }
    val shockwave = remember { Animatable(0f) }
    val sealFlash = remember { Animatable(0f) }
    val coreScale = remember { Animatable(0.88f) }

    LaunchedEffect(phase) {
        if (phase == EncryptionVisualPhase.ENCRYPTING) {
            sealProgress.snapTo(0f)
            shockwave.snapTo(0f)
            sealFlash.snapTo(0f)
            coreScale.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow))
            var elapsedMs = 0L
            while (true) {
                delay(80L)
                elapsedMs += 80L
                hexTick += 1
                timeSec = elapsedMs / 1_000f
                val nextStage = when {
                    elapsedMs < 680L -> 0
                    elapsedMs < 1_380L -> 1
                    else -> 2
                }
                if (nextStage != activeStage) activeStage = nextStage
            }
        } else {
            activeStage = 3
            launch {
                sealProgress.animateTo(1f, tween(480, easing = FlightMotion.EmphasizedDecelerate))
            }
            launch {
                delay(110L)
                sealFlash.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
                sealFlash.animateTo(0f, tween(440, easing = FastOutSlowInEasing))
            }
            launch {
                delay(100L)
                shockwave.animateTo(1f, tween(740, easing = LinearEasing))
            }
            launch {
                coreScale.animateTo(1.14f, spring(dampingRatio = 0.44f, stiffness = Spring.StiffnessMedium))
                coreScale.animateTo(1.0f, spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessLow))
            }
        }
    }

    val targetProgress = when (activeStage) {
        0 -> 0.30f
        1 -> 0.64f
        2 -> 0.90f
        else -> 1.0f
    }
    val smoothProgressState = animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
        label = "encrypt_progress_bar"
    )

    val activeAccent by animateColorAsState(
        targetValue = if (isCompleted) tertiary else primary,
        animationSpec = tween(380, easing = FastOutSlowInEasing),
        label = "encrypt_accent"
    )

    val canvasSizeDp = if (compact) 210.dp else 248.dp
    val coreSizeDp = if (compact) 70.dp else 82.dp
    val encryptCd = stringResource(R.string.encrypt_anim_cd)

    val stageMessage = stringResource(
        when (activeStage) {
            0 -> R.string.encrypt_anim_stage_derive
            1 -> R.string.encrypt_anim_stage_seal
            2 -> R.string.encrypt_anim_stage_verify
            else -> R.string.encrypt_anim_stage_done
        }
    )
    val stageBadge = stringResource(
        when (activeStage) {
            0 -> R.string.encrypt_anim_badge_derive
            1 -> R.string.encrypt_anim_badge_seal
            2 -> R.string.encrypt_anim_badge_verify
            else -> R.string.encrypt_anim_badge_done
        }
    )
    val hexReadout = remember(hexTick, isCompleted) {
        if (isCompleted) "AES-256 · SEALED" else formatPseudoHexStream(hexTick)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = encryptCd }
            .testTag("encryption_vault_animation"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Luminous status pill
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(activeAccent.copy(alpha = if (isDark) 0.16f else 0.11f))
                .border(
                    width = 1.dp,
                    color = activeAccent.copy(alpha = if (isDark) 0.48f else 0.36f),
                    shape = RoundedCornerShape(999.dp)
                )
                .padding(horizontal = 14.dp, vertical = 5.dp)
        ) {
            AnimatedContent(
                targetState = stageBadge,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                label = "encrypt_badge_text"
            ) { label ->
                Text(
                    text = label,
                    style = MonoReadoutStyle.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.25.sp
                    ),
                    color = activeAccent,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(if (compact) 12.dp else 20.dp))

        // Main quantum astrolabe cipher canvas + floating liquid-glass core
        Box(
            modifier = Modifier.size(canvasSizeDp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        val c = Offset(w * 0.5f, h * 0.5f)
                        val maxR = minOf(w, h) * 0.485f
                        val outerR = maxR * 0.96f
                        val midOuterR = maxR * 0.77f
                        val midInnerR = maxR * 0.64f
                        val innerR = maxR * 0.49f
                        val starPath = Path()
                        val hexPath = Path()
                        val strokeThin = Stroke(width = 1.05.dp.toPx(), cap = StrokeCap.Round)
                        val strokeArc = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                        val strokeArcBold = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                        val strokeHexOuter = Stroke(width = 1.35.dp.toPx(), cap = StrokeCap.Round)
                        val strokeHexInner = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round)
                        val strokeTrail = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)

                        val auraBrush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to prismCyan.copy(alpha = if (isDark) 0.30f else 0.16f),
                                0.42f to primary.copy(alpha = if (isDark) 0.24f else 0.14f),
                                0.76f to prismViolet.copy(alpha = if (isDark) 0.10f else 0.06f),
                                1.00f to Color.Transparent
                            ),
                            center = c,
                            radius = maxR * 1.14f
                        )
                        val doneAuraBrush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to tertiary.copy(alpha = if (isDark) 0.52f else 0.30f),
                                0.48f to prismCyan.copy(alpha = if (isDark) 0.22f else 0.12f),
                                1.00f to Color.Transparent
                            ),
                            center = c,
                            radius = maxR * 1.22f
                        )
                        val flashBrush = Brush.radialGradient(
                            colors = listOf(
                                (if (isDark) Color.White else tertiary).copy(alpha = 0.78f),
                                tertiary.copy(alpha = 0.32f),
                                Color.Transparent
                            ),
                            center = c,
                            radius = maxR * 0.92f
                        )
                        val outerSweepBrush = Brush.sweepGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Transparent,
                                0.28f to prismViolet.copy(alpha = 0.0f),
                                0.56f to prismViolet.copy(alpha = if (isDark) 0.78f else 0.62f),
                                0.76f to primary.copy(alpha = 0.96f),
                                0.92f to prismCyan.copy(alpha = 0.98f),
                                1.00f to Color.Transparent
                            ),
                            center = c
                        )
                        val innerSweepBrush = Brush.sweepGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Transparent,
                                0.48f to Color.Transparent,
                                0.72f to prismCyan.copy(alpha = 0.76f),
                                0.88f to tertiary.copy(alpha = 0.95f),
                                1.00f to Color.Transparent
                            ),
                            center = c
                        )
                        val starCoreColor = if (isDark) Color.White else primary

                        val buildHex = { radius: Float ->
                            hexPath.reset()
                            for (i in 0 until 6) {
                                val px = c.x + HEX_COS[i] * radius
                                val py = c.y + HEX_SIN[i] * radius
                                if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
                            }
                            hexPath.close()
                        }

                        onDrawBehind {
                            val seal = sealProgress.value
                            val wave = shockwave.value
                            val flash = sealFlash.value
                            val breathe = pulseState.value
                            val liveSpin = outerSpinState.value
                            val revSpin = midSpinState.value
                            val sweepPhase = sweepShiningState.value
                            val tSec = timeSec + (liveSpin / 360f) * 6.4f

                            // 1. Multi-stop aurora nebula glow
                            drawCircle(
                                brush = auraBrush,
                                radius = maxR * (0.96f + breathe * 0.16f),
                                center = c,
                                alpha = (1f - seal * 0.62f).coerceIn(0f, 1f)
                            )
                            if (seal > 0.01f) {
                                drawCircle(
                                    brush = doneAuraBrush,
                                    radius = maxR * (0.94f + wave * 0.26f),
                                    center = c,
                                    alpha = seal.coerceIn(0f, 1f)
                                )
                            }

                            val ringTint = lerp(primary, tertiary, seal)

                            // 2. Subtle structural concentric hairlines
                            drawCircle(
                                color = ringTint.copy(alpha = if (isDark) 0.18f else 0.15f),
                                radius = outerR,
                                center = c,
                                style = strokeThin
                            )
                            drawCircle(
                                color = lerp(prismCyan, tertiary, seal).copy(alpha = if (isDark) 0.15f else 0.14f),
                                radius = innerR,
                                center = c,
                                style = strokeThin
                            )

                            // 3. 48 engraved precision dial ticks with sweeping light wave
                            for (i in 0 until HEX_TICK_COUNT) {
                                val cosA = TICK_COS[i]
                                val sinA = TICK_SIN[i]
                                val isMajor = i % 4 == 0
                                val waveIndex = ((i.toFloat() / HEX_TICK_COUNT) - sweepPhase + 1f) % 1f
                                val lit = (1f - (waveIndex * 4.5f)).coerceIn(0f, 1f)
                                val tickLen = (if (isMajor) 7.5.dp.toPx() else 3.6.dp.toPx()) + lit * 2.6.dp.toPx()
                                val rIn = outerR - tickLen
                                val baseColor = if (isDark) Color.White.copy(alpha = 0.16f) else onSurface.copy(alpha = 0.13f)
                                val waveTint = lerp(prismViolet, prismCyan, lit)
                                val tickColor = lerp(
                                    baseColor,
                                    lerp(waveTint, tertiary, seal),
                                    (lit * 0.92f + seal * 0.65f).coerceIn(0f, 1f)
                                )
                                drawLine(
                                    color = tickColor.copy(alpha = (0.24f + lit * 0.70f + seal * 0.25f).coerceIn(0f, 1f)),
                                    start = Offset(c.x + cosA * rIn, c.y + sinA * rIn),
                                    end = Offset(c.x + cosA * outerR, c.y + sinA * outerR),
                                    strokeWidth = if (isMajor) 1.55.dp.toPx() else 0.9.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }

                            // 4. Counter-rotating prismatic aurora comet arcs
                            if (seal < 0.98f) {
                                val arcAlpha = (1f - seal * 0.85f).coerceIn(0f, 1f)
                                rotate(degrees = liveSpin, pivot = c) {
                                    drawCircle(
                                        brush = outerSweepBrush,
                                        radius = outerR,
                                        center = c,
                                        alpha = arcAlpha,
                                        style = strokeArcBold
                                    )
                                }
                                rotate(degrees = revSpin * 1.15f, pivot = c) {
                                    drawCircle(
                                        brush = innerSweepBrush,
                                        radius = innerR,
                                        center = c,
                                        alpha = arcAlpha * 0.94f,
                                        style = strokeArc
                                    )
                                }
                            } else {
                                drawCircle(
                                    color = tertiary.copy(alpha = 0.82f),
                                    radius = outerR,
                                    center = c,
                                    style = strokeArc
                                )
                            }

                            // 5. Dual counter-rotating crystalline hexagonal vault lattices
                            val hexOuterRot = revSpin * 0.34f * (1f - seal)
                            val hexInnerRot = (liveSpin * 0.42f + 30f) * (1f - seal)
                            val hexOuterScale = 1f - seal * 0.12f + breathe * 0.025f * (1f - seal)
                            val hexInnerScale = 1f - seal * 0.06f - breathe * 0.02f * (1f - seal)

                            rotate(degrees = hexOuterRot, pivot = c) {
                                val r = midOuterR * hexOuterScale
                                buildHex(r)
                                drawPath(
                                    path = hexPath,
                                    color = lerp(primary, tertiary, seal).copy(alpha = (if (isDark) 0.38f else 0.30f) + seal * 0.28f),
                                    style = strokeHexOuter
                                )
                                for (i in 0 until 6) {
                                    val vx = c.x + HEX_COS[i] * r
                                    val vy = c.y + HEX_SIN[i] * r
                                    val nodeCol = lerp(prismCyan, tertiary, seal)
                                    drawCircle(
                                        color = nodeCol.copy(alpha = 0.28f),
                                        radius = (4.6f + breathe * 1.4f).dp.toPx(),
                                        center = Offset(vx, vy)
                                    )
                                    drawCircle(
                                        color = lerp(nodeCol, starCoreColor, if (isDark) 0.45f else 0.05f),
                                        radius = (2.1f + breathe * 0.7f).dp.toPx(),
                                        center = Offset(vx, vy)
                                    )
                                }
                            }

                            rotate(degrees = hexInnerRot, pivot = c) {
                                val r = midInnerR * hexInnerScale
                                buildHex(r)
                                drawPath(
                                    path = hexPath,
                                    color = lerp(prismViolet, tertiary, seal).copy(alpha = (if (isDark) 0.32f else 0.25f) + seal * 0.22f),
                                    style = strokeHexInner
                                )
                            }

                            // 6. 26 orbiting luminous cipher motes with silky ribbon trails converging on seal
                            val convergeEase = seal.pow(1.6f)
                            for (i in CIPHER_MOTES.indices) {
                                val m = CIPHER_MOTES[i]
                                val baseR = maxR * m.orbitRadiusFrac +
                                    sin(tSec * m.wobbleFreq + m.wobblePhase) * (maxR * m.wobbleAmpFrac)
                                val r = baseR * (1f - convergeEase * 0.88f)
                                val angle = m.baseAngleRad +
                                    tSec * m.angularSpeed * (1f - convergeEase * 0.25f) +
                                    m.spiralTwistRad * convergeEase

                                val lx = cos(angle) * r
                                val ly = sin(angle) * r * m.ellipticalRatio
                                val px = c.x + lx * m.tiltCos - ly * m.tiltSin
                                val py = c.y + lx * m.tiltSin + ly * m.tiltCos

                                // Ribbon tail trailing along orbital arc
                                val tailAngle = angle + m.tailRad * (1f + convergeEase * 0.9f)
                                val tailR = r * (1f + convergeEase * 0.14f)
                                val tlx = cos(tailAngle) * tailR
                                val tly = sin(tailAngle) * tailR * m.ellipticalRatio
                                val tx = c.x + tlx * m.tiltCos - tly * m.tiltSin
                                val ty = c.y + tlx * m.tiltSin + tly * m.tiltCos

                                val moteBase = when (m.tintIndex) {
                                    0 -> primary
                                    1 -> prismCyan
                                    2 -> prismViolet
                                    else -> tertiary
                                }
                                val moteColor = lerp(moteBase, if (isDark) starCoreColor else tertiary, seal * 0.62f)
                                val moteAlpha = ((0.55f + 0.45f * sin(tSec * 2.8f + m.wobblePhase)) * (1f - seal * 0.78f))
                                    .coerceIn(0f, 1f)
                                if (moteAlpha > 0.02f) {
                                    // Tapered ribbon wake
                                    drawLine(
                                        color = moteColor.copy(alpha = moteAlpha * (if (isDark) 0.42f else 0.30f)),
                                        start = Offset(tx, ty),
                                        end = Offset(px, py),
                                        strokeWidth = strokeTrail.width * (0.7f + (if (m.isStar) 0.5f else 0f)),
                                        cap = StrokeCap.Round
                                    )
                                    val sizePx = m.sizeDp.dp.toPx() * (1f - convergeEase * 0.32f)
                                    // Soft glow bloom
                                    drawCircle(
                                        color = moteColor.copy(alpha = moteAlpha * (if (isDark) 0.34f else 0.22f)),
                                        radius = sizePx * 2.15f,
                                        center = Offset(px, py)
                                    )
                                    if (m.isStar) {
                                        drawFourPointStar(
                                            path = starPath,
                                            center = Offset(px, py),
                                            outerRadius = sizePx * 1.18f,
                                            color = lerp(moteColor, starCoreColor, if (isDark) 0.50f else 0.12f)
                                                .copy(alpha = moteAlpha)
                                        )
                                    } else {
                                        drawCircle(
                                            color = lerp(moteColor, starCoreColor, if (isDark) 0.42f else 0.0f)
                                                .copy(alpha = moteAlpha),
                                            radius = sizePx * 0.74f,
                                            center = Offset(px, py)
                                        )
                                    }
                                }
                            }

                            // 7. Completion radiant flash + dual expanding shockwave + 12-ray starburst bloom
                            if (flash > 0.01f) {
                                drawCircle(
                                    brush = flashBrush,
                                    radius = maxR * (0.52f + flash * 0.38f),
                                    center = c,
                                    alpha = flash * (if (isDark) 0.72f else 0.54f)
                                )
                            }
                            if (wave > 0.005f) {
                                val e1 = 1f - (1f - wave).pow(2.5f)
                                val a1 = (1f - wave).coerceIn(0f, 1f)
                                drawCircle(
                                    color = tertiary.copy(alpha = a1 * 0.85f),
                                    radius = innerR * 0.62f + (maxR * 0.60f) * e1,
                                    center = c,
                                    style = Stroke(width = (3.6f * (1f - wave * 0.72f)).dp.toPx())
                                )
                                val wave2 = ((wave - 0.14f) / 0.86f).coerceIn(0f, 1f)
                                if (wave2 > 0.01f) {
                                    val e2 = 1f - (1f - wave2).pow(2.1f)
                                    drawCircle(
                                        color = prismCyan.copy(alpha = (1f - wave2) * 0.62f),
                                        radius = innerR * 0.52f + (maxR * 0.54f) * e2,
                                        center = c,
                                        style = Stroke(width = 1.8.dp.toPx())
                                    )
                                }
                                drawStarburstRays(c, innerR * 0.78f, maxR * 1.08f, wave, lerp(prismCyan, tertiary, wave), starPath)
                            }
                        }
                    }
            )

            // Central liquid-glass lock medallion with spring breathing & optical specular rim
            val glassTint = if (isCompleted) {
                tertiary.copy(alpha = if (isDark) 0.30f else 0.18f)
            } else {
                primary.copy(alpha = if (isDark) 0.24f else 0.14f)
            }
            Box(
                modifier = Modifier
                    .size(coreSizeDp)
                    .graphicsLayer {
                        val s = coreScale.value * (if (isCompleted) 1f else 0.985f + pulseState.value * 0.035f)
                        scaleX = s
                        scaleY = s
                    }
                    .liquidGlass(
                        shape = CircleShape,
                        tier = LiquidGlassTier.KEY,
                        tint = glassTint,
                        borderColor = activeAccent.copy(alpha = if (isDark) 0.68f else 0.54f),
                        borderWidth = 1.6.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = isCompleted,
                    transitionSpec = {
                        (scaleIn(spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium), initialScale = 0.38f) +
                            fadeIn(tween(180))) togetherWith
                            (scaleOut(tween(140), targetScale = 0.5f) + fadeOut(tween(120)))
                    },
                    label = "encrypt_core_icon"
                ) { done ->
                    Icon(
                        imageVector = if (done) Icons.Rounded.Check else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (done) tertiary else activeAccent,
                        modifier = Modifier.size(if (compact) 31.dp else 36.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(if (compact) 12.dp else 18.dp))

        // Title
        AnimatedContent(
            targetState = isCompleted,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "encrypt_title_swap"
        ) { done ->
            Text(
                text = stringResource(if (done) R.string.encrypt_anim_title_done else R.string.encrypt_anim_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = onSurface,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Live stage subtitle
        AnimatedContent(
            targetState = stageMessage,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(160)) },
            label = "encrypt_stage_msg"
        ) { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3 stage indicator beads
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (idx in 0..2) {
                val beadDone = activeStage > idx || isCompleted
                val beadCurrent = activeStage == idx && !isCompleted
                val beadColor by animateColorAsState(
                    targetValue = when {
                        beadDone -> tertiary
                        beadCurrent -> primary
                        else -> if (isDark) Color.White.copy(alpha = 0.22f) else onSurface.copy(alpha = 0.16f)
                    },
                    animationSpec = tween(260),
                    label = "encrypt_stage_bead_$idx"
                )
                Box(
                    modifier = Modifier
                        .size(
                            width = if (beadCurrent) 22.dp else 7.dp,
                            height = 7.dp
                        )
                        .clip(CircleShape)
                        .background(beadColor)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Sleek gradient progress rail with continuously gliding luminous highlight
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 264.dp)
                .height(6.5.dp)
                .clip(RoundedCornerShape(999.dp))
                .drawWithCache {
                    val railBg = if (isDark) Color.White.copy(alpha = 0.10f) else onSurface.copy(alpha = 0.08f)
                    val corner = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                    val barPath = Path()
                    val barBrush = Brush.horizontalGradient(
                        colors = listOf(prismViolet, primary, prismCyan, tertiary)
                    )
                    val sheenColor = if (isDark) Color.White.copy(alpha = 0.56f) else Color.White.copy(alpha = 0.72f)
                    onDrawBehind {
                        drawRoundRect(color = railBg, size = size, cornerRadius = corner)
                        val fillW = (size.width * smoothProgressState.value).coerceIn(0f, size.width)
                        if (fillW > 1f) {
                            barPath.reset()
                            barPath.addRoundRect(
                                androidx.compose.ui.geometry.RoundRect(
                                    left = 0f,
                                    top = 0f,
                                    right = fillW,
                                    bottom = size.height,
                                    cornerRadius = corner
                                )
                            )
                            clipPath(barPath) {
                                drawRect(brush = barBrush, size = Size(fillW, size.height))
                                if (!isCompleted) {
                                    val sheenW = size.width * 0.24f
                                    val sheenX = barShimmerState.value * size.width - sheenW * 0.5f
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(Color.Transparent, sheenColor, Color.Transparent),
                                            startX = sheenX,
                                            endX = sheenX + sheenW
                                        ),
                                        topLeft = Offset(sheenX, 0f),
                                        size = Size(sheenW, size.height)
                                    )
                                }
                            }
                        }
                    }
                }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Subtle live hex digest readout
        Text(
            text = hexReadout,
            style = MonoReadoutStyle.copy(
                fontSize = 11.5.sp,
                letterSpacing = 1.4.sp
            ),
            color = activeAccent.copy(alpha = if (isDark) 0.88f else 0.90f),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

private fun DrawScope.drawStarburstRays(
    center: Offset,
    startR: Float,
    endR: Float,
    wave: Float,
    color: Color,
    starPath: Path
) {
    val alpha = (1f - wave).coerceIn(0f, 1f)
    if (alpha <= 0.02f) return
    val eased = 1f - (1f - wave).pow(2.2f)
    val dist = startR + (endR - startR) * eased
    val starR = (3.8f * (1f - wave * 0.52f)).dp.toPx()
    for (i in 0 until BURST_RAY_COUNT) {
        val px = center.x + BURST_COS[i] * dist
        val py = center.y + BURST_SIN[i] * dist
        drawFourPointStar(
            path = starPath,
            center = Offset(px, py),
            outerRadius = starR,
            color = color.copy(alpha = alpha * 0.92f)
        )
    }
}
