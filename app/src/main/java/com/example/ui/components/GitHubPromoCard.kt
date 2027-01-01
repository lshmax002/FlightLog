package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalFlightLogColors

/**
 * Liquid-glass promotional card pointing to the app's GitHub repository.
 * Opens the external browser via a zero-permission `ACTION_VIEW` intent and offers one-tap copy.
 */
@Composable
fun GitHubPromoCard(
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val isDark = LocalFlightLogColors.current.isDark
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    val fullUrl = stringResource(R.string.settings_github_full_url)
    val displayUrl = stringResource(R.string.settings_github_display_url)
    val copiedMsg = stringResource(R.string.settings_github_copied_toast)
    val openFailedMsg = stringResource(R.string.settings_github_open_failed_toast)

    val cardShape = RoundedCornerShape(22.dp)
    val urlBarShape = RoundedCornerShape(14.dp)
    val badgeShape = RoundedCornerShape(50)

    val copyUrl: () -> Unit = {
        view.performTapHaptic()
        copyToClipboard(context, fullUrl)
        onShowMessage(copiedMsg)
    }

    val openRepo: () -> Unit = {
        view.performTapHaptic()
        val opened = runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(fullUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.isSuccess
        if (!opened) {
            copyToClipboard(context, fullUrl)
            onShowMessage(openFailedMsg)
        }
    }

    val cardTint = if (isDark) {
        primary.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.72f)
    }
    val cardBorder = if (isDark) {
        Color.White.copy(alpha = 0.24f)
    } else {
        primary.copy(alpha = 0.28f)
    }
    val urlBarBg = if (isDark) {
        Color.Black.copy(alpha = 0.28f)
    } else {
        primary.copy(alpha = 0.06f)
    }
    val urlBarBorder = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        primary.copy(alpha = 0.18f)
    }
    val urlRipple = remember(primary) { ripple(bounded = true, color = primary.copy(alpha = 0.20f)) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = cardShape,
                tier = LiquidGlassTier.KEY,
                tint = cardTint,
                borderColor = cardBorder,
                borderWidth = 1.dp
            )
            .clip(cardShape)
            .drawWithCache {
                val auroraWash = Brush.linearGradient(
                    0.0f to primary.copy(alpha = if (isDark) 0.20f else 0.14f),
                    0.52f to Color.Transparent,
                    1.0f to secondary.copy(alpha = if (isDark) 0.16f else 0.12f),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                val specularTop = Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = if (isDark) 0.22f else 0.62f),
                    0.34f to Color.White.copy(alpha = if (isDark) 0.03f else 0.12f),
                    0.60f to Color.Transparent
                )
                val glowSpot = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = if (isDark) 0.22f else 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.14f, size.height * 0.20f),
                    radius = size.width * 0.56f
                )
                onDrawBehind {
                    drawRect(brush = auroraWash)
                    drawRect(brush = glowSpot)
                    drawRect(brush = specularTop)
                }
            }
            .testTag("github_promo_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row: GitHub orb + title/subtitle + pill badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassIconOrb(
                    accentColor = primary,
                    size = 44.dp,
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = AppIcons.GitHub,
                        contentDescription = null,
                        tint = if (isDark) Color.White else onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_github_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Box(
                            modifier = Modifier
                                .clip(badgeShape)
                                .background(primary.copy(alpha = if (isDark) 0.22f else 0.14f))
                                .border(
                                    width = 0.8.dp,
                                    color = primary.copy(alpha = if (isDark) 0.48f else 0.34f),
                                    shape = badgeShape
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_github_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDark) Color.White.copy(alpha = 0.92f) else primary,
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.settings_github_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Recessed liquid-glass URL strip with tap-to-open and 48.dp copy button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(urlBarShape)
                    .background(urlBarBg, urlBarShape)
                    .border(width = 0.9.dp, color = urlBarBorder, shape = urlBarShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = urlRipple,
                        onClick = openRepo
                    )
                    .padding(start = 12.dp, end = 2.dp)
                    .testTag("github_url_strip"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = AppIcons.Public,
                    contentDescription = null,
                    tint = primary.copy(alpha = 0.90f),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = displayUrl,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium
                    ),
                    color = onSurface.copy(alpha = if (isDark) 0.90f else 0.84f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = copyUrl,
                    modifier = Modifier.testTag("github_copy_button")
                ) {
                    Icon(
                        imageVector = AppIcons.ContentCopy,
                        contentDescription = stringResource(R.string.settings_github_copy_cd),
                        tint = primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Primary glossy liquid-glass CTA button
            LiquidGlassButton(
                onClick = openRepo,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("github_open_button"),
                shape = RoundedCornerShape(14.dp),
                tier = LiquidGlassTier.KEY,
                glossy = true,
                tint = primary.copy(alpha = if (isDark) 0.34f else 0.22f),
                contentColor = if (isDark) Color.White else onSurface,
                borderColor = primary.copy(alpha = if (isDark) 0.68f else 0.50f),
                rippleColor = primary
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_github_open_button),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDark) Color.White else onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = AppIcons.OpenInNew,
                        contentDescription = null,
                        tint = if (isDark) Color.White.copy(alpha = 0.92f) else primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("GitHub URL", text))
}
