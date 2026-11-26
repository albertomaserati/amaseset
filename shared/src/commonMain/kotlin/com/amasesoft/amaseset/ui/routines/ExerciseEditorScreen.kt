package com.amasesoft.amaseset.ui.routines

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.RadioButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.amasesoft.amaseset.components.RowDivider
import com.amasesoft.amaseset.components.TimeSelector
import com.amasesoft.amaseset.domain.ExerciseKind
import com.amasesoft.amaseset.domain.compactSummary
import com.amasesoft.amaseset.domain.formatSeconds
import com.amasesoft.amaseset.theme.AppTextStyles
import com.amasesoft.amaseset.theme.TabularNumbers
import org.jetbrains.compose.resources.pluralStringResource
import com.amasesoft.amaseset.resources.action_retry
import com.amasesoft.amaseset.resources.editor_prepare
import com.amasesoft.amaseset.resources.exercise_duration
import com.amasesoft.amaseset.resources.exercise_duration_hint
import com.amasesoft.amaseset.resources.exercise_kind_label
import com.amasesoft.amaseset.resources.exercise_kind_reps
import com.amasesoft.amaseset.resources.exercise_kind_timed
import com.amasesoft.amaseset.resources.exercise_kind_workout
import com.amasesoft.amaseset.resources.exercise_rest
import com.amasesoft.amaseset.resources.exercise_rest_hint
import com.amasesoft.amaseset.resources.exercise_time_section
import com.amasesoft.amaseset.resources.exercise_timed_increase_hint
import com.amasesoft.amaseset.resources.exercise_timed_repeat_hint
import com.amasesoft.amaseset.resources.exercise_workout_deleted
import com.amasesoft.amaseset.resources.exercise_workout_empty
import com.amasesoft.amaseset.resources.exercise_workout_hint
import com.amasesoft.amaseset.resources.exercise_workout_load_error
import com.amasesoft.amaseset.resources.exercise_workout_required
import com.amasesoft.amaseset.resources.exercise_workout_section
import com.amasesoft.amaseset.resources.home_custom_cycles
import com.amasesoft.amaseset.resources.home_cycles
import com.amasesoft.amaseset.resources.home_sets
import com.amasesoft.amaseset.resources.home_summary
import com.amasesoft.amaseset.resources.ic_error
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.amasesoft.amaseset.components.CountSelector
import com.amasesoft.amaseset.components.SectionCard
import com.amasesoft.amaseset.components.ValueEntryDialog
import com.amasesoft.amaseset.components.WeightEntry
import com.amasesoft.amaseset.components.WeightFormat
import com.amasesoft.amaseset.components.WeightSelector
import com.amasesoft.amaseset.components.rememberWeightFormat
import com.amasesoft.amaseset.domain.ExerciseLimits
import com.amasesoft.amaseset.domain.MAX_EXERCISES_PER_ROUTINE
import com.amasesoft.amaseset.domain.Progression
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import com.amasesoft.amaseset.resources.Res
import com.amasesoft.amaseset.resources.a11y_delete
import com.amasesoft.amaseset.resources.action_back
import com.amasesoft.amaseset.resources.action_cancel
import com.amasesoft.amaseset.resources.action_delete
import com.amasesoft.amaseset.resources.action_save
import com.amasesoft.amaseset.resources.char_counter
import com.amasesoft.amaseset.resources.editor_description
import com.amasesoft.amaseset.resources.editor_discard_confirm
import com.amasesoft.amaseset.resources.editor_discard_message
import com.amasesoft.amaseset.resources.editor_discard_title
import com.amasesoft.amaseset.resources.exercise_delete_message
import com.amasesoft.amaseset.resources.exercise_delete_title
import com.amasesoft.amaseset.resources.exercise_increment
import com.amasesoft.amaseset.resources.exercise_increment_other
import com.amasesoft.amaseset.resources.exercise_limit_reached
import com.amasesoft.amaseset.resources.exercise_name
import com.amasesoft.amaseset.resources.exercise_progression_increase_hint
import com.amasesoft.amaseset.resources.exercise_progression_no_weight_hint
import com.amasesoft.amaseset.resources.exercise_progression_repeat_hint
import com.amasesoft.amaseset.resources.exercise_progression_section
import com.amasesoft.amaseset.resources.exercise_reps
import com.amasesoft.amaseset.resources.exercise_sets
import com.amasesoft.amaseset.resources.exercise_title_edit
import com.amasesoft.amaseset.resources.exercise_title_new
import com.amasesoft.amaseset.resources.exercise_use_weight
import com.amasesoft.amaseset.resources.exercise_use_weight_hint
import com.amasesoft.amaseset.resources.exercise_volume_section
import com.amasesoft.amaseset.resources.exercise_weight
import com.amasesoft.amaseset.resources.exercise_weight_hint
import com.amasesoft.amaseset.resources.exercise_weight_section
import com.amasesoft.amaseset.resources.ic_arrow_back
import com.amasesoft.amaseset.resources.ic_delete
import com.amasesoft.amaseset.resources.progression_increase
import com.amasesoft.amaseset.resources.progression_repeat
import com.amasesoft.amaseset.resources.storage_error

