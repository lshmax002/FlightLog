package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFlightLogColors
import com.example.util.OemCompat
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.min
import kotlinx.coroutines.launch

/**
 * Current captured backdrop layer provided by the active container (e.g. live starry night /
 * sunny sky, or sky + scrollable screen content for floating bars and FABs).
 *
 * Must be set to `null` inside separate Android windows such as `Dialog` / `ModalBottomSheet`
 * so glass elements cleanly fall back to optical frosted glass without cross-window capture.
 */
val LocalLiquidBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * Bottom clearance inset reserved for the floating liquid glass bottom navigation bar on
 * compact top-level screens so scrollable content can glide visibly underneath the dock.
 */
val LocalBottomGlassBarInset = compositionLocalOf { 0.dp }

/**
 * Top clearance inset reserved for the floating progressive-blur top navigation bar on
 * top-level screens so scrollable content can glide visibly underneath the frosted edge.
 */
val LocalTopGlassBarInset = compositionLocalOf { 0.dp }

/**
 * Indicates whether the hosting top-level pager tab is currently active or being swiped into view.
 * Off-screen tabs set this to `false` so continuous ambient Canvas loops pause cleanly until needed.
 */
val LocalPageActive = compositionLocalOf { true }

/**
 * Optical hierarchy balancing refractive drama on focal controls against silky frame pacing
 * inside dense scrollable lists.
 */
enum class LiquidGlassTier {
    /** Content cards & boxes inside scrollable lists: crisp frost + gentle edge lens. */
    CARD,
    /** Floating navigation dock, rail, top-bar action pill, batch dock, and toast banner. */
    BAR,
    /** Tactile action buttons and prominent interactive pills. */
    BUTTON,
    /** Spherical/squircle PIN keypad keys & hero emblem with jewel-like refraction. */
    KEY,
    /** Floating primary add button (`+` FAB) with rich tinted chromatic refraction. */
    FAB,
    /** Lightweight chips, status badges, and runway indicator tray. */
    CHIP
}

private val DefaultHighlightProvider: () -> Highlight = { Highlight.Default }
private val DefaultShadowProvider: () -> Shadow = { Shadow.Default }

private class GlassSurfaceDrawCache {
    var size: Size = Size.Unspecified
    var layoutDirection: LayoutDirection = LayoutDirection.Ltr
    var strokePx: Float = -1f
    var meniscusBrush: Brush? = null
    var rimBrush: Brush? = null
    var outline: Outline? = null
    var stroke: Stroke? = null
}

@Immutable
private data class GlassSpec(
    val blurRadius: Dp,
    val useVibrancy: Boolean,
    val refractionHeight: Dp,
    val refractionAmount: Dp,
    val depthEffect: Boolean,
    val chromaticAberration: Boolean,
    val useShadow: Boolean,
    val fallbackShadow: Dp,
    val borderWidth: Dp,
    val topSheenAlphaDark: Float,
    val topSheenAlphaLight: Float
)

private fun specFor(tier: LiquidGlassTier): GlassSpec = when (tier) {
    LiquidGlassTier.CARD -> GlassSpec(
        blurRadius = 10.dp,
        useVibrancy = false,
        refractionHeight = 0.dp,
        refractionAmount = 0.dp,
        depthEffect = false,
        chromaticAberration = false,
        useShadow = false,
        fallbackShadow = 0.dp,
        borderWidth = 1.dp,
        topSheenAlphaDark = 0.18f,
        topSheenAlphaLight = 0.62f
    )
    LiquidGlassTier.BAR -> GlassSpec(
        blurRadius = 20.dp,
        useVibrancy = true,
        refractionHeight = 14.dp,
        refractionAmount = 26.dp,
        depthEffect = true,
        chromaticAberration = true,
        useShadow = true,
        fallbackShadow = 12.dp,
        borderWidth = 1.15.dp,
        topSheenAlphaDark = 0.28f,
        topSheenAlphaLight = 0.86f
    )
    LiquidGlassTier.BUTTON -> GlassSpec(
        blurRadius = 14.dp,
        useVibrancy = true,
        refractionHeight = 9.dp,
        refractionAmount = 18.dp,
        depthEffect = true,
        chromaticAberration = false,
        useShadow = false,
        fallbackShadow = 4.dp,
        borderWidth = 1.dp,
        topSheenAlphaDark = 0.24f,
        topSheenAlphaLight = 0.78f
    )
    LiquidGlassTier.KEY -> GlassSpec(
        blurRadius = 16.dp,
        useVibrancy = true,
        refractionHeight = 12.dp,
        refractionAmount = 24.dp,
        depthEffect = true,
        chromaticAberration = true,
        useShadow = true,
        fallbackShadow = 6.dp,
        borderWidth = 1.1.dp,
        topSheenAlphaDark = 0.28f,
        topSheenAlphaLight = 0.86f
    )
    LiquidGlassTier.FAB -> GlassSpec(
        blurRadius = 16.dp,
        useVibrancy = true,
        refractionHeight = 13.dp,
        refractionAmount = 26.dp,
        depthEffect = true,
        chromaticAberration = true,
        useShadow = true,
        fallbackShadow = 10.dp,
        borderWidth = 1.25.dp,
        topSheenAlphaDark = 0.34f,
        topSheenAlphaLight = 0.82f
    )
    LiquidGlassTier.CHIP -> GlassSpec(
        blurRadius = 10.dp,
        useVibrancy = false,
        refractionHeight = 0.dp,
        refractionAmount = 0.dp,
        depthEffect = false,
        chromaticAberration = false,
        useShadow = false,
        fallbackShadow = 0.dp,
        borderWidth = 0.9.dp,
        topSheenAlphaDark = 0.22f,
        topSheenAlphaLight = 0.72f
    )
}

