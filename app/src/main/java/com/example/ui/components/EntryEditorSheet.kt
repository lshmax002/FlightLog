package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.DateTimeUtils
import com.example.domain.FlightDebriefEngine
import com.example.model.DurationReferenceGroup
import com.example.model.EntryConstraints
import com.example.model.EntryDraft
import com.example.model.FlightEntry
import com.example.model.MoodTag
import com.example.ui.theme.LocalFlightLogColors
import com.example.ui.theme.MonoReadoutStyle
import com.example.util.AppLocaleHelper
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DURATION_PRESETS = listOf(5, 10, 15, 20, 30, 45)

private enum class PickerTarget {
    START_DATE, START_TIME, END_DATE, END_TIME
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntryEditorSheet(
    editingEntry: FlightEntry?,
    prefilledDurationMinutes: Int? = null,
    fromStopwatch: Boolean = false,
    stopwatchElapsedSeconds: Int? = null,
    stopwatchElapsedMillis: Long? = null,
    nickname: String = "",
    referenceGroup: DurationReferenceGroup = DurationReferenceGroup.GLOBAL,
    keepStartFixed: Boolean = true,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (draft: EntryDraft, occurredAtChanged: Boolean) -> Unit,
    onSaveAnimationComplete: (() -> Unit)? = null,
    gender: com.example.model.UserGender = com.example.model.UserGender.MALE
) {
    val isFemale = gender == com.example.model.UserGender.FEMALE
    val view = LocalView.current
    val activeLanguage by AppLocaleHelper.languageFlow.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val extended = LocalFlightLogColors.current
    val initialWindow = remember(
        editingEntry?.id,
        editingEntry?.durationMillis,
        prefilledDurationMinutes,
        fromStopwatch,
        stopwatchElapsedSeconds,
        stopwatchElapsedMillis
    ) {
        computeInitialEditorWindow(
            editingOccurredAtMillis = editingEntry?.occurredAtMillis,
            editingDurationMinutes = editingEntry?.durationMinutes,
            prefilledDurationMinutes = prefilledDurationMinutes,
            fromStopwatch = fromStopwatch,
            stopwatchElapsedSeconds = stopwatchElapsedSeconds,
            nowMillis = System.currentTimeMillis(),
            editingDurationMillis = editingEntry?.durationMillis,
            stopwatchElapsedMillis = stopwatchElapsedMillis
        )
    }
    val initialStartMillis = initialWindow.first
    val initialEndMillis = initialWindow.second
    val initialDurMins = initialWindow.third
    val initialDurationText = remember(initialDurMins) {
        initialDurMins?.toString().orEmpty()
    }

    var startMillis by remember(editingEntry?.id, editingEntry?.durationMillis, fromStopwatch, stopwatchElapsedSeconds, stopwatchElapsedMillis) {
        mutableStateOf(initialStartMillis)
    }
    var endMillis by remember(editingEntry?.id, editingEntry?.durationMillis, prefilledDurationMinutes, fromStopwatch, stopwatchElapsedSeconds, stopwatchElapsedMillis) {
        mutableStateOf(initialEndMillis)
    }
    var dateTimeModified by remember(editingEntry?.id, fromStopwatch) { mutableStateOf(false) }
    var durationText by remember(editingEntry?.id, editingEntry?.durationMillis, prefilledDurationMinutes, fromStopwatch, stopwatchElapsedSeconds, stopwatchElapsedMillis) {
        mutableStateOf(initialDurationText)
    }
    var exactDurationMillis by remember(
        editingEntry?.id,
        editingEntry?.durationMillis,
        prefilledDurationMinutes,
        fromStopwatch,
        stopwatchElapsedSeconds,
        stopwatchElapsedMillis
    ) {
        mutableStateOf(
            when {
                fromStopwatch -> stopwatchElapsedMillis ?: stopwatchElapsedSeconds?.toLong()?.times(1_000L)
                editingEntry != null -> editingEntry.effectiveDurationMillis
                prefilledDurationMinutes != null -> prefilledDurationMinutes.toLong() * 60_000L
                else -> null
            }
        )
    }
    var selectedMoods by remember(editingEntry?.id, fromStopwatch) {
        mutableStateOf(editingEntry?.moodTags ?: emptySet())
    }
    var selectedIntensity by remember(editingEntry?.id, fromStopwatch) { mutableStateOf(editingEntry?.intensity) }
    var noteText by remember(editingEntry?.id, fromStopwatch) { mutableStateOf(editingEntry?.note.orEmpty()) }
    var isFavorite by remember(editingEntry?.id, fromStopwatch) { mutableStateOf(editingEntry?.isFavorite ?: false) }

    var activePickerTarget by remember { mutableStateOf<PickerTarget?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var allowDismiss by remember { mutableStateOf(false) }
    var debriefSeed by remember(stopwatchElapsedSeconds) { mutableIntStateOf(0) }

    fun updateDuration(newDurText: String) {
        durationText = newDurText
        validationError = null
        val parsed = newDurText.toIntOrNull()
        val mins = parsed ?: 0
        exactDurationMillis = if (newDurText.isBlank()) null else parsed?.toLong()?.times(60_000L)
        if (keepStartFixed) {
            endMillis = startMillis + mins * 60_000L
        } else {
            startMillis = (endMillis - mins * 60_000L).coerceAtLeast(0L)
        }
    }

    val isNewEntry = editingEntry == null
    val hasUnsavedContent = hasEntryEditorUnsavedContent(
        fromStopwatch = fromStopwatch,
        initialStartMillis = initialStartMillis,
        currentStartMillis = startMillis,
        initialEndMillis = initialEndMillis,
        currentEndMillis = endMillis,
        initialDurationText = initialDurationText,
        currentDurationText = durationText,
        initialMoods = editingEntry?.moodTags ?: emptySet(),
        currentMoods = selectedMoods,
        initialIntensity = editingEntry?.intensity,
        currentIntensity = selectedIntensity,
        initialNote = editingEntry?.note.orEmpty(),
        currentNote = noteText,
        initialFavorite = editingEntry?.isFavorite ?: false,
        currentFavorite = isFavorite
    )
    // Unsaved new/timed sheets always confirm; already-saved widget-stop backfills only confirm if edited
    val shouldGuardDismiss = isNewEntry || hasUnsavedContent

    val currentIsSaving by rememberUpdatedState(isSaving)
    val currentShouldGuard by rememberUpdatedState(shouldGuardDismiss)
    val currentAllowDismiss by rememberUpdatedState(allowDismiss)

    var sheetReopenKey by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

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
            if (onSaveAnimationComplete != null) {
                onSaveAnimationComplete()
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
        if (shouldGuardDismiss) {
            showDiscardDialog = true
        } else {
            allowDismiss = true
            onDismiss()
        }
    }

    val futureErrorMsg = stringResource(R.string.editor_future_error)
    val durationErrorMsg = stringResource(R.string.editor_duration_error)
    val dividerColor = extended.hairlineBorder.copy(alpha = 0.55f)

    fun attemptSave(): Boolean {
        if (isSaving || isDissolving) return false
        val now = System.currentTimeMillis()
        val occurredAtChanged = dateTimeModified || startMillis != initialStartMillis
        if (occurredAtChanged && startMillis > now + 60_000L) {
            view.performRejectHaptic()
            validationError = futureErrorMsg
            return false
        }
        val parsedDuration = if (durationText.isBlank()) {
            null
        } else {
            val value = durationText.toIntOrNull()
            if (value == null || value !in EntryConstraints.MIN_DURATION_MINUTES..EntryConstraints.MAX_DURATION_MINUTES) {
                view.performRejectHaptic()
                validationError = durationErrorMsg
                return false
            }
            value
        }
        view.performConfirmHaptic()
        validationError = null
        showDiscardDialog = false
        val draft = EntryDraft(
            occurredAtMillis = startMillis,
            useServerTimestamp = editingEntry == null && !occurredAtChanged && !fromStopwatch,
            durationMinutes = parsedDuration,
            moods = selectedMoods,
            intensity = selectedIntensity,
            note = noteText.trim().takeIf { it.isNotEmpty() },
            isFavorite = isFavorite,
            durationMillis = exactDurationMillis ?: parsedDuration?.let { it.toLong() * 60_000L }
        )
        onSave(draft, occurredAtChanged)
        startSaveDissolveExit()
        return true
    }

    var reopenAttempts by remember { mutableIntStateOf(0) }
    key(sheetReopenKey) {
        val sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { target ->
                if (target == SheetValue.Hidden && !currentAllowDismiss) {
                    when {
                        currentIsSaving -> false
                        currentShouldGuard -> {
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

        // Safety net: only restore if the sheet was already visible and a gesture/predictive back
        // forced it to Hidden while guarded (never on initial mount before anchors attach).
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
            label = "editor_sheet_scrim"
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
                            .padding(horizontal = 22.dp)
                            .padding(bottom = 28.dp)
                            .navigationBarsPadding()
                            .imePadding()
                    ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            when {
                                fromStopwatch && isFemale -> R.string.editor_timed_title_female
                                fromStopwatch -> R.string.editor_timed_title
                                isNewEntry -> R.string.editor_new_title
                                else -> R.string.editor_edit_title
                            }
                        ),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (fromStopwatch) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                if (isFemale) R.string.editor_timed_subtitle_female
                                else R.string.editor_timed_subtitle
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TactileIconButton(
                    onClick = { requestClose() },
                    modifier = Modifier.testTag("editor_close_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tier = LiquidGlassTier.CHIP,
                                tint = MaterialTheme.colorScheme.surfaceVariant.copy(
                                    alpha = if (extended.isDark) 0.42f else 0.62f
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

            // Post-timed-flight debrief card (witty, encouraging, health-conscious)
            if (fromStopwatch && stopwatchElapsedSeconds != null) {
                Spacer(modifier = Modifier.height(16.dp))
                FlightDebriefCard(
                    elapsedSeconds = stopwatchElapsedSeconds,
                    referenceGroup = referenceGroup,
                    nickname = nickname,
                    seed = debriefSeed,
                    onShuffle = { debriefSeed += 1 },
                    modifier = Modifier.staggeredEntrance(0, durationMs = 340),
                    gender = gender
                )
            }

            if (fromStopwatch) {
                val recordedDurationMs = exactDurationMillis
                    ?: stopwatchElapsedMillis
                    ?: stopwatchElapsedSeconds?.toLong()?.times(1_000L)
                    ?: 0L
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(
                        alpha = if (extended.isDark) 0.28f else 0.42f
                    ),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = if (extended.isDark) 0.34f else 0.28f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_timed_duration_box")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        MaterialTheme.colorScheme.primary.copy(
                                            alpha = if (extended.isDark) 0.20f else 0.12f
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AppIcons.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.editor_timed_duration_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.editor_timed_duration_precision),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = DateTimeUtils.formatDurationMillisFull(recordedDurationMs),
                            style = MonoReadoutStyle.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("editor_timed_duration_value")
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(24.dp))

                // 1. Date & Time section (多久到多久两个框，自选开始和结束时间，自动计算持续时间)
                EditorSectionHeader(
                    icon = AppIcons.Schedule,
                    title = stringResource(R.string.editor_datetime_label),
                    accent = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TimeRangeBox(
                        label = stringResource(R.string.editor_start_time_label),
                        icon = AppIcons.CalendarToday,
                        dateText = DateTimeUtils.formatFullDate(startMillis),
                        timeText = DateTimeUtils.formatTimeWithMillis(startMillis),
                        onDateClick = {
                            view.performTapHaptic()
                            activePickerTarget = PickerTarget.START_DATE
                        },
                        onTimeClick = {
                            view.performTapHaptic()
                            activePickerTarget = PickerTarget.START_TIME
                        },
                        modifier = Modifier.weight(1f)
                    )
                    TimeRangeBox(
                        label = stringResource(R.string.editor_end_time_label),
                        icon = AppIcons.Schedule,
                        dateText = DateTimeUtils.formatFullDate(endMillis),
                        timeText = DateTimeUtils.formatTimeWithMillis(endMillis),
                        onDateClick = {
                            view.performTapHaptic()
                            activePickerTarget = PickerTarget.END_DATE
                        },
                        onTimeClick = {
                            view.performTapHaptic()
                            activePickerTarget = PickerTarget.END_TIME
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.editor_auto_calc_duration),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        val calculatedDurMs = exactDurationMillis
                        Text(
                            text = if (calculatedDurMs != null) DateTimeUtils.formatStopwatchMillis(calculatedDurMs) else "00:00.000",
                            style = MonoReadoutStyle.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))
                HorizontalDivider(color = dividerColor)
                Spacer(modifier = Modifier.height(22.dp))

                // 2. Duration section (Quick presets + analog clock dial + numeric input synced in real time)
                EditorSectionHeader(
                    icon = AppIcons.Timer,
                    title = stringResource(R.string.editor_duration_section_title),
                    accent = MaterialTheme.colorScheme.primary,
                    optional = true,
                    trailing = {
                        AnimatedVisibility(
                            visible = durationText.isNotEmpty(),
                            enter = fadeIn(tween(180)) + scaleIn(FlightMotion.snappySpring(), initialScale = 0.85f),
                            exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.85f)
                        ) {
                            val clearInteraction = remember { MutableInteractionSource() }
                            TextButton(
                                onClick = {
                                    view.performTapHaptic()
                                    updateDuration("")
                                },
                                interactionSource = clearInteraction,
                                modifier = Modifier.pressScale(clearInteraction, 0.92f)
                            ) {
                                Text(
                                    text = stringResource(R.string.editor_clear),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))

                val parsedForClock = durationText.toIntOrNull()?.coerceIn(
                    EntryConstraints.MIN_DURATION_MINUTES,
                    EntryConstraints.MAX_DURATION_MINUTES
                )
                androidx.compose.foundation.layout.BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val presetColWidth = 76.dp
                    val columnGap = 10.dp
                    // Account for ClockDurationPicker's internal 16.dp horizontal padding on each side
                    val dialSize = (maxWidth - presetColWidth - columnGap - 32.dp)
                        .coerceIn(136.dp, 212.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(columnGap)
                    ) {
                        ClockDurationPicker(
                            minutes = parsedForClock,
                            onMinutesChange = { mins ->
                                updateDuration(mins.toString())
                            },
                            dialSize = dialSize,
                            modifier = Modifier.weight(1f)
                        )
                        Column(
                            modifier = Modifier.width(presetColWidth),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            DURATION_PRESETS.forEach { preset ->
                                val selected = durationText == preset.toString()
                                val containerColor by animateColorAsState(
                                    targetValue = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(
                                            alpha = if (extended.isDark) 0.36f else 0.55f
                                        )
                                    },
                                    animationSpec = tween(160),
                                    label = "duration_preset_bg_$preset"
                                )
                                val contentColor by animateColorAsState(
                                    targetValue = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    animationSpec = tween(160),
                                    label = "duration_preset_fg_$preset"
                                )
                                val borderColor by animateColorAsState(
                                    targetValue = if (selected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                    } else {
                                        extended.hairlineBorder
                                    },
                                    animationSpec = tween(160),
                                    label = "duration_preset_border_$preset"
                                )
                                LiquidGlassButton(
                                    onClick = {
                                        view.performTickHaptic()
                                        updateDuration(if (selected) "" else preset.toString())
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    tier = LiquidGlassTier.CHIP,
                                    tint = containerColor,
                                    contentColor = contentColor,
                                    borderColor = borderColor,
                                    pressedScale = 0.94f,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("editor_duration_preset_$preset")
                                ) {
                                    Text(
                                        text = stringResource(R.string.editor_preset_min_fmt, preset),
                                        style = MonoReadoutStyle.copy(
                                            fontSize = 14.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = contentColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = durationText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() }.take(4)
                        updateDuration(filtered)
                    },
                    placeholder = { Text(stringResource(R.string.editor_duration_hint)) },
                    suffix = {
                        Text(
                            text = stringResource(R.string.editor_duration_suffix),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = if (durationText.isNotEmpty()) {
                        {
                            TactileIconButton(
                                onClick = {
                                    updateDuration("")
                                },
                                modifier = Modifier.testTag("editor_duration_clear_icon")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.editor_clear),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(15.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_duration_input")
                )
            }

            Spacer(modifier = Modifier.height(26.dp))
            HorizontalDivider(color = dividerColor)
            Spacer(modifier = Modifier.height(22.dp))

            // 3. Mood tags (多选)
            EditorSectionHeader(
                icon = AppIcons.Mood,
                title = stringResource(R.string.editor_mood_section_title),
                accent = MaterialTheme.colorScheme.secondary,
                optional = true,
                trailing = {
                    AnimatedVisibility(
                        visible = selectedMoods.isNotEmpty(),
                        enter = fadeIn(tween(160)) + scaleIn(FlightMotion.snappySpring(), initialScale = 0.85f),
                        exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.85f)
                    ) {
                        TextButton(
                            onClick = {
                                view.performTapHaptic()
                                selectedMoods = emptySet()
                            }
                        ) {
                            Text(
                                text = stringResource(R.string.editor_clear),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MoodTag.entries.forEach { mood ->
                    val selected = mood in selectedMoods
                    FilterChip(
                        selected = selected,
                        onClick = {
                            view.performTickHaptic()
                            selectedMoods = if (selected) selectedMoods - mood else selectedMoods + mood
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = mood.icon,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(mood.labelRes),
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("editor_mood_${mood.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))
            HorizontalDivider(color = dividerColor)
            Spacer(modifier = Modifier.height(22.dp))

            // 4. Intensity (5-star interactive rating bar with tap & drag)
            EditorSectionHeader(
                icon = AppIcons.Speed,
                title = stringResource(R.string.editor_intensity_section_title),
                accent = MaterialTheme.colorScheme.tertiary,
                optional = true,
                trailing = {
                    AnimatedVisibility(
                        visible = selectedIntensity != null,
                        enter = fadeIn(tween(160)) + scaleIn(FlightMotion.snappySpring(), initialScale = 0.85f),
                        exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.85f)
                    ) {
                        TextButton(
                            onClick = {
                                view.performTapHaptic()
                                selectedIntensity = null
                            }
                        ) {
                            Text(
                                text = stringResource(R.string.editor_clear),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            IntensityStarBar(
                selectedIntensity = selectedIntensity,
                onSelect = { selectedIntensity = it },
                allowToggleOff = true,
                showCaption = true,
                testTagPrefix = "editor_intensity_"
            )

            Spacer(modifier = Modifier.height(26.dp))
            HorizontalDivider(color = dividerColor)
            Spacer(modifier = Modifier.height(22.dp))

            // 5. Note
            EditorSectionHeader(
                icon = Icons.Rounded.Edit,
                title = stringResource(
                    if (isFemale) R.string.editor_note_section_title_female
                    else R.string.editor_note_section_title
                ),
                accent = MaterialTheme.colorScheme.primary,
                optional = true,
                trailing = {
                    Text(
                        text = "${noteText.length}/${EntryConstraints.MAX_NOTE_LENGTH}",
                        style = MonoReadoutStyle.copy(fontSize = 12.sp),
                        color = extended.mutedText
                    )
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = noteText,
                onValueChange = { raw ->
                    noteText = raw.take(EntryConstraints.MAX_NOTE_LENGTH)
                },
                placeholder = { Text(stringResource(R.string.editor_note_hint)) },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(15.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_note_input")
            )

            Spacer(modifier = Modifier.height(18.dp))

            // 6. Favorite toggle row
            val favBg by animateColorAsState(
                targetValue = if (isFavorite) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                animationSpec = tween(220, easing = FlightMotion.StandardEasing),
                label = "editor_fav_bg"
            )
            val favBorder by animateColorAsState(
                targetValue = if (isFavorite) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                else extended.hairlineBorder,
                animationSpec = tween(220, easing = FlightMotion.StandardEasing),
                label = "editor_fav_border"
            )
            val favInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = {
                    view.performTickHaptic()
                    isFavorite = !isFavorite
                },
                interactionSource = favInteraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScale(favInteraction, 0.98f)
                    .testTag("editor_favorite_row"),
                shape = RoundedCornerShape(16.dp),
                color = favBg,
                border = BorderStroke(1.dp, favBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.editor_favorite_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.editor_favorite_desc),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    AnimatedFavoriteStarButton(
                        isFavorite = isFavorite,
                        contentDescription = stringResource(if (isFavorite) R.string.cd_favorite_remove else R.string.cd_favorite_add),
                        onClick = {
                            view.performTickHaptic()
                            isFavorite = !isFavorite
                        },
                        iconSize = 26.dp
                    )
                }
            }

            AnimatedVisibility(
                visible = validationError != null,
                enter = expandVertically(tween(220, easing = FlightMotion.EmphasizedDecelerate)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
            ) {
                Column {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            val saveInteraction = remember { MutableInteractionSource() }
            val saveColor = MaterialTheme.colorScheme.secondary
            val onSaveColor = MaterialTheme.colorScheme.onSecondary
            LiquidGlassButton(
                onClick = { attemptSave() },
                enabled = !isSaving,
                shape = RoundedCornerShape(16.dp),
                tier = LiquidGlassTier.BUTTON,
                tint = saveColor.copy(alpha = if (extended.isDark) 0.84f else 0.90f),
                contentColor = onSaveColor,
                borderColor = saveColor.copy(alpha = 0.78f),
                rippleColor = Color.White,
                interactionSource = saveInteraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("editor_save_button")
            ) {
                AnimatedContent(
                    targetState = isSaving,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "editor_save_label"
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
                                style = MaterialTheme.typography.titleSmall,
                                color = onSaveColor,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.editor_save),
                                style = MaterialTheme.typography.titleSmall,
                                color = onSaveColor,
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
            val elapsedReadable = remember(stopwatchElapsedSeconds, stopwatchElapsedMillis, activeLanguage) {
                if (stopwatchElapsedMillis != null) {
                    DateTimeUtils.formatStopwatchMillis(stopwatchElapsedMillis)
                } else {
                    FlightDebriefEngine.formatElapsedReadable(stopwatchElapsedSeconds ?: 0)
                }
            }
            val discardTitle = stringResource(
                when {
                    fromStopwatch && isNewEntry -> R.string.editor_discard_title_timed
                    isNewEntry && hasUnsavedContent -> R.string.editor_discard_title_new_dirty
                    isNewEntry -> R.string.editor_discard_title_new
                    else -> R.string.editor_discard_title_edit
                }
            )
            val discardMessage = when {
                fromStopwatch && isNewEntry -> stringResource(
                    if (isFemale) R.string.editor_discard_message_timed_female
                    else R.string.editor_discard_message_timed,
                    elapsedReadable
                )
                isNewEntry && hasUnsavedContent -> stringResource(R.string.editor_discard_message_new_dirty)
                isNewEntry -> stringResource(R.string.editor_discard_message_new)
                else -> stringResource(R.string.editor_discard_message_edit)
            }
            UnsavedChangesDialog(
                title = discardTitle,
                message = discardMessage,
                hasUnsavedContent = hasUnsavedContent,
                onContinueEditing = { keepEditing() },
                onDiscard = {
                    view.performTickHaptic()
                    startDiscardDissolveExit()
                },
                onSave = {
                    if (!attemptSave()) {
                        keepEditing()
                        scope.launch { scrollState.animateScrollTo(scrollState.maxValue) }
                    }
                },
                isSaving = isSaving,
                dialogTestTag = "editor_discard_dialog",
                saveButtonTestTag = "editor_discard_save_button",
                keepButtonTestTag = "editor_discard_keep_button",
                discardButtonTestTag = "editor_discard_confirm_button"
            )
        }
    }

    val showDatePicker = activePickerTarget == PickerTarget.START_DATE || activePickerTarget == PickerTarget.END_DATE
    if (showDatePicker) {
        val pickerMillis = if (activePickerTarget == PickerTarget.START_DATE) startMillis else endMillis
        val (utcInit, selectableDates) = remember(pickerMillis) {
            val utcTz = TimeZone.getTimeZone("UTC")
            val localCal = Calendar.getInstance().apply { timeInMillis = pickerMillis }
            val initMillis = Calendar.getInstance(utcTz).apply {
                clear()
                set(localCal.get(Calendar.YEAR), localCal.get(Calendar.MONTH), localCal.get(Calendar.DAY_OF_MONTH))
            }.timeInMillis
            val nowLocal = Calendar.getInstance()
            val maxYear = nowLocal.get(Calendar.YEAR)
            val endRange = Calendar.getInstance(utcTz).apply {
                clear()
                set(maxYear, nowLocal.get(Calendar.MONTH), nowLocal.get(Calendar.DAY_OF_MONTH), 23, 59, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
            val dates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= endRange
                override fun isSelectableYear(year: Int): Boolean = year <= maxYear
            }
            initMillis to dates
        }

        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = utcInit,
            selectableDates = selectableDates
        )
        DatePickerDialog(
            onDismissRequest = { activePickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        view.performTapHaptic()
                        pickerState.selectedDateMillis?.let { pickedUtc ->
                            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = pickedUtc
                            }
                            if (activePickerTarget == PickerTarget.START_DATE) {
                                val merged = Calendar.getInstance().apply {
                                    timeInMillis = startMillis
                                    set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                    set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                    set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                                }
                                startMillis = merged.timeInMillis
                                if (endMillis < startMillis) {
                                    val curMins = durationText.toIntOrNull() ?: 0
                                    endMillis = startMillis + curMins * 60_000L
                                }
                            } else {
                                val merged = Calendar.getInstance().apply {
                                    timeInMillis = endMillis
                                    set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                    set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                    set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                                }
                                endMillis = merged.timeInMillis
                                if (endMillis < startMillis) {
                                    startMillis = endMillis
                                }
                            }
                            val diffMs = (endMillis - startMillis).coerceAtLeast(0L)
                            val diff = (diffMs / 60_000L).toInt()
                            durationText = if (diff > 0) diff.toString() else ""
                            exactDurationMillis = if (diffMs > 0L) diffMs else null
                            dateTimeModified = true
                            validationError = null
                        }
                        activePickerTarget = null
                    }
                ) {
                    Text(stringResource(R.string.editor_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        view.performTapHaptic()
                        activePickerTarget = null
                    }
                ) {
                    Text(stringResource(R.string.detail_cancel))
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    val showTimePicker = activePickerTarget == PickerTarget.START_TIME || activePickerTarget == PickerTarget.END_TIME
    if (showTimePicker) {
        val pickerMillis = if (activePickerTarget == PickerTarget.START_TIME) startMillis else endMillis
        val localCal = remember(pickerMillis) {
            Calendar.getInstance().apply { timeInMillis = pickerMillis }
        }
        val timeState = rememberTimePickerState(
            initialHour = localCal.get(Calendar.HOUR_OF_DAY),
            initialMinute = localCal.get(Calendar.MINUTE),
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { activePickerTarget = null },
            title = { Text(stringResource(R.string.editor_pick_time)) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        view.performTapHaptic()
                        if (activePickerTarget == PickerTarget.START_TIME) {
                            val merged = Calendar.getInstance().apply {
                                timeInMillis = startMillis
                                set(Calendar.HOUR_OF_DAY, timeState.hour)
                                set(Calendar.MINUTE, timeState.minute)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            startMillis = merged.timeInMillis
                            if (endMillis < startMillis) {
                                val curMins = durationText.toIntOrNull() ?: 0
                                endMillis = startMillis + curMins * 60_000L
                            }
                        } else {
                            val merged = Calendar.getInstance().apply {
                                timeInMillis = endMillis
                                set(Calendar.HOUR_OF_DAY, timeState.hour)
                                set(Calendar.MINUTE, timeState.minute)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            endMillis = merged.timeInMillis
                            if (endMillis < startMillis) {
                                startMillis = endMillis
                            }
                        }
                        val diffMs = (endMillis - startMillis).coerceAtLeast(0L)
                        val diff = (diffMs / 60_000L).toInt()
                        durationText = if (diff > 0) diff.toString() else ""
                        exactDurationMillis = if (diffMs > 0L) diffMs else null
                        dateTimeModified = true
                        validationError = null
                        activePickerTarget = null
                    }
                ) {
                    Text(stringResource(R.string.editor_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        view.performTapHaptic()
                        activePickerTarget = null
                    }
                ) {
                    Text(stringResource(R.string.detail_cancel))
                }
            }
        )
    }
}

@Composable
private fun TimeRangeBox(
    label: String,
    icon: ImageVector,
    dateText: String,
    timeText: String,
    onDateClick: () -> Unit,
    onTimeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, LocalFlightLogColors.current.hairlineBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                onClick = onDateClick,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, LocalFlightLogColors.current.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = dateText,
                    style = MonoReadoutStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                onClick = onTimeClick,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, LocalFlightLogColors.current.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = timeText,
                    style = MonoReadoutStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
internal fun EditorSectionHeader(
    icon: ImageVector,
    title: String,
    accent: Color,
    modifier: Modifier = Modifier,
    optional: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (optional) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = stringResource(R.string.editor_optional_tag),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
        trailing?.invoke()
    }
}
