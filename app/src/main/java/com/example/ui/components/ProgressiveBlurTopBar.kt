package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.SakuraMistBg
import com.example.ui.theme.SakuraNightSkyTop
import com.example.util.OemCompat
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy

private val DarkTopMist = Color(0xFF000000)
private val LightTopMist = Color(0xFFFFFFFF)

/**
 * Returns the crisp high-contrast foreground color for top navigation bar text and icons:
 * pure white in dark mode and pure black in light mode.
 */
@Composable
fun topBarForegroundColor(isDark: Boolean): Color {
    val color by animateColorAsState(
        targetValue = if (isDark) Color.White else Color.Black,
        animationSpec = tween(durationMillis = 260),
        label = "top_bar_fg_color"
    )
    return color
}

/**
 * Full-width top navigation bar container with a true vertical progressive blur:
 * heavily frosted/blurred at the top (status bar & upper edge) and smoothly clearing to
 * 100% sharp at the bottom with no hard seam.
 *
 * On Android 12+ with live backdrop support, stacks three graduated [drawBackdrop] blur
 * bands (light -> medium -> strong) masked with [BlendMode.DstIn] so the perceived blur
 * radius increases continuously from bottom to top. On older devices or restricted ROMs,
 * degrades gracefully to a matching smooth frosted atmospheric gradient.
 *
 * Automatically provides pure white [LocalContentColor] in dark mode and pure black in
 * light mode. The trailing [fadeTail] region below [content] is non-intercepting so
 * underlying cards stay interactive as they glide beneath the fading edge.
 */
@Composable
fun ProgressiveBlurTopBar(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalLiquidBackdrop.current,
    fadeTail: Dp = 22.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val isInspection = LocalInspectionMode.current
    val deviceSupportsBackdrop = remember(context) { OemCompat.supportsLiveBackdrop(context) }
    val canUseLiveBackdrop = backdrop != null &&
        !isInspection &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        view.isHardwareAccelerated &&
        deviceSupportsBackdrop

    val foregroundColor = topBarForegroundColor(isDark)
    val isFemale = LocalFlightLogColors.current.isFemale
    val mistBase by animateColorAsState(
        targetValue = when {
            isFemale && isDark -> SakuraNightSkyTop
            isFemale -> SakuraMistBg
            isDark -> DarkTopMist
            else -> LightTopMist
        },
        animationSpec = tween(durationMillis = 360),
        label = "top_bar_mist_base"
    )

    val softMask = remember {
        Brush.verticalGradient(
            0.00f to Color.White,
            0.38f to Color.White.copy(alpha = 0.94f),
            0.64f to Color.White.copy(alpha = 0.56f),
            0.84f to Color.White.copy(alpha = 0.16f),
            1.00f to Color.Transparent
        )
    }
    val mediumMask = remember {
        Brush.verticalGradient(
            0.00f to Color.White,
            0.26f to Color.White.copy(alpha = 0.92f),
            0.48f to Color.White.copy(alpha = 0.50f),
            0.68f to Color.White.copy(alpha = 0.12f),
            0.80f to Color.Transparent,
            1.00f to Color.Transparent
        )
    }
    val deepMask = remember {
        Brush.verticalGradient(
            0.00f to Color.White,
            0.16f to Color.White.copy(alpha = 0.92f),
            0.34f to Color.White.copy(alpha = 0.46f),
            0.50f to Color.White.copy(alpha = 0.10f),
            0.60f to Color.Transparent,
            1.00f to Color.Transparent
        )
    }

    val scrimBrush = remember(mistBase, isDark, canUseLiveBackdrop) {
        if (canUseLiveBackdrop) {
            val topAlpha = if (isDark) 0.72f else 0.78f
            val upperMidAlpha = if (isDark) 0.52f else 0.58f
            val lowerMidAlpha = if (isDark) 0.24f else 0.28f
            val tailAlpha = if (isDark) 0.06f else 0.07f
            Brush.verticalGradient(
                0.00f to mistBase.copy(alpha = topAlpha),
                0.34f to mistBase.copy(alpha = upperMidAlpha),
                0.62f to mistBase.copy(alpha = lowerMidAlpha),
                0.84f to mistBase.copy(alpha = tailAlpha),
                1.00f to Color.Transparent
            )
        } else {
            val topAlpha = if (isDark) 0.90f else 0.92f
            val upperMidAlpha = if (isDark) 0.70f else 0.74f
            val lowerMidAlpha = if (isDark) 0.34f else 0.36f
            val tailAlpha = if (isDark) 0.08f else 0.09f
            Brush.verticalGradient(
                0.00f to mistBase.copy(alpha = topAlpha),
                0.36f to mistBase.copy(alpha = upperMidAlpha),
                0.66f to mistBase.copy(alpha = lowerMidAlpha),
                0.86f to mistBase.copy(alpha = tailAlpha),
                1.00f to Color.Transparent
            )
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        // Progressive blur & mist backdrop matching the exact height of bar + soft fade tail
        Box(modifier = Modifier.matchParentSize()) {
            if (canUseLiveBackdrop && backdrop != null) {
                ProgressiveBlurBand(
                    backdrop = backdrop,
                    blurRadius = 6.dp,
                    useVibrancy = false,
                    alphaMask = softMask
                )
                ProgressiveBlurBand(
                    backdrop = backdrop,
                    blurRadius = 14.dp,
                    useVibrancy = false,
                    alphaMask = mediumMask
                )
                ProgressiveBlurBand(
                    backdrop = backdrop,
                    blurRadius = 26.dp,
                    useVibrancy = true,
                    alphaMask = deepMask
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimBrush)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CompositionLocalProvider(LocalContentColor provides foregroundColor) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                    content = content
                )
            }
            if (fadeTail > 0.dp) {
                Spacer(modifier = Modifier.height(fadeTail))
            }
        }
    }
}

@Composable
private fun ProgressiveBlurBand(
    backdrop: Backdrop,
    blurRadius: Dp,
    useVibrancy: Boolean,
    alphaMask: Brush
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                drawRect(brush = alphaMask, blendMode = BlendMode.DstIn)
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { RectangleShape },
                    effects = {
                        if (useVibrancy) {
                            vibrancy()
                        }
                        val blurPx = blurRadius.toPx()
                        if (blurPx >= 1f) {
                            blur(blurPx)
                        }
                    },
                    highlight = null,
                    shadow = null,
                    onDrawSurface = {}
                )
        )
    }
}