/**
 * Default translucent glass body tint tuned for crisp text legibility against both the deep
 * starry night sky (dark mode) and the bright sky-blue cloudscape (light mode).
 */
@Composable
fun liquidGlassDefaultTint(
    tier: LiquidGlassTier,
    isDark: Boolean = LocalFlightLogColors.current.isDark,
    liveBackdrop: Boolean = true
): Color {
    val surface = MaterialTheme.colorScheme.surface
    return if (isDark) {
        val alpha = when (tier) {
            LiquidGlassTier.CARD -> if (liveBackdrop) 0.56f else 0.78f
            LiquidGlassTier.BAR -> if (liveBackdrop) 0.44f else 0.84f
            LiquidGlassTier.BUTTON -> if (liveBackdrop) 0.48f else 0.76f
            LiquidGlassTier.KEY -> if (liveBackdrop) 0.40f else 0.72f
            LiquidGlassTier.FAB -> if (liveBackdrop) 0.72f else 0.88f
            LiquidGlassTier.CHIP -> if (liveBackdrop) 0.44f else 0.70f
        }
        surface.copy(alpha = alpha)
    } else {
        val alpha = when (tier) {
            LiquidGlassTier.CARD -> if (liveBackdrop) 0.60f else 0.80f
            LiquidGlassTier.BAR -> if (liveBackdrop) 0.48f else 0.84f
            LiquidGlassTier.BUTTON -> if (liveBackdrop) 0.52f else 0.78f
            LiquidGlassTier.KEY -> if (liveBackdrop) 0.44f else 0.76f
            LiquidGlassTier.FAB -> if (liveBackdrop) 0.76f else 0.90f
            LiquidGlassTier.CHIP -> if (liveBackdrop) 0.48f else 0.74f
        }
        Color.White.copy(alpha = alpha)
    }
}

