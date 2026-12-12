package com.buttonsquared.workoutlog.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Locale
import java.util.UUID
import kotlin.math.max

@Serializable
data class WarmupStep(
    val id: String = UUID.randomUUID().toString(),
    val load: Load,
    val reps: Int,
) {
    @Serializable
    sealed interface Load {
        @Serializable
        @SerialName("bar")
        data object Bar : Load

        @Serializable
        @SerialName("percent")
        data class Percent(val fraction: Double) : Load
    }

    val label: String
        get() = when (load) {
            Load.Bar -> "Bar × $reps"
            is Load.Percent ->
                "${WeightFormatter.roundHalfAwayFromZero(load.fraction * 100.0).toInt()}% × $reps"
        }
}

data class PlannedSet(
    val kind: Kind,
    val weight: Double,
    val reps: Int?,
    val repsText: String?,
    val loadLabel: String,
    val restAfterSeconds: Int?,
) {
    sealed interface Kind {
        data class Warmup(val index: Int, val of: Int) : Kind
        data class Working(val index: Int, val of: Int) : Kind
    }

    val isWarmup: Boolean get() = kind is Kind.Warmup

    val repsDisplay: String
        get() = if (reps != null) "$reps reps" else (repsText ?: "")
}

object SetPlanner {
    const val DEFAULT_REST_SECONDS = 180

    fun parseSetsReps(label: String): Pair<Int, Int?>? {
        val cleaned = label.trim()
        if (cleaned.isEmpty()) return null
        val parts = cleaned
            .split('×', 'x', 'X', '*')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (parts.size == 2) {
            val sets = parts[0].toIntOrNull()
            if (sets != null && sets > 0) {
                return sets to parts[1].toIntOrNull()
            }
        }
        if (parts.size == 1) {
            val sets = parts[0].toIntOrNull()
            if (sets != null && sets > 0) {
                return sets to null
            }
        }
        return null
    }

    fun warmupWeight(
        load: WarmupStep.Load,
        workingWeight: Double,
        barWeight: Double,
        roundingIncrement: Double,
    ): Double = when (load) {
        WarmupStep.Load.Bar -> barWeight
        is WarmupStep.Load.Percent -> {
            val raw = workingWeight * load.fraction
            val rounded = if (roundingIncrement > 0.0) {
                WeightFormatter.roundHalfAwayFromZero(raw / roundingIncrement) * roundingIncrement
            } else {
                raw
            }
            max(barWeight, rounded)
        }
    }

    fun plan(
        warmups: List<WarmupStep>,
        setsRepsLabel: String,
        workingWeight: Double,
        barWeight: Double,
        roundingIncrement: Double,
        warmupRestSeconds: Int,
        workingRestSeconds: Int,
    ): List<PlannedSet> {
        val result = mutableListOf<PlannedSet>()

        warmups.forEachIndexed { idx, step ->
            val loadLabel = when (val load = step.load) {
                WarmupStep.Load.Bar -> "Bar"
                is WarmupStep.Load.Percent ->
                    "${WeightFormatter.roundHalfAwayFromZero(load.fraction * 100.0).toInt()}%"
            }
            result.add(
                PlannedSet(
                    kind = PlannedSet.Kind.Warmup(index = idx + 1, of = warmups.size),
                    weight = warmupWeight(
                        load = step.load,
                        workingWeight = workingWeight,
                        barWeight = barWeight,
                        roundingIncrement = roundingIncrement,
                    ),
                    reps = step.reps,
                    repsText = null,
                    loadLabel = loadLabel,
                    restAfterSeconds = max(0, warmupRestSeconds),
                )
            )
        }

        val parsed = parseSetsReps(setsRepsLabel)
        val setCount = parsed?.first ?: 1
        for (idx in 0 until setCount) {
            result.add(
                PlannedSet(
                    kind = PlannedSet.Kind.Working(index = idx + 1, of = setCount),
                    weight = workingWeight,
                    reps = parsed?.second,
                    repsText = if (parsed == null) setsRepsLabel else null,
                    loadLabel = "Working",
                    restAfterSeconds = max(0, workingRestSeconds),
                )
            )
        }

        if (result.isNotEmpty()) {
            val last = result.last()
            result[result.lastIndex] = last.copy(restAfterSeconds = null)
        }
        return result
    }

    fun formatDuration(seconds: Int): String {
        val clamped = max(0, seconds)
        return String.format(Locale.US, "%d:%02d", clamped / 60, clamped % 60)
    }
}
