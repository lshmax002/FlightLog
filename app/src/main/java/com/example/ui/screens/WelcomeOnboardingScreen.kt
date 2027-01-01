package com.example.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppLanguage
import com.example.model.DurationReferenceGroup
import com.example.model.EntryConstraints
import com.example.model.UserGender
import com.example.ui.components.AppIcons
import com.example.ui.components.EncryptionVaultAnimationPanel
import com.example.ui.components.EncryptionVisualPhase
import com.example.ui.components.FlightMotion
import com.example.ui.components.GalaxyWelcomeOverlay
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.drawVectorExcavator
import com.example.ui.components.LiquidGlassReferenceGroupOption
import com.example.ui.components.LiquidGlassTier
import com.example.ui.components.PinPadContent
import com.example.ui.components.TactileIconButton
import com.example.ui.components.drawFourPointStar
import com.example.ui.components.liquidGlass
import com.example.ui.components.performConfirmHaptic
import com.example.ui.components.performTapHaptic
import com.example.ui.components.performTickHaptic
import com.example.ui.components.pressScale
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoReadoutStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val WELCOME_BURST_TRIG = FloatArray(24).also { arr ->
    for (i in 0 until 12) {
        val rad = (i * 30.0 - 90.0) * (PI / 180.0)
        arr[i * 2] = cos(rad).toFloat()
        arr[i * 2 + 1] = sin(rad).toFloat()
    }
}

/**
 * First-launch 3-step animated onboarding:
 * Step 0: Welcome & Nickname (机长呼号)
 * Step 1: Select Duration Reference Group / Race (时长参考人群) with entertainment disclaimer
 * Step 2: Mandatory 6-digit PIN setup (mandatory app lock)
 */
