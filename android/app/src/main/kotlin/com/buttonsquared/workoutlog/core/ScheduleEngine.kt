package com.buttonsquared.workoutlog.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max

data class TemplateSummary(
    val id: String,
    val name: String,
    val sortOrder: Int,
)

data class ScheduledWorkoutSlot(
    val date: LocalDate,
    val weekday: Weekday,
    val template: TemplateSummary,
    val isToday: Boolean,
    val isCarriedOver: Boolean,
) {
    val id: String get() = "${date.toEpochDay()}-${template.id}"
}

object ScheduleEngine {
    fun normalizedIndex(index: Int, templateCount: Int): Int {
        if (templateCount <= 0) return 0
        val mod = index % templateCount
        return if (mod >= 0) mod else mod + templateCount
    }

    fun nextIndexAfterCompleting(
        completedTemplateIndex: Int,
        templateCount: Int,
    ): Int {
        if (templateCount <= 0) return 0
        return normalizedIndex(completedTemplateIndex + 1, templateCount)
    }

    /**
     * Returns the most recent scheduled weekday strictly before [referenceDate] that was missed
     * (occurred after the last completed session, or on/after program start if no sessions yet).
     */
    fun mostRecentMissedScheduledDate(
        scheduledWeekdays: Set<Weekday>,
        lastCompletedSessionDate: Instant?,
        programStartDate: Instant,
        asOf: Instant,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): LocalDate? {
        if (scheduledWeekdays.isEmpty()) return null

        val today = asOf.atZone(zoneId).toLocalDate()
        val programStart = programStartDate.atZone(zoneId).toLocalDate()
        val lowerBoundDay: LocalDate
        val lowerBoundExclusive: Boolean

        if (lastCompletedSessionDate != null) {
            lowerBoundDay = lastCompletedSessionDate.atZone(zoneId).toLocalDate()
            lowerBoundExclusive = true
        } else {
            lowerBoundDay = programStart
            lowerBoundExclusive = false
        }

        // Look back up to 14 days for the most recent missed scheduled workout day.
        for (offset in 1L..14L) {
            val candidate = today.minusDays(offset)
            if (lowerBoundExclusive) {
                if (!candidate.isAfter(lowerBoundDay)) break
            } else {
                if (candidate.isBefore(lowerBoundDay)) break
            }

            val weekday = Weekday.from(candidate)
            if (weekday in scheduledWeekdays) {
                return candidate
            }
        }

        return null
    }

    /**
     * Projects the upcoming scheduled workout slots starting from [from],
     * carrying over [nextTemplateIndex] whenever previous scheduled days were missed.
     */
    fun upcomingWorkouts(
        templates: List<TemplateSummary>,
        scheduledWeekdays: Set<Weekday>,
        nextTemplateIndex: Int,
        lastCompletedSessionDate: Instant?,
        programStartDate: Instant,
        from: Instant,
        count: Int = 5,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<ScheduledWorkoutSlot> {
        if (templates.isEmpty() || scheduledWeekdays.isEmpty() || count <= 0) {
            return emptyList()
        }

        val ordered = templates.sortedBy { it.sortOrder }
        val startIndex = normalizedIndex(nextTemplateIndex, ordered.size)
        val today = from.atZone(zoneId).toLocalDate()

        val completedToday = lastCompletedSessionDate?.atZone(zoneId)?.toLocalDate() == today

        val missedDate = if (completedToday) {
            null
        } else {
            mostRecentMissedScheduledDate(
                scheduledWeekdays = scheduledWeekdays,
                lastCompletedSessionDate = lastCompletedSessionDate,
                programStartDate = programStartDate,
                asOf = from,
                zoneId = zoneId,
            )
        }

        val slots = mutableListOf<ScheduledWorkoutSlot>()
        var dayOffset = if (completedToday) 1L else 0L
        val maxSearchDays = max(60, count * 14).toLong()

        while (slots.size < count && dayOffset <= maxSearchDays) {
            val candidate = today.plusDays(dayOffset)
            val weekday = Weekday.from(candidate)
            if (weekday in scheduledWeekdays) {
                val templateIndex = normalizedIndex(startIndex + slots.size, ordered.size)
                val isFirst = slots.isEmpty()
                slots.add(
                    ScheduledWorkoutSlot(
                        date = candidate,
                        weekday = weekday,
                        template = ordered[templateIndex],
                        isToday = dayOffset == 0L,
                        isCarriedOver = isFirst && missedDate != null,
                    )
                )
            }
            dayOffset += 1L
        }

        return slots
    }
}
