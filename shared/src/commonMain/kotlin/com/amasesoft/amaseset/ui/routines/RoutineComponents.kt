package com.amasesoft.amaseset.ui.routines

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.role
import com.amasesoft.amaseset.domain.compactSummary
import com.amasesoft.amaseset.domain.durationParts
import com.amasesoft.amaseset.domain.formatSeconds
import com.amasesoft.amaseset.domain.repsSummary
import com.amasesoft.amaseset.theme.TabularNumbers
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import com.amasesoft.amaseset.resources.a11y_progression_increase_time_state
import com.amasesoft.amaseset.resources.a11y_progression_repeat_time_state
import com.amasesoft.amaseset.resources.a11y_hours
import com.amasesoft.amaseset.resources.a11y_minutes
import com.amasesoft.amaseset.resources.a11y_seconds
import com.amasesoft.amaseset.resources.a11y_sets_of
import com.amasesoft.amaseset.resources.a11y_start
import com.amasesoft.amaseset.resources.action_start
import com.amasesoft.amaseset.resources.exercise_kind_workout
import com.amasesoft.amaseset.resources.home_custom_cycles
import com.amasesoft.amaseset.resources.home_cycles
import com.amasesoft.amaseset.resources.home_sets
import com.amasesoft.amaseset.resources.home_summary
import com.amasesoft.amaseset.resources.ic_error
import com.amasesoft.amaseset.resources.ic_play
import com.amasesoft.amaseset.resources.ic_timer
import com.amasesoft.amaseset.resources.routine_workout_deleted
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amasesoft.amaseset.components.MoveButtons
import com.amasesoft.amaseset.components.WeightFormat
import com.amasesoft.amaseset.components.WholeWordsText
import com.amasesoft.amaseset.domain.GymNameError
import com.amasesoft.amaseset.domain.Progression
import com.amasesoft.amaseset.domain.RoutineLimits
import com.amasesoft.amaseset.theme.AppTextStyles
import com.amasesoft.amaseset.theme.CondensedFontFamily
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.amasesoft.amaseset.resources.Res
import com.amasesoft.amaseset.resources.a11y_apply
import com.amasesoft.amaseset.resources.a11y_no_weight
import com.amasesoft.amaseset.resources.a11y_progression
import com.amasesoft.amaseset.resources.a11y_progression_increase_state
import com.amasesoft.amaseset.resources.a11y_progression_repeat_state
import com.amasesoft.amaseset.resources.a11y_reps
import com.amasesoft.amaseset.resources.a11y_sets
import com.amasesoft.amaseset.resources.action_apply
import com.amasesoft.amaseset.resources.action_cancel
import com.amasesoft.amaseset.resources.action_edit
import com.amasesoft.amaseset.resources.action_save
import com.amasesoft.amaseset.resources.char_counter
import com.amasesoft.amaseset.resources.editor_name_required
import com.amasesoft.amaseset.resources.exercise_next_short
import com.amasesoft.amaseset.resources.name_too_long
import com.amasesoft.amaseset.resources.progression_increase_letter
import com.amasesoft.amaseset.resources.progression_repeat_letter
import com.amasesoft.amaseset.resources.routine_name
import com.amasesoft.amaseset.resources.routine_name_taken
import com.amasesoft.amaseset.resources.routine_rename_title
import com.amasesoft.amaseset.resources.routines_new

/**
 * Single-line name field with an inline error (same style as the workout editor) and a
 * character counter. Input is not truncated: going over [maxLength] shows the error.
 */
