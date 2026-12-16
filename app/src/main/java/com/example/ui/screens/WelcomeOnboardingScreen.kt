package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.EntryConstraints
import com.example.ui.components.AppIcons
import com.example.ui.components.FlightMotion
import com.example.ui.components.TactileIconButton
import com.example.ui.components.drawFourPointStar
import com.example.ui.components.performConfirmHaptic
import com.example.ui.components.performTapHaptic
import com.example.ui.components.pressScale
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoReadoutStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// (xFrac, yFrac, radiusDp, phaseRad) — 14 twinkling horizon stars
private val WELCOME_STARS = floatArrayOf(
    0.10f, 0.12f, 1.4f, 0.2f,
    0.24f, 0.08f, 1.1f, 1.4f,
    0.42f, 0.06f, 0.9f, 2.5f,
    0.66f, 0.09f, 1.3f, 0.8f,
    0.85f, 0.13f, 1.6f, 3.1f,
    0.16f, 0.26f, 1.2f, 4.0f,
    0.31f, 0.22f, 1.0f, 5.2f,
    0.76f, 0.24f, 1.4f, 1.9f,
    0.90f, 0.29f, 1.1f, 4.6f,
    0.09f, 0.42f, 1.0f, 2.2f,
    0.88f, 0.46f, 1.2f, 5.6f,
    0.22f, 0.56f, 0.9f, 3.4f,
    0.78f, 0.58f, 1.0f, 0.6f,
    0.50f, 0.15f, 1.3f, 2.9f
)

private val WELCOME_BURST_TRIG = FloatArray(24).also { arr ->
    for (i in 0 until 12) {
        val rad = (i * 30.0 - 90.0) * (PI / 180.0)
        arr[i * 2] = cos(rad).toFloat()
        arr[i * 2 + 1] = sin(rad).toFloat()
    }
}

/**
 * First-launch animated aviation welcome screen that introduces the app,
 * asks for the user's preferred nickname, and launches into the main cockpit.
 */
