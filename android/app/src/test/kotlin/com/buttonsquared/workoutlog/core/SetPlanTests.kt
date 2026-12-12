package com.buttonsquared.workoutlog.core

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetPlanTests {
    @Test
    fun parseSetsReps() {
        assertEquals(3, SetPlanner.parseSetsReps("3×5")?.first)
        assertEquals(5, SetPlanner.parseSetsReps("3×5")?.second)
        assertEquals(5, SetPlanner.parseSetsReps("5x3")?.first)
        assertEquals(12, SetPlanner.parseSetsReps(" 3 X 12 ")?.second)
        assertEquals(4, SetPlanner.parseSetsReps("4")?.first)
        assertNull(SetPlanner.parseSetsReps("4")?.second)
        assertNull(SetPlanner.parseSetsReps("AMRAP"))
        assertNull(SetPlanner.parseSetsReps(""))
    }

    @Test
    fun squatWarmupExampleBuildsFullPlan() {
        val plan = SetPlanner.plan(
            warmups = listOf(
                WarmupStep(load = WarmupStep.Load.Bar, reps = 10),
                WarmupStep(load = WarmupStep.Load.Percent(0.5), reps = 5),
                WarmupStep(load = WarmupStep.Load.Percent(0.75), reps = 3),
            ),
            setsRepsLabel = "3×5",
            workingWeight = 225.0,
            barWeight = 45.0,
            roundingIncrement = 5.0,
            warmupRestSeconds = 120,
            workingRestSeconds = 180,
        )

        assertEquals(6, plan.size)
        assertEquals(listOf(45.0, 115.0, 170.0, 225.0, 225.0, 225.0), plan.map { it.weight })
        assertEquals(listOf(10, 5, 3, 5, 5, 5), plan.map { it.reps })
        assertEquals(listOf(120, 120, 120, 180, 180, null), plan.map { it.restAfterSeconds })
        assertEquals(PlannedSet.Kind.Warmup(1, 3), plan[0].kind)
        assertEquals(PlannedSet.Kind.Working(1, 3), plan[3].kind)
        assertTrue(plan[2].isWarmup)
        assertFalse(plan[3].isWarmup)
    }

    @Test
    fun noWarmupDefaultsToWorkingSetsOnly() {
        val plan = SetPlanner.plan(
            warmups = emptyList(),
            setsRepsLabel = "3×8",
            workingWeight = 95.0,
            barWeight = 45.0,
            roundingIncrement = 5.0,
            warmupRestSeconds = SetPlanner.DEFAULT_REST_SECONDS,
            workingRestSeconds = SetPlanner.DEFAULT_REST_SECONDS,
        )
        assertEquals(3, plan.size)
        assertEquals(listOf(180, 180, null), plan.map { it.restAfterSeconds })
    }

    @Test
    fun percentWarmupNeverBelowBar() {
        val weight = SetPlanner.warmupWeight(
            load = WarmupStep.Load.Percent(0.4),
            workingWeight = 75.0,
            barWeight = 45.0,
            roundingIncrement = 5.0,
        )
        assertEquals(45.0, weight, 0.0001)
    }

    @Test
    fun unparseableLabelGivesSingleSetWithText() {
        val plan = SetPlanner.plan(
            warmups = emptyList(),
            setsRepsLabel = "AMRAP",
            workingWeight = 100.0,
            barWeight = 45.0,
            roundingIncrement = 5.0,
            warmupRestSeconds = 60,
            workingRestSeconds = 60,
        )
        assertEquals(1, plan.size)
        assertEquals("AMRAP", plan[0].repsDisplay)
        assertNull(plan[0].restAfterSeconds)
    }

    @Test
    fun warmupStepRoundTripsThroughJson() {
        val steps = listOf(
            WarmupStep(load = WarmupStep.Load.Bar, reps = 10),
            WarmupStep(load = WarmupStep.Load.Percent(0.5), reps = 5),
        )
        val encoded = Json.encodeToString(steps)
        assertEquals(steps, Json.decodeFromString<List<WarmupStep>>(encoded))
    }

    @Test
    fun formatDuration() {
        assertEquals("3:00", SetPlanner.formatDuration(180))
        assertEquals("1:15", SetPlanner.formatDuration(75))
        assertEquals("0:00", SetPlanner.formatDuration(-5))
    }
}