@Composable
internal fun GymNameField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: GymNameError?,
    maxLength: Int,
    modifier: Modifier = Modifier,
    duplicateMessage: StringResource = Res.string.routine_name_taken,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: () -> Unit = {},
) {
    val length = value.trim().length
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null || length > maxLength,
        supportingText = {
            Row {
                Text(
                    text = when (error) {
                        GymNameError.Empty -> stringResource(Res.string.editor_name_required)
                        GymNameError.TooLong -> stringResource(Res.string.name_too_long, maxLength)
                        GymNameError.Duplicate -> stringResource(duplicateMessage)
                        null -> ""
                    },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                // The counter is visual only; the error text is what matters to screen readers.
                Text(
                    text = stringResource(Res.string.char_counter, length, maxLength),
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = imeAction),
        keyboardActions = KeyboardActions(onAny = { onImeAction() }),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Create / rename dialog of a routine. */
@Composable
internal fun RoutineNameDialogView(
    dialog: RoutineNameDialog,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (dialog.target is RoutineNameTarget.Rename) Res.string.routine_rename_title else Res.string.routines_new,
                ),
            )
        },
        text = {
            GymNameField(
                value = dialog.text,
                onValueChange = onNameChange,
                label = stringResource(Res.string.routine_name),
                error = dialog.error,
                maxLength = RoutineLimits.NAME_MAX_LENGTH,
                imeAction = ImeAction.Done,
                onImeAction = onConfirm,
                modifier = Modifier.focusRequester(focusRequester),
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !dialog.isSaving) { Text(stringResource(Res.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        },
    )
}

// Exercise rows of the Routines tab: name (+ description, + "Next 16 · Apply") | "4 × 8" | "14.5 kg" | A/R,
// with the timed and linked-workout variants described on ExerciseRow.

/**
 * Vertical offset that centers a 48 dp touch target on the first text line of a row (24 sp
 * line height, so it follows the font scale): -12 dp at 100%.
 */
@Composable
private fun firstLineTargetOffset(): Dp = with(LocalDensity.current) { 24.sp.toDp() } / 2 - 24.dp

// Fixed widths of the value columns, so values line up from row to row without a header: each
// value says what it is ("4 × 8", "14.5 kg", stopwatch + "3 × 0:45"). Sized for "⏱ 3 × 0:45"
// and "14,5 kg" at 360 dp; longer values (hours, "120,5 kg") shrink instead of being cut.
private val SetsColumnWidth = 76.dp
private val ColumnGap = 6.dp
private val WeightColumnWidth = 64.dp
private val ProgressionColumnWidth = 48.dp

/** Text of the weight cell: "14,5 kg" with the in-app decimal separator, empty without a weight. */
internal fun weightCellText(weightHalfKg: Int?, weightFormat: WeightFormat): String =
    weightHalfKg?.let(weightFormat::withUnit).orEmpty()

/**
 * One exercise of the Routines tab. No column header: every value says what it is, and the
 * fixed-width columns keep them aligned from row to row.
 * - Reps: name (+ description, + "Next 16 · Apply") | "4 × 8" | "14.5 kg" (empty without weight) | A/R;
 * - Timed: name (+ description, + "▶ Start") | stopwatch + "3 × 0:45" or "20:00" | (empty) | A/R;
 * - Workout (linked timer): name + compact summary | total duration | ▶ (in the A/R column).
 *
 * The ▶ of a timed exercise sits under the name, like "Apply", instead of a fifth column: the
 * number columns stay aligned with the other rows and the name keeps its width at 360 dp and
 * large font scales. In reorder mode the trailing columns give way to up/down arrows.
 */
@Composable
internal fun ExerciseRow(
    item: ExerciseItem,
    weightFormat: WeightFormat,
    isReordering: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
    onToggleProgression: () -> Unit,
    onApply: () -> Unit,
    onStart: () -> Unit,
    onMove: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val centered = item is ExerciseItem.Workout
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(
                enabled = !isReordering,
                // The row is the way to edit (and delete) the exercise: say so.
                onClickLabel = stringResource(Res.string.action_edit),
                onClick = onClick,
            )
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        // Numbers line up with the first line of the name; a linked timer is centered like the
        // Home rows it mirrors.
        verticalAlignment = if (centered) Alignment.CenterVertically else Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            WholeWordsText(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
            )
            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            when (item) {
                is ExerciseItem.Reps ->
                    // Only with something to apply: Increase *and* a weight (hidden while
                    // reordering). AnimatedContent keeps the outgoing value during the exit
                    // (after Apply the exercise is back to Repeat, so the new state has no value).
                    AnimatedContent(
                        targetState = item.nextWeightHalfKg.takeUnless { isReordering },
                        transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) },
                        label = "nextWeight",
                    ) { next ->
                        if (next != null) {
                            NextWeightLine(
                                exerciseName = item.name,
                                nextWeight = weightFormat.number(next),
                                nextWeightSpoken = weightFormat.withUnit(next),
                                onApply = onApply,
                            )
                        }
                    }

                is ExerciseItem.Timed -> AnimatedVisibility(visible = !isReordering) {
                    StartLine(exerciseName = item.name, onStart = onStart)
                }

                is ExerciseItem.Workout -> WorkoutLinkLine(link = item.link, exerciseName = item.name)
            }
        }
        AnimatedContent(
            targetState = isReordering,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentAlignment = if (centered) Alignment.CenterEnd else Alignment.TopEnd,
            label = "exerciseColumns",
        ) { reordering ->
            if (reordering) {
                MoveButtons(
                    name = item.name,
                    isFirst = isFirst,
                    isLast = isLast,
                    onMove = onMove,
                    modifier = if (centered) Modifier else Modifier.offset(y = firstLineTargetOffset()),
                )
            } else {
                when (item) {
                    is ExerciseItem.Reps -> RepsColumns(item, weightFormat, onToggleProgression)
                    is ExerciseItem.Timed -> TimedColumns(item, onToggleProgression)
                    is ExerciseItem.Workout -> WorkoutColumns(item, onStart)
                }
            }
        }
    }
}

