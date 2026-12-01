package com.amasesoft.amaseset.ui.routines

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amasesoft.amaseset.data.AppliedIncrease
import com.amasesoft.amaseset.data.GymRepository
import com.amasesoft.amaseset.data.GymStore
import com.amasesoft.amaseset.data.WorkoutRepository
import com.amasesoft.amaseset.domain.Exercise
import com.amasesoft.amaseset.domain.ExerciseKind
import com.amasesoft.amaseset.domain.SavedWorkout
import com.amasesoft.amaseset.domain.WorkoutConfig
import com.amasesoft.amaseset.domain.timedSummary
import com.amasesoft.amaseset.domain.timedWorkoutConfig
import kotlinx.coroutines.Job
import com.amasesoft.amaseset.domain.MAX_EXERCISES_PER_ROUTINE
import com.amasesoft.amaseset.domain.MAX_ROUTINES
import com.amasesoft.amaseset.domain.Progression
import com.amasesoft.amaseset.domain.Routine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okio.IOException

/** A routine in the selector / manage list. */
@Immutable
data class RoutineSummary(val id: Long, val name: String, val exerciseCount: Int)

/** A row of the Routines tab, one subtype per [ExerciseKind]. */
@Immutable
sealed interface ExerciseItem {
    val id: Long
    val name: String
    val description: String

    /** Sets × reps with an optional weight. */
    @Immutable
    data class Reps(
        override val id: Long,
        override val name: String,
        override val description: String,
        val sets: Int,
        val reps: Int,
        val weightHalfKg: Int?,
        val progression: Progression,
        val incrementHalfKg: Int,
        /** Weight after "Apply"; `null` when there is nothing to apply (Repeat, or no weight). */
        val nextWeightHalfKg: Int?,
    ) : ExerciseItem

    /** Sets of a fixed duration, started right away with [config]. */
    @Immutable
    data class Timed(
        override val id: Long,
        override val name: String,
        override val description: String,
        val sets: Int,
        val durationSeconds: Int,
        /** A/R as a reminder only (no increment). */
        val progression: Progression,
        val config: WorkoutConfig,
    ) : ExerciseItem {
        /** "20:00" or "3 × 0:45". */
        val summary: String get() = timedSummary(sets, durationSeconds)
    }

    /** A link to a saved timer workout, resolved against `workouts.json`. */
    @Immutable
    data class Workout(
        override val id: Long,
        override val name: String,
        override val description: String,
        val link: WorkoutLink,
    ) : ExerciseItem
}

/** What a [ExerciseItem.Workout] points to. */
@Immutable
sealed interface WorkoutLink {
    data class Found(val workoutId: Long, val workoutName: String, val config: WorkoutConfig, val totalSeconds: Int) :
        WorkoutLink

    /** The workout was deleted from the HIIT section: "Workout deleted", nothing to start. */
    data object Deleted : WorkoutLink

    /** `workouts.json` could not be read: the workout is unknown (not deleted). */
    data object Unknown : WorkoutLink
}

/** Result of reading the routines file. */
sealed interface GymLoad {
    data object Loading : GymLoad

    /** @param workouts the saved timer workouts, `null` if they could not be read. */
    data class Loaded(val store: GymStore, val workouts: List<SavedWorkout>? = emptyList()) : GymLoad
    data object Error : GymLoad
}

@Immutable
data class RoutinesUiState(
    val isLoading: Boolean = true,
    /** The file could not be read: the routines are unknown (not "none"). */
    val loadError: Boolean = false,
    val routines: List<RoutineSummary> = emptyList(),
    val selectedId: Long? = null,
    val exercises: List<ExerciseItem> = emptyList(),
    val nameDialog: RoutineNameDialog? = null,
    /** Manual reordering of the exercises (up/down arrows on each row). */
    val isReordering: Boolean = false,
) {
    /** Only a known list allows creating or changing anything. */
    val isListAvailable: Boolean get() = !isLoading && !loadError

    val selected: RoutineSummary? get() = routines.firstOrNull { it.id == selectedId }
    val canAddRoutine: Boolean get() = routines.size < MAX_ROUTINES
    val canAddExercise: Boolean get() = exercises.size < MAX_EXERCISES_PER_ROUTINE
}

