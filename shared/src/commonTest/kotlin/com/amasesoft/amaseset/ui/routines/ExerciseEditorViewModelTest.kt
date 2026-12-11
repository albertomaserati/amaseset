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
import com.amasesoft.amaseset.domain.ExerciseLimits
import com.amasesoft.amaseset.domain.GymNameError
import com.amasesoft.amaseset.domain.MAX_EXERCISES_PER_ROUTINE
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
class ExerciseEditorViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** Routine 1 with exercise 2 (Panca 4x8, 14 kg). */
    private val store = GymStore().createRoutine("A").first
        .addExercise(1, Exercise(0, "Panca", sets = 4, reps = 8, weightHalfKg = 28)).first

    @Test
    fun newExerciseIsAddedToTheRoutine() = runTest(dispatcher) {
        val repo = FakeGymRepository(store)
        val vm = ExerciseEditorViewModel(routineId = 1, exerciseId = null, repository = repo, workoutRepository = FakeWorkoutRepository())
        val events = mutableListOf<ExerciseEditorEvent>()
        backgroundScope.launch { vm.events.collect { events += it } }

        vm.save()
        assertEquals(GymNameError.Empty, vm.state.value.nameError)
        vm.setName("x".repeat(ExerciseLimits.NAME_MAX_LENGTH + 1))
        vm.save()
        assertEquals(GymNameError.TooLong, vm.state.value.nameError)

        vm.setName("  Rematore ")
        vm.setSets(5)
        vm.setReps(12)
        vm.setWeight(25)
        vm.setProgression(Progression.Increase)
        vm.setIncrement(5)
        vm.save()
        assertEquals(listOf<ExerciseEditorEvent>(ExerciseEditorEvent.Close), events)
        val added = repo.state.value.routines.single().exercises.last()
        assertEquals(Exercise(3, "Rematore", "", 5, 12, 25, Progression.Increase, 5), added)
    }

    @Test
    fun savingANewExerciseTwiceDoesNotAddACopy() = runTest(dispatcher) {
        val repo = FakeGymRepository(store)
        val vm = ExerciseEditorViewModel(routineId = 1, exerciseId = null, repository = repo, workoutRepository = FakeWorkoutRepository())
        val events = mutableListOf<ExerciseEditorEvent>()
        backgroundScope.launch { vm.events.collect { events += it } }

        vm.setName("Rematore")
        vm.save()
        // Second tap while the screen is closing (or after a dropped Close): an update, not a new exercise.
        vm.setReps(10)
        vm.save()

        val exercises = repo.state.value.routines.single().exercises
        assertEquals(listOf("Panca", "Rematore"), exercises.map { it.name })
        assertEquals(10, exercises.last().reps)
        assertEquals(listOf<ExerciseEditorEvent>(ExerciseEditorEvent.Close, ExerciseEditorEvent.Close), events)
    }

    @Test
    fun weightCanBeRemovedAndIsRememberedWhileOff() = runTest(dispatcher) {
        val repo = FakeGymRepository(store)
        val vm = ExerciseEditorViewModel(1, 2, repo, FakeWorkoutRepository())
        assertTrue(vm.state.value.draft.useWeight)
        vm.setUseWeight(false)
        assertTrue(vm.state.value.hasUnsavedChanges)
        vm.setUseWeight(true)
        assertEquals(28, vm.state.value.draft.weightHalfKg)
        assertFalse(vm.state.value.hasUnsavedChanges)

        vm.setUseWeight(false)
        vm.save()
        assertNull(repo.state.value.exercise(2)!!.weightHalfKg)
    }

    @Test
    fun valuesAreClampedToTheRanges() = runTest(dispatcher) {
        val vm = ExerciseEditorViewModel(1, null, FakeGymRepository(store), FakeWorkoutRepository())
        vm.setSets(0)
        vm.setReps(1000)
        vm.setWeight(5000)
        vm.setIncrement(0)
        vm.setDescription("d".repeat(500))
        val draft = vm.state.value.draft
        assertEquals(ExerciseLimits.sets.first, draft.sets)
        assertEquals(ExerciseLimits.reps.last, draft.reps)
        assertEquals(ExerciseLimits.weightHalfKg.last, draft.weightHalfKg)
        assertEquals(ExerciseLimits.incrementHalfKg.first, draft.incrementHalfKg)
        assertEquals(ExerciseLimits.DESCRIPTION_MAX_LENGTH, draft.description.length)
    }

    @Test
    fun backAsksBeforeDiscardingChanges() = runTest(dispatcher) {
        val vm = ExerciseEditorViewModel(1, 2, FakeGymRepository(store), FakeWorkoutRepository())
        val events = mutableListOf<ExerciseEditorEvent>()
        backgroundScope.launch { vm.events.collect { events += it } }
        assertEquals("Panca", vm.state.value.draft.name)
        vm.setReps(10)
        vm.requestBack()
        assertTrue(vm.state.value.showDiscardConfirm)
        assertTrue(events.isEmpty())
        vm.confirmDiscard()
        assertEquals(listOf<ExerciseEditorEvent>(ExerciseEditorEvent.Close), events)
    }

    @Test
    fun deleteAsksThenCloses() = runTest(dispatcher) {
        val repo = FakeGymRepository(store)
        val vm = ExerciseEditorViewModel(1, 2, repo, FakeWorkoutRepository())
        val events = mutableListOf<ExerciseEditorEvent>()
        backgroundScope.launch { vm.events.collect { events += it } }
        vm.requestDelete()
        assertTrue(vm.state.value.showDeleteConfirm)
        vm.confirmDelete()
        assertNull(repo.state.value.exercise(2))
        assertEquals(listOf<ExerciseEditorEvent>(ExerciseEditorEvent.Close), events)
    }

    @Test
    fun limitReachedKeepsTheEditorOpen() = runTest(dispatcher) {
        val full = (1..MAX_EXERCISES_PER_ROUTINE).fold(GymStore().createRoutine("A").first) { s, i ->
            s.addExercise(1, Exercise(0, "E$i")).first
        }
        val vm = ExerciseEditorViewModel(1, null, FakeGymRepository(full), FakeWorkoutRepository())
        val events = mutableListOf<ExerciseEditorEvent>()
        backgroundScope.launch { vm.events.collect { events += it } }
        vm.setName("Extra")
        vm.save()
        assertEquals(listOf<ExerciseEditorEvent>(ExerciseEditorEvent.LimitReached), events)
        assertTrue(vm.state.value.hasUnsavedChanges)
    }

    @Test
    fun unreadableExerciseIsNeverOverwritten() = runTest(dispatcher) {
        val repo = FakeGymRepository(store).apply { failReads = true }
        val events = mutableListOf<ExerciseEditorEvent>()
        val vm = ExerciseEditorViewModel(1, 2, repo, FakeWorkoutRepository())
        backgroundScope.launch { vm.events.collect { events += it } }
        assertEquals(listOf(ExerciseEditorEvent.StorageError, ExerciseEditorEvent.Close), events)
        assertTrue(vm.state.value.isLoading)
        vm.save() // ignored while not loaded
        assertEquals(28, store.exercise(2)!!.weightHalfKg)
    }

    @Test
    fun writeErrorIsReported() = runTest(dispatcher) {
        val repo = FakeGymRepository(store).apply { failWrites = true }
        val vm = ExerciseEditorViewModel(1, 2, repo, FakeWorkoutRepository())
        val events = mutableListOf<ExerciseEditorEvent>()
        backgroundScope.launch { vm.events.collect { events += it } }
        vm.setReps(12)
        vm.save()
        assertEquals(listOf<ExerciseEditorEvent>(ExerciseEditorEvent.StorageError), events)
        assertFalse(vm.state.value.isSaving)
    }

    // region Exercise kinds

    /** Saved workouts "Tabata" (id 1) and "HIIT" (id 2). */
    private fun workouts() = FakeWorkoutRepository(
        WorkoutStore()
            .create("Tabata", "", WorkoutConfig.Default, 0).first
            .create("HIIT", "", WorkoutConfig(sets = 2, plan = CyclePlan.Uniform(40, 20, 6)), 0).first,
    )

    @Test
    fun switchingKindKeepsTheOtherValuesUntilSaved() = runTest(dispatcher) {
        val repo = FakeGymRepository(store)
        val vm = ExerciseEditorViewModel(1, 2, repo, workouts())
        vm.setKind(ExerciseKind.Timed)
        vm.setSets(1)
        vm.setDuration(20 * 60)
        vm.setPrepare(0)
        assertTrue(vm.state.value.hasUnsavedChanges)
        // Back to reps: weight and reps are still there, only the shared sets changed.
        vm.setKind(ExerciseKind.Reps)
        assertEquals(28, vm.state.value.draft.weightHalfKg)
        assertEquals(8, vm.state.value.draft.reps)
        vm.setSets(4)
        assertFalse(vm.state.value.hasUnsavedChanges)
        // And the timed values are still in the draft.
        vm.setKind(ExerciseKind.Timed)
        assertEquals(1200, vm.state.value.draft.durationSeconds)

        vm.setSets(1)
        vm.save()
        // Only the timed fields are saved: no weight, default reps.
        assertEquals(
            Exercise(2, "Panca", kind = ExerciseKind.Timed, sets = 1, durationSeconds = 1200, prepareSeconds = 0),
            repo.state.value.exercise(2),
        )
    }

    @Test
    fun timedValuesAreClampedAndDefaultToThreeSecondsOfPreparation() = runTest(dispatcher) {
        val vm = ExerciseEditorViewModel(1, null, FakeGymRepository(store), workouts())
        assertEquals(ExerciseLimits.DEFAULT_PREPARE_SECONDS, vm.state.value.draft.prepareSeconds)
        assertEquals(3, vm.state.value.draft.prepareSeconds)
        vm.setDuration(0)
        assertEquals(1, vm.state.value.draft.durationSeconds)
        vm.setDuration(99_999)
        assertEquals(3 * 3600, vm.state.value.draft.durationSeconds)
        vm.setRest(9999)
        assertEquals(600, vm.state.value.draft.restSeconds)
        vm.setPrepare(120)
        assertEquals(60, vm.state.value.draft.prepareSeconds)
    }

    @Test
    fun choosingAWorkoutFillsTheNameUntilItIsCustomized() = runTest(dispatcher) {
        val repo = FakeGymRepository(store)
        val vm = ExerciseEditorViewModel(1, null, repo, workouts())
        val events = mutableListOf<ExerciseEditorEvent>()
        backgroundScope.launch { vm.events.collect { events += it } }
        vm.setKind(ExerciseKind.Workout)
        val loaded = assertIs<WorkoutChoices.Loaded>(vm.state.value.workouts)
        assertEquals(listOf("Tabata", "HIIT"), loaded.workouts.map { it.name })

        // Nothing chosen yet: Save asks for a timer.
        vm.save()
        assertEquals(WorkoutLinkError.NotSelected, vm.state.value.workoutError)
        assertTrue(events.isEmpty())

        vm.selectWorkout(1)
        assertEquals("Tabata", vm.state.value.draft.name)
        assertNull(vm.state.value.workoutError)
        // Still the workout's name: it follows the new choice.
        vm.selectWorkout(2)
        assertEquals("HIIT", vm.state.value.draft.name)
        // Customized: kept.
        vm.setName("HIIT gambe")
        vm.selectWorkout(1)
        assertEquals("HIIT gambe", vm.state.value.draft.name)

        vm.save()
        assertEquals(listOf<ExerciseEditorEvent>(ExerciseEditorEvent.Close), events)
        assertEquals(
            Exercise(3, "HIIT gambe", kind = ExerciseKind.Workout, workoutId = 1),
            repo.state.value.routines.single().exercises.last(),
        )
    }

    @Test
    fun aDeletedWorkoutIsReportedAndMustBeReplaced() = runTest(dispatcher) {
        val gym = FakeGymRepository(
            store.addExercise(1, Exercise(0, "Vecchio", kind = ExerciseKind.Workout, workoutId = 42)).first,
        )
        val vm = ExerciseEditorViewModel(1, 3, gym, workouts())
        val events = mutableListOf<ExerciseEditorEvent>()
        backgroundScope.launch { vm.events.collect { events += it } }
        assertEquals(ExerciseKind.Workout, vm.state.value.draft.kind)
        assertTrue(vm.state.value.isLinkedWorkoutDeleted)
        assertNull(vm.state.value.selectedWorkout)

        vm.save()
        assertEquals(WorkoutLinkError.Deleted, vm.state.value.workoutError)
        assertTrue(events.isEmpty())

        // A custom name is kept when a replacement is chosen.
        vm.selectWorkout(2)
        assertFalse(vm.state.value.isLinkedWorkoutDeleted)
        assertEquals("Vecchio", vm.state.value.draft.name)
        vm.save()
        assertEquals(listOf<ExerciseEditorEvent>(ExerciseEditorEvent.Close), events)
        assertEquals(2L, gym.state.value.exercise(3)!!.workoutId)
    }

    @Test
    fun unreadableWorkoutsDoNotBlockAnExistingLink() = runTest(dispatcher) {
        val gym = FakeGymRepository(
            store.addExercise(1, Exercise(0, "Tabata", kind = ExerciseKind.Workout, workoutId = 1)).first,
        )
        val vm = ExerciseEditorViewModel(1, 3, gym, workouts().apply { failReads = true })
        assertEquals(WorkoutChoices.Error, vm.state.value.workouts)
        assertFalse(vm.state.value.isLinkedWorkoutDeleted)
        vm.setName("Tabata 2")
        vm.save()
        assertEquals("Tabata 2", gym.state.value.exercise(3)!!.name)
    }

    // endregion

    @Test
    fun unreadableWorkoutsCanBeReadAgain() = runTest(dispatcher) {
        val workouts = workouts().apply { failReads = true }
        val vm = ExerciseEditorViewModel(1, null, FakeGymRepository(store), workouts)
        assertEquals(WorkoutChoices.Error, vm.state.value.workouts)
        vm.retryWorkouts()
        assertEquals(WorkoutChoices.Error, vm.state.value.workouts)

        workouts.failReads = false
        vm.retryWorkouts()
        assertEquals(2, assertIs<WorkoutChoices.Loaded>(vm.state.value.workouts).workouts.size)

        // Choosing the Timer kind also retries.
        val failing = workouts().apply { failReads = true }
        val other = ExerciseEditorViewModel(1, null, FakeGymRepository(store), failing)
        assertEquals(WorkoutChoices.Error, other.state.value.workouts)
        failing.failReads = false
        other.setKind(ExerciseKind.Workout)
        assertIs<WorkoutChoices.Loaded>(other.state.value.workouts)
    }
}
