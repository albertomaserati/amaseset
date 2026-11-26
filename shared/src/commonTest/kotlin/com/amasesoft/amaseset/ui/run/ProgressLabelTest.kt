package com.amasesoft.amaseset.ui.run

import kotlin.test.Test
import kotlin.test.assertEquals

class ProgressLabelTest {

    @Test
    fun setsAreShownOnlyWhenThereAreSeveral() {
        assertEquals(ProgressLabel.CyclesAndSets(2, 8, 1, 2), progressLabel(2, 8, 1, 2, cyclesAreSets = false))
        // A single set (most quick workouts, every Home run with sets = 1): no " · SET 1 / 1".
        assertEquals(ProgressLabel.Cycles(2, 8), progressLabel(2, 8, 1, 1, cyclesAreSets = false))
    }

    @Test
    fun aTimedExerciseCountsItsCyclesAsSets() {
        // Plank 3 × 0:45 runs as one timer set of 3 cycles: "SET 2 / 3".
        assertEquals(ProgressLabel.ExerciseSets(2, 3), progressLabel(2, 3, 1, 1, cyclesAreSets = true))
    }
}