/**
 * MVVM, like the Home: a list with independent actions (select, toggle, apply, move).
 * Writes go to the repository, and the screen is rebuilt from the file content it emits.
 */
class RoutinesViewModel(
    private val repository: GymRepository,
    private val workoutRepository: WorkoutRepository,
) : ViewModel() {

    private val _events = Channel<RoutinesEvent>(Channel.BUFFERED)
    val events: Flow<RoutinesEvent> = _events.receiveAsFlow()

    private val nameDialog = RoutineNameDialogController(viewModelScope, repository) { _events.send(it) }

    /** Each increment re-subscribes to the repository, i.e. re-reads the file. */
    private val reloadTrigger = MutableStateFlow(0)

    private val reorderRequested = MutableStateFlow(false)

    /** Selection shown immediately, while it is being written. */
    private val pendingSelection = MutableStateFlow<Long?>(null)

    /** Each increment re-reads `workouts.json` after a read error ([retryWorkouts]). */
    private val workoutsRetry = MutableStateFlow(0)
    private var workoutsUnreadable = false

    /**
     * Linked workouts follow `workouts.json`; an unreadable workouts file must not hide the
     * routines: those rows only lose their details ([WorkoutLink.Unknown]) until a retry.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val workouts: Flow<List<SavedWorkout>?> = workoutsRetry.flatMapLatest {
        workoutRepository.workouts
            .map<List<SavedWorkout>, List<SavedWorkout>?> {
                workoutsUnreadable = false
                it
            }
            .catch { e ->
                if (e !is IOException) throw e
                workoutsUnreadable = true
                emit(null)
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val load: Flow<GymLoad> = reloadTrigger.flatMapLatest {
        combine(repository.store, workouts) { store, list -> GymLoad.Loaded(store, list) as GymLoad }
            .onStart { emit(GymLoad.Loading) }
            .catch { e -> if (e is IOException) emit(GymLoad.Error) else throw e }
    }

    val state: StateFlow<RoutinesUiState> = combine(
        load,
        pendingSelection,
        nameDialog.state,
        reorderRequested,
    ) { load, pending, dialog, reorder ->
        when (load) {
            GymLoad.Loading -> RoutinesUiState(isLoading = true)
            GymLoad.Error -> RoutinesUiState(isLoading = false, loadError = true)
            is GymLoad.Loaded -> {
                val store = load.store
                val selected = store.routines.firstOrNull { it.id == pending } ?: store.selectedRoutine
                val workouts = load.workouts?.associateBy { it.id }
                val exercises = selected?.exercises.orEmpty().map { it.toItem(workouts) }
                RoutinesUiState(
                    isLoading = false,
                    routines = store.routines.map { it.toSummary() },
                    selectedId = selected?.id,
                    exercises = exercises,
                    nameDialog = dialog,
                    // Nothing to reorder with fewer than two exercises.
                    isReordering = reorder && exercises.size > 1,
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoutinesUiState())

    /** "Retry" after a read error. */
    fun reload() {
        reorderRequested.value = false
        reloadTrigger.update { it + 1 }
    }

    /** Enters/leaves the reorder mode (Done, system back, or switching routine leave it). */
    fun setReordering(enabled: Boolean) {
        reorderRequested.value = enabled
    }

    /**
     * Reads `workouts.json` again if it could not be read (the linked timers are shown as
     * unknown). Called when the tab comes back to the foreground and when switching routine.
     */
    fun retryWorkouts() {
        if (workoutsUnreadable) workoutsRetry.update { it + 1 }
    }

    /** Shows [id] and remembers it for the next launch. */
    fun select(id: Long) {
        if (id == state.value.selectedId) return
        retryWorkouts()
        reorderRequested.value = false
        pendingSelection.value = id
        viewModelScope.launch {
            try {
                repository.selectRoutine(id)
            } catch (_: IOException) {
                _events.send(RoutinesEvent.StorageError)
            } finally {
                // From now on the stored selection is the truth (or the old one, if the write failed).
                pendingSelection.compareAndSet(id, null)
            }
        }
    }

    // region Name dialog (create)

    fun openNewRoutine() {
        if (!state.value.isListAvailable) return
        if (state.value.canAddRoutine) {
            nameDialog.openNew()
        } else {
            _events.trySend(RoutinesEvent.RoutineLimitReached)
        }
    }

    fun setDialogName(value: String) = nameDialog.setText(value)
    fun dismissDialog() = nameDialog.dismiss()
    fun submitDialog() = nameDialog.submit()

    // endregion

    // region Exercises

    fun toggleProgression(exerciseId: Long) = write { repository.toggleProgression(exerciseId) }

    /** weight += increment and back to Repeat; the screen offers Undo. Repeated taps apply once. */
    fun applyIncrease(exerciseId: Long) = write {
        val applied = repository.applyIncrease(exerciseId) ?: return@write
        _events.send(RoutinesEvent.IncreaseApplied(applied))
    }

    fun undoIncrease(applied: AppliedIncrease) = write { repository.undoIncrease(applied) }

    fun moveExercise(exerciseId: Long, offset: Int) = write { repository.moveExercise(exerciseId, offset) }

    private var startJob: Job? = null

    /**
     * ▶ on a timed exercise or a linked workout. A timed exercise runs its own configuration
     * (no workout id: no use is counted); a linked workout is read again and started as from the
     * Home, so its use is counted. Repeated taps are ignored while a start is being resolved.
     */
    fun start(exerciseId: Long) {
        if (startJob?.isActive == true) return
        val item = state.value.exercises.firstOrNull { it.id == exerciseId } ?: return
        startJob = viewModelScope.launch {
            when (item) {
                is ExerciseItem.Timed ->
                    _events.send(RoutinesEvent.StartRun(item.config, item.name, workoutId = null, cyclesAreSets = true))
                is ExerciseItem.Workout -> {
                    val link = item.link as? WorkoutLink.Found ?: return@launch
                    val workout = try {
                        workoutRepository.get(link.workoutId)
                    } catch (_: IOException) {
                        _events.send(RoutinesEvent.StorageError)
                        return@launch
                    } ?: return@launch // deleted meanwhile: the row is about to say so
                    _events.send(RoutinesEvent.StartRun(workout.config, workout.name, workout.id))
                }

                is ExerciseItem.Reps -> Unit
            }
        }
    }

    // endregion

    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (_: IOException) {
                _events.send(RoutinesEvent.StorageError)
            }
        }
    }
}

