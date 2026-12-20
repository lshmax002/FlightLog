package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BatchEntryUpdate
import com.example.model.BatchFieldUpdate
import com.example.model.EntryConstraints
import com.example.model.MoodTag
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoReadoutStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class BatchNoteMode {
    UNCHANGED,
    REPLACE,
    CLEAR
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BatchEditSheet(
    selectedCount: Int,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onApply: (BatchEntryUpdate) -> Unit,
    onApplyAnimationComplete: (() -> Unit)? = null
) {
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var favoriteUpdate by remember { mutableStateOf<BatchFieldUpdate<Boolean>>(BatchFieldUpdate.Unchanged) }
    var moodUpdate by remember { mutableStateOf<BatchFieldUpdate<Set<MoodTag>>>(BatchFieldUpdate.Unchanged) }
    var intensityUpdate by remember { mutableStateOf<BatchFieldUpdate<Int?>>(BatchFieldUpdate.Unchanged) }
    var noteMode by remember { mutableStateOf(BatchNoteMode.UNCHANGED) }
    var noteText by remember { mutableStateOf("") }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var allowDismiss by remember { mutableStateOf(false) }
    var sheetReopenKey by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val draftUpdate = BatchEntryUpdate(
        mood = moodUpdate,
        intensity = intensityUpdate,
        isFavorite = favoriteUpdate,
        note = when (noteMode) {
            BatchNoteMode.UNCHANGED -> BatchFieldUpdate.Unchanged
            BatchNoteMode.REPLACE -> BatchFieldUpdate.Set(noteText.trim().takeIf { it.isNotEmpty() })
            BatchNoteMode.CLEAR -> BatchFieldUpdate.Set(null)
        }
    )

    val hasChanges = draftUpdate.hasAnyChange
    val currentIsSaving by rememberUpdatedState(isSaving)
    val currentHasChanges by rememberUpdatedState(hasChanges)
    val currentAllowDismiss by rememberUpdatedState(allowDismiss)

    var exitMode by remember { mutableStateOf(EditorExitMode.NONE) }
    val isDissolving = exitMode != EditorExitMode.NONE
    val dissolveAnim = remember { Animatable(0f) }

    fun startSaveDissolveExit() {
        if (exitMode != EditorExitMode.NONE) return
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        exitMode = EditorExitMode.SAVE
        showDiscardDialog = false
        scope.launch {
            dissolveAnim.snapTo(0f)
            dissolveAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(DISSOLVE_DURATION_MS, easing = LinearEasing)
            )
            allowDismiss = true
            if (onApplyAnimationComplete != null) {
                onApplyAnimationComplete()
            } else {
                onDismiss()
            }
        }
    }

    fun startDiscardDissolveExit() {
        if (exitMode != EditorExitMode.NONE) return
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        showDiscardDialog = false
        exitMode = EditorExitMode.DISCARD
        scope.launch {
            dissolveAnim.snapTo(0f)
            dissolveAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(DISCARD_DISSOLVE_DURATION_MS, easing = LinearEasing)
            )
            allowDismiss = true
            onDismiss()
        }
    }

    fun requestClose() {
        if (isSaving || isDissolving) return
        if (hasChanges) {
            showDiscardDialog = true
        } else {
            allowDismiss = true
            onDismiss()
        }
    }

    fun applyChanges() {
        if (isSaving || isDissolving || !hasChanges || selectedCount <= 0) return
        view.performConfirmHaptic()
        showDiscardDialog = false
        onApply(draftUpdate)
        startSaveDissolveExit()
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.primary
    )
    val unchangedLabel = stringResource(R.string.batch_edit_unchanged)
    val clearLabel = stringResource(R.string.batch_edit_clear_field)

    var reopenAttempts by remember { mutableIntStateOf(0) }
    key(sheetReopenKey) {
        val sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { target ->
                if (target == SheetValue.Hidden && !currentAllowDismiss) {
                    when {
                        currentIsSaving -> false
                        currentHasChanges -> {
                            showDiscardDialog = true
                            false
                        }
                        else -> true
                    }
                } else {
                    true
                }
            }
        )
        var hasBeenVisible by remember { mutableStateOf(false) }

        LaunchedEffect(sheetState.isVisible, sheetState.targetValue) {
            if (sheetState.isVisible || sheetState.targetValue != SheetValue.Hidden) {
                hasBeenVisible = true
                reopenAttempts = 0
            }
        }

        fun keepEditing() {
            showDiscardDialog = false
            scope.launch {
                if (!sheetState.isVisible && sheetState.targetValue == SheetValue.Hidden && !currentAllowDismiss) {
                    val showed = try {
                        sheetState.show()
                        true
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        false
                    }
                    if ((!showed || (!sheetState.isVisible && sheetState.targetValue == SheetValue.Hidden)) &&
                        !currentAllowDismiss && !showDiscardDialog && !isDissolving && reopenAttempts < 2
                    ) {
                        reopenAttempts += 1
                        sheetReopenKey += 1
                    }
                }
            }
        }

        LaunchedEffect(
            hasBeenVisible,
            sheetState.currentValue,
            sheetState.targetValue,
            sheetState.isVisible,
            allowDismiss,
            showDiscardDialog,
            isDissolving
        ) {
            if (hasBeenVisible && !allowDismiss && !showDiscardDialog && !isDissolving &&
                !sheetState.isVisible &&
                sheetState.currentValue == SheetValue.Hidden &&
                sheetState.targetValue == SheetValue.Hidden
            ) {
                delay(80L)
                if (!allowDismiss && !showDiscardDialog && !isDissolving &&
                    !sheetState.isVisible &&
                    sheetState.currentValue == SheetValue.Hidden &&
                    sheetState.targetValue == SheetValue.Hidden
                ) {
                    val showed = try {
                        sheetState.show()
                        true
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        false
                    }
                    if ((!showed || (!sheetState.isVisible && sheetState.targetValue == SheetValue.Hidden)) &&
                        !allowDismiss && !showDiscardDialog && !isDissolving && reopenAttempts < 2
                    ) {
                        reopenAttempts += 1
                        sheetReopenKey += 1
                    }
                }
            }
        }

        val sheetShape = remember { RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp) }
        val sheetScrimColor by animateColorAsState(
            targetValue = if (isDissolving) Color.Transparent else BottomSheetDefaults.ScrimColor,
            animationSpec = tween(durationMillis = if (exitMode == EditorExitMode.DISCARD) 240 else 420),
            label = "batch_sheet_scrim"
        )

        ModalBottomSheet(
            onDismissRequest = { if (!isDissolving) requestClose() },
            sheetState = sheetState,
            properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            scrimColor = sheetScrimColor,
            tonalElevation = 0.dp,
            dragHandle = null,
            shape = sheetShape
        ) {
            CompositionLocalProvider(LocalLiquidBackdrop provides null) {
            BackHandler(enabled = true) {
                if (!isDissolving) requestClose()
            }
            Box(modifier = Modifier.fillMaxWidth()) {
                val dissolveModifier = when (exitMode) {
                    EditorExitMode.SAVE -> Modifier.dissolveSheetContent(
                        isDissolving = true,
                        progressProvider = { dissolveAnim.value }
                    )
                    EditorExitMode.DISCARD -> Modifier.ashDissolveSheetContent(
                        isDissolving = true,
                        progressProvider = { dissolveAnim.value }
                    )
                    EditorExitMode.NONE -> Modifier
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(dissolveModifier)
                        .clip(sheetShape)
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 36.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f))
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 24.dp)
                            .navigationBarsPadding()
                            .imePadding()
                    ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.batch_edit_title, selectedCount),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                val isDarkBatch = LocalFlightLogColors.current.isDark
                TactileIconButton(
                    onClick = { requestClose() },
                    modifier = Modifier.testTag("batch_edit_close_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tier = LiquidGlassTier.CHIP,
                                tint = MaterialTheme.colorScheme.surfaceVariant.copy(
                                    alpha = if (isDarkBatch) 0.42f else 0.62f
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.detail_cancel),
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.batch_edit_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Favorite state
            Text(
                text = stringResource(R.string.batch_edit_favorite_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = favoriteUpdate is BatchFieldUpdate.Unchanged,
                    onClick = { favoriteUpdate = BatchFieldUpdate.Unchanged },
                    label = { Text(unchangedLabel) },
                    colors = chipColors
                )
                FilterChip(
                    selected = favoriteUpdate == BatchFieldUpdate.Set(true),
                    onClick = { favoriteUpdate = BatchFieldUpdate.Set(true) },
                    leadingIcon = {
                        Icon(
                            imageVector = AppIcons.Star,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(stringResource(R.string.batch_edit_favorite_on)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.tertiary
                    ),
                    modifier = Modifier.testTag("batch_edit_fav_on")
                )
                FilterChip(
                    selected = favoriteUpdate == BatchFieldUpdate.Set(false),
                    onClick = { favoriteUpdate = BatchFieldUpdate.Set(false) },
                    leadingIcon = {
                        Icon(
                            imageVector = AppIcons.StarOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(stringResource(R.string.batch_edit_favorite_off)) },
                    colors = chipColors,
                    modifier = Modifier.testTag("batch_edit_fav_off")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Mood tags
            Text(
                text = stringResource(R.string.editor_mood_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = moodUpdate is BatchFieldUpdate.Unchanged,
                    onClick = { moodUpdate = BatchFieldUpdate.Unchanged },
                    label = { Text(unchangedLabel) },
                    colors = chipColors
                )
                FilterChip(
                    selected = moodUpdate == BatchFieldUpdate.Set<Set<MoodTag>>(emptySet()),
                    onClick = { moodUpdate = BatchFieldUpdate.Set(emptySet()) },
                    label = { Text(clearLabel) },
                    colors = chipColors
                )
                MoodTag.entries.forEach { mood ->
                    val currentSet = (moodUpdate as? BatchFieldUpdate.Set<Set<MoodTag>>)?.value ?: emptySet()
                    val selected = mood in currentSet
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val next = if (selected) currentSet - mood else currentSet + mood
                            moodUpdate = BatchFieldUpdate.Set(next)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = mood.icon,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text(stringResource(mood.labelRes)) },
                        colors = chipColors
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Intensity
            Text(
                text = stringResource(R.string.editor_intensity_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = intensityUpdate is BatchFieldUpdate.Unchanged,
                    onClick = { intensityUpdate = BatchFieldUpdate.Unchanged },
                    label = { Text(unchangedLabel) },
                    colors = chipColors
                )
                FilterChip(
                    selected = intensityUpdate == BatchFieldUpdate.Set<Int?>(null),
                    onClick = { intensityUpdate = BatchFieldUpdate.Set(null) },
                    label = { Text(clearLabel) },
                    colors = chipColors
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            val currentBatchIntensity = (intensityUpdate as? BatchFieldUpdate.Set<Int?>)?.value
            IntensityStarBar(
                selectedIntensity = currentBatchIntensity,
                onSelect = { level ->
                    intensityUpdate = if (level == null) BatchFieldUpdate.Set(null) else BatchFieldUpdate.Set(level)
                },
                allowToggleOff = false,
                showCaption = true,
                testTagPrefix = "batch_edit_intensity_"
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Note mode
            Text(
                text = stringResource(R.string.editor_note_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = noteMode == BatchNoteMode.UNCHANGED,
                    onClick = { noteMode = BatchNoteMode.UNCHANGED },
                    label = { Text(unchangedLabel) },
                    colors = chipColors
                )
                FilterChip(
                    selected = noteMode == BatchNoteMode.REPLACE,
                    onClick = { noteMode = BatchNoteMode.REPLACE },
                    label = { Text(stringResource(R.string.batch_edit_note_replace)) },
                    colors = chipColors,
                    modifier = Modifier.testTag("batch_edit_note_replace")
                )
                FilterChip(
                    selected = noteMode == BatchNoteMode.CLEAR,
                    onClick = { noteMode = BatchNoteMode.CLEAR },
                    label = { Text(clearLabel) },
                    colors = chipColors
                )
            }
            AnimatedVisibility(
                visible = noteMode == BatchNoteMode.REPLACE,
                enter = expandVertically(tween(240, easing = FlightMotion.EmphasizedDecelerate)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
            ) {
                Column {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { raw -> noteText = raw.take(EntryConstraints.MAX_NOTE_LENGTH) },
                        placeholder = { Text(stringResource(R.string.editor_note_hint)) },
                        supportingText = {
                            Text("${noteText.length}/${EntryConstraints.MAX_NOTE_LENGTH}")
                        },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("batch_edit_note_input")
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            val applyInteraction = remember { MutableInteractionSource() }
            val applyEnabled = !isSaving && draftUpdate.hasAnyChange && selectedCount > 0
            val saveColor = MaterialTheme.colorScheme.secondary
            val onSaveColor = MaterialTheme.colorScheme.onSecondary
            val isDarkApply = LocalFlightLogColors.current.isDark
            LiquidGlassButton(
                onClick = { applyChanges() },
                enabled = applyEnabled,
                shape = RoundedCornerShape(16.dp),
                tier = LiquidGlassTier.BUTTON,
                tint = if (applyEnabled) {
                    saveColor.copy(alpha = if (isDarkApply) 0.84f else 0.90f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f)
                },
                contentColor = if (applyEnabled) {
                    onSaveColor
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                borderColor = if (applyEnabled) {
                    saveColor.copy(alpha = 0.78f)
                } else {
                    LocalFlightLogColors.current.hairlineBorder
                },
                rippleColor = if (applyEnabled) Color.White else saveColor,
                interactionSource = applyInteraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("batch_edit_apply_button")
            ) {
                AnimatedContent(
                    targetState = isSaving,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "batch_apply_label"
                ) { saving ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (saving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = onSaveColor,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.editor_saving),
                                color = onSaveColor,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.batch_edit_apply, selectedCount),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (applyEnabled) {
                                    onSaveColor
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            }
        }
            when (exitMode) {
                EditorExitMode.SAVE -> ParticleDissolveOverlay(
                    progressProvider = { dissolveAnim.value },
                    modifier = Modifier.matchParentSize()
                )
                EditorExitMode.DISCARD -> DiscardDissolveOverlay(
                    progressProvider = { dissolveAnim.value },
                    modifier = Modifier.matchParentSize()
                )
                EditorExitMode.NONE -> Unit
            }
            }
            }
        }

        if (showDiscardDialog) {
            UnsavedChangesDialog(
                title = stringResource(R.string.batch_edit_discard_title),
                message = stringResource(R.string.batch_edit_discard_message, selectedCount),
                hasUnsavedContent = hasChanges && selectedCount > 0,
                onContinueEditing = { keepEditing() },
                onDiscard = {
                    view.performTickHaptic()
                    startDiscardDissolveExit()
                },
                onSave = { applyChanges() },
                isSaving = isSaving,
                dialogTestTag = "batch_edit_discard_dialog",
                saveButtonTestTag = "batch_edit_discard_save_button",
                keepButtonTestTag = "batch_edit_discard_keep_button",
                discardButtonTestTag = "batch_edit_discard_confirm_button"
            )
        }
    }
}
