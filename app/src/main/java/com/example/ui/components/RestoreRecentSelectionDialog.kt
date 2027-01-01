package com.example.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.DateTimeUtils
import com.example.model.FlightEntry
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoReadoutStyle
import com.example.util.AppLocaleHelper
import com.example.util.OemCompat
import kotlinx.coroutines.delay

const val MAX_RESTORE_RECENT_SELECTION = 3

/**
 * Liquid-glass multi-select modal dialog letting the user pick up to [maxSelection] hidden
 * records from the past 24 hours to restore back to the home Recent list.
 */
@Composable
fun RestoreRecentSelectionDialog(
    entries: List<FlightEntry>,
    intervalMap: Map<String, Long?>,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    maxSelection: Int = MAX_RESTORE_RECENT_SELECTION
) {
    val view = LocalView.current
    val context = LocalContext.current
    val isDark = LocalFlightLogColors.current.isDark
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val dialogShape = remember { RoundedCornerShape(30.dp) }

    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var capNudgeTrigger by remember { mutableIntStateOf(0) }
    var isCapHighlighted by remember { mutableStateOf(false) }

    LaunchedEffect(entries) {
        if (entries.isEmpty()) {
            onDismiss()
        } else {
            val valid = entries.mapTo(HashSet()) { it.id }
            val filtered = selectedIds.filterTo(LinkedHashSet()) { it in valid }
            if (filtered.size != selectedIds.size) {
                selectedIds = filtered
            }
        }
    }

    LaunchedEffect(capNudgeTrigger) {
        if (capNudgeTrigger > 0) {
            isCapHighlighted = true
            delay(900L)
            isCapHighlighted = false
        }
    }

    Dialog(
        onDismissRequest = {
            view.performTapHaptic()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // Apply native Android 12+ cross-window background blur behind the glass dialog when supported.
        val dialogView = LocalView.current
        SideEffect {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && OemCompat.supportsLiveBackdrop(context)) {
                runCatching {
                    val window = (dialogView.parent as? DialogWindowProvider)?.window ?: return@runCatching
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    val params = window.attributes
                    params.blurBehindRadius = 38
                    params.dimAmount = if (isDark) 0.42f else 0.28f
                    window.attributes = params
                }
            }
        }

        // Separate Dialog window uses optical frosted liquid-glass fallback without cross-window capture.
        CompositionLocalProvider(LocalLiquidBackdrop provides null) {
            val glassTint = if (isDark) {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.66f)
            } else {
                Color.White.copy(alpha = 0.72f)
            }
            val glassBorder = if (isDark) {
                primary.copy(alpha = 0.34f)
            } else {
                Color.White.copy(alpha = 0.92f)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 416.dp)
                    .padding(horizontal = 20.dp, vertical = 24.dp)
                    .liquidGlass(
                        shape = dialogShape,
                        tier = LiquidGlassTier.BAR,
                        tint = glassTint,
                        borderColor = glassBorder
                    )
                    .clip(dialogShape)
                    .background(
                        Brush.verticalGradient(
                            0.0f to (if (isDark) primary.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.32f)),
                            0.45f to Color.Transparent,
                            1.0f to (if (isDark) MaterialTheme.colorScheme.secondary.copy(alpha = 0.05f) else primary.copy(alpha = 0.04f))
                        )
                    )
                    .testTag("restore_recent_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tier = LiquidGlassTier.CHIP,
                                tint = MaterialTheme.colorScheme.primaryContainer.copy(
                                    alpha = if (isDark) 0.46f else 0.64f
                                ),
                                borderColor = primary.copy(alpha = 0.42f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.Visibility,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = stringResource(R.string.recent_restore_dialog_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = stringResource(R.string.recent_restore_dialog_subtitle, maxSelection),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val isAtLimit = selectedIds.size >= maxSelection
                    val counterTint by animateColorAsState(
                        targetValue = when {
                            isCapHighlighted -> tertiary.copy(alpha = if (isDark) 0.34f else 0.24f)
                            isAtLimit -> primary.copy(alpha = if (isDark) 0.28f else 0.20f)
                            selectedIds.isNotEmpty() -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.42f else 0.56f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.32f else 0.52f)
                        },
                        animationSpec = tween(200),
                        label = "restore_cap_chip_bg"
                    )
                    val counterBorder by animateColorAsState(
                        targetValue = when {
                            isCapHighlighted -> tertiary.copy(alpha = 0.72f)
                            isAtLimit -> primary.copy(alpha = 0.64f)
                            selectedIds.isNotEmpty() -> primary.copy(alpha = 0.40f)
                            else -> LocalFlightLogColors.current.hairlineBorder
                        },
                        animationSpec = tween(200),
                        label = "restore_cap_chip_border"
                    )
                    val counterTextColor = when {
                        isCapHighlighted -> tertiary
                        selectedIds.isNotEmpty() -> primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Box(
                        modifier = Modifier
                            .liquidGlass(
                                shape = CircleShape,
                                tier = LiquidGlassTier.CHIP,
                                tint = counterTint,
                                borderColor = counterBorder
                            )
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                            .testTag("restore_recent_selection_counter")
                    ) {
                        Text(
                            text = if (isAtLimit) {
                                stringResource(R.string.recent_restore_limit_reached, selectedIds.size, maxSelection)
                            } else {
                                stringResource(R.string.recent_restore_selected_count, selectedIds.size, maxSelection)
                            },
                            style = MonoReadoutStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = counterTextColor
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 316.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        entries.forEach { entry ->
                            val isSelected = entry.id in selectedIds
                            val isCappedOut = isAtLimit && !isSelected
                            RestoreRecentEntryOptionRow(
                                entry = entry,
                                intervalMillis = intervalMap[entry.id],
                                isSelected = isSelected,
                                isCappedOut = isCappedOut,
                                onToggle = {
                                    if (isSelected) {
                                        view.performTapHaptic()
                                        selectedIds = selectedIds - entry.id
                                    } else if (selectedIds.size < maxSelection) {
                                        view.performTickHaptic()
                                        selectedIds = selectedIds + entry.id
                                    } else {
                                        view.performTapHaptic()
                                        capNudgeTrigger += 1
                                    }
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    DialogActionColumn {
                        DialogActionButton(
                            text = if (selectedIds.isEmpty()) {
                                stringResource(R.string.recent_restore_confirm_empty)
                            } else {
                                stringResource(R.string.recent_restore_confirm_count, selectedIds.size)
                            },
                            onClick = {
                                val chosenOrdered = entries
                                    .asSequence()
                                    .filter { it.id in selectedIds }
                                    .take(maxSelection)
                                    .map { it.id }
                                    .toList()
                                if (chosenOrdered.isNotEmpty()) {
                                    view.performConfirmHaptic()
                                    onConfirm(chosenOrdered)
                                }
                            },
                            style = DialogActionStyle.PRIMARY,
                            enabled = selectedIds.isNotEmpty(),
                            testTag = "restore_recent_confirm_button"
                        )
                        DialogActionButton(
                            text = stringResource(R.string.detail_cancel),
                            onClick = {
                                view.performTapHaptic()
                                onDismiss()
                            },
                            style = DialogActionStyle.OUTLINED,
                            testTag = "restore_recent_cancel_button"
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RestoreRecentEntryOptionRow(
    entry: FlightEntry,
    intervalMillis: Long?,
    isSelected: Boolean,
    isCappedOut: Boolean,
    onToggle: () -> Unit
) {
    val isDark = LocalFlightLogColors.current.isDark
    val primary = MaterialTheme.colorScheme.primary
    val optionShape = remember { RoundedCornerShape(18.dp) }

    val optionTint by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.50f else 0.66f)
            isDark -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isCappedOut) 0.18f else 0.30f)
            else -> Color.White.copy(alpha = if (isCappedOut) 0.38f else 0.56f)
        },
        animationSpec = tween(180),
        label = "restore_option_tint"
    )
    val optionBorder by animateColorAsState(
        targetValue = if (isSelected) {
            primary.copy(alpha = if (isDark) 0.72f else 0.62f)
        } else {
            LocalFlightLogColors.current.hairlineBorder.copy(alpha = if (isCappedOut) 0.45f else 0.85f)
        },
        animationSpec = tween(180),
        label = "restore_option_border"
    )
    val checkFill by animateColorAsState(
        targetValue = if (isSelected) primary else Color.Transparent,
        animationSpec = tween(160),
        label = "restore_option_check_fill"
    )
    val checkRing by animateColorAsState(
        targetValue = when {
            isSelected -> primary
            isCappedOut -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        },
        animationSpec = tween(160),
        label = "restore_option_check_ring"
    )

    val activeLanguage by AppLocaleHelper.languageFlow.collectAsStateWithLifecycle()
    val timeText = remember(entry.occurredAtMillis, activeLanguage) { DateTimeUtils.formatTime(entry.occurredAtMillis) }
    val monthDayText = remember(entry.occurredAtMillis, activeLanguage) { DateTimeUtils.formatMonthDay(entry.occurredAtMillis) }
    val intervalText = intervalMillis?.let {
        stringResource(R.string.counter_interval_prefix, DateTimeUtils.formatIntervalCompact(it))
    } ?: stringResource(R.string.counter_first_record)

    LiquidGlassButton(
        onClick = onToggle,
        shape = optionShape,
        tier = LiquidGlassTier.BUTTON,
        tint = optionTint,
        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        borderColor = optionBorder,
        pressedScale = if (isCappedOut) 0.995f else 0.98f,
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { selected = isSelected }
            .testTag("restore_recent_option_${entry.id}")
    ) {
        val contentAlpha = if (isCappedOut) 0.56f else 1f
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(checkFill)
                    .border(width = 1.6.dp, color = checkRing, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = isSelected,
                    enter = fadeIn(tween(140)) + scaleIn(tween(160), initialScale = 0.6f),
                    exit = fadeOut(tween(100)) + scaleOut(tween(120), targetScale = 0.6f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = timeText,
                        style = MonoMetricStyle.copy(fontSize = 15.sp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = monthDayText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
                    )
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalFlightLogColors.current.mutedText.copy(alpha = contentAlpha)
                    )
                    Text(
                        text = intervalText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = contentAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entry.isFavorite) {
                        Icon(
                            imageVector = AppIcons.Star,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.tertiary.copy(alpha = contentAlpha)
                        )
                    }
                }

                val effectiveDurMs = entry.effectiveDurationMillis
                val note = entry.note?.trim().orEmpty()
                if (effectiveDurMs != null || entry.moodTags.isNotEmpty() || entry.intensity != null || note.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        effectiveDurMs?.let { durMs ->
                            val durLabel = remember(durMs) { DateTimeUtils.formatStopwatchMillis(durMs) }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
                                )
                                Text(
                                    text = durLabel,
                                    style = MonoReadoutStyle.copy(fontSize = 11.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        entry.intensity?.let { IntensityDots(intensity = it) }
                        entry.moodTags.take(2).forEach { mood ->
                            MoodBadge(mood = mood)
                        }
                    }
                    if (note.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = LocalFlightLogColors.current.mutedText.copy(alpha = contentAlpha),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
