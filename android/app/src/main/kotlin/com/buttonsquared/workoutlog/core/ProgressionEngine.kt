package com.buttonsquared.workoutlog.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class ExerciseProgressionState(
    val startingWeight: Double,
    val lastPerformedWeight: Double? = null,
    val lastOutcome: ExerciseOutcome? = null,
    val lastSessionDate: Instant? = null,
    val lastProgressionAnchorDate: Instant? = null,
    val progressionMode: ProgressionMode = ProgressionMode.EVERY_WORKOUT,
    val incrementAmount: Double = 5.0,
    val intervalWeeks: Int = 1,
    val roundingIncrement: Double = 5.0,
    val deloadPercentage: Double = 0.10,
)

sealed interface PrescriptionReason {
    data object StartingWeight : PrescriptionReason
    data class ProgressedEveryWorkout(val increment: Double) : PrescriptionReason
    data class ProgressedAfterInterval(val weeks: Int, val increment: Double) : PrescriptionReason
    data class WaitingForInterval(val daysRemaining: Int, val nextIncreaseDate: LocalDate) : PrescriptionReason
    data object HeldFromLastSession : PrescriptionReason
    data class ReducedByPercentage(val from: Double, val percentage: Double) : PrescriptionReason
    data object ManualCarryOver : PrescriptionReason

    fun description(unit: WeightUnit): String = when (this) {
        StartingWeight -> "Starting weight"
        is ProgressedEveryWorkout ->
            "+${WeightFormatter.format(increment, unit)} from last workout"
        is ProgressedAfterInterval -> {
            val period = if (weeks == 1) "1-week" else "$weeks-week"
            "+${WeightFormatter.format(increment, unit)} ($period progression)"
        }
        is WaitingForInterval -> {
            val unitLabel = if (daysRemaining == 1) "day" else "days"
            "Holding — next increase in $daysRemaining $unitLabel"
        }
        HeldFromLastSession -> "Held from last session"
        is ReducedByPercentage -> {
            val pct = WeightFormatter.roundHalfAwayFromZero(percentage * 100.0).toInt()
            "Reduced $pct% from ${WeightFormatter.format(from, unit)}"
        }
        ManualCarryOver -> "Carried over from last session"
    }
}

data class WeightPrescription(
    val weight: Double,
    val reason: PrescriptionReason,
)

object ProgressionEngine {
    fun roundWeight(value: Double, toNearest: Double): Double {
        val clamped = max(0.0, value)
        if (toNearest <= 0.0) return clamped
        return WeightFormatter.roundHalfAwayFromZero(clamped / toNearest) * toNearest
    }

    fun reducedWeight(
        from: Double,
        deloadPercentage: Double = 0.10,
        roundingIncrement: Double = 5.0,
    ): Double {
        if (from <= 0.0) return 0.0
        val clampedPct = min(max(deloadPercentage, 0.0), 0.9)
        val raw = from * (1.0 - clampedPct)
        var rounded = roundWeight(raw, toNearest = roundingIncrement)

        // Ensure a positive deload percentage actually steps down when rounding would otherwise snap back.
        if (clampedPct > 0.0 && rounded >= from) {
            val step = if (roundingIncrement > 0.0) roundingIncrement else 1.0
            rounded = max(0.0, from - step)
        }
        return max(0.0, rounded)
    }

    fun prescribe(
        state: ExerciseProgressionState,
        on: Instant,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): WeightPrescription {
        val lastWeight = state.lastPerformedWeight
            ?: return WeightPrescription(
                weight = max(0.0, state.startingWeight),
                reason = PrescriptionReason.StartingWeight,
            )

        return when (state.lastOutcome) {
            ExerciseOutcome.REDUCE -> {
                val nextWeight = reducedWeight(
                    from = lastWeight,
                    deloadPercentage = state.deloadPercentage,
                    roundingIncrement = state.roundingIncrement,
                )
                WeightPrescription(
                    weight = nextWeight,
                    reason = PrescriptionReason.ReducedByPercentage(
                        from = lastWeight,
                        percentage = state.deloadPercentage,
                    ),
                )
            }

            ExerciseOutcome.HOLD -> WeightPrescription(
                weight = max(0.0, lastWeight),
                reason = PrescriptionReason.HeldFromLastSession,
            )

            ExerciseOutcome.WENT_WELL, null -> when (state.progressionMode) {
                ProgressionMode.MANUAL -> WeightPrescription(
                    weight = max(0.0, lastWeight),
                    reason = PrescriptionReason.ManualCarryOver,
                )

                ProgressionMode.EVERY_WORKOUT -> {
                    val increment = max(0.0, state.incrementAmount)
                    WeightPrescription(
                        weight = max(0.0, lastWeight + increment),
                        reason = PrescriptionReason.ProgressedEveryWorkout(increment = increment),
                    )
                }

                ProgressionMode.EVERY_N_WEEKS -> {
                    val weeks = max(1, state.intervalWeeks)
                    val requiredDays = weeks * 7L
                    val anchor = state.lastProgressionAnchorDate ?: state.lastSessionDate ?: on
                    val anchorDay = anchor.atZone(zoneId).toLocalDate()
                    val currentDay = on.atZone(zoneId).toLocalDate()
                    val elapsedDays = ChronoUnit.DAYS.between(anchorDay, currentDay)

                    if (elapsedDays >= requiredDays) {
                        val increment = max(0.0, state.incrementAmount)
                        WeightPrescription(
                            weight = max(0.0, lastWeight + increment),
                            reason = PrescriptionReason.ProgressedAfterInterval(
                                weeks = weeks,
                                increment = increment,
                            ),
                        )
                    } else {
                        val remaining = max(1L, requiredDays - elapsedDays).toInt()
                        val nextDate = anchorDay.plusDays(requiredDays)
                        WeightPrescription(
                            weight = max(0.0, lastWeight),
                            reason = PrescriptionReason.WaitingForInterval(
                                daysRemaining = remaining,
                                nextIncreaseDate = nextDate,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun applyCompletedLog(
        state: ExerciseProgressionState,
        actualWeight: Double,
        outcome: ExerciseOutcome,
        sessionDate: Instant,
    ): ExerciseProgressionState {
        val previousWeight = state.lastPerformedWeight
        val sanitizedWeight = max(0.0, actualWeight)

        val weightChanged = if (previousWeight != null) {
            abs(sanitizedWeight - previousWeight) > 0.0001
        } else {
            true
        }

        val newAnchor = if (
            state.lastProgressionAnchorDate == null ||
            outcome == ExerciseOutcome.HOLD ||
            outcome == ExerciseOutcome.REDUCE ||
            weightChanged
        ) {
            sessionDate
        } else {
            state.lastProgressionAnchorDate
        }

        return state.copy(
            lastPerformedWeight = sanitizedWeight,
            lastOutcome = outcome,
            lastSessionDate = sessionDate,
            lastProgressionAnchorDate = newAnchor,
        )
    }

    fun previewNextSession(
        state: ExerciseProgressionState,
        actualWeight: Double,
        outcome: ExerciseOutcome,
        sessionDate: Instant,
        nextSessionDate: Instant? = null,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): WeightPrescription {
        val updated = applyCompletedLog(
            state = state,
            actualWeight = actualWeight,
            outcome = outcome,
            sessionDate = sessionDate,
        )
        val targetDate = nextSessionDate ?: sessionDate.plus(2, ChronoUnit.DAYS)
        return prescribe(state = updated, on = targetDate, zoneId = zoneId)
    }
}
