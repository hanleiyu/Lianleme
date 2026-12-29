package com.lianleme.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class WeekSummaryTest {
    private val monday = LocalDate.of(2026, 12, 28)

    @Test
    fun `week runs Monday to Sunday and crosses the year boundary`() {
        val week = WeekSummary.of(LocalDate.of(2027, 1, 2), emptyList(), emptyList())
        assertEquals(monday, week.days.first().date)
        assertEquals(LocalDate.of(2027, 1, 3), week.days.last().date)
        assertEquals(53, week.isoWeek)
    }

    @Test
    fun `counts only activity inside the current week`() {
        val week = WeekSummary.of(
            today = monday.plusDays(6),
            workoutDates = listOf(monday.minusDays(1), monday, monday, monday.plusDays(6), monday.plusDays(7)),
            swimDates = listOf(monday.minusDays(1), monday.plusDays(3)),
        )
        assertEquals(3, week.dumbbellCount)
        assertEquals(1, week.swimCount)
    }

    @Test
    fun `day marks show both activities and today`() {
        val week = WeekSummary.of(monday.plusDays(1), listOf(monday), listOf(monday))
        assertEquals(DayMark(monday, dumbbell = true, swim = true, isToday = false), week.days[0])
        assertEquals(DayMark(monday.plusDays(1), dumbbell = false, swim = false, isToday = true), week.days[1])
    }

    @Test
    fun `yearly swims reset on January 1 while a shared ISO week does not`() {
        val swims = listOf(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1))
        val today = LocalDate.of(2027, 1, 2)
        assertEquals(1, yearlyCount(today, swims))
        assertEquals(2, WeekSummary.of(today, emptyList(), swims).swimCount)
    }

    @Test
    fun `comeback banner appears from the fourth day off and never for newcomers`() {
        assertNull(comebackMessage(monday, null))
        assertNull(comebackMessage(monday, monday))
        assertNull(comebackMessage(monday, monday.minusDays(3)))
        assertEquals("隔几天再练也算数，动起来就赢了", comebackMessage(monday, monday.minusDays(4)))
        assertNotNull(comebackMessage(monday, monday.minusDays(40)))
    }
}
