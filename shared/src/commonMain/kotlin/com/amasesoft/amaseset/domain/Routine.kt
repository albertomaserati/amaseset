package com.amasesoft.amaseset.domain

import kotlinx.serialization.Serializable

/** Maximum number of gym routines ("schede"). */
const val MAX_ROUTINES = 20

/** Maximum number of exercises in a single routine. */
const val MAX_EXERCISES_PER_ROUTINE = 50

/**
 * A gym routine ("scheda"): a named, ordered list of exercises. Independent from the timer.
 *
 * Weights are stored as integers in **half kilograms** (`weightHalfKg = 25` is 12.5 kg): only
 * half-kilo steps are allowed, and integers avoid any floating point rounding.
 */
@Serializable
data class Routine(
    val id: Long,
    val name: String,
    val exercises: List<Exercise> = emptyList(),
)

/** What to do with the weight next time: [Increase] ("A", aumenta) or [Repeat] ("R", ripeti). */
@Serializable
enum class Progression { Repeat, Increase }

/**
 * What an exercise is.
 *
 * - [Reps]: sets × reps with an optional weight (the original kind, default for old files).
 * - [Timed]: sets of a fixed duration (e.g. bike 20:00, plank 3 × 0:45), run with the timer.
 * - [Workout]: a link to one of the saved timer workouts ([Exercise.workoutId]).
 */
@Serializable
enum class ExerciseKind { Reps, Timed, Workout }

/**
 * One exercise of a routine. A flat class (not a sealed hierarchy) so that files written before
 * [kind] existed decode as [ExerciseKind.Reps] without a migration: every field added later has
 * a default. Fields that do not apply to [kind] are reset to their defaults by [sanitized].
 */
@Serializable
data class Exercise(
    val id: Long,
    val name: String,
    val description: String = "",
    /** Sets of a [ExerciseKind.Reps] or [ExerciseKind.Timed] exercise. */
    val sets: Int = ExerciseLimits.DEFAULT_SETS,
    val reps: Int = ExerciseLimits.DEFAULT_REPS,
    /** Same weight for every set, in half kilograms; `null` = no weight (bodyweight exercise). */
    val weightHalfKg: Int? = null,
    /** Reps and Timed. For Timed, Increase is only a reminder (no increment, no "Apply"). */
    val progression: Progression = Progression.Repeat,
    /** Weight added by "Apply" when [progression] is [Progression.Increase], in half kilograms. */
    val incrementHalfKg: Int = ExerciseLimits.DEFAULT_INCREMENT_HALF_KG,
    val kind: ExerciseKind = ExerciseKind.Reps,
    /** Timed: duration of every set. */
    val durationSeconds: Int = ExerciseLimits.DEFAULT_DURATION_SECONDS,
    /** Timed: rest between two sets (none after the last one). */
    val restSeconds: Int = ExerciseLimits.DEFAULT_REST_SECONDS,
    /** Timed: countdown before the first set. */
    val prepareSeconds: Int = ExerciseLimits.DEFAULT_PREPARE_SECONDS,
    /**
     * Workout: id of the linked saved workout (a link, not a copy: edits to the workout show up
     * here). The workout may have been deleted meanwhile; the exercise stays and says so.
     */
    val workoutId: Long? = null,
) {
    /** Weight to use next time, shown only when there is something to apply (Reps with a weight). */
    val nextWeightHalfKg: Int?
        get() = if (kind == ExerciseKind.Reps && progression == Progression.Increase && weightHalfKg != null) {
            (weightHalfKg + incrementHalfKg).coerceAtMost(ExerciseLimits.weightHalfKg.last)
        } else {
            null
        }

    /** Whether the A/R toggle applies ([ExerciseKind.Workout] has none). */
    val hasProgression: Boolean get() = kind != ExerciseKind.Workout

    /**
     * Values clamped to the allowed ranges (input from the UI or from an edited file), and the
     * fields that do not apply to [kind] back to their defaults, so that two exercises that look
     * the same are equal.
     */
    fun sanitized(): Exercise {
        val base = Exercise(
            id = id,
            name = name.trim().take(ExerciseLimits.NAME_MAX_LENGTH),
            description = description.trim().take(ExerciseLimits.DESCRIPTION_MAX_LENGTH),
            kind = kind,
        )
        return when (kind) {
            ExerciseKind.Reps -> base.copy(
                sets = sets.coerceIn(ExerciseLimits.sets),
                reps = reps.coerceIn(ExerciseLimits.reps),
                weightHalfKg = weightHalfKg?.coerceIn(ExerciseLimits.weightHalfKg),
                progression = progression,
                incrementHalfKg = incrementHalfKg.coerceIn(ExerciseLimits.incrementHalfKg),
            )

            ExerciseKind.Timed -> base.copy(
                sets = sets.coerceIn(ExerciseLimits.sets),
                progression = progression,
                durationSeconds = durationSeconds.coerceIn(ExerciseLimits.durationSeconds),
                restSeconds = restSeconds.coerceIn(ExerciseLimits.restSeconds),
                prepareSeconds = prepareSeconds.coerceIn(ExerciseLimits.prepareSeconds),
            )

            ExerciseKind.Workout -> base.copy(workoutId = workoutId)
        }
    }
}

object ExerciseLimits {
    const val NAME_MAX_LENGTH = 40
    const val DESCRIPTION_MAX_LENGTH = 200
    const val DEFAULT_SETS = 3
    const val DEFAULT_REPS = 10
    const val DEFAULT_INCREMENT_HALF_KG = 4 // 2 kg
    const val DEFAULT_WEIGHT_HALF_KG = 20 // 10 kg
    const val DEFAULT_DURATION_SECONDS = 60
    const val DEFAULT_REST_SECONDS = 30
    const val DEFAULT_PREPARE_SECONDS = 3

    val sets = 1..20
    val reps = 1..100

    /** 0.5..500 kg. */
    val weightHalfKg = 1..1000

    /** 0.5..50 kg. */
    val incrementHalfKg = 1..100

    /** Timed: 0:01..3:00:00 per set. */
    val durationSeconds = 1..3 * 3600

    /** Timed: 0..10:00 between sets. */
    val restSeconds = 0..600

    /** Timed: 0..1:00 before the first set. */
    val prepareSeconds = 0..60
}

/** Routine names: same rules as workout names (required, max length, unique). */
object RoutineLimits {
    const val NAME_MAX_LENGTH = 40
}

/** Why a name (routine or exercise) cannot be saved; shown inline under the field. */
enum class GymNameError { Empty, TooLong, Duplicate }

/** Local checks only; uniqueness is checked by the store, atomically with the write. */
fun validateGymName(name: String, maxLength: Int): GymNameError? {
    val trimmed = name.trim()
    return when {
        trimmed.isEmpty() -> GymNameError.Empty
        trimmed.length > maxLength -> GymNameError.TooLong
        else -> null
    }
}

/**
 * Formats a weight in half kilograms without unit: whole kilos without decimals ("14"),
 * otherwise with a single ".5" decimal using [decimalSeparator] ("12,5" in Italian).
 */
fun formatWeight(halfKg: Int, decimalSeparator: Char): String {
    val kilos = halfKg / 2
    return if (halfKg % 2 == 0) "$kilos" else "$kilos${decimalSeparator}5"
}
