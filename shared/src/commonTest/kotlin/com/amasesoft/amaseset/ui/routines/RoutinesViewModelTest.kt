package com.amasesoft.amaseset.ui.routines

import com.amasesoft.amaseset.data.FakeGymRepository
import com.amasesoft.amaseset.data.FakeWorkoutRepository
import com.amasesoft.amaseset.data.WorkoutStore
import com.amasesoft.amaseset.data.create
import com.amasesoft.amaseset.domain.CyclePlan
import com.amasesoft.amaseset.domain.ExerciseKind
import com.amasesoft.amaseset.domain.WorkoutConfig
import com.amasesoft.amaseset.data.GymStore
import com.amasesoft.amaseset.data.addExercise
import com.amasesoft.amaseset.data.createRoutine
import com.amasesoft.amaseset.data.exercise
import com.amasesoft.amaseset.domain.Exercise
import com.amasesoft.amaseset.domain.GymNameError
import com.amasesoft.amaseset.domain.MAX_ROUTINES
import com.amasesoft.amaseset.domain.Progression
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class RoutinesViewModelTest {

    // Shared by Main (viewModelScope) and runTest, so collectors start eagerly.
    private val dispatcher = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** Routines "A" (id 1, exercises 3 and 4) and "B" (id 2, exercise 5); B selected. */
    private val store = GymStore()
        .createRoutine("A").first
        .createRoutine("B").first
        .addExercise(1, Exercise(0, "Panca", weightHalfKg = 28, progression = Progression.Increase, incrementHalfKg = 4)).first
        .addExercise(1, Exercise(0, "Trazioni", weightHalfKg = null, progression = Progression.Increase)).first
        .addExercise(2, Exercise(0, "Squat", weightHalfKg = 80)).first

    @Test
    fun restoresTheLastSelectedRoutine() = runTest(dispatcher) {
        val vm = RoutinesViewModel(FakeGymRepository(store), FakeWorkoutRepository())
        backgroundScope.launch { vm.state.collect {} }
        assertEquals(2L, vm.state.value.selectedId)
        assertEquals(listOf("Squat"), vm.state.value.exercises.map { it.name })
    }

    @Test
    fun selectionIsShownAndPersisted() = runTest(dispatcher) {
        val repo = FakeGymRepository(store)
        val vm = RoutinesViewModel(repo, FakeWorkoutRepository())
        backgroundScope.launch { vm.state.collect {} }
        vm.select(1)
        assertEquals(1L, vm.state.value.selectedId)
        assertEquals(listOf("Panca", "Trazioni"), vm.state.value.exercises.map { it.name })
        assertEquals(1L, repo.state.value.selectedRoutineId)

        // A new ViewModel (next launch) restores it.
        val next = RoutinesViewModel(repo, FakeWorkoutRepository())
        backgroundScope.launch { next.state.collect {} }
        assertEquals(1L, next.state.value.selectedId)
    }

    @Test
    fun nextWeightOnlyForIncreaseWithAWeight() = runTest(dispatcher) {
        val vm = RoutinesViewModel(FakeGymRepository(store.copy(selectedRoutineId = 1)), FakeWorkoutRepository())
        backgroundScope.launch { vm.state.collect {} }
        val (panca, trazioni) = vm.state.value.exercises.map { it as ExerciseItem.Reps }
        assertEquals(32, panca.nextWeightHalfKg)
        assertNull(trazioni.nextWeightHalfKg) // bodyweight: badge only
    }

    @Test
    fun applyThenUndo() = runTest(dispatcher) {
        val repo = FakeGymRepository(store.copy(selectedRoutineId = 1))
        val vm = RoutinesViewModel(repo, FakeWorkoutRepository())
        val events = mutableListOf<RoutinesEvent>()
        backgroundScope.launch { vm.state.collect {} }
        backgroundScope.launch { vm.events.collect { events += it } }

        vm.applyIncrease(3)
        val panca = vm.state.value.exercises.first() as ExerciseItem.Reps
        assertEquals(32, panca.weightHalfKg)
        assertEquals(Progression.Repeat, panca.progression)
        assertNull(panca.nextWeightHalfKg)
        val applied = assertIs<RoutinesEvent.IncreaseApplied>(events.single()).applied
        assertEquals(32, applied.newWeightHalfKg)

        // A double tap applies only once.
        vm.applyIncrease(3)
        assertEquals(32, repo.state.value.exercise(3)!!.weightHalfKg)
        assertEquals(1, events.size)

        vm.undoIncrease(applied)
        val restored = vm.state.value.exercises.first() as ExerciseItem.Reps
        assertEquals(28, restored.weightHalfKg)
        assertEquals(Progression.Increase, restored.progression)
    }

    @Test
    fun undoAfterAChangeDoesNothing() = runTest(dispatcher) {
        val vm = RoutinesViewModel(FakeGymRepository(store.copy(selectedRoutineId = 1)), FakeWorkoutRepository())
        val events = mutableListOf<RoutinesEvent>()
        backgroundScope.launch { vm.state.collect {} }
        backgroundScope.launch { vm.events.collect { events += it } }
        vm.applyIncrease(3)
        val applied = assertIs<RoutinesEvent.IncreaseApplied>(events.single()).applied
        vm.toggleProgression(3) // back to Increase, at the new weight
        vm.undoIncrease(applied)
        val panca = vm.state.value.exercises.first() as ExerciseItem.Reps
        assertEquals(32, panca.weightHalfKg)
        assertEquals(Progression.Increase, panca.progression)
    }

    @Test
    fun toggleAndMove() = runTest(dispatcher) {
        val vm = RoutinesViewModel(FakeGymRepository(store.copy(selectedRoutineId = 1)), FakeWorkoutRepository())
        backgroundScope.launch { vm.state.collect {} }
        vm.toggleProgression(3)
        assertEquals(Progression.Repeat, (vm.state.value.exercises.first() as ExerciseItem.Reps).progression)
        vm.moveExercise(4, -1)
        assertEquals(listOf("Trazioni", "Panca"), vm.state.value.exercises.map { it.name })
    }

    @Test
    fun createRoutineFromTheEmptyState() = runTest(dispatcher) {
        val vm = RoutinesViewModel(FakeGymRepository(), FakeWorkoutRepository())
        backgroundScope.launch { vm.state.collect {} }
        assertTrue(vm.state.value.isListAvailable)
        assertTrue(vm.state.value.routines.isEmpty())

        vm.openNewRoutine()
        vm.submitDialog()
        assertEquals(GymNameError.Empty, vm.state.value.nameDialog?.error)
        vm.setDialogName("x".repeat(41))
        vm.submitDialog()
        assertEquals(GymNameError.TooLong, vm.state.value.nameDialog?.error)
        vm.setDialogName("Giorno A")
        assertNull(vm.state.value.nameDialog?.error)
        vm.submitDialog()
        assertNull(vm.state.value.nameDialog)
        assertEquals("Giorno A", vm.state.value.selected?.name)

        vm.openNewRoutine()
        vm.setDialogName(" giorno a ")
        vm.submitDialog()
        assertEquals(GymNameError.Duplicate, vm.state.value.nameDialog?.error)
    }

    @Test
    fun routineLimitIsExplained() = runTest(dispatcher) {
        val full = (1..MAX_ROUTINES).fold(GymStore()) { s, i -> s.createRoutine("R$i").first }
        val vm = RoutinesViewModel(FakeGymRepository(full), FakeWorkoutRepository())
        val events = mutableListOf<RoutinesEvent>()
        backgroundScope.launch { vm.state.collect {} }
        backgroundScope.launch { vm.events.collect { events += it } }
        assertFalse(vm.state.value.canAddRoutine)
        vm.openNewRoutine()
        assertNull(vm.state.value.nameDialog)
        assertEquals(listOf<RoutinesEvent>(RoutinesEvent.RoutineLimitReached), events)
    }

    @Test
    fun readErrorThenRetry() = runTest(dispatcher) {
        val repo = FakeGymRepository(store).apply { failReads = true }
        val vm = RoutinesViewModel(repo, FakeWorkoutRepository())
        backgroundScope.launch { vm.state.collect {} }
        assertTrue(vm.state.value.loadError)
        assertFalse(vm.state.value.isListAvailable)
        assertTrue(vm.state.value.routines.isEmpty())

        repo.failReads = false
        vm.reload()
        assertFalse(vm.state.value.loadError)
        assertEquals(2, vm.state.value.routines.size)
    }

    @Test
    fun writeErrorIsReportedAndSelectionReverts() = runTest(dispatcher) {
        val repo = FakeGymRepository(store).apply { failWrites = true }
        val vm = RoutinesViewModel(repo, FakeWorkoutRepository())
        val events = mutableListOf<RoutinesEvent>()
        backgroundScope.launch { vm.state.collect {} }
        backgroundScope.launch { vm.events.collect { events += it } }
        vm.applyIncrease(3)
        vm.select(1)
        assertEquals(listOf<RoutinesEvent>(RoutinesEvent.StorageError, RoutinesEvent.StorageError), events)
        assertEquals(2L, vm.state.value.selectedId)
    }

    @Test
    fun reorderModeNeedsTwoExercisesAndEndsWhenSwitchingRoutine() = runTest(dispatcher) {
        val vm = RoutinesViewModel(FakeGymRepository(store.copy(selectedRoutineId = 1)), FakeWorkoutRepository())
        backgroundScope.launch { vm.state.collect {} }

        vm.setReordering(true)
        assertTrue(vm.state.value.isReordering)
        val ids = vm.state.value.exercises.map { it.id }
        vm.moveExercise(ids[1], -1)
        assertEquals(ids.reversed(), vm.state.value.exercises.map { it.id })
        assertTrue(vm.state.value.isReordering)

        vm.select(2)
        assertFalse(vm.state.value.isReordering)
        // A single exercise: nothing to reorder.
        vm.setReordering(true)
        assertFalse(vm.state.value.isReordering)

        vm.select(1)
        assertFalse(vm.state.value.isReordering)
        vm.setReordering(true)
        assertTrue(vm.state.value.isReordering)
        vm.setReordering(false)
        assertFalse(vm.state.value.isReordering)
    }

    // region Timed exercises and linked timers

    /** Routine "C" (id 1): Plank timed (2), link to Tabata (3), link to a missing workout (4). */
    private val kindsStore = GymStore()
        .createRoutine("C").first
        .addExercise(1, Exercise(0, "Plank", kind = ExerciseKind.Timed, sets = 3, durationSeconds = 45, restSeconds = 15)).first
        .addExercise(1, Exercise(0, "Tabata gambe", kind = ExerciseKind.Workout, workoutId = 1)).first
        .addExercise(1, Exercise(0, "Vecchio", kind = ExerciseKind.Workout, workoutId = 99)).first

    /** Saved workout "Tabata" (id 1). */
    private fun workouts() = FakeWorkoutRepository(WorkoutStore().create("Tabata", "", WorkoutConfig.Default, 0).first)

    @Test
    fun resolvesLinkedWorkoutsAndReportsDeletedOnes() = runTest(dispatcher) {
        val workouts = workouts()
        val vm = RoutinesViewModel(FakeGymRepository(kindsStore), workouts)
        backgroundScope.launch { vm.state.collect {} }
        val (plank, tabata, old) = vm.state.value.exercises
        val timed = assertIs<ExerciseItem.Timed>(plank)
        assertEquals("3 × 0:45", timed.summary)
        assertEquals(Progression.Repeat, timed.progression)
        val found = assertIs<WorkoutLink.Found>(assertIs<ExerciseItem.Workout>(tabata).link)
        assertEquals("Tabata", found.workoutName)
        assertEquals(240, found.totalSeconds)
        assertEquals(WorkoutLink.Deleted, assertIs<ExerciseItem.Workout>(old).link)

        // A link, not a copy: edits to the workout show up; deleting it leaves "Workout deleted".
        workouts.update(1, "Tabata lungo", "", WorkoutConfig.Default.copy(sets = 2, restBetweenSetsSeconds = 60))
        val edited = assertIs<WorkoutLink.Found>((vm.state.value.exercises[1] as ExerciseItem.Workout).link)
        assertEquals("Tabata lungo", edited.workoutName)
        assertEquals(2, edited.config.sets)
        workouts.delete(1)
        assertEquals(WorkoutLink.Deleted, (vm.state.value.exercises[1] as ExerciseItem.Workout).link)
        assertEquals("Tabata gambe", vm.state.value.exercises[1].name)
    }

    @Test
    fun unreadableWorkoutsDoNotHideTheRoutine() = runTest(dispatcher) {
        val vm = RoutinesViewModel(FakeGymRepository(kindsStore), workouts().apply { failReads = true })
        backgroundScope.launch { vm.state.collect {} }
        assertFalse(vm.state.value.loadError)
        assertEquals(3, vm.state.value.exercises.size)
        // Unknown, not "deleted".
        assertEquals(WorkoutLink.Unknown, (vm.state.value.exercises[1] as ExerciseItem.Workout).link)
        assertEquals(WorkoutLink.Unknown, (vm.state.value.exercises[2] as ExerciseItem.Workout).link)
    }

    @Test
    fun startingATimedExerciseOrALinkedTimer() = runTest(dispatcher) {
        val vm = RoutinesViewModel(FakeGymRepository(kindsStore), workouts())
        val events = mutableListOf<RoutinesEvent>()
        backgroundScope.launch { vm.state.collect {} }
        backgroundScope.launch { vm.events.collect { events += it } }

        // Timed: its own configuration, titled with the exercise, no workout id (no use counted).
        vm.start(2)
        val timed = assertIs<RoutinesEvent.StartRun>(events.single())
        assertEquals("Plank", timed.title)
        assertNull(timed.workoutId)
        // Its cycles are its sets: "SET 1 / 3" on the run screen.
        assertTrue(timed.cyclesAreSets)
        assertEquals(
            WorkoutConfig(prepareSeconds = 3, sets = 1, restBetweenSetsSeconds = 0, plan = CyclePlan.Uniform(45, 15, 3)),
            timed.config,
        )

        // Linked timer: started as from the Home, with its own name and id.
        vm.start(3)
        val linked = assertIs<RoutinesEvent.StartRun>(events.last())
        assertEquals(RoutinesEvent.StartRun(WorkoutConfig.Default, "Tabata", 1, cyclesAreSets = false), linked)

        // Deleted link and repetition exercises: nothing to start.
        vm.start(4)
        assertEquals(2, events.size)
    }

    @Test
    fun linkedTimersHaveNoProgression() = runTest(dispatcher) {
        val repo = FakeGymRepository(kindsStore)
        val vm = RoutinesViewModel(repo, workouts())
        backgroundScope.launch { vm.state.collect {} }
        vm.toggleProgression(2)
        vm.toggleProgression(3)
        assertEquals(Progression.Increase, (vm.state.value.exercises[0] as ExerciseItem.Timed).progression)
        assertEquals(Progression.Repeat, repo.state.value.exercise(3)!!.progression)
    }

    // endregion

    @Test
    fun aLinkedTimerIsReadAgainWhenStarted() = runTest(dispatcher) {
        val workouts = workouts()
        val vm = RoutinesViewModel(FakeGymRepository(kindsStore), workouts)
        val events = mutableListOf<RoutinesEvent>()
        backgroundScope.launch { vm.state.collect {} }
        backgroundScope.launch { vm.events.collect { events += it } }

        // Edited after the tab was loaded: the run uses the current version.
        val longer = WorkoutConfig.Default.copy(sets = 3)
        workouts.update(1, "Tabata x3", "", longer)
        vm.start(3)
        assertEquals(RoutinesEvent.StartRun(longer, "Tabata x3", 1), events.single())

        // Unreadable at start: storage error, no run.
        workouts.failGet = true
        vm.start(3)
        assertEquals(RoutinesEvent.StorageError, events.last())
        assertEquals(2, events.size)

        // Deleted between the list and the tap: nothing starts (the row is about to say "deleted").
        workouts.failGet = false
        workouts.getFindsNothing = true
        vm.start(3)
        assertEquals(2, events.size)
    }

    @Test
    fun unreadableWorkoutsAreReadAgainOnRetry() = runTest(dispatcher) {
        val workouts = workouts().apply { failReads = true }
        val gym = FakeGymRepository(kindsStore.createRoutine("D").first.copy(selectedRoutineId = 1))
        val vm = RoutinesViewModel(gym, workouts)
        backgroundScope.launch { vm.state.collect {} }
        fun link() = (vm.state.value.exercises[1] as ExerciseItem.Workout).link
        assertEquals(WorkoutLink.Unknown, link())

        // Readable again: nothing changes by itself...
        workouts.failReads = false
        assertEquals(WorkoutLink.Unknown, link())
        // ...until a retry (the screen calls it when the tab is resumed).
        vm.retryWorkouts()
        assertIs<WorkoutLink.Found>(link())

        // Switching routine retries too.
        workouts.failReads = true
        vm.reload()
        assertEquals(WorkoutLink.Unknown, link())
        workouts.failReads = false
        vm.select(5)
        vm.select(1)
        assertIs<WorkoutLink.Found>(link())
    }
}
