package com.amasesoft.amaseset.ui.routines

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amasesoft.amaseset.data.GymRepository
import com.amasesoft.amaseset.data.GymResult
import com.amasesoft.amaseset.data.WorkoutRepository
import com.amasesoft.amaseset.domain.Exercise
import com.amasesoft.amaseset.domain.ExerciseKind
import com.amasesoft.amaseset.domain.SavedWorkout
import com.amasesoft.amaseset.domain.WorkoutConfig
import com.amasesoft.amaseset.domain.ExerciseLimits
import com.amasesoft.amaseset.domain.GymNameError
import com.amasesoft.amaseset.domain.Progression
import com.amasesoft.amaseset.domain.validateGymName
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okio.IOException

/**
 * Form content. Values hidden by the current choices are kept: the weight while "Use weight" is
 * off ([useWeight] = false), and the fields of the other kinds while [kind] is changed, so going
 * back restores the last values instead of defaults. Only the fields of [kind] are saved.
 */
@Immutable
data class ExerciseDraft(
    val name: String = "",
    val description: String = "",
    val kind: ExerciseKind = ExerciseKind.Reps,
    /** Shared by Reps and Timed. */
    val sets: Int = ExerciseLimits.DEFAULT_SETS,
    val reps: Int = ExerciseLimits.DEFAULT_REPS,
    val useWeight: Boolean = true,
    val weightHalfKg: Int = ExerciseLimits.DEFAULT_WEIGHT_HALF_KG,
    /** Shared by Reps and Timed (for Timed only a reminder). */
    val progression: Progression = Progression.Repeat,
    val incrementHalfKg: Int = ExerciseLimits.DEFAULT_INCREMENT_HALF_KG,
    val durationSeconds: Int = ExerciseLimits.DEFAULT_DURATION_SECONDS,
    val restSeconds: Int = ExerciseLimits.DEFAULT_REST_SECONDS,
    val prepareSeconds: Int = ExerciseLimits.DEFAULT_PREPARE_SECONDS,
    val workoutId: Long? = null,
) {
    /** The exercise as it would be saved: the fields of the other kinds are dropped. */
    fun toExercise(id: Long): Exercise = Exercise(
        id = id,
        name = name.trim(),
        description = description.trim(),
        kind = kind,
        sets = sets,
        reps = reps,
        weightHalfKg = if (useWeight) weightHalfKg else null,
        progression = progression,
        incrementHalfKg = incrementHalfKg,
        durationSeconds = durationSeconds,
        restSeconds = restSeconds,
        prepareSeconds = prepareSeconds,
        workoutId = workoutId,
    ).sanitized().copy(name = name.trim()) // the length is checked on save, not silently cut

    companion object {
        fun of(exercise: Exercise): ExerciseDraft = exercise.sanitized().let {
            ExerciseDraft(
                name = it.name,
                description = it.description,
                kind = it.kind,
                sets = it.sets,
                reps = it.reps,
                useWeight = it.kind != ExerciseKind.Reps || it.weightHalfKg != null,
                weightHalfKg = it.weightHalfKg ?: ExerciseLimits.DEFAULT_WEIGHT_HALF_KG,
                progression = it.progression,
                incrementHalfKg = it.incrementHalfKg,
                durationSeconds = it.durationSeconds,
                restSeconds = it.restSeconds,
                prepareSeconds = it.prepareSeconds,
                workoutId = it.workoutId,
            )
        }
    }
}

/** A saved timer workout that can be linked ([ExerciseKind.Workout]). */
@Immutable
data class WorkoutChoice(val id: Long, val name: String, val config: WorkoutConfig, val totalSeconds: Int)

/** The saved workouts offered by the "Timer" kind. */
sealed interface WorkoutChoices {
    data object Loading : WorkoutChoices
    data class Loaded(val workouts: List<WorkoutChoice>) : WorkoutChoices

    /** `workouts.json` could not be read: the list (and whether the link is valid) is unknown. */
    data object Error : WorkoutChoices
}

/** Why a "Timer" exercise cannot be saved. */
enum class WorkoutLinkError { NotSelected, Deleted }

@Immutable
data class ExerciseEditorUiState(
    val isNew: Boolean,
    val isLoading: Boolean = true,
    val draft: ExerciseDraft = ExerciseDraft(),
    val nameError: GymNameError? = null,
    /** Shown after Save with the "Timer" kind and no valid workout. */
    val workoutError: WorkoutLinkError? = null,
    val workouts: WorkoutChoices = WorkoutChoices.Loading,
    val isSaving: Boolean = false,
    val showDiscardConfirm: Boolean = false,
    val showDeleteConfirm: Boolean = false,
    /** Content as loaded; null while loading. */
    val savedDraft: ExerciseDraft? = null,
) {
    /** Compared as saved values: e.g. a weight hidden by "Use weight" off does not count. */
    val hasUnsavedChanges: Boolean
        get() = savedDraft != null && savedDraft.toExercise(0) != draft.toExercise(0)

    /** The linked workout, when the list is known and it still exists. */
    val selectedWorkout: WorkoutChoice?
        get() = (workouts as? WorkoutChoices.Loaded)?.workouts?.firstOrNull { it.id == draft.workoutId }

    /** A "Timer" exercise whose workout was deleted from the HIIT section: choose another one. */
    val isLinkedWorkoutDeleted: Boolean
        get() = draft.kind == ExerciseKind.Workout && draft.workoutId != null &&
            workouts is WorkoutChoices.Loaded && selectedWorkout == null
}

