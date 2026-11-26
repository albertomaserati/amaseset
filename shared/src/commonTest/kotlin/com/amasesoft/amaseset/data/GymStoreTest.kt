package com.amasesoft.amaseset.data

import com.amasesoft.amaseset.domain.Exercise
import com.amasesoft.amaseset.domain.ExerciseKind
import com.amasesoft.amaseset.domain.ExerciseLimits
import com.amasesoft.amaseset.domain.MAX_EXERCISES_PER_ROUTINE
import com.amasesoft.amaseset.domain.MAX_ROUTINES
import com.amasesoft.amaseset.domain.Progression
import com.amasesoft.amaseset.domain.RoutineLimits
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class GymStoreTest {

    private fun GymStore.withRoutine(name: String): GymStore = createRoutine(name).first

    private fun GymStore.withExercise(routineId: Long, exercise: Exercise): GymStore = addExercise(routineId, exercise).first

    private fun exercise(name: String = "Panca", weight: Int? = 28, progression: Progression = Progression.Repeat, inc: Int = 4) =
        Exercise(id = 0, name = name, sets = 4, reps = 8, weightHalfKg = weight, progression = progression, incrementHalfKg = inc)

    // region Routines

    @Test
    fun createAssignsIdsTrimsAndSelects() {
        val (store, result) = GymStore().createRoutine("  Giorno A ")
        assertEquals(GymResult.Saved(1), result)
        assertEquals("Giorno A", store.routines.single().name)
        assertEquals(1L, store.selectedRoutineId)
        assertEquals(2L, store.nextId)
    }

    @Test
    fun namesAreUniqueIgnoringCaseAndSpaces() {
        val store = GymStore().withRoutine("Giorno A")
        assertEquals(GymResult.NameTaken, store.createRoutine(" giorno a  ").second)
        val withB = store.withRoutine("Giorno B")
        assertEquals(GymResult.NameTaken, withB.renameRoutine(2, "GIORNO A").second)
        // Renaming to itself (another case) is allowed.
        val (renamed, result) = withB.renameRoutine(1, "giorno A")
        assertEquals(GymResult.Saved(1), result)
        assertEquals("giorno A", renamed.routines.first().name)
    }

    @Test
    fun routineLimit() {
        val full = (1..MAX_ROUTINES).fold(GymStore()) { s, i -> s.withRoutine("R$i") }
        assertEquals(MAX_ROUTINES, full.routines.size)
        val (same, result) = full.createRoutine("Extra")
        assertEquals(GymResult.LimitReached, result)
        assertSame(full, same)
        assertEquals(GymResult.LimitReached, full.duplicateRoutine(1, "copia").second)
    }

    @Test
    fun duplicateCopiesExercisesWithNewIdsAndUniqueName() {
        val base = GymStore().withRoutine("Giorno A").withRoutine("Giorno B").let { s ->
            s.withExercise(1, exercise("Panca")).withExercise(1, exercise("Squat"))
        }
        val (copy1, r1) = base.duplicateRoutine(1, "copia")
        val newId = (r1 as GymResult.Saved).id
        // Inserted right after the original, and selected.
        assertEquals(listOf("Giorno A", "Giorno A (copia)", "Giorno B"), copy1.routines.map { it.name })
        assertEquals(newId, copy1.selectedRoutineId)
        val original = copy1.routines[0].exercises
        val copied = copy1.routines[1].exercises
        assertEquals(original.map { it.name }, copied.map { it.name })
        assertTrue(copied.map { it.id }.none { it in original.map(Exercise::id) })
        assertEquals((copy1.routines.flatMap { r -> r.exercises.map { it.id } + r.id }).toSet().size,
            copy1.routines.sumOf { it.exercises.size + 1 })

        val (copy2, _) = copy1.duplicateRoutine(1, "copia")
        assertTrue(copy2.routines.any { it.name == "Giorno A (copia 2)" })
    }

    @Test
    fun duplicateNameStaysWithinTheLimit() {
        val long = "x".repeat(RoutineLimits.NAME_MAX_LENGTH)
        val store = GymStore().withRoutine(long)
        val (copy, _) = store.duplicateRoutine(1, "copy")
        val name = copy.routines[1].name
        assertTrue(name.length <= RoutineLimits.NAME_MAX_LENGTH, name)
        assertTrue(name.endsWith(" (copy)"))
    }

    @Test
    fun deleteFixesTheSelection() {
        val store = GymStore().withRoutine("A").withRoutine("B").withRoutine("C").selectRoutine(2)
        // Deleting the selected one selects its neighbour (same position).
        assertEquals(3L, store.deleteRoutine(2).selectedRoutine?.id)
        // Deleting another one keeps the selection.
        assertEquals(2L, store.deleteRoutine(1).selectedRoutineId)
        // Deleting the last selected one selects the previous.
        assertEquals(2L, store.selectRoutine(3).deleteRoutine(3).selectedRoutine?.id)
        assertNull(GymStore().withRoutine("A").deleteRoutine(1).selectedRoutine)
    }

    @Test
    fun moveRoutineClamps() {
        val store = GymStore().withRoutine("A").withRoutine("B").withRoutine("C")
        assertEquals(listOf("B", "A", "C"), store.moveRoutine(2, -1).routines.map { it.name })
        assertEquals(listOf("B", "C", "A"), store.moveRoutine(1, 10).routines.map { it.name })
        assertSame(store, store.moveRoutine(1, -1))
    }

    @Test
    fun staleSelectionFallsBackToFirst() {
        val store = GymStore().withRoutine("A").withRoutine("B").copy(selectedRoutineId = 99)
        assertEquals(1L, store.selectedRoutine?.id)
        assertSame(store, store.selectRoutine(42))
    }

    // endregion

    // region Exercises

    @Test
    fun addExerciseSanitizesAndRespectsTheLimit() {
        val store = GymStore().withRoutine("A")
        val (added, result) = store.addExercise(1, exercise().copy(sets = 99, reps = 0, weightHalfKg = 5000, name = " Panca "))
        assertEquals(GymResult.Saved(2), result)
        val ex = added.routines.single().exercises.single()
        assertEquals("Panca", ex.name)
        assertEquals(ExerciseLimits.sets.last, ex.sets)
        assertEquals(ExerciseLimits.reps.first, ex.reps)
        assertEquals(ExerciseLimits.weightHalfKg.last, ex.weightHalfKg)

        assertEquals(GymResult.NotFound, store.addExercise(42, exercise()).second)

        val full = (1..MAX_EXERCISES_PER_ROUTINE).fold(store) { s, i -> s.withExercise(1, exercise("E$i")) }
        assertEquals(GymResult.LimitReached, full.addExercise(1, exercise()).second)
    }

    @Test
    fun updateMoveDeleteExercise() {
        val store = GymStore().withRoutine("A").withExercise(1, exercise("Panca")).withExercise(1, exercise("Squat"))
        val (updated, result) = store.updateExercise(store.exercise(2)!!.copy(name = "Panca piana", weightHalfKg = null))
        assertEquals(GymResult.Saved(2), result)
        assertNull(updated.exercise(2)!!.weightHalfKg)
        assertEquals(GymResult.NotFound, store.updateExercise(exercise().copy(id = 99)).second)

        assertEquals(listOf("Squat", "Panca"), store.moveExercise(3, -1).routines[0].exercises.map { it.name })
        assertEquals(listOf("Squat"), store.deleteExercise(2).routines[0].exercises.map { it.name })
    }

    @Test
    fun toggleProgression() {
        val store = GymStore().withRoutine("A").withExercise(1, exercise())
        val toggled = store.toggleProgression(2)
        assertEquals(Progression.Increase, toggled.exercise(2)!!.progression)
        assertEquals(Progression.Repeat, toggled.toggleProgression(2).exercise(2)!!.progression)
    }

    @Test
    fun applyIncreaseAddsTheIncrementAndGoesBackToRepeat() {
        val store = GymStore().withRoutine("A").withExercise(1, exercise(weight = 28, progression = Progression.Increase, inc = 4))
        val (applied, result) = store.applyIncrease(2)
        val ex = applied.exercise(2)!!
        assertEquals(32, ex.weightHalfKg) // 14 kg + 2 kg
        assertEquals(Progression.Repeat, ex.progression)
        assertEquals(AppliedIncrease(ProgressSnapshot(2, 28, Progression.Increase), 32), result)

        // A second tap has nothing to apply.
        val (again, none) = applied.applyIncrease(2)
        assertNull(none)
        assertSame(applied, again)

        // Undo restores weight and progression.
        val undone = applied.undoIncrease(result!!)
        assertEquals(store.exercise(2), undone.exercise(2))
    }

    @Test
    fun undoKeepsOtherEdits() {
        val store = GymStore().withRoutine("A").withExercise(1, exercise(weight = 28, progression = Progression.Increase))
        val (applied, result) = store.applyIncrease(2)
        val edited = applied.updateExercise(applied.exercise(2)!!.copy(reps = 12)).first
        val undone = edited.undoIncrease(result!!).exercise(2)!!
        assertEquals(12, undone.reps)
        assertEquals(28, undone.weightHalfKg)
        assertEquals(Progression.Increase, undone.progression)
    }

    @Test
    fun staleUndoChangesNothing() {
        val store = GymStore().withRoutine("A").withExercise(1, exercise(weight = 28, progression = Progression.Increase))
        val (applied, result) = store.applyIncrease(2)
        // Weight edited after Apply.
        val reweighed = applied.updateExercise(applied.exercise(2)!!.copy(weightHalfKg = 40)).first
        assertSame(reweighed, reweighed.undoIncrease(result!!))
        // Progression toggled back to Increase after Apply.
        val toggled = applied.toggleProgression(2)
        assertSame(toggled, toggled.undoIncrease(result))
        // Exercise deleted.
        val deleted = applied.deleteExercise(2)
        assertSame(deleted, deleted.undoIncrease(result))
    }

    @Test
    fun renameToSameNameWithDifferentCase() {
        val store = GymStore().withRoutine("panca").withRoutine("Squat")
        val (renamed, result) = store.renameRoutine(1, "Panca")
        assertEquals(GymResult.Saved(1), result)
        assertEquals(listOf("Panca", "Squat"), renamed.routines.map { it.name })
    }

    @Test
    fun duplicateAtTheLimit() {
        val full = (1..MAX_ROUTINES).fold(GymStore()) { s, i -> s.withRoutine("R$i") }
        val (same, result) = full.duplicateRoutine(1, "copia")
        assertEquals(GymResult.LimitReached, result)
        assertSame(full, same)
    }

    @Test
    fun applyIncreaseNeedsIncreaseAndAWeight() {
        val repeat = GymStore().withRoutine("A").withExercise(1, exercise(progression = Progression.Repeat))
        assertNull(repeat.applyIncrease(2).second)
        val bodyweight = GymStore().withRoutine("A").withExercise(1, exercise(weight = null, progression = Progression.Increase))
        assertNull(bodyweight.applyIncrease(2).second)
        assertNull(GymStore().applyIncrease(1).second)
    }

    @Test
    fun applyIncreaseIsCappedAtTheMaximum() {
        val max = ExerciseLimits.weightHalfKg.last
        val store = GymStore().withRoutine("A").withExercise(1, exercise(weight = max - 1, progression = Progression.Increase, inc = 20))
        assertEquals(max, store.applyIncrease(2).first.exercise(2)!!.weightHalfKg)
    }

    // endregion

    @Test
    fun decodesOlderOrPartialFiles() {
        val json = """{"routines":[{"id":3,"name":"A","exercises":[{"id":4,"name":"Panca"}]}],"unknown":1}"""
        val store = StorageJson.decodeFromString(GymStore.serializer(), json)
        val ex = store.routines.single().exercises.single()
        assertNull(ex.weightHalfKg)
        assertEquals(Progression.Repeat, ex.progression)
        assertEquals(ExerciseLimits.DEFAULT_INCREMENT_HALF_KG, ex.incrementHalfKg)
        assertEquals(3L, store.selectedRoutine?.id)
    }

    // region Exercise kinds

    @Test
    fun decodesTheCurrentFileFormatAsRepetitionExercises() {
        // A gym.json as written before the exercise kinds existed (every field of that version).
        val json = """
            {"schemaVersion":1,"nextId":6,"routines":[{"id":1,"name":"Giorno A","exercises":[
              {"id":2,"name":"Panca","description":"Manubri","sets":4,"reps":8,"weightHalfKg":29,
               "progression":"Increase","incrementHalfKg":4},
              {"id":3,"name":"Trazioni","description":"","sets":3,"reps":10,"weightHalfKg":null,
               "progression":"Repeat","incrementHalfKg":4}
            ]}],"selectedRoutineId":1}
        """.trimIndent()
        val store = StorageJson.decodeFromString(GymStore.serializer(), json)
        val (panca, trazioni) = store.routines.single().exercises
        assertEquals(
            Exercise(2, "Panca", "Manubri", 4, 8, 29, Progression.Increase, 4, kind = ExerciseKind.Reps),
            panca,
        )
        assertEquals(ExerciseKind.Reps, trazioni.kind)
        assertNull(trazioni.workoutId)
        assertEquals(ExerciseLimits.DEFAULT_PREPARE_SECONDS, trazioni.prepareSeconds)
        assertEquals(33, panca.nextWeightHalfKg)
        // Round trip with the new fields.
        val timed = Exercise(7, "Plank", kind = ExerciseKind.Timed, sets = 3, durationSeconds = 45, restSeconds = 15)
        val linked = Exercise(8, "Tabata", kind = ExerciseKind.Workout, workoutId = 12)
        val withKinds = store.copy(routines = store.routines.map { it.copy(exercises = it.exercises + timed + linked) })
        val encoded = StorageJson.encodeToString(GymStore.serializer(), withKinds)
        assertEquals(withKinds, StorageJson.decodeFromString(GymStore.serializer(), encoded))
    }

    @Test
    fun duplicateKeepsTimedExercisesAndWorkoutLinks() {
        val timed = Exercise(0, "Plank", kind = ExerciseKind.Timed, sets = 3, durationSeconds = 45, restSeconds = 15, prepareSeconds = 5)
        val linked = Exercise(0, "Tabata", kind = ExerciseKind.Workout, workoutId = 12)
        val store = GymStore().withRoutine("A").withExercise(1, timed).withExercise(1, linked)
        val (copy, result) = store.duplicateRoutine(1, "copia")
        val copied = copy.routines.first { it.id == (result as GymResult.Saved).id }.exercises
        assertEquals(listOf(ExerciseKind.Timed, ExerciseKind.Workout), copied.map { it.kind })
        assertEquals(timed.copy(id = copied[0].id), copied[0])
        // Still a link to the same workout, not a copy of it.
        assertEquals(12L, copied[1].workoutId)
        assertTrue(copied.none { c -> store.routines[0].exercises.any { it.id == c.id } })
        assertEquals(2, copy.routinesUsingWorkout(12))
    }

    @Test
    fun countsTheRoutinesUsingAWorkout() {
        val link = { id: Long -> Exercise(0, "T", kind = ExerciseKind.Workout, workoutId = id) }
        val store = GymStore().withRoutine("A").withRoutine("B").withRoutine("C")
            .withExercise(1, link(5)).withExercise(1, link(5)) // twice in the same routine: one routine
            .withExercise(2, link(5))
            .withExercise(3, link(6))
            // A repetition exercise never counts, whatever its (unused) workoutId.
            .withExercise(3, Exercise(0, "Panca", workoutId = 5))
        assertEquals(2, store.routinesUsingWorkout(5))
        assertEquals(1, store.routinesUsingWorkout(6))
        assertEquals(0, store.routinesUsingWorkout(7))
        assertEquals(0, GymStore().routinesUsingWorkout(5))
    }

    @Test
    fun progressionOfTimedAndLinkedExercises() {
        val store = GymStore().withRoutine("A")
            .withExercise(1, Exercise(0, "Plank", kind = ExerciseKind.Timed))
            .withExercise(1, Exercise(0, "Tabata", kind = ExerciseKind.Workout, workoutId = 1))
        val toggled = store.toggleProgression(2).toggleProgression(3)
        // Timed: A/R works (a reminder) but there is nothing to apply.
        assertEquals(Progression.Increase, toggled.exercise(2)!!.progression)
        assertNull(toggled.exercise(2)!!.nextWeightHalfKg)
        assertNull(toggled.applyIncrease(2).second)
        // Workout: no A/R at all.
        assertEquals(Progression.Repeat, toggled.exercise(3)!!.progression)
    }

    // endregion

    @Test
    fun applyAndUndoDoNothingOnATimedExercise() {
        val store = GymStore().withRoutine("A")
            .withExercise(1, Exercise(0, "Plank", kind = ExerciseKind.Timed, progression = Progression.Increase))
        val (applied, result) = store.applyIncrease(2)
        assertNull(result)
        assertSame(store, applied)
        val fake = AppliedIncrease(ProgressSnapshot(2, weightHalfKg = 20, progression = Progression.Increase), newWeightHalfKg = 24)
        assertEquals(store, store.undoIncrease(fake))
    }
}
