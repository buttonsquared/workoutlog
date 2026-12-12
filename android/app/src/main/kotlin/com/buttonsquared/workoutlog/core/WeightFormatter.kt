package com.buttonsquared.workoutlog.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sign

object WeightFormatter {
    internal fun roundHalfAwayFromZero(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return value
        return sign(value) * floor(abs(value) + 0.5)
    }

    fun format(weight: Double, unit: WeightUnit? = null): String {
        val roundedInt = roundHalfAwayFromZero(weight)
        val formatted = when {
            abs(roundedInt - weight) < 0.001 -> String.format(Locale.US, "%.0f", roundedInt)
            abs(roundHalfAwayFromZero(weight * 10.0) - (weight * 10.0)) < 0.001 ->
                String.format(Locale.US, "%.1f", weight)
            else -> String.format(Locale.US, "%.2f", weight)
        }
        return if (unit != null) "$formatted ${unit.displayName}" else formatted
    }
}