sealed interface ExerciseEditorEvent {
    data object Close : ExerciseEditorEvent
    data object StorageError : ExerciseEditorEvent
    data object LimitReached : ExerciseEditorEvent
}

/**
 * MVVM: a form of independent fields, like the workout editor. The kind (Reps / Timed / Timer)
 * only chooses which fields are shown and saved.
 *
 * @param exerciseId `null` for a new exercise, added at the end of [routineId].
 */
class ExerciseEditorViewModel(
    private val routineId: Long,
    private val exerciseId: Long?,
    private val repository: GymRepository,
    private val workoutRepository: WorkoutRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ExerciseEditorUiState(isNew = exerciseId == null))

    /**
     * Exercise written by this editor: [exerciseId], or the id of the exercise created by the
     * first successful save. Saving again (a second tap while the screen is closing, or after
     * the Close was dropped because the app was in background) updates it, never adds a copy.
     */
    private var savedExerciseId: Long? = exerciseId
    val state: StateFlow<ExerciseEditorUiState> = _state.asStateFlow()

    private val _events = Channel<ExerciseEditorEvent>(Channel.BUFFERED)
    val events: Flow<ExerciseEditorEvent> = _events.receiveAsFlow()

    init {
        loadWorkouts()

        viewModelScope.launch {
            if (exerciseId == null) {
                loaded(ExerciseDraft())
                return@launch
            }
            try {
                val exercise = repository.exercise(exerciseId)
                if (exercise == null) _events.send(ExerciseEditorEvent.Close) else loaded(ExerciseDraft.of(exercise))
            } catch (_: IOException) {
                // Never let an unreadable exercise be overwritten with defaults.
                _events.send(ExerciseEditorEvent.StorageError)
                _events.send(ExerciseEditorEvent.Close)
            }
        }
    }

    private var workoutsJob: Job? = null

    /** The saved workouts for the "Timer" kind; a link follows the workout, so the list is live. */
    private fun loadWorkouts() {
        workoutsJob?.cancel()
        workoutsJob = workoutRepository.workouts
            .map<List<SavedWorkout>, WorkoutChoices> { list -> WorkoutChoices.Loaded(list.map { it.toChoice() }) }
            .onStart { emit(WorkoutChoices.Loading) }
            .catch { e -> if (e is IOException) emit(WorkoutChoices.Error) else throw e }
            .onEach { choices -> _state.update { it.copy(workouts = choices) } }
            .launchIn(viewModelScope)
    }

    /** "Retry" after a read error of `workouts.json` (also when the Timer kind is chosen again). */
    fun retryWorkouts() {
        if (_state.value.workouts == WorkoutChoices.Error) loadWorkouts()
    }

    private fun loaded(draft: ExerciseDraft) {
        _state.update { it.copy(isLoading = false, draft = draft, savedDraft = draft) }
    }

    private fun edit(transform: (ExerciseDraft) -> ExerciseDraft) = _state.update { it.copy(draft = transform(it.draft)) }

    // region Fields

    /** Not truncated: a name over the limit shows an inline error (e.g. after a paste). */
    fun setName(value: String) = _state.update { it.copy(draft = it.draft.copy(name = value), nameError = null) }

    /** Switches the form; the values of the other kinds stay in the draft until saved. */
    fun setKind(value: ExerciseKind) {
        _state.update { it.copy(draft = it.draft.copy(kind = value), workoutError = null) }
        if (value == ExerciseKind.Workout) retryWorkouts()
    }

    fun setDescription(value: String) = edit { it.copy(description = value.take(ExerciseLimits.DESCRIPTION_MAX_LENGTH)) }
    fun setSets(value: Int) = edit { it.copy(sets = value.coerceIn(ExerciseLimits.sets)) }
    fun setReps(value: Int) = edit { it.copy(reps = value.coerceIn(ExerciseLimits.reps)) }
    fun setUseWeight(value: Boolean) = edit { it.copy(useWeight = value) }
    fun setWeight(halfKg: Int) = edit { it.copy(weightHalfKg = halfKg.coerceIn(ExerciseLimits.weightHalfKg)) }
    fun setProgression(value: Progression) = edit { it.copy(progression = value) }
    fun setIncrement(halfKg: Int) = edit { it.copy(incrementHalfKg = halfKg.coerceIn(ExerciseLimits.incrementHalfKg)) }
    fun setDuration(seconds: Int) = edit { it.copy(durationSeconds = seconds.coerceIn(ExerciseLimits.durationSeconds)) }
    fun setRest(seconds: Int) = edit { it.copy(restSeconds = seconds.coerceIn(ExerciseLimits.restSeconds)) }
    fun setPrepare(seconds: Int) = edit { it.copy(prepareSeconds = seconds.coerceIn(ExerciseLimits.prepareSeconds)) }

    /**
     * Links the saved workout [id]. The name follows the workout while it was not customized:
     * when it is empty or still equal to the name of the previously linked workout.
     */
    fun selectWorkout(id: Long) = _state.update { state ->
        val choices = (state.workouts as? WorkoutChoices.Loaded)?.workouts ?: return@update state
        val chosen = choices.firstOrNull { it.id == id } ?: return@update state
        val previousName = choices.firstOrNull { it.id == state.draft.workoutId }?.name
        val name = state.draft.name.trim()
        val followsWorkout = name.isEmpty() || (previousName != null && name == previousName.trim())
        state.copy(
            draft = state.draft.copy(
                workoutId = id,
                name = if (followsWorkout) chosen.name.trim().take(ExerciseLimits.NAME_MAX_LENGTH) else state.draft.name,
            ),
            nameError = if (followsWorkout) null else state.nameError,
            workoutError = null,
        )
    }

    // endregion

    // region Save / delete

    fun save() {
        val current = _state.value
        if (current.isLoading || current.isSaving) return
        val nameError = validateGymName(current.draft.name, ExerciseLimits.NAME_MAX_LENGTH)
        val workoutError = current.workoutLinkError()
        if (nameError != null || workoutError != null) {
            _state.value = current.copy(nameError = nameError, workoutError = workoutError)
            return
        }
        _state.value = current.copy(isSaving = true)
        viewModelScope.launch {
            val id = savedExerciseId
            val result = try {
                if (id == null) {
                    repository.addExercise(routineId, current.draft.toExercise(0))
                } else {
                    repository.updateExercise(current.draft.toExercise(id))
                }
            } catch (_: IOException) {
                null
            } finally {
                _state.update { it.copy(isSaving = false) }
            }
            when (result) {
                null -> _events.send(ExerciseEditorEvent.StorageError)
                is GymResult.Saved -> {
                    savedExerciseId = result.id
                    _state.update { it.copy(savedDraft = current.draft) }
                    _events.send(ExerciseEditorEvent.Close)
                }

                GymResult.LimitReached -> _events.send(ExerciseEditorEvent.LimitReached)
                // The routine/exercise was deleted meanwhile; names of exercises need not be unique.
                GymResult.NotFound, GymResult.NameTaken -> _events.send(ExerciseEditorEvent.Close)
            }
        }
    }

    fun requestDelete() {
        if (exerciseId != null && !_state.value.isLoading) _state.update { it.copy(showDeleteConfirm = true) }
    }

    fun dismissDelete() = _state.update { it.copy(showDeleteConfirm = false) }

    fun confirmDelete() {
        val id = exerciseId ?: return
        _state.update { it.copy(showDeleteConfirm = false) }
        viewModelScope.launch {
            try {
                repository.deleteExercise(id)
                _events.send(ExerciseEditorEvent.Close)
            } catch (_: IOException) {
                _events.send(ExerciseEditorEvent.StorageError)
            }
        }
    }

    // endregion

    // region Leaving

    /** Back/up: asks before discarding unsaved changes. */
    fun requestBack() {
        if (_state.value.hasUnsavedChanges) {
            _state.update { it.copy(showDiscardConfirm = true) }
        } else {
            _events.trySend(ExerciseEditorEvent.Close)
        }
    }

    fun confirmDiscard() {
        _state.update { it.copy(showDiscardConfirm = false) }
        _events.trySend(ExerciseEditorEvent.Close)
    }

    fun dismissDiscard() = _state.update { it.copy(showDiscardConfirm = false) }

    // endregion
}

/**
 * A "Timer" exercise needs an existing workout. With an unreadable workouts file the link cannot
 * be checked: an already chosen workout is accepted rather than blocking the save.
 */
private fun ExerciseEditorUiState.workoutLinkError(): WorkoutLinkError? = when {
    draft.kind != ExerciseKind.Workout -> null
    draft.workoutId == null -> WorkoutLinkError.NotSelected
    isLinkedWorkoutDeleted -> WorkoutLinkError.Deleted
    else -> null
}

private fun SavedWorkout.toChoice() = WorkoutChoice(id = id, name = name, config = config, totalSeconds = totalSeconds)
