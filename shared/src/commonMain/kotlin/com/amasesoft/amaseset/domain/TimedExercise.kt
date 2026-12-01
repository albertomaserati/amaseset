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

/** Row value of a timed exercise: `"20:00"` for a single set, `"3 × 0:45"` otherwise (shown after a stopwatch icon). */
fun timedSummary(sets: Int, durationSeconds: Int): String =
    if (sets <= 1) formatSeconds(durationSeconds) else "$sets × ${formatSeconds(durationSeconds)}"

/** Row value of a repetition exercise: `"4 × 8"` (sets × reps). */
fun repsSummary(sets: Int, reps: Int): String = "$sets × $reps"

/** A duration split for screen readers ("1 hour 30 minutes"); zero parts are left out by the caller. */
data class DurationParts(val hours: Int, val minutes: Int, val seconds: Int)

fun durationParts(totalSeconds: Int): DurationParts {
    val safe = totalSeconds.coerceAtLeast(0)
    return DurationParts(hours = safe / 3600, minutes = safe % 3600 / 60, seconds = safe % 60)
}