/** Increment chips: 1, 2, 2.5, 5, 10 kg (half kilograms). */
private val IncrementPresets = listOf(2, 4, 5, 10, 20)
private val SetPresets = listOf(2, 3, 4, 5)
private val RepPresets = listOf(5, 6, 8, 10, 12, 15)
private val TimedSetPresets = listOf(1, 2, 3, 4, 5)
private val DurationPresets = listOf(30, 45, 60, 5 * 60, 10 * 60, 20 * 60)
private val TimedRestPresets = listOf(10, 15, 30, 60, 90, 120)
private val PreparePresets = listOf(0, 3, 5, 10, 15, 30)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseEditorScreen(viewModel: ExerciseEditorViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnBack by rememberUpdatedState(onBack)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                ExerciseEditorEvent.Close -> currentOnBack()
                ExerciseEditorEvent.StorageError -> snackbarHostState.showSnackbar(getString(Res.string.storage_error))
                ExerciseEditorEvent.LimitReached ->
                    snackbarHostState.showSnackbar(getString(Res.string.exercise_limit_reached, MAX_EXERCISES_PER_ROUTINE))
            }
        }
    }

    // System back/gesture goes through the same unsaved-changes check as the top-bar arrow.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.hasUnsavedChanges,
        onBackCompleted = viewModel::requestBack,
    )

    Scaffold(
        modifier = Modifier.imePadding(), // keeps the Save bar above the keyboard
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (state.isNew) Res.string.exercise_title_new else Res.string.exercise_title_edit))
                },
                navigationIcon = {
                    IconButton(onClick = viewModel::requestBack) {
                        Icon(painterResource(Res.drawable.ic_arrow_back), stringResource(Res.string.action_back))
                    }
                },
                actions = {
                    if (!state.isNew) {
                        IconButton(onClick = viewModel::requestDelete, enabled = !state.isLoading) {
                            Icon(
                                painterResource(Res.drawable.ic_delete),
                                stringResource(Res.string.a11y_delete, state.savedDraft?.name.orEmpty()),
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            SaveBar(enabled = !state.isLoading && !state.isSaving, onSave = viewModel::save)
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(padding)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExerciseForm(state = state, viewModel = viewModel)
            }
        }
    }

    if (state.showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDiscard,
            title = { Text(stringResource(Res.string.editor_discard_title)) },
            text = { Text(stringResource(Res.string.editor_discard_message)) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDiscard) { Text(stringResource(Res.string.editor_discard_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDiscard) { Text(stringResource(Res.string.action_cancel)) }
            },
        )
    }

    if (state.showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDelete,
            title = { Text(stringResource(Res.string.exercise_delete_title)) },
            text = { Text(stringResource(Res.string.exercise_delete_message, state.savedDraft?.name.orEmpty())) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete) { Text(stringResource(Res.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDelete) { Text(stringResource(Res.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun ExerciseForm(state: ExerciseEditorUiState, viewModel: ExerciseEditorViewModel) {
    val draft = state.draft

    KindSelector(kind = draft.kind, onChange = viewModel::setKind)

    SectionCard {
        GymNameField(
            value = draft.name,
            onValueChange = viewModel::setName,
            label = stringResource(Res.string.exercise_name),
            error = state.nameError,
            maxLength = ExerciseLimits.NAME_MAX_LENGTH,
        )
        OutlinedTextField(
            value = draft.description,
            onValueChange = viewModel::setDescription,
            label = { Text(stringResource(Res.string.editor_description)) },
            supportingText = {
                Text(
                    stringResource(Res.string.char_counter, draft.description.length, ExerciseLimits.DESCRIPTION_MAX_LENGTH),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End,
                )
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    // Only the fields of the chosen kind; the others stay in the draft.
    AnimatedContent(
        targetState = draft.kind,
        transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) },
        contentAlignment = Alignment.TopCenter,
        label = "exerciseKind",
    ) { kind ->
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (kind) {
                ExerciseKind.Reps -> RepsFields(draft = draft, viewModel = viewModel)
                ExerciseKind.Timed -> TimedFields(draft = draft, viewModel = viewModel)
                ExerciseKind.Workout -> WorkoutPicker(
                    state = state,
                    onSelect = viewModel::selectWorkout,
                    onRetry = viewModel::retryWorkouts,
                )
            }
        }
    }
}

/** Reps / Timed / Timer, at the top of the form. */
@Composable
private fun KindSelector(kind: ExerciseKind, onChange: (ExerciseKind) -> Unit) {
    val options = listOf(
        ExerciseKind.Reps to Res.string.exercise_kind_reps,
        ExerciseKind.Timed to Res.string.exercise_kind_timed,
        ExerciseKind.Workout to Res.string.exercise_kind_workout,
    )
    val groupLabel = stringResource(Res.string.exercise_kind_label)
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = groupLabel },
    ) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = kind == value,
                onClick = { onChange(value) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size, baseShape = MaterialTheme.shapes.small),
                // No check mark: three labels must fit at large font scales; the color shows the choice.
                icon = {},
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    stringResource(label),
                    maxLines = 1,
                    softWrap = false,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
                )
            }
        }
    }
}

@Composable
private fun RepsFields(draft: ExerciseDraft, viewModel: ExerciseEditorViewModel) {
    val weightFormat = rememberWeightFormat()
    SectionCard(title = stringResource(Res.string.exercise_volume_section)) {
        CountSelector(
            title = stringResource(Res.string.exercise_sets),
            value = draft.sets,
            onValueChange = viewModel::setSets,
            range = ExerciseLimits.sets,
            presets = SetPresets,
        )
        CountSelector(
            title = stringResource(Res.string.exercise_reps),
            value = draft.reps,
            onValueChange = viewModel::setReps,
            range = ExerciseLimits.reps,
            presets = RepPresets,
        )
    }

    SectionCard(title = stringResource(Res.string.exercise_weight_section)) {
        SwitchRow(
            title = stringResource(Res.string.exercise_use_weight),
            hint = stringResource(Res.string.exercise_use_weight_hint),
            checked = draft.useWeight,
            onCheckedChange = viewModel::setUseWeight,
        )
        AnimatedVisibility(visible = draft.useWeight) {
            WeightSelector(
                title = stringResource(Res.string.exercise_weight),
                valueHalfKg = draft.weightHalfKg,
                onValueChange = viewModel::setWeight,
                supportingText = stringResource(Res.string.exercise_weight_hint),
            )
        }
    }

    SectionCard(title = stringResource(Res.string.exercise_progression_section)) {
        ProgressionSelector(progression = draft.progression, onChange = viewModel::setProgression)
        val increase = draft.progression == Progression.Increase
        ProgressionHint(
            stringResource(
                when {
                    !increase -> Res.string.exercise_progression_repeat_hint
                    draft.useWeight -> Res.string.exercise_progression_increase_hint
                    else -> Res.string.exercise_progression_no_weight_hint
                },
            ),
        )
        AnimatedVisibility(visible = increase) {
            IncrementChips(
                valueHalfKg = draft.incrementHalfKg,
                onValueChange = viewModel::setIncrement,
                weightFormat = weightFormat,
            )
        }
    }
}

/** Sets, duration of each set, rest between sets (from 2 sets, as in the timer editor), prepare. */
@Composable
private fun TimedFields(draft: ExerciseDraft, viewModel: ExerciseEditorViewModel) {
    val severalSets = draft.sets > 1
    SectionCard(title = stringResource(Res.string.exercise_time_section)) {
        CountSelector(
            title = stringResource(Res.string.exercise_sets),
            value = draft.sets,
            onValueChange = viewModel::setSets,
            range = ExerciseLimits.sets,
            presets = TimedSetPresets,
        )
        TimeSelector(
            title = stringResource(Res.string.exercise_duration),
            value = draft.durationSeconds,
            onValueChange = viewModel::setDuration,
            range = ExerciseLimits.durationSeconds,
            presets = DurationPresets,
            supportingText = if (severalSets) stringResource(Res.string.exercise_duration_hint) else null,
        )
        TimeSelector(
            title = stringResource(Res.string.exercise_rest),
            value = draft.restSeconds,
            onValueChange = viewModel::setRest,
            range = ExerciseLimits.restSeconds,
            presets = TimedRestPresets,
            enabled = severalSets,
            // With a single set the field is disabled: that says enough.
            supportingText = if (severalSets) stringResource(Res.string.exercise_rest_hint) else null,
        )
        TimeSelector(
            title = stringResource(Res.string.editor_prepare),
            value = draft.prepareSeconds,
            onValueChange = viewModel::setPrepare,
            range = ExerciseLimits.prepareSeconds,
            presets = PreparePresets,
        )
    }

    // A/R as a reminder only: no increment, no "Apply".
    SectionCard(title = stringResource(Res.string.exercise_progression_section)) {
        ProgressionSelector(progression = draft.progression, onChange = viewModel::setProgression)
        ProgressionHint(
            stringResource(
                if (draft.progression == Progression.Increase) {
                    Res.string.exercise_timed_increase_hint
                } else {
                    Res.string.exercise_timed_repeat_hint
                },
            ),
        )
    }
}

@Composable
private fun ProgressionHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
    )
}