@Composable
private fun RepsColumns(item: ExerciseItem.Reps, weightFormat: WeightFormat, onToggleProgression: () -> Unit) {
    // "4 sets of 8 reps, 14.5 kg" / "4 serie da 8 ripetizioni, 14,5 kg".
    val spoken = stringResource(
        Res.string.a11y_sets_of,
        pluralStringResource(Res.plurals.a11y_sets, item.sets, item.sets),
        pluralStringResource(Res.plurals.a11y_reps, item.reps, item.reps),
    ) + ", " + (item.weightHalfKg?.let(weightFormat::withUnit) ?: stringResource(Res.string.a11y_no_weight))
    Row(verticalAlignment = Alignment.Top) {
        ValueColumns(
            setsText = repsSummary(item.sets, item.reps),
            weightText = weightCellText(item.weightHalfKg, weightFormat),
            spoken = spoken,
        )
        ProgressionToggle(
            exerciseName = item.name,
            progression = item.progression,
            stateText = if (item.progression == Progression.Increase) {
                stringResource(Res.string.a11y_progression_increase_state, weightFormat.withUnit(item.incrementHalfKg))
            } else {
                stringResource(Res.string.a11y_progression_repeat_state)
            },
            onToggle = onToggleProgression,
            modifier = Modifier.offset(y = firstLineTargetOffset()),
        )
    }
}

/** Stopwatch + "20:00" or "3 × 0:45" in the sets column, no weight, A/R as a reminder. */
@Composable
private fun TimedColumns(item: ExerciseItem.Timed, onToggleProgression: () -> Unit) {
    // "3 sets of 45 seconds" / "3 serie da 45 secondi"; a single set: "20 minutes".
    val duration = spokenDuration(item.durationSeconds)
    val spoken = if (item.sets > 1) {
        stringResource(Res.string.a11y_sets_of, pluralStringResource(Res.plurals.a11y_sets, item.sets, item.sets), duration)
    } else {
        duration
    }
    Row(verticalAlignment = Alignment.Top) {
        ValueColumns(setsText = item.summary, weightText = "", spoken = spoken, timed = true)
        ProgressionToggle(
            exerciseName = item.name,
            progression = item.progression,
            stateText = stringResource(
                if (item.progression == Progression.Increase) {
                    Res.string.a11y_progression_increase_time_state
                } else {
                    Res.string.a11y_progression_repeat_time_state
                },
            ),
            onToggle = onToggleProgression,
            modifier = Modifier.offset(y = firstLineTargetOffset()),
        )
    }
}

