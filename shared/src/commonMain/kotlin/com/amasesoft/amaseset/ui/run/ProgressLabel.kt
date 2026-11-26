package com.amasesoft.amaseset.ui.run

/**
 * What the run screen says about the position, above the ring (pure, unit tested; the screen
 * maps it to a string resource).
 */
sealed interface ProgressLabel {
    /** "CYCLE 1 / 8 · SET 1 / 2". */
    data class CyclesAndSets(val cycle: Int, val totalCycles: Int, val set: Int, val totalSets: Int) : ProgressLabel

    /** "CYCLE 1 / 8": a single set says nothing. */
    data class Cycles(val cycle: Int, val totalCycles: Int) : ProgressLabel

    /** "SET 1 / 3" ("SERIE 1 / 3"): a timed gym exercise, whose sets run as the cycles of one timer set. */
    data class ExerciseSets(val set: Int, val totalSets: Int) : ProgressLabel
}

/**
 * @param cyclesAreSets the run is a timed gym exercise: its cycles are the exercise's sets
 *   (see `timedWorkoutConfig`), so they are called sets and the single timer set is not shown.
 */
fun progressLabel(cycle: Int, totalCycles: Int, set: Int, totalSets: Int, cyclesAreSets: Boolean): ProgressLabel = when {
    cyclesAreSets -> ProgressLabel.ExerciseSets(set = cycle, totalSets = totalCycles)
    totalSets == 1 -> ProgressLabel.Cycles(cycle, totalCycles)
    else -> ProgressLabel.CyclesAndSets(cycle, totalCycles, set, totalSets)
}