/**
 * The saved timer workouts as rows with dividers (name, compact summary, duration), one of them
 * selected. A deleted link and a missing choice are reported at the top of the card.
 */
@Composable
private fun WorkoutPicker(state: ExerciseEditorUiState, onSelect: (Long) -> Unit, onRetry: () -> Unit) {
    SectionCard(title = stringResource(Res.string.exercise_workout_section)) {
        val warning = when {
            state.isLinkedWorkoutDeleted -> Res.string.exercise_workout_deleted
            state.workoutError == WorkoutLinkError.NotSelected -> Res.string.exercise_workout_required
            else -> null
        }
        if (warning != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(Res.drawable.ic_error),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(warning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        when (val choices = state.workouts) {
            WorkoutChoices.Loading -> Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            WorkoutChoices.Error -> Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { PickerMessage(stringResource(Res.string.exercise_workout_load_error)) }
                TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.action_retry))
                }
            }

            is WorkoutChoices.Loaded -> if (choices.workouts.isEmpty()) {
                PickerMessage(stringResource(Res.string.exercise_workout_empty))
            } else {
                ProgressionHint(stringResource(Res.string.exercise_workout_hint))
                Column(Modifier.selectableGroup()) {
                    choices.workouts.forEachIndexed { index, workout ->
                        if (index > 0) RowDivider()
                        WorkoutChoiceRow(
                            workout = workout,
                            selected = workout.id == state.draft.workoutId,
                            onClick = { onSelect(workout.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
    )
}

@Composable
private fun WorkoutChoiceRow(workout: WorkoutChoice, selected: Boolean, onClick: () -> Unit) {
    val compact = workout.config.compactSummary(stringResource(Res.string.home_custom_cycles))
    val spoken = stringResource(
        Res.string.home_summary,
        formatSeconds(workout.totalSeconds),
        pluralStringResource(Res.plurals.home_sets, workout.config.sets, workout.config.sets),
        pluralStringResource(Res.plurals.home_cycles, workout.config.plan.count, workout.config.plan.count),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(MaterialTheme.shapes.small)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "${workout.name}, $spoken" }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).clearAndSetSemantics { }) {
            Text(
                text = workout.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = compact,
                style = MaterialTheme.typography.titleSmall.merge(TabularNumbers),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            text = formatSeconds(workout.totalSeconds),
            style = AppTextStyles.numberMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 8.dp, end = 4.dp).clearAndSetSemantics { },
        )
    }
}

@Composable
private fun ProgressionSelector(progression: Progression, onChange: (Progression) -> Unit) {
    val options = listOf(Progression.Repeat to Res.string.progression_repeat, Progression.Increase to Res.string.progression_increase)
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = progression == value,
                onClick = { onChange(value) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size, baseShape = MaterialTheme.shapes.small),
            ) { Text(stringResource(label), maxLines = 1) }
        }
    }
}