@Composable
fun WelcomeOnboardingScreen(
    currentLanguage: AppLanguage = AppLanguage.ZH_CN,
    onLanguageChange: (AppLanguage) -> Unit = {},
    onComplete: (nickname: String, refGroup: DurationReferenceGroup, pin: String, gender: UserGender) -> Unit,
    onEncryptPin: (suspend (pin: String) -> Boolean)? = null,
    onFinalizeOnboarding: (suspend (nickname: String, refGroup: DurationReferenceGroup, gender: UserGender) -> Unit)? = null,
    onGenderPreviewChange: (UserGender) -> Unit = {}
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val extended = LocalFlightLogColors.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val bg = MaterialTheme.colorScheme.background
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val onBackground = MaterialTheme.colorScheme.onBackground

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()

    var step by rememberSaveable { mutableIntStateOf(0) }
    var selectedGender by rememberSaveable { mutableStateOf(UserGender.MALE) }
    val isFemale = selectedGender == UserGender.FEMALE
    var nickname by rememberSaveable { mutableStateOf("") }
    var selectedGroup by rememberSaveable { mutableStateOf(DurationReferenceGroup.GLOBAL) }
    var pinDraft by rememberSaveable { mutableStateOf("") }
    var isLaunching by remember { mutableStateOf(false) }
    var encryptPhase by remember { mutableStateOf<EncryptionVisualPhase?>(null) }
    var lastEncryptPhase by remember { mutableStateOf(EncryptionVisualPhase.ENCRYPTING) }
    var showGalaxyIntro by rememberSaveable { mutableStateOf(true) }
    val excavatorPath = remember { Path() }

    if (encryptPhase != null && encryptPhase != lastEncryptPhase) {
        lastEncryptPhase = encryptPhase!!
    }

    fun goToStep(target: Int) {
        val next = target.coerceIn(0, 2)
        if (next != step) {
            focusManager.clearFocus()
            keyboardController?.hide()
            step = next
        }
    }

    // Keep parent theme preview aligned after configuration changes (e.g. rotation)
    LaunchedEffect(selectedGender) {
        onGenderPreviewChange(selectedGender)
    }

    // Intercept system back to step backward cleanly (and guard against backing out mid-encryption)
    BackHandler(enabled = !showGalaxyIntro && isLaunching) {
        // Ignore back presses while the encryption vault is sealing.
    }
    BackHandler(enabled = !showGalaxyIntro && step > 0 && !isLaunching) {
        view.performTapHaptic()
        goToStep(step - 1)
    }

    val emblemScale = remember { Animatable(0.45f) }
    val emblemAlpha = remember { Animatable(0f) }
    val emblemPulse = remember { Animatable(1f) }
    val burstAnim = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val cardAlpha = remember { Animatable(0f) }
    val ringRotation = remember { Animatable(0f) }
    var hasRevealed by remember { mutableStateOf(false) }

    LaunchedEffect(showGalaxyIntro) {
        if (!showGalaxyIntro) {
            hasRevealed = true
            launch { emblemAlpha.animateTo(1f, tween(420, easing = FlightMotion.EmphasizedDecelerate)) }
            launch { emblemScale.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessLow)) }
            launch {
                delay(120L)
                burstAnim.animateTo(1f, tween(760, easing = LinearEasing))
            }
            launch {
                delay(180L)
                textAlpha.animateTo(1f, tween(460, easing = FlightMotion.EmphasizedDecelerate))
            }
            launch {
                delay(300L)
                cardAlpha.animateTo(1f, tween(480, easing = FlightMotion.EmphasizedDecelerate))
            }
        }
    }

    // Smoothly scroll back to top and give the emblem a subtle kinetic pulse on every step change
    LaunchedEffect(step) {
        if (hasRevealed && !showGalaxyIntro) {
            launch { scrollState.animateScrollTo(0, tween(280, easing = FlightMotion.EmphasizedDecelerate)) }
            launch {
                emblemPulse.snapTo(0.88f)
                emblemPulse.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                ringRotation.animateTo(
                    targetValue = step * 60f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow)
                )
            }
            launch {
                burstAnim.snapTo(0f)
                burstAnim.animateTo(1f, tween(680, easing = LinearEasing))
            }
        }
    }

    val infinite = rememberInfiniteTransition(label = "welcome_ambient")
    val bobState = infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2_400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "welcome_bob"
    )

    val bgBrush = remember(bg, surfaceVariant, extended.isDark) {
        Brush.verticalGradient(
            listOf(
                bg.copy(alpha = if (extended.isDark) 0.30f else 0.22f),
                surfaceVariant.copy(alpha = if (extended.isDark) 0.26f else 0.32f),
                bg.copy(alpha = if (extended.isDark) 0.42f else 0.34f)
            )
        )
    }
    val scrimBrush = remember(bg, extended.isDark) {
        Brush.verticalGradient(
            listOf(
                bg.copy(alpha = if (extended.isDark) 0.44f else 0.50f),
                bg.copy(alpha = if (extended.isDark) 0.70f else 0.72f)
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("welcome_onboarding_screen")
    ) {
        Image(
            painter = painterResource(
                id = if (extended.isDark) {
                    R.drawable.img_auth_horizon_1797411347955
                } else {
                    R.drawable.img_auth_horizon_light
                }
            ),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = when {
                isFemale && extended.isDark -> 0.14f
                isFemale -> 0.18f
                extended.isDark -> 0.26f
                else -> 0.38f
            }
        )
        if (isFemale) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to primary.copy(alpha = if (extended.isDark) 0.22f else 0.16f),
                            0.45f to extended.glowSecondary.copy(alpha = if (extended.isDark) 0.14f else 0.10f),
                            1.0f to bg.copy(alpha = if (extended.isDark) 0.85f else 0.78f)
                        )
                    )
            )
        }
        Box(modifier = Modifier.fillMaxSize().background(scrimBrush))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Animated Step Indicator Badge
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        alpha = textAlpha.value
                        translationY = (1f - textAlpha.value) * 8.dp.toPx()
                    }
                    .liquidGlass(
                        shape = RoundedCornerShape(999.dp),
                        tier = LiquidGlassTier.CHIP,
                        tint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (extended.isDark) 0.44f else 0.56f),
                        borderColor = primary.copy(alpha = 0.38f)
                    )
            ) {
                AnimatedContent(
                    targetState = Pair(step, isFemale),
                    transitionSpec = {
                        val forward = targetState.first >= initialState.first
                        if (targetState.first != initialState.first) {
                            val dir = if (forward) 1 else -1
                            (slideInVertically(tween(260, easing = FlightMotion.EmphasizedDecelerate)) { h -> dir * h / 2 } +
                                fadeIn(tween(220))) togetherWith
                                (slideOutVertically(tween(200, easing = FlightMotion.EmphasizedAccelerate)) { h -> -dir * h / 2 } +
                                    fadeOut(tween(150)))
                        } else {
                            fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                        }
                    },
                    label = "onboarding_step_badge"
                ) { (currentStep, female) ->
                    Text(
                        text = if (female) {
                            stringResource(R.string.onboarding_step_badge_female, currentStep + 1)
                        } else {
                            stringResource(R.string.onboarding_step_badge, currentStep + 1)
                        },
                        style = MonoReadoutStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Kinetic 3-segment step progress bar
            Row(
                modifier = Modifier
                    .graphicsLayer { alpha = textAlpha.value }
                    .testTag("onboarding_step_progress"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (index in 0..2) {
                    val isActive = index == step
                    val isDone = index < step
                    val segWidth by animateDpAsState(
                        targetValue = if (isActive) 28.dp else 10.dp,
                        animationSpec = spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMedium),
                        label = "onboarding_seg_width_$index"
                    )
                    val segColor by animateColorAsState(
                        targetValue = when {
                            isActive -> primary
                            isDone -> primary.copy(alpha = 0.56f)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f)
                        },
                        animationSpec = tween(260, easing = FlightMotion.StandardEasing),
                        label = "onboarding_seg_color_$index"
                    )
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(segWidth)
                            .clip(CircleShape)
                            .background(segColor)
                    )
                }
            }

            AnimatedVisibility(
                visible = step == 0,
                enter = expandVertically(
                    animationSpec = tween(320, easing = FlightMotion.EmphasizedDecelerate),
                    expandFrom = Alignment.Top
                ) + fadeIn(
                    animationSpec = tween(240, delayMillis = 60, easing = FlightMotion.EmphasizedDecelerate)
                ),
                exit = shrinkVertically(
                    animationSpec = tween(260, easing = FlightMotion.EmphasizedAccelerate),
                    shrinkTowards = Alignment.Top
                ) + fadeOut(
                    animationSpec = tween(180, easing = FlightMotion.StandardEasing)
                )
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(modifier = Modifier.height(14.dp))

                    // Animated Emblem with dynamic step pulse & dashed orbital rotation
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .drawWithCache {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val r = size.minDimension * 0.44f
                                val starPath = Path()
                                val glowBrush = Brush.radialGradient(
                                    colors = listOf(primary.copy(alpha = 0.32f), Color.Transparent),
                                    center = center,
                                    radius = r * 1.8f
                                )
                                val stroke = Stroke(width = 1.2.dp.toPx())
                                val dashStroke = Stroke(
                                    width = 1.1.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 14f), 0f)
                                )
                                onDrawBehind {
                                    drawCircle(brush = glowBrush, radius = r * 1.8f, center = center)
                                    drawCircle(color = primary.copy(alpha = 0.22f), radius = r * 1.4f, center = center, style = stroke)
                                    rotate(degrees = ringRotation.value, pivot = center) {
                                        drawCircle(color = secondary.copy(alpha = 0.24f), radius = r, center = center, style = dashStroke)
                                    }
                                    val t = burstAnim.value
                                    if (t > 0.005f && t < 0.995f) {
                                        val burstR = r * 0.85f * t
                                        val alpha = (1f - t).coerceIn(0f, 1f)
                                        for (i in 0 until 12) {
                                            val px = center.x + WELCOME_BURST_TRIG[i * 2] * burstR
                                            val py = center.y + WELCOME_BURST_TRIG[i * 2 + 1] * burstR
                                            drawFourPointStar(starPath, Offset(px, py), 4.dp.toPx() * (1f - t * 0.4f), secondary.copy(alpha = alpha * 0.85f))
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .graphicsLayer {
                                    val combinedScale = emblemScale.value * emblemPulse.value
                                    scaleX = combinedScale
                                    scaleY = combinedScale
                                    alpha = emblemAlpha.value
                                    translationY = bobState.value * 3.dp.toPx()
                                }
                                .liquidGlass(
                                    shape = CircleShape,
                                    tier = LiquidGlassTier.KEY,
                                    tint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (extended.isDark) 0.48f else 0.66f),
                                    borderColor = primary.copy(alpha = 0.55f),
                                    borderWidth = 1.4.dp
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = isFemale,
                                transitionSpec = {
                                    (fadeIn(tween(260, easing = FlightMotion.EmphasizedDecelerate)) +
                                        scaleIn(tween(300, easing = FlightMotion.EmphasizedDecelerate), initialScale = 0.72f)) togetherWith
                                        (fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.72f))
                                },
                                label = "onboarding_emblem_morph"
                            ) { female ->
                                if (female) {
                                    androidx.compose.foundation.Canvas(modifier = Modifier.size(44.dp)) {
                                        drawVectorExcavator(
                                            center = Offset(size.width * 0.44f, size.height * 0.56f),
                                            scalePx = 36.dp.toPx(),
                                            boomAngleDeg = -36f + bobState.value * 8f,
                                            stickAngleDeg = 64f - bobState.value * 8f,
                                            bucketAngleDeg = 52f + bobState.value * 10f,
                                            beaconGlow = 0.65f + bobState.value * 0.35f,
                                            path = excavatorPath
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = null,
                                        tint = primary,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .graphicsLayer { rotationZ = -35f }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    AnimatedContent(
                        targetState = isFemale,
                        transitionSpec = {
                            (fadeIn(tween(260, easing = FlightMotion.EmphasizedDecelerate)) +
                                slideInVertically(tween(260, easing = FlightMotion.EmphasizedDecelerate)) { it / 4 }) togetherWith
                                fadeOut(tween(160))
                        },
                        modifier = Modifier.graphicsLayer {
                            alpha = textAlpha.value
                            translationY = (1f - textAlpha.value) * 10.dp.toPx()
                        },
                        label = "onboarding_header_text"
                    ) { female ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(if (female) R.string.onboarding_title_female else R.string.onboarding_title),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = onBackground,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(if (female) R.string.onboarding_subtitle_female else R.string.onboarding_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 480.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (step == 0) 22.dp else 18.dp))

            // Step Content Card with directional slide + fade + smooth height morph
            val stepCardShape = remember { RoundedCornerShape(26.dp) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp)
                    .graphicsLayer {
                        alpha = cardAlpha.value
                        translationY = (1f - cardAlpha.value) * 18.dp.toPx()
                    }
                    .liquidGlass(
                        shape = stepCardShape,
                        tier = LiquidGlassTier.BAR
                    )
                    .clip(stepCardShape)
            ) {
                AnimatedContent(
                    targetState = step.coerceIn(0, 2),
                    transitionSpec = {
                        val goingForward = targetState > initialState
                        val enterOffset: (Int) -> Int = { fullWidth ->
                            if (goingForward) (fullWidth * 0.28f).toInt() else -(fullWidth * 0.28f).toInt()
                        }
                        val exitOffset: (Int) -> Int = { fullWidth ->
                            if (goingForward) -(fullWidth * 0.22f).toInt() else (fullWidth * 0.22f).toInt()
                        }
                        val enter = slideInHorizontally(
                            animationSpec = tween(360, easing = FlightMotion.EmphasizedDecelerate),
                            initialOffsetX = enterOffset
                        ) + fadeIn(
                            animationSpec = tween(280, delayMillis = 40, easing = FlightMotion.EmphasizedDecelerate)
                        ) + scaleIn(
                            animationSpec = tween(360, easing = FlightMotion.EmphasizedDecelerate),
                            initialScale = 0.96f
                        )
                        val exit = slideOutHorizontally(
                            animationSpec = tween(240, easing = FlightMotion.EmphasizedAccelerate),
                            targetOffsetX = exitOffset
                        ) + fadeOut(
                            animationSpec = tween(180, easing = FlightMotion.StandardEasing)
                        ) + scaleOut(
                            animationSpec = tween(220, easing = FlightMotion.EmphasizedAccelerate),
                            targetScale = 0.96f
                        )
                        (enter togetherWith exit) using SizeTransform(
                            clip = true,
                            sizeAnimationSpec = { _, _ ->
                                tween(durationMillis = 340, easing = FlightMotion.EmphasizedDecelerate)
                            }
                        )
                    },
                    label = "onboarding_step_card_transition"
                ) { currentStep ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        when (currentStep) {
                        0 -> {
                            // Step 0: Gender (主题版本) + Nickname (呼号/昵称)
                            Text(
                                text = stringResource(R.string.onboarding_gender_label),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.onboarding_gender_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                listOf(
                                    Triple(UserGender.MALE, R.string.gender_male, R.string.gender_male_role),
                                    Triple(UserGender.FEMALE, R.string.gender_female, R.string.gender_female_role)
                                ).forEach { (genderOption, titleRes, roleRes) ->
                                    val selected = selectedGender == genderOption
                                    val optionTint = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (extended.isDark) 0.56f else 0.72f)
                                    } else if (extended.isDark) {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                                    } else {
                                        Color.White.copy(alpha = 0.52f)
                                    }
                                    val optionBorder = if (selected) {
                                        primary.copy(alpha = 0.72f)
                                    } else {
                                        extended.hairlineBorder
                                    }
                                    LiquidGlassButton(
                                        onClick = {
                                            view.performTickHaptic()
                                            selectedGender = genderOption
                                            onGenderPreviewChange(genderOption)
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        tier = LiquidGlassTier.BUTTON,
                                        tint = optionTint,
                                        borderColor = optionBorder,
                                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 58.dp)
                                            .testTag("onboarding_gender_${genderOption.name.lowercase()}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = stringResource(titleRes),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = stringResource(roleRes),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp)
                                        .testTag("onboarding_nickname_label"),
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
                                        text = stringResource(
                                            if (isFemale) R.string.onboarding_nickname_label_female
                                            else R.string.onboarding_nickname_label
                                        ),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(
                                        alpha = if (extended.isDark) 0.42f else 0.65f
                                    ),
                                    border = BorderStroke(0.8.dp, extended.hairlineBorder),
                                    modifier = Modifier.testTag("onboarding_nickname_counter")
                                ) {
                                    Text(
                                        text = "${nickname.length}/${EntryConstraints.MAX_NICKNAME_LENGTH}",
                                        style = MonoReadoutStyle.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = extended.mutedText,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = nickname,
                                onValueChange = { raw ->
                                    nickname = raw.replace("\n", "").take(EntryConstraints.MAX_NICKNAME_LENGTH)
                                },
                                placeholder = {
                                    Text(
                                        text = stringResource(
                                            if (isFemale) R.string.onboarding_nickname_hint_female
                                            else R.string.onboarding_nickname_hint
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    cursorColor = primary,
                                    focusedBorderColor = primary,
                                    unfocusedBorderColor = extended.hairlineBorder,
                                    focusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                singleLine = true,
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
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(onNext = {
                                    view.performTapHaptic()
                                    goToStep(1)
                                }),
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
                                        text = stringResource(
                                            if (isFemale) R.string.onboarding_greeting_preview_female
                                            else R.string.onboarding_greeting_preview,
                                            trimmed
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = secondary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(
                                    if (isFemale) R.string.onboarding_nickname_helper_female
                                    else R.string.onboarding_nickname_helper
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                lineHeight = 16.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            LiquidGlassButton(
                                onClick = {
                                    view.performTapHaptic()
                                    goToStep(1)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("onboarding_next_to_ref"),
                                shape = RoundedCornerShape(16.dp),
                                tint = primary.copy(alpha = 0.82f),
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                borderColor = primary.copy(alpha = 0.72f)
                            ) {
                                Text(
                                    text = stringResource(R.string.onboarding_next_to_ref),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        1 -> {
                            // Step 1: Select Duration Reference Group / Race
                            Text(
                                text = stringResource(R.string.settings_ref_group_dialog_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(
                                    if (isFemale) R.string.settings_ref_group_subtitle_female
                                    else R.string.settings_ref_group_subtitle
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DurationReferenceGroup.entries.forEach { group ->
                                    val isSelected = group == selectedGroup
                                    LiquidGlassReferenceGroupOption(
                                        group = group,
                                        isSelected = isSelected,
                                        gender = selectedGender,
                                        onClick = {
                                            view.performTickHaptic()
                                            selectedGroup = group
                                        },
                                        modifier = Modifier.testTag("onboarding_ref_group_${group.name.lowercase()}")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlass(
                                        shape = RoundedCornerShape(14.dp),
                                        tier = LiquidGlassTier.CHIP,
                                        tint = MaterialTheme.colorScheme.surfaceVariant.copy(
                                            alpha = if (extended.isDark) 0.34f else 0.52f
                                        ),
                                        borderColor = extended.hairlineBorder
                                    )
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_ref_group_disclaimer),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                LiquidGlassButton(
                                    onClick = {
                                        view.performTapHaptic()
                                        goToStep(0)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("onboarding_back_to_nickname"),
                                    shape = RoundedCornerShape(14.dp),
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ) {
                                    Text(
                                        text = stringResource(R.string.onboarding_back),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                LiquidGlassButton(
                                    onClick = {
                                        view.performTapHaptic()
                                        goToStep(2)
                                    },
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .heightIn(min = 48.dp)
                                        .testTag("onboarding_next_to_pin"),
                                    shape = RoundedCornerShape(14.dp),
                                    tint = primary.copy(alpha = 0.82f),
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    borderColor = primary.copy(alpha = 0.72f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.onboarding_next_to_pin),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                        2 -> {
                            // Step 2: Mandatory 6-digit PIN setup with live encrypting vault animation
                            val activeEncryptPhase = encryptPhase
                            AnimatedContent(
                                targetState = activeEncryptPhase != null,
                                transitionSpec = {
                                    (fadeIn(tween(260, easing = FlightMotion.EmphasizedDecelerate)) +
                                        scaleIn(tween(300, easing = FlightMotion.EmphasizedDecelerate), initialScale = 0.94f)) togetherWith
                                        fadeOut(tween(180))
                                },
                                label = "onboarding_encrypt_morph"
                            ) { showEncrypt ->
                                if (showEncrypt) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        EncryptionVaultAnimationPanel(
                                            phase = lastEncryptPhase,
                                            compact = false
                                        )
                                    }
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        PinPadContent(
                                            title = stringResource(R.string.onboarding_pin_title),
                                            subtitle = if (isFemale) {
                                                stringResource(R.string.onboarding_pin_subtitle_female)
                                            } else {
                                                stringResource(R.string.onboarding_pin_subtitle)
                                            },
                                            errorText = null,
                                            pinLength = EntryConstraints.PIN_LENGTH,
                                            compact = true,
                                            stepLabel = stringResource(R.string.onboarding_pin_step_label),
                                            onPinComplete = { entered ->
                                                if (!isLaunching) {
                                                    isLaunching = true
                                                    pinDraft = entered
                                                    encryptPhase = EncryptionVisualPhase.ENCRYPTING
                                                    scope.launch {
                                                        val startedAt = SystemClock.elapsedRealtime()
                                                        val ok = if (onEncryptPin != null) {
                                                            runCatching { onEncryptPin(entered) }.getOrDefault(false)
                                                        } else {
                                                            true
                                                        }
                                                        val remaining = (2_000L - (SystemClock.elapsedRealtime() - startedAt))
                                                            .coerceAtLeast(0L)
                                                        if (remaining > 0L) delay(remaining)
                                                        if (ok) {
                                                            encryptPhase = EncryptionVisualPhase.COMPLETED
                                                            view.performConfirmHaptic()
                                                            delay(880L)
                                                            if (onFinalizeOnboarding != null) {
                                                                onFinalizeOnboarding(nickname, selectedGroup, selectedGender)
                                                            } else {
                                                                onComplete(nickname, selectedGroup, pinDraft, selectedGender)
                                                            }
                                                        } else {
                                                            encryptPhase = null
                                                            isLaunching = false
                                                        }
                                                    }
                                                }
                                            }
                                        )

                                        Spacer(modifier = Modifier.height(12.dp))

                                        LiquidGlassButton(
                                            onClick = {
                                                view.performTapHaptic()
                                                goToStep(1)
                                            },
                                            enabled = !isLaunching,
                                            shape = RoundedCornerShape(14.dp),
                                            tier = LiquidGlassTier.BUTTON,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("onboarding_back_to_ref")
                                        ) {
                                            Text(
                                                text = stringResource(R.string.onboarding_back_to_ref),
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val privacyTipShape = remember { RoundedCornerShape(18.dp) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp)
                    .graphicsLayer {
                        alpha = cardAlpha.value
                        translationY = (1f - cardAlpha.value) * 14.dp.toPx()
                    }
                    .liquidGlass(
                        shape = privacyTipShape,
                        tier = LiquidGlassTier.CHIP,
                        tint = MaterialTheme.colorScheme.secondaryContainer.copy(
                            alpha = if (extended.isDark) 0.28f else 0.42f
                        ),
                        borderColor = secondary.copy(alpha = 0.30f)
                    )
                    .testTag("onboarding_screen_secure_hint")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Security,
                        contentDescription = null,
                        tint = secondary,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.onboarding_screen_secure_hint),
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (step == 0) 76.dp else 24.dp))
        }

        // Bottom-right circular frosted-glass language switcher on Step 0 (gender selection page)
        AnimatedVisibility(
            visible = !showGalaxyIntro && step == 0,
            enter = fadeIn(tween(260, delayMillis = 240)) + scaleIn(
                tween(280, delayMillis = 240, easing = FlightMotion.EmphasizedDecelerate),
                initialScale = 0.72f
            ),
            exit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.78f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
        ) {
            val nextLang = if (currentLanguage == AppLanguage.ZH_CN) AppLanguage.EN else AppLanguage.ZH_CN
            LiquidGlassButton(
                onClick = {
                    view.performTickHaptic()
                    onLanguageChange(nextLang)
                },
                shape = CircleShape,
                tier = LiquidGlassTier.KEY,
                tint = if (extended.isDark) {
                    Color.White.copy(alpha = 0.14f)
                } else {
                    Color.White.copy(alpha = 0.76f)
                },
                borderColor = if (extended.isDark) {
                    primary.copy(alpha = 0.52f)
                } else {
                    primary.copy(alpha = 0.36f)
                },
                contentColor = if (extended.isDark) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("onboarding_language_toggle")
            ) {
                AnimatedContent(
                    targetState = nextLang,
                    transitionSpec = {
                        (fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.75f)) togetherWith
                            (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.75f))
                    },
                    label = "onboarding_lang_badge"
                ) { target ->
                    Text(
                        text = target.shortBadge,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (showGalaxyIntro) {
            GalaxyWelcomeOverlay(
                onFinished = { showGalaxyIntro = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
