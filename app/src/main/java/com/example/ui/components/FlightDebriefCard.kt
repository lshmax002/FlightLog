package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.DebriefTone
import com.example.domain.FlightDebriefEngine
import com.example.model.DurationReferenceGroup
import com.example.model.UserGender
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoReadoutStyle
import com.example.util.AppLocaleHelper

/**
 * Shared glass tower-debrief card displayed after timed flights in [EntryEditorSheet] and at the
 * bottom of [com.example.ui.screens.EntryDetailScreen]. Rotates through diverse persona styles,
 * population-aware insights, and health tips whenever the user taps the shuffle control.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlightDebriefCard(
    elapsedSeconds: Int?,
    referenceGroup: DurationReferenceGroup,
    nickname: String,
    seed: Int,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    isFromStopwatch: Boolean = true,
    gender: UserGender = UserGender.MALE
) {
    val isFemale = gender == UserGender.FEMALE
    val isDark = LocalFlightLogColors.current.isDark
    val mutedText = LocalFlightLogColors.current.mutedText
    val scheme = MaterialTheme.colorScheme
    val range = remember(referenceGroup, gender) { referenceGroup.rangeFor(gender) }

    val activeLanguage by AppLocaleHelper.languageFlow.collectAsStateWithLifecycle()
    val debrief = remember(elapsedSeconds, referenceGroup, nickname, seed, gender, activeLanguage) {
        if (elapsedSeconds == null) {
            FlightDebriefEngine.evaluateEntry(
                durationMinutes = null,
                group = referenceGroup,
                nickname = nickname,
                seed = seed,
                gender = gender
            )
        } else {
            FlightDebriefEngine.evaluate(
                elapsedSeconds = elapsedSeconds,
                group = referenceGroup,
                nickname = nickname,
                seed = seed,
                gender = gender
            )
        }
    }

    val accent = when (debrief.tone) {
        DebriefTone.QUICK -> scheme.primary
        DebriefTone.BALANCED -> scheme.secondary
        DebriefTone.EXTENDED -> scheme.tertiary
        DebriefTone.NEUTRAL -> scheme.onSurfaceVariant
    }
    val containerTint = when (debrief.tone) {
        DebriefTone.QUICK -> scheme.primaryContainer.copy(alpha = if (isDark) 0.28f else 0.44f)
        DebriefTone.BALANCED -> scheme.secondaryContainer.copy(alpha = if (isDark) 0.28f else 0.44f)
        DebriefTone.EXTENDED -> scheme.tertiaryContainer.copy(alpha = if (isDark) 0.28f else 0.44f)
        DebriefTone.NEUTRAL -> Color.Unspecified
    }
    val groupLabel = stringResource(referenceGroup.labelRes)
    val durationSubtitle = when {
        debrief.isDurationUnset && isFemale -> stringResource(R.string.debrief_unset_duration_female)
        debrief.isDurationUnset -> stringResource(R.string.debrief_unset_duration)
        isFromStopwatch -> stringResource(R.string.debrief_recorded_fmt, debrief.formattedElapsed)
        isFemale -> stringResource(R.string.debrief_detail_duration_fmt_female, debrief.formattedElapsed)
        else -> stringResource(R.string.debrief_detail_duration_fmt, debrief.formattedElapsed)
    }

    var spinTarget by remember { mutableFloatStateOf(0f) }
    val spinAngle by animateFloatAsState(
        targetValue = spinTarget,
        animationSpec = tween(durationMillis = 420, easing = FlightMotion.EmphasizedDecelerate),
        label = "debrief_shuffle_spin"
    )

    AvionicsCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("flight_debrief_card"),
        containerColor = containerTint,
        borderColor = accent.copy(alpha = if (isDark) 0.42f else 0.34f),
        cornerRadius = 24.dp,
        glassTier = LiquidGlassTier.BAR
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val cornerGlow = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = if (isDark) 0.17f else 0.11f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.10f, size.height * 0.08f),
                        radius = size.maxDimension * 0.64f
                    )
                    onDrawBehind {
                        drawRect(brush = cornerGlow)
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 16.dp)
            ) {
                // Header: glowing medallion + title/duration + rotating 48.dp shuffle button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(34.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = if (isDark) 0.22f else 0.14f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = AppIcons.AutoAwesome,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(if (isFemale) R.string.debrief_card_title_female else R.string.debrief_card_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = durationSubtitle,
                            style = MonoReadoutStyle.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    TactileIconButton(
                        onClick = {
                            spinTarget += 360f
                            onShuffle()
                        },
                        hapticTick = true,
                        modifier = Modifier.testTag("debrief_shuffle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.debrief_shuffle_cd),
                            tint = accent,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer { rotationZ = spinAngle }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Column(modifier = Modifier.padding(end = 8.dp)) {
                    AnimatedContent(
                        targetState = debrief,
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInVertically(tween(220, easing = FlightMotion.EmphasizedDecelerate)) { it / 10 }) togetherWith
                                (fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 12 }) using
                                SizeTransform(clip = false)
                        },
                        contentKey = { Triple(it.headline, it.styleLabel, it.healthTip) },
                        label = "debrief_text_swap"
                    ) { current ->
                        Column {
                            // Badge + persona style pill
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = accent.copy(alpha = if (isDark) 0.22f else 0.14f),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.36f))
                                ) {
                                    Text(
                                        text = current.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                                if (current.styleLabel.isNotBlank()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = scheme.onSurface.copy(alpha = if (isDark) 0.10f else 0.06f),
                                        border = BorderStroke(0.8.dp, scheme.onSurface.copy(alpha = if (isDark) 0.16f else 0.10f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(4.dp)
                                                    .background(accent.copy(alpha = 0.78f), CircleShape)
                                            )
                                            Text(
                                                text = current.styleLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = scheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = current.headline,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 23.sp,
                                color = scheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(5.dp))

                            Text(
                                text = current.encouragement,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                lineHeight = 20.sp,
                                color = scheme.onSurface.copy(alpha = if (isDark) 0.84f else 0.80f)
                            )

                            if (current.groupInsight.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.5.dp)
                                            .height(12.dp)
                                            .background(accent.copy(alpha = 0.65f), CircleShape)
                                    )
                                    Text(
                                        text = current.groupInsight,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        lineHeight = 16.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Frosted health tip callout
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = scheme.surface.copy(alpha = if (isDark) 0.56f else 0.74f),
                                border = BorderStroke(0.9.dp, accent.copy(alpha = 0.22f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Favorite,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(14.dp)
                                    )
                                    Text(
                                        text = current.healthTip,
                                        style = MaterialTheme.typography.labelMedium,
                                        lineHeight = 18.sp,
                                        color = scheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = stringResource(
                            R.string.debrief_reference_fmt,
                            groupLabel,
                            range.typicalMinMinutes,
                            range.typicalMaxMinutes,
                            range.medianMinMinutes,
                            range.medianMaxMinutes
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedText
                    )
                }
            }
        }
    }
}
