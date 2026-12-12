package com.buttonsquared.workoutlog.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class Weekday(
    val rawValue: Int,
    val shortName: String,
    val singleLetter: String,
    val fullName: String,
    val dayOfWeek: DayOfWeek,
) {
    SUNDAY(1, "Sun", "S", "Sunday", DayOfWeek.SUNDAY),
    MONDAY(2, "Mon", "M", "Monday", DayOfWeek.MONDAY),
    TUESDAY(3, "Tue", "T", "Tuesday", DayOfWeek.TUESDAY),
    WEDNESDAY(4, "Wed", "W", "Wednesday", DayOfWeek.WEDNESDAY),
    THURSDAY(5, "Thu", "T", "Thursday", DayOfWeek.THURSDAY),
    FRIDAY(6, "Fri", "F", "Friday", DayOfWeek.FRIDAY),
    SATURDAY(7, "Sat", "S", "Saturday", DayOfWeek.SATURDAY);

    companion object {
        fun fromRawValue(rawValue: Int): Weekday? = entries.firstOrNull { it.rawValue == rawValue }

        fun from(dayOfWeek: DayOfWeek): Weekday = entries.first { it.dayOfWeek == dayOfWeek }

        fun from(date: LocalDate): Weekday = from(date.dayOfWeek)

        fun from(instant: Instant, zoneId: ZoneId = ZoneId.systemDefault()): Weekday =
            from(instant.atZone(zoneId).toLocalDate())
    }
}

enum class WeightUnit(
    val rawValue: String,
    val displayName: String,
    val defaultIncrement: Double,
    val defaultBarWeight: Double,
) {
    LBS("lbs", "lbs", 5.0, 45.0),
    KG("kg", "kg", 2.5, 20.0);

    companion object {
        fun fromRawValue(rawValue: String?): WeightUnit? =
            entries.firstOrNull { it.rawValue == rawValue }
    }
}

enum class ProgressionMode(
    val rawValue: String,
    val displayName: String,
) {
    EVERY_WORKOUT("everyWorkout", "Every Workout"),
    EVERY_N_WEEKS("everyNWeeks", "Every N Weeks"),
    MANUAL("manual", "Manual");

    companion object {
        fun fromRawValue(rawValue: String?): ProgressionMode? =
            entries.firstOrNull { it.rawValue == rawValue }
    }
}

enum class ExerciseOutcome(
    val rawValue: String,
    val displayName: String,
    val shortLabel: String,
) {
    WENT_WELL("wentWell", "Went Well", "Went Well"),
    HOLD("hold", "Didn't Go Well", "Hold"),
    REDUCE("reduce", "Reduce", "Reduce -10%");

    companion object {
        fun fromRawValue(rawValue: String?): ExerciseOutcome? =
            entries.firstOrNull { it.rawValue == rawValue }
    }
}
