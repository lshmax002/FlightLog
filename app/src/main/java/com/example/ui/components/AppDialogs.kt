package com.example.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.R
import com.example.model.DurationReferenceGroup
import com.example.model.MoodTag
import com.example.ui.theme.LocalFlightLogColors
import com.example.util.OemCompat

private val DialogButtonShape = RoundedCornerShape(14.dp)
private val DialogButtonPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)

enum class DialogActionStyle {
    PRIMARY,
    SAVE,
    DESTRUCTIVE,
    DESTRUCTIVE_OUTLINED,
    TONAL,
    OUTLINED
}

/**
 * Full-width vertically stacked action container for confirmation dialogs.
 * Pass as `confirmButton` with `dismissButton = null` so Material 3 never lays buttons out horizontally.
 */
@Composable
fun DialogActionColumn(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

/**
 * Full-width dialog action button meeting the 48.dp minimum touch target while expanding safely
 * under larger system font scales.
 */
@Composable
fun DialogActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: DialogActionStyle = DialogActionStyle.PRIMARY,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    testTag: String? = null
) {
    val isDark = LocalFlightLogColors.current.isDark
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val errorColor = MaterialTheme.colorScheme.error
    val interactionSource = remember { MutableInteractionSource() }
    val baseModifier = modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)

    val isBold = style == DialogActionStyle.PRIMARY ||
        style == DialogActionStyle.SAVE ||
        style == DialogActionStyle.DESTRUCTIVE
    val buttonTint: Color
    val buttonBorder: Color
    val buttonContentColor: Color
    val buttonRipple: Color

    when (style) {
        DialogActionStyle.PRIMARY -> {
            buttonTint = primary.copy(alpha = if (isDark) 0.78f else 0.86f)
            buttonBorder = primary.copy(alpha = if (isDark) 0.72f else 0.68f)
            buttonContentColor = MaterialTheme.colorScheme.onPrimary
            buttonRipple = Color.White
        }
        DialogActionStyle.SAVE -> {
            buttonTint = secondary.copy(alpha = if (isDark) 0.84f else 0.90f)
            buttonBorder = secondary.copy(alpha = if (isDark) 0.78f else 0.74f)
            buttonContentColor = MaterialTheme.colorScheme.onSecondary
            buttonRipple = Color.White
        }
        DialogActionStyle.DESTRUCTIVE -> {
            buttonTint = errorColor.copy(alpha = if (isDark) 0.82f else 0.90f)
            buttonBorder = errorColor.copy(alpha = 0.76f)
            buttonContentColor = MaterialTheme.colorScheme.onError
            buttonRipple = Color.White
        }
        DialogActionStyle.DESTRUCTIVE_OUTLINED -> {
            buttonTint = errorColor.copy(alpha = if (isDark) 0.16f else 0.10f)
            buttonBorder = errorColor.copy(alpha = if (enabled && !isLoading) 0.56f else 0.22f)
            buttonContentColor = errorColor
            buttonRipple = errorColor
        }
        DialogActionStyle.TONAL -> {
            buttonTint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.42f else 0.58f)
            buttonBorder = primary.copy(alpha = if (isDark) 0.36f else 0.28f)
            buttonContentColor = MaterialTheme.colorScheme.onPrimaryContainer
            buttonRipple = primary
        }
        DialogActionStyle.OUTLINED -> {
            buttonTint = if (isDark) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f)
            } else {
                Color.White.copy(alpha = 0.56f)
            }
            buttonBorder = LocalFlightLogColors.current.hairlineBorder
            buttonContentColor = MaterialTheme.colorScheme.onSurface
            buttonRipple = primary
        }
    }

    LiquidGlassButton(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = DialogButtonShape,
        tier = LiquidGlassTier.BUTTON,
        tint = buttonTint,
        contentColor = buttonContentColor,
        borderColor = buttonBorder,
        rippleColor = buttonRipple,
        pressedScale = if (enabled && !isLoading) 0.97f else 1f,
        interactionSource = interactionSource,
        modifier = baseModifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(DialogButtonPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = buttonContentColor
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled && !isLoading) buttonContentColor else buttonContentColor.copy(alpha = 0.48f),
                fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Reusable liquid-glass radio option card for selecting [DurationReferenceGroup]
 * consistently across Settings and First-Launch Onboarding.
 */
@Composable
fun LiquidGlassReferenceGroupOption(
    group: DurationReferenceGroup,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    gender: com.example.model.UserGender = com.example.model.UserGender.MALE
) {
    val isDark = LocalFlightLogColors.current.isDark
    val primary = MaterialTheme.colorScheme.primary
    val optionShape = remember { RoundedCornerShape(16.dp) }
    val optionContentColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val optionTint = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.48f else 0.62f)
    } else if (isDark) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
    } else {
        Color.White.copy(alpha = 0.54f)
    }
    val optionBorder = if (isSelected) {
        primary.copy(alpha = if (isDark) 0.62f else 0.52f)
    } else {
        LocalFlightLogColors.current.hairlineBorder
    }

    LiquidGlassButton(
        onClick = onClick,
        shape = optionShape,
        tier = LiquidGlassTier.BUTTON,
        tint = optionTint,
        contentColor = optionContentColor,
        borderColor = optionBorder,
        pressedScale = 0.98f,
        contentAlignment = Alignment.CenterStart,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            RadioButton(
                selected = isSelected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(
                    selectedColor = primary,
                    unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 8.dp, end = 6.dp, bottom = 2.dp)
            ) {
                Text(
                    text = stringResource(group.labelRes),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = optionContentColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(group.noteResFor(gender)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Applies native Android 12+ cross-window background blur (`FLAG_BLUR_BEHIND`) behind a frosted
 * liquid-glass [Dialog] window when supported by the current device/ROM.
 */
@Composable
internal fun ApplyGlassDialogBlur(
    isDark: Boolean,
    blurRadius: Int = 38
) {
    val context = LocalContext.current
    val dialogView = LocalView.current
    SideEffect {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && OemCompat.supportsLiveBackdrop(context)) {
            runCatching {
                val window = (dialogView.parent as? DialogWindowProvider)?.window ?: return@runCatching
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                val params = window.attributes
                params.blurBehindRadius = blurRadius
                params.dimAmount = if (isDark) 0.42f else 0.28f
                window.attributes = params
            }
        }
    }
}

/**
 * Luminous frosted liquid-glass confirmation modal dialog with optional circular glass icon orb,
 * subtle accent sheen, Android 12+ cross-window blur-behind, and vertically stacked action buttons.
 *
 * Safe inside compact/freeform small windows via internal vertical scrolling.
 */
@Composable
fun LiquidGlassConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    cancelText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    icon: ImageVector? = null,
    isDestructive: Boolean = false,
    isLoading: Boolean = false,
    confirmEnabled: Boolean = true,
    cancelEnabled: Boolean = true,
    dialogTestTag: String? = null,
    confirmButtonTestTag: String? = null,
    cancelButtonTestTag: String? = null
) {
    val isDark = LocalFlightLogColors.current.isDark
    val accentColor = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    val dialogShape = remember { RoundedCornerShape(30.dp) }

    Dialog(
        onDismissRequest = {
            if (!isLoading && cancelEnabled) {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ApplyGlassDialogBlur(isDark = isDark)

        CompositionLocalProvider(LocalLiquidBackdrop provides null) {
            val glassTint = if (isDark) {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.66f)
            } else {
                Color.White.copy(alpha = 0.72f)
            }
            val glassBorder = if (isDark) {
                accentColor.copy(alpha = if (isDestructive) 0.36f else 0.34f)
            } else {
                Color.White.copy(alpha = 0.92f)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 392.dp)
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .liquidGlass(
                        shape = dialogShape,
                        tier = LiquidGlassTier.BAR,
                        tint = glassTint,
                        borderColor = glassBorder
                    )
                    .clip(dialogShape)
                    .background(
                        Brush.verticalGradient(
                            0.0f to (if (isDark) accentColor.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.36f)),
                            0.46f to Color.Transparent,
                            1.0f to accentColor.copy(alpha = if (isDark) 0.06f else 0.05f)
                        )
                    )
                    .then(if (dialogTestTag != null) Modifier.testTag(dialogTestTag) else Modifier)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (icon != null) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tier = LiquidGlassTier.CHIP,
                                    tint = accentColor.copy(alpha = if (isDark) 0.22f else 0.14f),
                                    borderColor = accentColor.copy(alpha = if (isDark) 0.44f else 0.34f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    DialogActionColumn {
                        DialogActionButton(
                            text = confirmText,
                            onClick = onConfirm,
                            style = if (isDestructive) DialogActionStyle.DESTRUCTIVE else DialogActionStyle.PRIMARY,
                            enabled = confirmEnabled,
                            isLoading = isLoading,
                            testTag = confirmButtonTestTag
                        )
                        DialogActionButton(
                            text = cancelText,
                            onClick = onDismiss,
                            style = DialogActionStyle.OUTLINED,
                            enabled = cancelEnabled && !isLoading,
                            testTag = cancelButtonTestTag
                        )
                    }
                }
            }
        }
    }
}

/**
 * Secondary confirmation dialog shown before closing an editor surface.
 *
 * Rendered inside a luminous frosted liquid-glass dialog container with vertically stacked
 * liquid-glass action buttons (Save, Continue Editing, Discard).
 */
@Composable
fun UnsavedChangesDialog(
    title: String,
    message: String,
    hasUnsavedContent: Boolean,
    onContinueEditing: () -> Unit,
    onDiscard: () -> Unit,
    onSave: (() -> Unit)? = null,
    isSaving: Boolean = false,
    dialogTestTag: String? = null,
    saveButtonTestTag: String? = null,
    keepButtonTestTag: String? = null,
    discardButtonTestTag: String? = null
) {
    val view = LocalView.current
    val isDark = LocalFlightLogColors.current.isDark
    val primary = MaterialTheme.colorScheme.primary
    val showSaveOption = hasUnsavedContent && onSave != null
    val dialogShape = remember { RoundedCornerShape(30.dp) }
    Dialog(
        onDismissRequest = {
            if (!isSaving) {
                view.performTapHaptic()
                onContinueEditing()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ApplyGlassDialogBlur(isDark = isDark)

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
                    .widthIn(max = 392.dp)
                    .padding(horizontal = 24.dp, vertical = 20.dp)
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
                            1.0f to primary.copy(alpha = if (isDark) 0.05f else 0.04f)
                        )
                    )
                    .then(if (dialogTestTag != null) Modifier.testTag(dialogTestTag) else Modifier)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 22.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    DialogActionColumn {
                        if (showSaveOption) {
                            DialogActionButton(
                                text = stringResource(R.string.editor_discard_save),
                                onClick = { onSave.invoke() },
                                style = DialogActionStyle.SAVE,
                                enabled = !isSaving,
                                isLoading = isSaving,
                                testTag = saveButtonTestTag
                            )
                        }
                        DialogActionButton(
                            text = stringResource(R.string.editor_discard_keep),
                            onClick = {
                                view.performTapHaptic()
                                onContinueEditing()
                            },
                            style = DialogActionStyle.OUTLINED,
                            enabled = !isSaving,
                            testTag = keepButtonTestTag
                        )
                        DialogActionButton(
                            text = stringResource(R.string.editor_discard_confirm),
                            onClick = {
                                view.performTapHaptic()
                                onDiscard()
                            },
                            style = DialogActionStyle.DESTRUCTIVE,
                            enabled = !isSaving,
                            testTag = discardButtonTestTag
                        )
                    }
                }
            }
        }
    }
}

