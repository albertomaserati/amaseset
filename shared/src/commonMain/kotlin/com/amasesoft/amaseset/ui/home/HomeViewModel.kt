package com.amasesoft.amaseset.ui.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amasesoft.amaseset.data.GymRepository
import com.amasesoft.amaseset.data.SettingsRepository
import com.amasesoft.amaseset.data.routinesUsingWorkout
import com.amasesoft.amaseset.data.WorkoutRepository
import com.amasesoft.amaseset.domain.MAX_SAVED_WORKOUTS
import com.amasesoft.amaseset.domain.SavedWorkout
import com.amasesoft.amaseset.domain.WorkoutConfig
import com.amasesoft.amaseset.domain.WorkoutPlanner
import com.amasesoft.amaseset.domain.WorkoutSort
import com.amasesoft.amaseset.domain.sortedFor
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import okio.IOException

@Immutable
data class WorkoutItem(
    val id: Long,
    val name: String,
    val description: String,
    val totalSeconds: Int,
    val config: WorkoutConfig,
    val usageCount: Int,
) {
    val sets: Int get() = config.sets
    val cycles: Int get() = config.plan.count
}

/**
 * Confirmation before deleting a saved workout. [usedInRoutines] = routines with an exercise
 * linked to it (0 also when `gym.json` could not be read: the standard message is shown).
 */
@Immutable
data class DeleteConfirm(val id: Long, val name: String, val usedInRoutines: Int)

/** Result of reading the saved workouts. */
sealed interface WorkoutsLoad {
    data object Loading : WorkoutsLoad
    data class Loaded(val workouts: List<SavedWorkout>) : WorkoutsLoad
    data object Error : WorkoutsLoad
}

@Immutable
data class HomeUiState(
    val isLoading: Boolean = true,
    /** The saved workouts could not be read: the list is unknown (not empty). */
    val loadError: Boolean = false,
    val workouts: List<WorkoutItem> = emptyList(),
    val sort: WorkoutSort = WorkoutSort.Custom,
    val isReordering: Boolean = false,
    /**
     * Last quick configuration (or the default), shown and started by the "Quick start" row;
     * `null` until the settings have been read, so the row never starts a stale default.
     */
    val quickConfig: WorkoutConfig? = null,
    /** Delete confirmation being shown, if any. */
    val deleteConfirm: DeleteConfirm? = null,
) {
    val quickTotalSeconds: Int? get() = quickConfig?.let(WorkoutPlanner::totalSeconds)

    /** True only when the list is known: while loading or after a read error, the limit cannot be checked. */
    val isListAvailable: Boolean get() = !isLoading && !loadError

    val isAtLimit: Boolean get() = workouts.size >= MAX_SAVED_WORKOUTS
}

/**
 * MVVM: a list with independent actions (sort, delete, reorder). The sort criterion lives in
 * the persisted settings, so it is restored on next launch.
 */
class HomeViewModel(
    private val workoutRepository: WorkoutRepository,
    private val settingsRepository: SettingsRepository,
    /** Read only, to say in how many routines a workout is linked before deleting it. */
    private val gymRepository: GymRepository,
) : ViewModel() {

    private val isReordering = MutableStateFlow(false)

    private val deleteConfirm = MutableStateFlow<DeleteConfirm?>(null)

    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events: Flow<HomeEvent> = _events.receiveAsFlow()

    /** Each increment re-subscribes to the repository, i.e. re-reads the file. */
    private val reloadTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val workoutsLoad: Flow<WorkoutsLoad> = reloadTrigger.flatMapLatest {
        workoutRepository.workouts
            .map<List<SavedWorkout>, WorkoutsLoad> { WorkoutsLoad.Loaded(it) }
            .onStart { emit(WorkoutsLoad.Loading) }
            .catch { e -> if (e is IOException) emit(WorkoutsLoad.Error) else throw e }
    }

    val state: StateFlow<HomeUiState> = combine(
        workoutsLoad,
        settingsRepository.settings,
        isReordering,
        deleteConfirm,
    ) { load, settings, reordering, confirm ->
        val sort = settings.workoutSort
        // Sanitized like the editor does when it loads it: always runnable.
        val quick = settings.lastQuickConfig.sanitized()
        when (load) {
            WorkoutsLoad.Loading -> HomeUiState(isLoading = true, sort = sort, quickConfig = quick)
            WorkoutsLoad.Error -> HomeUiState(isLoading = false, loadError = true, sort = sort, quickConfig = quick)
            is WorkoutsLoad.Loaded -> HomeUiState(
                isLoading = false,
                workouts = load.workouts.sortedFor(sort).map { it.toItem() },
                sort = sort,
                isReordering = reordering && sort == WorkoutSort.Custom,
                quickConfig = quick,
                // Only while the workout is still there (e.g. not deleted from another screen).
                deleteConfirm = confirm?.takeIf { c -> load.workouts.any { it.id == c.id } },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** "Retry" after a read error. */
    fun reload() {
        isReordering.value = false
        reloadTrigger.update { it + 1 }
    }

    fun setSort(sort: WorkoutSort) {
        if (sort != WorkoutSort.Custom) isReordering.value = false
        write { settingsRepository.update { it.copy(workoutSort = sort) } }
    }

    /** Manual reordering only makes sense on the custom order, so it switches to it. */
    fun setReordering(enabled: Boolean) {
        if (enabled && state.value.sort != WorkoutSort.Custom) setSort(WorkoutSort.Custom)
        isReordering.value = enabled
    }

    fun move(id: Long, offset: Int) = write { workoutRepository.move(id, offset) }

    /** Moves to the top/bottom of the custom order, switching the list to it. */
    fun moveToEdge(id: Long, toTop: Boolean) {
        if (state.value.sort != WorkoutSort.Custom) setSort(WorkoutSort.Custom)
        write { workoutRepository.move(id, if (toTop) -MAX_SAVED_WORKOUTS else MAX_SAVED_WORKOUTS) }
    }

    fun delete(id: Long) = write { workoutRepository.delete(id) }

    /**
     * Asks before deleting [id], saying in how many routines it is linked. A `gym.json` that
     * cannot be read must not block the deletion: the standard message is shown instead.
     */
    fun requestDelete(id: Long) {
        val workout = state.value.workouts.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            val usedIn = try {
                gymRepository.store.first().routinesUsingWorkout(id)
            } catch (_: IOException) {
                0
            }
            deleteConfirm.value = DeleteConfirm(id = id, name = workout.name, usedInRoutines = usedIn)
        }
    }

    fun dismissDelete() {
        deleteConfirm.value = null
    }

    fun confirmDelete() {
        val confirm = deleteConfirm.value ?: return
        deleteConfirm.value = null
        delete(confirm.id)
    }

    private var startJob: Job? = null

    /** Ignores repeated taps while the previous start is still being resolved. */
    fun start(id: Long) {
        if (startJob?.isActive == true) return
        startJob = viewModelScope.launch {
            val workout = try {
                workoutRepository.get(id)
            } catch (_: IOException) {
                _events.send(HomeEvent.StorageError)
                null
            } ?: return@launch
            _events.send(HomeEvent.StartRun(workout))
        }
    }

    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (_: IOException) {
                _events.send(HomeEvent.StorageError)
            }
        }
    }
}

sealed interface HomeEvent {
    data class StartRun(val workout: SavedWorkout) : HomeEvent
    data object StorageError : HomeEvent
}

private fun SavedWorkout.toItem() = WorkoutItem(
    id = id,
    name = name,
    description = description,
    totalSeconds = totalSeconds,
    config = config,
    usageCount = usageCount,
)
