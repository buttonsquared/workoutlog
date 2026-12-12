package com.buttonsquared.workoutlog.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

class ProgressionEngineTests {
    private val utc = ZoneOffset.UTC

    private fun makeDate(year: Int, month: Int, day: Int, hour: Int = 12): Instant =
        LocalDateTime.of(year, month, day, hour, 0).toInstant(utc)

    @Test
    fun startingWeightBeforeFirstSession() {
        val state = ExerciseProgressionState(
            startingWeight = 135.0,
            progressionMode = ProgressionMode.EVERY_WORKOUT,
            incrementAmount = 5.0,
        )
        val prescription = ProgressionEngine.prescribe(state, on = makeDate(2026, 11, 1), zoneId = utc)

        assertEquals(135.0, prescription.weight, 0.0001)
        assertEquals(PrescriptionReason.StartingWeight, prescription.reason)
    }

    @Test
    fun everyWorkoutIncreasesAfterWentWell() {
        var state = ExerciseProgressionState(
            startingWeight = 200.0,
            progressionMode = ProgressionMode.EVERY_WORKOUT,
            incrementAmount = 5.0,
        )
        val day1 = makeDate(2026, 11, 1)
        val day2 = makeDate(2026, 11, 3)

        state = ProgressionEngine.applyCompletedLog(state, 200.0, ExerciseOutcome.WENT_WELL, day1)
        val next = ProgressionEngine.prescribe(state, on = day2, zoneId = utc)

        assertEquals(205.0, next.weight, 0.0001)
        assertEquals(PrescriptionReason.ProgressedEveryWorkout(5.0), next.reason)
    }

    @Test
    fun holdKeepsWeightThenResumesClimbingAfterWentWell() {
        var state = ExerciseProgressionState(
            startingWeight = 200.0,
            progressionMode = ProgressionMode.EVERY_WORKOUT,
            incrementAmount = 5.0,
        )
        val day1 = makeDate(2026, 11, 1)
        val day2 = makeDate(2026, 11, 3)
        val day3 = makeDate(2026, 11, 5)

        state = ProgressionEngine.applyCompletedLog(state, 200.0, ExerciseOutcome.HOLD, day1)
        val afterHold = ProgressionEngine.prescribe(state, on = day2, zoneId = utc)
        assertEquals(200.0, afterHold.weight, 0.0001)
        assertEquals(PrescriptionReason.HeldFromLastSession, afterHold.reason)

        state = ProgressionEngine.applyCompletedLog(state, 200.0, ExerciseOutcome.WENT_WELL, day2)
        val afterRecovery = ProgressionEngine.prescribe(state, on = day3, zoneId = utc)
        assertEquals(205.0, afterRecovery.weight, 0.0001)
        assertEquals(PrescriptionReason.ProgressedEveryWorkout(5.0), afterRecovery.reason)
    }

    @Test
    fun reduceDropsTenPercentRoundedToFiveAndClimbsAgain() {
        var state = ExerciseProgressionState(
            startingWeight = 135.0,
            progressionMode = ProgressionMode.EVERY_WORKOUT,
            incrementAmount = 5.0,
            roundingIncrement = 5.0,
            deloadPercentage = 0.10,
        )
        val day1 = makeDate(2026, 11, 1)
        val day2 = makeDate(2026, 11, 3)
        val day3 = makeDate(2026, 11, 5)

        state = ProgressionEngine.applyCompletedLog(state, 135.0, ExerciseOutcome.REDUCE, day1)
        val afterReduce = ProgressionEngine.prescribe(state, on = day2, zoneId = utc)
        assertEquals(120.0, afterReduce.weight, 0.0001)
        assertEquals(PrescriptionReason.ReducedByPercentage(135.0, 0.10), afterReduce.reason)

        state = ProgressionEngine.applyCompletedLog(state, 120.0, ExerciseOutcome.WENT_WELL, day2)
        val afterClimb = ProgressionEngine.prescribe(state, on = day3, zoneId = utc)
        assertEquals(125.0, afterClimb.weight, 0.0001)
        assertEquals(PrescriptionReason.ProgressedEveryWorkout(5.0), afterClimb.reason)
    }

    @Test
    fun reduceRoundingToTwoPointFive() {
        val reduced = ProgressionEngine.reducedWeight(from = 135.0, deloadPercentage = 0.10, roundingIncrement = 2.5)
        assertEquals(122.5, reduced, 0.0001)
    }

    @Test
    fun reduceSmallWeightStillStepsDown() {
        val reduced = ProgressionEngine.reducedWeight(from = 10.0, deloadPercentage = 0.10, roundingIncrement = 5.0)
        assertEquals(5.0, reduced, 0.0001)
    }