/**
 * Applies Kyant0's AndroidLiquidGlass (`io.github.kyant0:backdrop`) real-time backdrop blur,
 * vibrancy, optical lens refraction, specular highlight, and Fresnel rim lighting.
 *
 * Automatically degrades to a matching luminous frosted-glass surface when no live [backdrop] is
 * available (e.g. inside separate `Dialog` windows), in Compose previews, or on Android < 12.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    tier: LiquidGlassTier = LiquidGlassTier.CARD,
    tint: Color = Color.Unspecified,
    borderColor: Color = Color.Unspecified,
    borderWidth: Dp = Dp.Unspecified,
    backdropOverride: Backdrop? = null
): Modifier = composed {
    val isDark = LocalFlightLogColors.current.isDark
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val isInspection = LocalInspectionMode.current
    val context = LocalContext.current
    val view = LocalView.current
    val backdrop = backdropOverride ?: LocalLiquidBackdrop.current
    val deviceSupportsBackdrop = remember(context) { OemCompat.supportsLiveBackdrop(context) }
    val canUseLiveBackdrop = backdrop != null && !isInspection &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        view.isHardwareAccelerated &&
        deviceSupportsBackdrop
    val canUseLens = remember(context) { OemCompat.supportsAgslLens(context) }

    val spec = remember(tier) { specFor(tier) }
    val resolvedTint = if (tint != Color.Unspecified) {
        if (canUseLiveBackdrop) tint else tint.copy(alpha = (tint.alpha + 0.16f).coerceAtMost(0.94f))
    } else {
        liquidGlassDefaultTint(tier = tier, isDark = isDark, liveBackdrop = canUseLiveBackdrop)
    }
    val resolvedStroke = if (borderWidth != Dp.Unspecified) borderWidth else spec.borderWidth
    val isVibrantTint = remember(tint, isDark) {
        tint != Color.Unspecified && tint.luminance() < 0.62f && !isDark && tint.alpha >= 0.6f
    }
    val topSheenAlpha = when {
        isVibrantTint -> 0.42f
        isDark -> spec.topSheenAlphaDark
        else -> spec.topSheenAlphaLight
    }
    val bottomRimColor = remember(borderColor, isDark, tier) {
        if (borderColor != Color.Unspecified) {
            borderColor
        } else if (isDark) {
            Color.White.copy(alpha = if (tier == LiquidGlassTier.BAR || tier == LiquidGlassTier.KEY) 0.24f else 0.14f)
        } else {
            Color.Black.copy(alpha = if (tier == LiquidGlassTier.BAR || tier == LiquidGlassTier.KEY) 0.14f else 0.10f)
        }
    }
    val topRimColor = remember(isDark, topSheenAlpha, isVibrantTint) {
        if (isDark) {
            Color.White.copy(alpha = (topSheenAlpha * 1.45f).coerceAtMost(0.56f))
        } else {
            Color.White.copy(alpha = if (isVibrantTint) 0.68f else 0.88f)
        }
    }
    val midRimColor = remember(borderColor, isDark) {
        if (borderColor != Color.Unspecified) {
            borderColor.copy(alpha = (borderColor.alpha * 0.55f).coerceAtLeast(0.14f))
        } else if (isDark) {
            Color.White.copy(alpha = 0.10f)
        } else {
            Color.White.copy(alpha = 0.42f)
        }
    }
    val topMeniscusAlpha = if (isDark) topSheenAlpha * 0.58f else topSheenAlpha * 0.44f

    if (canUseLiveBackdrop) {
        val surfaceCache = remember(topMeniscusAlpha, bottomRimColor, topRimColor, midRimColor, isDark, shape) {
            GlassSurfaceDrawCache()
        }
        this.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                if (spec.useVibrancy) {
                    vibrancy()
                }
                val blurPx = spec.blurRadius.toPx()
                if (blurPx >= 1f) {
                    blur(blurPx)
                }
                if (canUseLens && spec.refractionHeight > 0.dp && spec.refractionAmount > 0.dp) {
                    val minDim = size.minDimension
                    if (minDim > 8f) {
                        val hPx = min(spec.refractionHeight.toPx(), minDim * 0.40f)
                        val aPx = min(spec.refractionAmount.toPx(), minDim * 0.48f)
                        if (hPx >= 1f && aPx >= 1f) {
                            lens(
                                refractionHeight = hPx,
                                refractionAmount = aPx,
                                depthEffect = spec.depthEffect,
                                chromaticAberration = spec.chromaticAberration
                            )
                        }
                    }
                }
            },
            highlight = if (tier == LiquidGlassTier.BAR || tier == LiquidGlassTier.KEY || tier == LiquidGlassTier.FAB) {
                DefaultHighlightProvider
            } else {
                null
            },
            shadow = if (spec.useShadow) {
                DefaultShadowProvider
            } else {
                null
            },
            onDrawSurface = {
                if (size.width <= 0.5f || size.height <= 0.5f) return@drawBackdrop
                val strokePx = resolvedStroke.toPx()
                if (surfaceCache.size != size ||
                    surfaceCache.layoutDirection != layoutDirection ||
                    surfaceCache.strokePx != strokePx
                ) {
                    surfaceCache.size = size
                    surfaceCache.layoutDirection = layoutDirection
                    surfaceCache.strokePx = strokePx
                    surfaceCache.meniscusBrush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = topMeniscusAlpha),
                        0.42f to Color.Transparent,
                        1.0f to bottomRimColor.copy(alpha = if (isDark) 0.08f else 0.06f)
                    )
                    if (strokePx > 0.1f) {
                        surfaceCache.outline = shape.createOutline(size, layoutDirection, this)
                        surfaceCache.rimBrush = Brush.linearGradient(
                            0.0f to topRimColor,
                            0.46f to midRimColor,
                            1.0f to bottomRimColor.copy(alpha = (bottomRimColor.alpha * 0.9f).coerceAtLeast(0.14f)),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        )
                        surfaceCache.stroke = Stroke(width = strokePx * 1.4f)
                    } else {
                        surfaceCache.outline = null
                        surfaceCache.rimBrush = null
                        surfaceCache.stroke = null
                    }
                }
                // Translucent glass body tint
                drawRect(color = resolvedTint)
                // Soft vertical internal meniscus light catch
                surfaceCache.meniscusBrush?.let { drawRect(brush = it) }
                // Crisp diagonal Fresnel edge rim following the exact shape outline
                val outline = surfaceCache.outline
                val rimBrush = surfaceCache.rimBrush
                val stroke = surfaceCache.stroke
                if (outline != null && rimBrush != null && stroke != null) {
                    drawOutline(
                        outline = outline,
                        brush = rimBrush,
                        style = stroke
                    )
                }
            }
        )
    } else {
        val shadowMod = if (spec.fallbackShadow > 0.dp) {
            Modifier.shadow(
                elevation = spec.fallbackShadow,
                shape = shape,
                ambientColor = if (isDark) Color.Black.copy(alpha = 0.55f) else primary.copy(alpha = 0.18f),
                spotColor = if (isDark) Color.Black.copy(alpha = 0.65f) else primary.copy(alpha = 0.24f)
            )
        } else {
            Modifier
        }
        val fallbackRimBrush = remember(topRimColor, midRimColor, bottomRimColor) {
            Brush.linearGradient(
                0.0f to topRimColor,
                0.46f to midRimColor,
                1.0f to bottomRimColor
            )
        }
        this
            .then(shadowMod)
            .clip(shape)
            .background(resolvedTint, shape)
            .drawWithCache {
                val meniscus = Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = topMeniscusAlpha * 1.15f),
                    0.46f to Color.Transparent,
                    1.0f to bottomRimColor.copy(alpha = if (isDark) 0.10f else 0.08f)
                )
                onDrawBehind {
                    drawRect(brush = meniscus)
                }
            }
            .border(
                width = resolvedStroke,
                brush = fallbackRimBrush,
                shape = shape
            )
    }
}

/**
 * Interactive liquid glass button container enforcing a 48.dp minimum touch target,
 * press-scale spring physics, Material ripple, and optical glass backdrop refraction.
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(16.dp),
    tier: LiquidGlassTier = LiquidGlassTier.BUTTON,
    tint: Color = Color.Unspecified,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = Color.Unspecified,
    rippleColor: Color = MaterialTheme.colorScheme.primary,
    pressedScale: Float = 0.96f,
    glossy: Boolean = false,
    backdropOverride: Backdrop? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val isDark = LocalFlightLogColors.current.isDark
    val effectiveContentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.45f)
    val isPressed by interactionSource.collectIsPressedAsState()
    val tapPulse = remember { Animatable(0f) }
    val pressOverlayAlphaState = animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = tween(durationMillis = if (isPressed) 80 else 170),
        label = "glass_button_press_overlay"
    )
    val pressTintColor = if (rippleColor != Color.Unspecified) rippleColor else effectiveContentColor
    val buttonRipple = remember(pressTintColor) { ripple(bounded = true, color = pressTintColor.copy(alpha = 0.22f)) }
    val glossTopColor = Color.White.copy(alpha = if (isDark) 0.22f else 0.46f)
    val glossMidColor = Color.White.copy(alpha = if (isDark) 0.04f else 0.10f)
    val glossBottomGlow = if (tint != Color.Unspecified) {
        tint.copy(alpha = if (isDark) 0.18f else 0.12f)
    } else {
        Color.White.copy(alpha = if (isDark) 0.06f else 0.14f)
    }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                if (enabled) {
                    val strength = maxOf(pressOverlayAlphaState.value, tapPulse.value).coerceIn(0f, 1f)
                    val s = 1f - (1f - pressedScale) * strength
                    scaleX = s
                    scaleY = s
                } else {
                    scaleX = 1f
                    scaleY = 1f
                }
            }
            .liquidGlass(
                shape = shape,
                tier = tier,
                tint = tint,
                borderColor = borderColor,
                backdropOverride = backdropOverride
            )
            .clip(shape)
            .drawWithCache {
                val glossVerticalBrush = if (glossy) {
                    Brush.verticalGradient(
                        0.0f to glossTopColor,
                        0.36f to glossMidColor,
                        0.62f to Color.Transparent,
                        1.0f to glossBottomGlow
                    )
                } else null
                val glossDiagBrush = if (glossy) {
                    Brush.linearGradient(
                        0.0f to Color.White.copy(alpha = if (isDark) 0.14f else 0.26f),
                        0.42f to Color.Transparent,
                        1.0f to Color.Transparent,
                        start = Offset.Zero,
                        end = Offset(size.width * 0.68f, size.height)
                    )
                } else null
                onDrawWithContent {
                    if (glossVerticalBrush != null && glossDiagBrush != null) {
                        drawRect(brush = glossVerticalBrush)
                        drawRect(brush = glossDiagBrush)
                    }
                    drawContent()
                    val alpha = maxOf(pressOverlayAlphaState.value, tapPulse.value).coerceIn(0f, 1f)
                    if (alpha > 0.005f) {
                        drawRect(color = pressTintColor.copy(alpha = 0.18f * alpha))
                    }
                }
            }
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = buttonRipple,
                onClick = {
                    scope.launch {
                        tapPulse.snapTo(1f)
                        tapPulse.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 220, easing = FlightMotion.EmphasizedDecelerate)
                        )
                    }
                    onClick()
                }
            ),
        contentAlignment = contentAlignment
    ) {
        CompositionLocalProvider(LocalContentColor provides effectiveContentColor) {
            content()
        }
    }
}

/**
 * Decorative crystalline liquid-glass droplet badge used around icons inside focal action buttons.
 * Must always reside inside an interactive parent that owns the 48.dp touch target.
 */