/** Preset increments plus "Other…", which opens the half-kilo keypad. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IncrementChips(valueHalfKg: Int, onValueChange: (Int) -> Unit, weightFormat: WeightFormat) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(Res.string.exercise_increment)
    Column(Modifier.padding(top = 4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            IncrementPresets.forEach { preset ->
                FilterChip(
                    selected = valueHalfKg == preset,
                    onClick = { onValueChange(preset) },
                    label = { Text(weightFormat.withUnit(preset)) },
                )
            }
            val custom = valueHalfKg !in IncrementPresets
            FilterChip(
                selected = custom,
                onClick = { showDialog = true },
                label = {
                    Text(if (custom) weightFormat.withUnit(valueHalfKg) else stringResource(Res.string.exercise_increment_other))
                },
            )
        }
    }
    if (showDialog) {
        ValueEntryDialog(
            title = title,
            initial = WeightEntry.of(valueHalfKg, weightFormat.decimalSeparator),
            range = ExerciseLimits.incrementHalfKg,
            presets = IncrementPresets,
            format = weightFormat::withUnit,
            entryFor = { WeightEntry.of(it, weightFormat.decimalSeparator) },
            extraKey = weightFormat.halfKey,
            onConfirm = {
                showDialog = false
                onValueChange(it)
            },
            onDismiss = { showDialog = false },
        )
    }
}

@Composable
private fun SwitchRow(title: String, hint: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun SaveBar(enabled: Boolean, onSave: () -> Unit) {
    Surface(tonalElevation = 3.dp, shadowElevation = 8.dp) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Button(
                onClick = onSave,
                enabled = enabled,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(56.dp),
            ) {
                Text(stringResource(Res.string.action_save), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