    @Test
    fun everyTwoWeeksProgressionAndEveningToMorningBoundary() {
        var state = ExerciseProgressionState(
            startingWeight = 185.0,
            progressionMode = ProgressionMode.EVERY_N_WEEKS,
            incrementAmount = 5.0,
            intervalWeeks = 2,
            roundingIncrement = 5.0,
        )

        val nov1Evening = makeDate(2026, 11, 1, hour = 18)
        state = ProgressionEngine.applyCompletedLog(state, 185.0, ExerciseOutcome.WENT_WELL, nov1Evening)

        val nov8 = makeDate(2026, 11, 8, hour = 12)
        val presNov8 = ProgressionEngine.prescribe(state, on = nov8, zoneId = utc)
        assertEquals(185.0, presNov8.weight, 0.0001)
        assertTrue(presNov8.reason is PrescriptionReason.WaitingForInterval)
        assertEquals(7, (presNov8.reason as PrescriptionReason.WaitingForInterval).daysRemaining)

        state = ProgressionEngine.applyCompletedLog(state, 185.0, ExerciseOutcome.WENT_WELL, nov8)
        assertEquals(nov1Evening, state.lastProgressionAnchorDate)

        val nov15Morning = makeDate(2026, 11, 15, hour = 7)
        val presNov15 = ProgressionEngine.prescribe(state, on = nov15Morning, zoneId = utc)
        assertEquals(190.0, presNov15.weight, 0.0001)
        assertEquals(PrescriptionReason.ProgressedAfterInterval(2, 5.0), presNov15.reason)

        state = ProgressionEngine.applyCompletedLog(state, 190.0, ExerciseOutcome.WENT_WELL, nov15Morning)
        assertEquals(nov15Morning, state.lastProgressionAnchorDate)

        val nov22 = makeDate(2026, 11, 22, hour = 12)
        val presNov22 = ProgressionEngine.prescribe(state, on = nov22, zoneId = utc)
        assertEquals(190.0, presNov22.weight, 0.0001)
    }

    @Test
    fun holdResetsWeeklyClockAndBlocksIncreaseEvenAfterLongBreak() {
        var state = ExerciseProgressionState(
            startingWeight = 185.0,
            progressionMode = ProgressionMode.EVERY_N_WEEKS,
            incrementAmount = 5.0,
            intervalWeeks = 1,
            roundingIncrement = 5.0,
        )
        val nov1 = makeDate(2026, 11, 1)
        val nov5 = makeDate(2026, 11, 5)
        val nov20 = makeDate(2026, 11, 20)

        state = ProgressionEngine.applyCompletedLog(state, 185.0, ExerciseOutcome.WENT_WELL, nov1)
        state = ProgressionEngine.applyCompletedLog(state, 185.0, ExerciseOutcome.HOLD, nov5)
        assertEquals(nov5, state.lastProgressionAnchorDate)

        val presNov20 = ProgressionEngine.prescribe(state, on = nov20, zoneId = utc)
        assertEquals(185.0, presNov20.weight, 0.0001)
        assertEquals(PrescriptionReason.HeldFromLastSession, presNov20.reason)
    }

    @Test
    fun changingProgressionRuleMidStreamUpdatesPrescriptionImmediately() {
        var state = ExerciseProgressionState(
            startingWeight = 225.0,
            progressionMode = ProgressionMode.EVERY_WORKOUT,
            incrementAmount = 5.0,
        )
        val nov1 = makeDate(2026, 11, 1)
        val nov4 = makeDate(2026, 11, 4)

        state = ProgressionEngine.applyCompletedLog(state, 225.0, ExerciseOutcome.WENT_WELL, nov1)
        assertEquals(230.0, ProgressionEngine.prescribe(state, on = nov4, zoneId = utc).weight, 0.0001)

        state = state.copy(progressionMode = ProgressionMode.EVERY_N_WEEKS, intervalWeeks = 2)
        assertEquals(225.0, ProgressionEngine.prescribe(state, on = nov4, zoneId = utc).weight, 0.0001)
    }

    @Test
    fun manualModeCarriesOverAndRespectsOverride() {
        var state = ExerciseProgressionState(
            startingWeight = 25.0,
            progressionMode = ProgressionMode.MANUAL,
            incrementAmount = 5.0,
        )
        val nov1 = makeDate(2026, 11, 1)
        val nov4 = makeDate(2026, 11, 4)
        val nov8 = makeDate(2026, 11, 8)

        state = ProgressionEngine.applyCompletedLog(state, 25.0, ExerciseOutcome.WENT_WELL, nov1)
        val presNov4 = ProgressionEngine.prescribe(state, on = nov4, zoneId = utc)
        assertEquals(25.0, presNov4.weight, 0.0001)
        assertEquals(PrescriptionReason.ManualCarryOver, presNov4.reason)

        state = ProgressionEngine.applyCompletedLog(state, 30.0, ExerciseOutcome.WENT_WELL, nov4)
        val presNov8 = ProgressionEngine.prescribe(state, on = nov8, zoneId = utc)
        assertEquals(30.0, presNov8.weight, 0.0001)
        assertEquals(PrescriptionReason.ManualCarryOver, presNov8.reason)
    }
}