@Composable
fun LiquidGlassIconOrb(
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    shape: Shape = RoundedCornerShape(10.dp),
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalFlightLogColors.current.isDark
    val effectiveAlphaScale = if (enabled) 1f else 0.45f
    val bodyTint = accentColor.copy(alpha = (if (isDark) 0.28f else 0.22f) * effectiveAlphaScale)
    val rimBrush = remember(accentColor, isDark, enabled) {
        Brush.linearGradient(
            0.0f to Color.White.copy(alpha = (if (isDark) 0.85f else 0.96f) * effectiveAlphaScale),
            0.38f to Color.White.copy(alpha = (if (isDark) 0.32f else 0.45f) * effectiveAlphaScale),
            0.75f to accentColor.copy(alpha = (if (isDark) 0.45f else 0.36f) * effectiveAlphaScale),
            1.0f to Color.White.copy(alpha = (if (isDark) 0.55f else 0.65f) * effectiveAlphaScale)
        )
    }
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 2.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.28f),
                spotColor = accentColor.copy(alpha = if (isDark) 0.35f else 0.22f)
            )
            .clip(shape)
            .background(bodyTint, shape)
            .drawWithCache {
                val upperMeniscus = Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = (if (isDark) 0.52f else 0.82f) * effectiveAlphaScale),
                    0.40f to Color.White.copy(alpha = (if (isDark) 0.12f else 0.22f) * effectiveAlphaScale),
                    0.65f to Color.Transparent,
                    1.0f to accentColor.copy(alpha = (if (isDark) 0.24f else 0.16f) * effectiveAlphaScale)
                )
                val primaryGleam = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (if (isDark) 0.58f else 0.75f) * effectiveAlphaScale),
                        Color.White.copy(alpha = (if (isDark) 0.15f else 0.25f) * effectiveAlphaScale),
                        Color.Transparent
                    ),
                    center = Offset(this.size.width * 0.28f, this.size.height * 0.26f),
                    radius = this.size.minDimension * 0.42f
                )
                val causticRimGleam = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (if (isDark) 0.32f else 0.45f) * effectiveAlphaScale),
                        Color.Transparent
                    ),
                    center = Offset(this.size.width * 0.74f, this.size.height * 0.76f),
                    radius = this.size.minDimension * 0.38f
                )
                onDrawBehind {
                    drawRect(brush = upperMeniscus)
                    drawRect(brush = primaryGleam)
                    drawRect(brush = causticRimGleam)
                }
            }
            .border(width = 1.2.dp, brush = rimBrush, shape = shape),
        contentAlignment = Alignment.Center,
        content = content
    )
}