/** "1 hour 30 minutes", "45 seconds" for screen readers (zero parts left out). */
@Composable
private fun spokenDuration(seconds: Int): String {
    val parts = durationParts(seconds)
    return listOfNotNull(
        parts.hours.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.a11y_hours, it, it) },
        parts.minutes.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.a11y_minutes, it, it) },
        parts.seconds.takeIf { it > 0 || seconds <= 0 }?.let { pluralStringResource(Res.plurals.a11y_seconds, it, it) },
    ).joinToString(" ")
}

/**
 * Sets and weight columns (fixed widths, values aligned to the end). [timed] puts the stopwatch
 * icon before the sets value. An empty [weightText] leaves the cell empty.
 */
@Composable
private fun ValueColumns(setsText: String, weightText: String, spoken: String, timed: Boolean = false) {
    val numberStyle = AppTextStyles.numberSmall
    val color = MaterialTheme.colorScheme.onSurface
    // Values shrink rather than wrap or get cut (large font scale, hours, heavy weights), so the
    // columns stay aligned.
    val autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = numberStyle.fontSize, stepSize = 0.5.sp)
    Row(Modifier.clearAndSetSemantics { contentDescription = spoken }) {
        Row(
            modifier = Modifier.width(SetsColumnWidth).height(with(LocalDensity.current) { numberStyle.lineHeight.toDp() }),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (timed) {
                Icon(
                    painterResource(Res.drawable.ic_timer),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = setsText,
                style = numberStyle,
                color = color,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
                autoSize = autoSize,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        Spacer(Modifier.width(ColumnGap))
        Text(
            text = weightText,
            style = numberStyle,
            color = color,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            autoSize = autoSize,
            modifier = Modifier.width(WeightColumnWidth),
        )
    }
}

/** Linked timer: big total duration and ▶, as on the Home; nothing to start if it is gone. */
@Composable
private fun WorkoutColumns(item: ExerciseItem.Workout, onStart: () -> Unit) {
    val link = item.link as? WorkoutLink.Found ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = formatSeconds(link.totalSeconds),
            style = AppTextStyles.numberLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(start = 8.dp).clearAndSetSemantics { },
        )
        IconButton(
            onClick = onStart,
            colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        ) {
            Icon(
                painterResource(Res.drawable.ic_play),
                stringResource(Res.string.a11y_start, item.name),
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

/**
 * Under the name of a linked timer: a discreet timer icon and the compact summary, preceded by
 * the workout's name when the exercise is called differently ("Tabata · 1 × 8 · 20/10"), or
 * "Workout deleted".
 */
@Composable
private fun WorkoutLinkLine(link: WorkoutLink, exerciseName: String) {
    val timerLabel = stringResource(Res.string.exercise_kind_workout)
    Row(
        modifier = Modifier.padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (link) {
            is WorkoutLink.Found -> {
                val spoken = stringResource(
                    Res.string.home_summary,
                    formatSeconds(link.totalSeconds),
                    pluralStringResource(Res.plurals.home_sets, link.config.sets, link.config.sets),
                    pluralStringResource(Res.plurals.home_cycles, link.config.plan.count, link.config.plan.count),
                )
                LinkIcon(Res.drawable.ic_timer, MaterialTheme.colorScheme.onSurfaceVariant)
                val compact = link.config.compactSummary(stringResource(Res.string.home_custom_cycles))
                val workoutName = link.workoutName.trim()
                Text(
                    text = if (workoutName.equals(exerciseName.trim(), ignoreCase = true)) {
                        compact
                    } else {
                        "$workoutName · $compact"
                    },
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumbers),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { contentDescription = "$timerLabel ${link.workoutName}, $spoken" },
                )
            }

            WorkoutLink.Deleted -> {
                LinkIcon(Res.drawable.ic_error, MaterialTheme.colorScheme.error)
                Text(
                    text = stringResource(Res.string.routine_workout_deleted),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            // Workouts unreadable: only say that it is a timer.
            WorkoutLink.Unknown -> {
                LinkIcon(Res.drawable.ic_timer, MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = timerLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LinkIcon(icon: DrawableResource, tint: Color) {
    Icon(
        painterResource(icon),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.padding(end = 6.dp).size(18.dp),
    )
}

/** "▶ Start" under a timed exercise: a text action with a 48 dp target, like "Apply". */
@Composable
private fun StartLine(exerciseName: String, onStart: () -> Unit) {
    val label = stringResource(Res.string.a11y_start, exerciseName)
    Row(
        modifier = Modifier
            // The triangle (inset in its 24-unit icon box) lines up with the name; the extra
            // width on the left is touch target.
            .offset(x = (-11).dp)
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClick = onStart)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
            }
            .padding(start = 2.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(Res.drawable.ic_play),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp),
        )
        Spacer(Modifier.width(2.dp))
        Text(
            text = stringResource(Res.string.action_start),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * A/R in a small circle: Increase filled with the primary color, Repeat outlined. One toggle
 * (switch role), announced with its label and state.
 */
@Composable
private fun ProgressionToggle(
    exerciseName: String,
    progression: Progression,
    /** Announced state, e.g. "Increase by 2 kg" or "Repeat the time". */
    stateText: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val increase = progression == Progression.Increase
    val primary = MaterialTheme.colorScheme.primary
    val fill by animateColorAsState(if (increase) primary else primary.copy(alpha = 0f), label = "progressionFill")
    val letterColor by animateColorAsState(
        if (increase) MaterialTheme.colorScheme.onPrimary else primary,
        label = "progressionLetter",
    )
    val label = stringResource(Res.string.a11y_progression, exerciseName)
    Box(
        modifier = modifier
            .size(ProgressionColumnWidth)
            .minimumInteractiveComponentSize()
            .toggleable(value = increase, role = Role.Switch, onValueChange = { onToggle() })
            // On the toggle node itself: label + custom state ("Increase by 2 kg"), read with
            // the switch role, a single focus stop.
            .semantics {
                contentDescription = label
                stateDescription = stateText
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(fill)
                .border(1.5.dp, primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(
                    if (increase) Res.string.progression_increase_letter else Res.string.progression_repeat_letter,
                ),
                // Sized in dp: the letter must stay inside the 28 dp circle at any font scale.
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = CondensedFontFamily,
                    fontSize = with(LocalDensity.current) { 16.dp.toSp() },
                    lineHeight = with(LocalDensity.current) { 18.dp.toSp() },
                ),
                color = letterColor,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
    }
}

/** "Next 16 · Apply": the weight after the increase and a text action (48 dp target). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NextWeightLine(
    exerciseName: String,
    nextWeight: String,
    nextWeightSpoken: String,
    onApply: () -> Unit,
) {
    // A flow row: when the name column is narrow (360 dp, large font scale) "Apply" moves to the
    // next line as a whole instead of wrapping letter by letter.
    FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(Res.string.exercise_next_short, nextWeight) + " ·",
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = CondensedFontFamily, fontSize = 17.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics { },
        )
        val applyLabel = stringResource(Res.string.a11y_apply, nextWeightSpoken, exerciseName)
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(MaterialTheme.shapes.small)
                .clickable(role = Role.Button, onClick = onApply)
                .semantics { contentDescription = applyLabel }
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(Res.string.action_apply),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
    }
}
