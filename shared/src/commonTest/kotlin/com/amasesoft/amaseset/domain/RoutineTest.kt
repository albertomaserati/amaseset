package com.amasesoft.amaseset.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class RoutineTest {

    @Test
    fun formatsWholeAndHalfKilos() {
        assertEquals("14", formatWeight(28, ','))
        assertEquals("12,5", formatWeight(25, ','))
        assertEquals("12.5", formatWeight(25, '.'))
        assertEquals("0,5", formatWeight(1, ','))
        assertEquals("500", formatWeight(1000, '.'))
    }

    @Test
    fun nextWeightOnlyWhenIncreasingAWeight() {
        val ex = Exercise(id = 1, name = "Panca", weightHalfKg = 28, progression = Progression.Increase, incrementHalfKg = 5)
        assertEquals(33, ex.nextWeightHalfKg) // 14 + 2.5 = 16.5 kg
        assertNull(ex.copy(progression = Progression.Repeat).nextWeightHalfKg)
        assertNull(ex.copy(weightHalfKg = null).nextWeightHalfKg)
    }

    @Test
    fun nameValidation() {
        assertEquals(GymNameError.Empty, validateGymName("   ", 40))
        assertEquals(GymNameError.TooLong, validateGymName("x".repeat(41), 40))
        assertNull(validateGymName("  ${"x".repeat(40)}  ", 40))
    }

    @Test
    fun sanitizedRepetitionExercise() {
        val wild = Exercise(
            id = 1, name = "  Panca  ", sets = 0, reps = 500, weightHalfKg = 0, incrementHalfKg = 0,
            progression = Progression.Increase,
            // Fields of the other kinds are dropped.
            durationSeconds = 99, restSeconds = 99, prepareSeconds = 9, workoutId = 4,
        )
        assertEquals(
            Exercise(1, "Panca", sets = 1, reps = 100, weightHalfKg = 1, progression = Progression.Increase, incrementHalfKg = 1),
            wild.sanitized(),
        )
    }

    @Test
    fun sanitizedTimedExercise() {
        val wild = Exercise(
            id = 1, name = "Plank", kind = ExerciseKind.Timed, sets = 30, reps = 12, weightHalfKg = 20,
            progression = Progression.Increase, incrementHalfKg = 9,
            durationSeconds = 0, restSeconds = 9999, prepareSeconds = -1, workoutId = 4,
        )
        assertEquals(
            Exercise(
                1, "Plank", kind = ExerciseKind.Timed, sets = 20, progression = Progression.Increase,
                durationSeconds = 1, restSeconds = 600, prepareSeconds = 0,
            ),
            wild.sanitized(),
        )
        assertEquals(10_800, wild.copy(durationSeconds = 50_000).sanitized().durationSeconds)
    }

    @Test
    fun sanitizedLinkedWorkout() {
        val wild = Exercise(
            id = 1, name = " Tabata ", description = " x ", kind = ExerciseKind.Workout, sets = 9, reps = 9,
            weightHalfKg = 9, progression = Progression.Increase, durationSeconds = 9, workoutId = 4,
        )
        assertEquals(Exercise(1, "Tabata", "x", kind = ExerciseKind.Workout, workoutId = 4), wild.sanitized())
        assertFalse(wild.hasProgression)
        assertNull(wild.nextWeightHalfKg)
    }
}
