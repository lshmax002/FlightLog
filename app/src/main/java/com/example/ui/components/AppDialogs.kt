package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MoodTag
import com.example.ui.theme.LocalFlightLogColors

private val DialogButtonShape = RoundedCornerShape(14.dp)
private val DialogButtonPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)

enum class DialogActionStyle {
    PRIMARY,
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
    val interactionSource = remember { MutableInteractionSource() }
    val baseModifier = modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .pressScale(interactionSource, pressedScale = if (enabled && !isLoading) 0.98f else 1f)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)

    val isBold = style == DialogActionStyle.PRIMARY || style == DialogActionStyle.DESTRUCTIVE
    val buttonContent: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = when (style) {
                        DialogActionStyle.PRIMARY -> MaterialTheme.colorScheme.onPrimary
                        DialogActionStyle.DESTRUCTIVE -> MaterialTheme.colorScheme.onError
                        DialogActionStyle.DESTRUCTIVE_OUTLINED -> MaterialTheme.colorScheme.error
                        DialogActionStyle.TONAL, DialogActionStyle.OUTLINED -> MaterialTheme.colorScheme.onSurface
                    }
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }

    when (style) {
        DialogActionStyle.PRIMARY -> {
            Button(
                onClick = onClick,
                enabled = enabled && !isLoading,
                shape = DialogButtonShape,
                contentPadding = DialogButtonPadding,
                interactionSource = interactionSource,
                modifier = baseModifier
            ) {
                buttonContent()
            }
        }
        DialogActionStyle.DESTRUCTIVE -> {
            Button(
                onClick = onClick,
                enabled = enabled && !isLoading,
                shape = DialogButtonShape,
                contentPadding = DialogButtonPadding,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                interactionSource = interactionSource,
                modifier = baseModifier
            ) {
                buttonContent()
            }
        }
        DialogActionStyle.DESTRUCTIVE_OUTLINED -> {
            val errorColor = MaterialTheme.colorScheme.error
            OutlinedButton(
                onClick = onClick,
                enabled = enabled && !isLoading,
                shape = DialogButtonShape,
                contentPadding = DialogButtonPadding,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (enabled && !isLoading) errorColor.copy(alpha = 0.52f)
                    else errorColor.copy(alpha = 0.22f)
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = errorColor
                ),
                interactionSource = interactionSource,
                modifier = baseModifier
            ) {
                buttonContent()
            }
        }
        DialogActionStyle.TONAL -> {
            FilledTonalButton(
                onClick = onClick,
                enabled = enabled && !isLoading,
                shape = DialogButtonShape,
                contentPadding = DialogButtonPadding,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                interactionSource = interactionSource,
                modifier = baseModifier
            ) {
                buttonContent()
            }
        }
        DialogActionStyle.OUTLINED -> {
            val borderColor = LocalFlightLogColors.current.hairlineBorder
            OutlinedButton(
                onClick = onClick,
                enabled = enabled && !isLoading,
                shape = DialogButtonShape,
                contentPadding = DialogButtonPadding,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (enabled && !isLoading) borderColor else borderColor.copy(alpha = 0.4f)
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                interactionSource = interactionSource,
                modifier = baseModifier
            ) {
                buttonContent()
            }
        }
    }
}

/**
 * Secondary confirmation dialog shown before closing an editor surface.
 *
 * When [hasUnsavedContent] is true and [onSave] is provided, displays three vertically stacked
 * options (Save, Continue Editing, Discard). Otherwise displays two (Continue Editing, Discard).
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
    val showSaveOption = hasUnsavedContent && onSave != null
    CompositionLocalProvider(LocalLiquidBackdrop provides null) {
    AlertDialog(
        onDismissRequest = {
            if (!isSaving) {
                view.performTapHaptic()
                onContinueEditing()
            }
        },
        modifier = if (dialogTestTag != null) Modifier.testTag(dialogTestTag) else Modifier,
        shape = RoundedCornerShape(26.dp),
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(text = message)
        },
        confirmButton = {
            DialogActionColumn {
                if (showSaveOption) {
                    DialogActionButton(
                        text = stringResource(R.string.editor_discard_save),
                        onClick = { onSave.invoke() },
                        style = DialogActionStyle.PRIMARY,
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
                    style = DialogActionStyle.TONAL,
                    enabled = !isSaving,
                    testTag = keepButtonTestTag
                )
                DialogActionButton(
                    text = stringResource(R.string.editor_discard_confirm),
                    onClick = {
                        view.performTapHaptic()
                        onDiscard()
                    },
                    style = if (showSaveOption) {
                        DialogActionStyle.DESTRUCTIVE_OUTLINED
                    } else {
                        DialogActionStyle.DESTRUCTIVE
                    },
                    enabled = !isSaving,
                    testTag = discardButtonTestTag
                )
            }
        }
    )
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
