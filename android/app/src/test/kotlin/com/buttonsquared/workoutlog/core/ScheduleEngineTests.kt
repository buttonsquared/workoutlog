package com.buttonsquared.workoutlog.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class ScheduleEngineTests {
    private val utc = ZoneOffset.UTC
    private val dayA = TemplateSummary(id = "day-a", name = "Day A", sortOrder = 0)
    private val dayB = TemplateSummary(id = "day-b", name = "Day B", sortOrder = 1)

    private fun makeDate(year: Int, month: Int, day: Int): Instant =
        LocalDateTime.of(year, month, day, 10, 0).toInstant(utc)

    @Test
    fun missedTuesdayCarriesOverDayAToThursdayAndDayBToSunday() {
        val schedule = setOf(Weekday.TUESDAY, Weekday.THURSDAY, Weekday.SUNDAY)
        val programStart = makeDate(2026, 11, 1)
        val completedSundayNov15 = makeDate(2026, 11, 15)
        val thursdayNov19 = makeDate(2026, 11, 19)

        val missed = ScheduleEngine.mostRecentMissedScheduledDate(
            scheduledWeekdays = schedule,
            lastCompletedSessionDate = completedSundayNov15,
            programStartDate = programStart,
            asOf = thursdayNov19,
            zoneId = utc,
        )
        assertEquals(LocalDate.of(2026, 11, 17), missed)

        val upcoming = ScheduleEngine.upcomingWorkouts(
            templates = listOf(dayA, dayB),
            scheduledWeekdays = schedule,
            nextTemplateIndex = 0,
            lastCompletedSessionDate = completedSundayNov15,
            programStartDate = programStart,
            from = thursdayNov19,
            count = 3,
            zoneId = utc,
        )

        assertEquals(3, upcoming.size)

        assertEquals(Weekday.THURSDAY, upcoming[0].weekday)
        assertEquals("Day A", upcoming[0].template.name)
        assertTrue(upcoming[0].isToday)
        assertTrue(upcoming[0].isCarriedOver)

        assertEquals(Weekday.SUNDAY, upcoming[1].weekday)
        assertEquals("Day B", upcoming[1].template.name)
        assertFalse(upcoming[1].isToday)
        assertFalse(upcoming[1].isCarriedOver)

        assertEquals(Weekday.TUESDAY, upcoming[2].weekday)
        assertEquals("Day A", upcoming[2].template.name)
        assertFalse(upcoming[2].isCarriedOver)
    }

    @Test
    fun completingTodayAdvancesNextSlotToFutureScheduledDay() {
        val schedule = setOf(Weekday.TUESDAY, Weekday.THURSDAY, Weekday.SUNDAY)
        val programStart = makeDate(2026, 11, 1)
        val tuesdayNov17 = makeDate(2026, 11, 17)

        val nextIndex = ScheduleEngine.nextIndexAfterCompleting(completedTemplateIndex = 0, templateCount = 2)
        assertEquals(1, nextIndex)

        val upcoming = ScheduleEngine.upcomingWorkouts(
            templates = listOf(dayA, dayB),
            scheduledWeekdays = schedule,
            nextTemplateIndex = nextIndex,
            lastCompletedSessionDate = tuesdayNov17,
            programStartDate = programStart,
            from = tuesdayNov17,
            count = 2,
            zoneId = utc,
        )

        assertEquals(2, upcoming.size)
        assertEquals(Weekday.THURSDAY, upcoming[0].weekday)
        assertEquals("Day B", upcoming[0].template.name)
        assertFalse(upcoming[0].isToday)
        assertFalse(upcoming[0].isCarriedOver)

        assertEquals(Weekday.SUNDAY, upcoming[1].weekday)
        assertEquals("Day A", upcoming[1].template.name)
    }

    @Test
    fun threeDayRotationCyclesCorrectly() {
        val dayC = TemplateSummary(id = "day-c", name = "Day C", sortOrder = 2)
        val schedule = setOf(Weekday.MONDAY, Weekday.WEDNESDAY, Weekday.FRIDAY)
        val mondayNov16 = makeDate(2026, 11, 16)

        val upcoming = ScheduleEngine.upcomingWorkouts(
            templates = listOf(dayA, dayB, dayC),
            scheduledWeekdays = schedule,
            nextTemplateIndex = 1,
            lastCompletedSessionDate = null,
            programStartDate = mondayNov16,
            from = mondayNov16,
            count = 4,
            zoneId = utc,
        )

        assertEquals(listOf("Day B", "Day C", "Day A", "Day B"), upcoming.map { it.template.name })
    }
}