@Composable
fun WelcomeOnboardingScreen(
    onComplete: (nickname: String) -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val extended = LocalFlightLogColors.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val bg = MaterialTheme.colorScheme.background
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val onBackground = MaterialTheme.colorScheme.onBackground

    var nickname by rememberSaveable { mutableStateOf("") }
    var isLaunching by remember { mutableStateOf(false) }

    // Choreographed entrance animations
    val emblemScale = remember { Animatable(0.45f) }
    val emblemAlpha = remember { Animatable(0f) }
    val burstAnim = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val cardAlpha = remember { Animatable(0f) }
    val launchAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            emblemAlpha.animateTo(1f, tween(420, easing = FlightMotion.EmphasizedDecelerate))
        }
        launch {
            emblemScale.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessLow))
        }
        launch {
            delay(140L)
            burstAnim.animateTo(1f, tween(760, easing = LinearEasing))
        }
        launch {
            delay(220L)
            textAlpha.animateTo(1f, tween(460, easing = FlightMotion.EmphasizedDecelerate))
        }
        launch {
            delay(400L)
            cardAlpha.animateTo(1f, tween(480, easing = FlightMotion.EmphasizedDecelerate))
        }
    }

    // Continuous ambient orbit & gentle float (read strictly in draw/graphicsLayer)
    val infinite = rememberInfiniteTransition(label = "welcome_ambient")
    val orbitAngleState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(22_000, easing = LinearEasing), RepeatMode.Restart),
        label = "welcome_orbit"
    )
    val bobState = infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2_400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "welcome_bob"
    )

    val bgBrush = remember(bg, surfaceVariant, extended.isDark) {
        Brush.verticalGradient(
            listOf(bg, surfaceVariant.copy(alpha = if (extended.isDark) 0.50f else 0.78f), bg)
        )
    }
    val scrimBrush = remember(bg, extended.isDark) {
        Brush.verticalGradient(
            listOf(
                bg.copy(alpha = if (extended.isDark) 0.56f else 0.72f),
                bg.copy(alpha = if (extended.isDark) 0.88f else 0.92f)
            )
        )
    }

    fun finish(nameToSave: String) {
        if (isLaunching) return
        isLaunching = true
        view.performConfirmHaptic()
        scope.launch {
            launchAnim.animateTo(1f, tween(420, easing = FlightMotion.EmphasizedAccelerate))
            onComplete(nameToSave)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .graphicsLayer {
                val lt = launchAnim.value
                alpha = (1f - lt).coerceIn(0f, 1f)
                val s = 1f + lt * 0.04f
                scaleX = s
                scaleY = s
            }
            .testTag("welcome_onboarding_screen"),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_auth_horizon_1797411347955),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = if (extended.isDark) 0.28f else 0.11f
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimBrush)
        )

        // Ambient starfield + concentric altitude rings + dual orbital sweep
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val anchor = Offset(size.width / 2f, size.height * 0.27f)
                    val baseR = size.minDimension * 0.24f
                    val glowR = (baseR * 2.2f).coerceAtLeast(1f)
                    val glowBrush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = if (extended.isDark) 0.34f else 0.20f), Color.Transparent),
                        center = anchor,
                        radius = glowR
                    )
                    val localCenter = Offset(size.width / 2f, size.height / 2f)
                    val tx = anchor.x - localCenter.x
                    val ty = anchor.y - localCenter.y
                    val sweepBrush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.68f to Color.Transparent,
                        0.92f to primary.copy(alpha = 0.50f),
                        1.0f to secondary.copy(alpha = 0.78f),
                        center = localCenter
                    )
                    val ringStroke = Stroke(width = 1.dp.toPx())
                    val dashedStroke = Stroke(
                        width = 1.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 18f), 0f)
                    )
                    val sweepStroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    val starColor = if (extended.isDark) onBackground else primary
                    val starMaxAlpha = if (extended.isDark) 0.60f else 0.28f
                    val starCount = WELCOME_STARS.size / 4
                    val starPath = Path()

                    onDrawBehind {
                        val angle = orbitAngleState.value
                        val bob = bobState.value
                        val glowScale = 0.94f + 0.06f * ((bob + 1f) * 0.5f)
                        drawCircle(brush = glowBrush, radius = glowR * glowScale, center = anchor)

                        val phase = angle * (PI.toFloat() / 80f)
                        for (i in 0 until starCount) {
                            val b = i * 4
                            val tw = 0.30f + 0.70f * ((sin((phase + WELCOME_STARS[b + 3]).toDouble()).toFloat() + 1f) * 0.5f)
                            val r = WELCOME_STARS[b + 2].dp.toPx() * (0.8f + 0.4f * tw)
                            val pos = Offset(size.width * WELCOME_STARS[b], size.height * WELCOME_STARS[b + 1])
                            if (i % 4 == 0) {
                                drawFourPointStar(starPath, pos, r * 1.9f, starColor.copy(alpha = starMaxAlpha * tw))
                            } else {
                                drawCircle(starColor.copy(alpha = starMaxAlpha * tw), radius = r, center = pos)
                            }
                        }

                        for (i in 1..4) {
                            drawCircle(
                                color = primary.copy(alpha = (if (extended.isDark) 0.16f else 0.12f) / i),
                                radius = baseR * (0.68f + i * 0.44f),
                                center = anchor,
                                style = ringStroke
                            )
                        }

                        translate(tx, ty) {
                            rotate(angle, pivot = localCenter) {
                                drawCircle(brush = sweepBrush, radius = baseR * 1.12f, center = localCenter, style = sweepStroke)
                                drawCircle(
                                    color = secondary,
                                    radius = 3.dp.toPx(),
                                    center = Offset(localCenter.x + baseR * 1.12f, localCenter.y)
                                )
                            }
                            rotate(-angle * 0.6f, pivot = localCenter) {
                                drawCircle(
                                    color = tertiary.copy(alpha = if (extended.isDark) 0.24f else 0.18f),
                                    radius = baseR * 1.56f,
                                    center = localCenter,
                                    style = dashedStroke
                                )
                            }
                        }

                        // One-shot golden/cyan entrance starburst around hero emblem
                        val bt = burstAnim.value
                        if (bt in 0.005f..0.995f) {
                            val ringEased = 1f - (1f - bt).pow(2.4f)
                            val ringAlpha = (1f - bt).pow(1.4f)
                            drawCircle(
                                color = primary.copy(alpha = ringAlpha * 0.55f),
                                radius = 44.dp.toPx() + 112.dp.toPx() * ringEased,
                                center = anchor,
                                style = Stroke(width = (2.8f * (1f - bt * 0.7f)).dp.toPx())
                            )
                            val sparkEased = 1f - (1f - bt).pow(2.2f)
                            for (i in 0 until 12) {
                                val dist = (52.dp.toPx() + (if (i % 2 == 0) 96.dp.toPx() else 68.dp.toPx()) * sparkEased)
                                val sx = anchor.x + WELCOME_BURST_TRIG[i * 2] * dist
                                val sy = anchor.y + WELCOME_BURST_TRIG[i * 2 + 1] * dist
                                val sr = (if (i % 2 == 0) 3.4f else 2.0f).dp.toPx() * (1f - bt * 0.55f)
                                val col = when (i % 3) {
                                    0 -> secondary
                                    1 -> tertiary
                                    else -> primary
                                }
                                if (i % 2 == 0) {
                                    drawFourPointStar(starPath, Offset(sx, sy), sr * 1.8f, col.copy(alpha = ringAlpha))
                                } else {
                                    drawCircle(col.copy(alpha = ringAlpha), radius = sr, center = Offset(sx, sy))
                                }
                            }
                        }
                    }
                }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top badge
            Surface(
                modifier = Modifier.graphicsLayer { alpha = emblemAlpha.value },
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (extended.isDark) 0.72f else 0.90f),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.34f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.AutoAwesome,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.onboarding_badge),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.55f, fill = true))
            Spacer(modifier = Modifier.height(24.dp))

            // Animated hero plane emblem
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .graphicsLayer {
                        val s = emblemScale.value
                        scaleX = s
                        scaleY = s
                        alpha = emblemAlpha.value
                    },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.size(116.dp),
                    shape = CircleShape,
                    color = primary.copy(alpha = 0.12f),
                    border = BorderStroke(1.5.dp, primary.copy(alpha = 0.32f))
                ) {}
                Surface(
                    modifier = Modifier.size(88.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (extended.isDark) 0.88f else 0.98f),
                    border = BorderStroke(2.dp, primary.copy(alpha = 0.58f)),
                    tonalElevation = 4.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.cd_app_logo),
                            tint = primary,
                            modifier = Modifier
                                .size(38.dp)
                                .graphicsLayer {
                                    val lt = launchAnim.value
                                    val fly = lt * lt * 120.dp.toPx()
                                    translationX = fly
                                    translationY = bobState.value * 4.dp.toPx() - fly
                                    rotationZ = -35f
                                }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Title & subtitle
            Column(
                modifier = Modifier.graphicsLayer {
                    val p = textAlpha.value
                    alpha = p
                    translationY = (1f - p) * 18.dp.toPx()
                },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.onboarding_title),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.onboarding_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 22.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(30.dp))

            // Nickname entry card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = cardAlpha.value
                        alpha = p
                        translationY = (1f - p) * 24.dp.toPx()
                        val s = 0.96f + 0.04f * p
                        scaleX = s
                        scaleY = s
                    },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (extended.isDark) 0.90f else 0.96f),
                border = BorderStroke(1.dp, extended.hairlineBorder),
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.onboarding_nickname_label),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${nickname.length}/${EntryConstraints.MAX_NICKNAME_LENGTH}",
                            style = MonoReadoutStyle.copy(fontSize = 12.sp),
                            color = extended.mutedText
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = nickname,
                        onValueChange = { raw ->
                            nickname = raw.replace("\n", "").take(EntryConstraints.MAX_NICKNAME_LENGTH)
                        },
                        placeholder = { Text(stringResource(R.string.onboarding_nickname_hint)) },
                        singleLine = true,
                        enabled = !isLaunching,
                        trailingIcon = if (nickname.isNotEmpty()) {
                            {
                                TactileIconButton(
                                    onClick = { nickname = "" },
                                    modifier = Modifier.testTag("onboarding_nickname_clear")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.editor_clear),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else null,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { finish(nickname) }),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_nickname_input")
                    )

                    val trimmed = nickname.trim()
                    AnimatedVisibility(
                        visible = trimmed.isNotEmpty(),
                        enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.onboarding_greeting_preview, trimmed),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = secondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.onboarding_nickname_helper),
                        style = MaterialTheme.typography.labelSmall,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    val startInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = { finish(nickname) },
                        enabled = !isLaunching,
                        interactionSource = startInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .pressScale(startInteraction, 0.97f)
                            .testTag("onboarding_start_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_start_button),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = -35f }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            TextButton(
                onClick = {
                    view.performTapHaptic()
                    finish("")
                },
                enabled = !isLaunching,
                modifier = Modifier
                    .graphicsLayer { alpha = cardAlpha.value }
                    .testTag("onboarding_skip_button")
            ) {
                Text(
                    text = stringResource(R.string.onboarding_skip_button),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.weight(0.65f, fill = true))
        }
    }
}
