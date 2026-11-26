package com.amasesoft.amaseset.domain

/**
 * The timer configuration that runs a [ExerciseKind.Timed] exercise: [Exercise.prepareSeconds]
 * of preparation, then a single set of [Exercise.sets] cycles of [Exercise.durationSeconds] work
 * and [Exercise.restSeconds] rest. As for every workout, the last cycle is work only.
 *
 * `null` for the other kinds.
 */
fun Exercise.timedWorkoutConfig(): WorkoutConfig? {
    if (kind != ExerciseKind.Timed) return null
    val clean = sanitized()
    return WorkoutConfig(
        prepareSeconds = clean.prepareSeconds,
        sets = 1,
        restBetweenSetsSeconds = 0,
        plan = CyclePlan.Uniform(workSeconds = clean.durationSeconds, restSeconds = clean.restSeconds, count = clean.sets),
    )
}

/** Sets column of a timed exercise: `"20:00"` for a single set, `"3 × 0:45"` otherwise. */
fun timedSummary(sets: Int, durationSeconds: Int): String =
    if (sets <= 1) formatSeconds(durationSeconds) else "$sets × ${formatSeconds(durationSeconds)}"