internal fun Routine.toSummary() = RoutineSummary(id = id, name = name, exerciseCount = exercises.size)

/** @param workouts saved workouts by id, `null` if they could not be read. */
internal fun Exercise.toItem(workouts: Map<Long, SavedWorkout>?): ExerciseItem = when (kind) {
    ExerciseKind.Reps -> ExerciseItem.Reps(
        id = id,
        name = name,
        description = description,
        sets = sets,
        reps = reps,
        weightHalfKg = weightHalfKg,
        progression = progression,
        incrementHalfKg = incrementHalfKg,
        nextWeightHalfKg = nextWeightHalfKg,
    )

    ExerciseKind.Timed -> ExerciseItem.Timed(
        id = id,
        name = name,
        description = description,
        sets = sets,
        durationSeconds = durationSeconds,
        progression = progression,
        config = timedWorkoutConfig() ?: WorkoutConfig.Default,
    )

    ExerciseKind.Workout -> ExerciseItem.Workout(
        id = id,
        name = name,
        description = description,
        link = when {
            workouts == null -> WorkoutLink.Unknown
            else -> workouts[workoutId]?.let {
                WorkoutLink.Found(workoutId = it.id, workoutName = it.name, config = it.config, totalSeconds = it.totalSeconds)
            } ?: WorkoutLink.Deleted
        },
    )
}