/**
 * Pure check determining whether the entry editor holds newly added or modified content that
 * warrants offering a "Save" action alongside "Continue Editing" and "Discard".
 */
internal fun hasEntryEditorUnsavedContent(
    fromStopwatch: Boolean,
    initialStartMillis: Long,
    currentStartMillis: Long,
    initialEndMillis: Long,
    currentEndMillis: Long,
    initialDurationText: String,
    currentDurationText: String,
    initialMoods: Set<MoodTag>,
    currentMoods: Set<MoodTag>,
    initialIntensity: Int?,
    currentIntensity: Int?,
    initialNote: String,
    currentNote: String,
    initialFavorite: Boolean,
    currentFavorite: Boolean
): Boolean {
    if (fromStopwatch) return true
    return currentStartMillis != initialStartMillis ||
        currentEndMillis != initialEndMillis ||
        currentDurationText.trim() != initialDurationText.trim() ||
        currentMoods != initialMoods ||
        currentIntensity != initialIntensity ||
        currentNote.trim() != initialNote.trim() ||
        currentFavorite != initialFavorite
}

/**
 * Computes initial `(startMillis, endMillis, durationMinutes)` for [EntryEditorSheet].
 * When opened from a stopped stopwatch, anchors `endMillis` at [nowMillis] and places
 * `startMillis` backwards by [stopwatchElapsedSeconds] instead of pushing the end into the future.
 */
internal fun computeInitialEditorWindow(
    editingOccurredAtMillis: Long?,
    editingDurationMinutes: Int?,
    prefilledDurationMinutes: Int?,
    fromStopwatch: Boolean,
    stopwatchElapsedSeconds: Int?,
    nowMillis: Long,
    editingDurationMillis: Long? = null,
    stopwatchElapsedMillis: Long? = null
): Triple<Long, Long, Int?> {
    if (editingOccurredAtMillis != null) {
        val dur = editingDurationMinutes ?: prefilledDurationMinutes
        val durMs = editingDurationMillis ?: ((dur ?: 0) * 60_000L)
        return Triple(editingOccurredAtMillis, editingOccurredAtMillis + durMs.coerceAtLeast(0L), dur)
    }
    if (fromStopwatch) {
        val elapsedMs = (stopwatchElapsedMillis ?: ((stopwatchElapsedSeconds ?: 0).toLong() * 1_000L))
            .coerceAtLeast(0L)
        val start = (nowMillis - elapsedMs).coerceAtLeast(0L)
        return Triple(start, nowMillis, prefilledDurationMinutes)
    }
    return Triple(nowMillis, nowMillis + (prefilledDurationMinutes ?: 0) * 60_000L, prefilledDurationMinutes)
}
