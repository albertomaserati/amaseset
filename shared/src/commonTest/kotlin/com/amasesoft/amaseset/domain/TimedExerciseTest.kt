package com.amasesoft.amaseset.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TimedExerciseTest {

    private val plank = Exercise(
        id = 1,
        name = "Plank",
        kind = ExerciseKind.Timed,
        sets = 3,
        durationSeconds = 45,
        restSeconds = 15,
    )

    @Test
    fun timedExerciseRunsAsOneSetOfCycles() {
        val config = plank.timedWorkoutConfig()!!
        assertEquals(
            WorkoutConfig(
                prepareSeconds = 3,
                sets = 1,
                restBetweenSetsSeconds = 0,
                plan = CyclePlan.Uniform(workSeconds = 45, restSeconds = 15, count = 3),
            ),
            config,
        )
        // 3 s prepare, work 45, rest 15, work 45, rest 15, work 45 (the last cycle is work only).
        val steps = WorkoutPlanner.steps(config)
        assertEquals(
            listOf(PhaseType.Prepare, PhaseType.Work, PhaseType.Rest, PhaseType.Work, PhaseType.Rest, PhaseType.Work),
            steps.map { it.type },
        )
        assertEquals(3 + 45 * 3 + 15 * 2, WorkoutPlanner.totalSeconds(config))
    }

    @Test
    fun singleSetAndNoPreparation() {
        val bike = Exercise(2, "Cyclette", kind = ExerciseKind.Timed, sets = 1, durationSeconds = 20 * 60, restSeconds = 30, prepareSeconds = 0)
        val steps = WorkoutPlanner.steps(bike.timedWorkoutConfig()!!)
        // No prepare step, no rest: a single block of work.
        assertEquals(listOf(Step(PhaseType.Work, 1200, setNumber = 1, cycleNumber = 1)), steps)
    }

    @Test
    fun valuesAreClampedAndLongDurationsStayRunnable() {
        val wild = plank.copy(sets = 99, durationSeconds = 99_999, restSeconds = -5, prepareSeconds = 500)
        val config = wild.timedWorkoutConfig()!!
        val plan = config.plan as CyclePlan.Uniform
        assertEquals(ExerciseLimits.sets.last, plan.count)
        assertEquals(ExerciseLimits.durationSeconds.last, plan.workSeconds)
        assertEquals(0, plan.restSeconds)
        assertEquals(ExerciseLimits.prepareSeconds.last, config.prepareSeconds)
        // The run screen must not cut a 3-hour set down to the timer editor limit.
        assertTrue(ExerciseLimits.durationSeconds.last <= WorkoutConfig.Limits.runnableWorkSeconds.last)
        assertEquals(config, config.sanitized(WorkoutConfig.Limits.runnableWorkSeconds))
    }

    @Test
    fun onlyTimedExercisesHaveAConfig() {
        assertNull(plank.copy(kind = ExerciseKind.Reps).timedWorkoutConfig())
        assertNull(plank.copy(kind = ExerciseKind.Workout).timedWorkoutConfig())
    }

    @Test
    fun rowSummary() {
        assertEquals("20:00", timedSummary(sets = 1, durationSeconds = 1200))
        assertEquals("3 × 0:45", timedSummary(sets = 3, durationSeconds = 45))
        assertEquals("2 × 1:00:00", timedSummary(sets = 2, durationSeconds = 3600))
    }

    @Test
    fun repetitionSummaryAndSpokenDurationParts() {
        assertEquals("4 × 8", repsSummary(4, 8))
        assertEquals("20 × 100", repsSummary(20, 100))
        assertEquals(DurationParts(0, 0, 45), durationParts(45))
        assertEquals(DurationParts(0, 20, 0), durationParts(1200))
        assertEquals(DurationParts(1, 30, 5), durationParts(5405))
        assertEquals(DurationParts(0, 0, 0), durationParts(-3))
    }
}
