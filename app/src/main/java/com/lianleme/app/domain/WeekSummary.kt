package com.lianleme.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters

data class DayMark(val date: LocalDate, val dumbbell: Boolean, val swim: Boolean, val isToday: Boolean)

data class WeekSummary(
    val isoWeek: Int,
    val dumbbellCount: Int,
    val swimCount: Int,
    val days: List<DayMark>,
) {
    companion object {
        fun of(today: LocalDate, workoutDates: List<LocalDate>, swimDates: List<LocalDate>): WeekSummary {
            val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val week = List(7) { monday.plusDays(it.toLong()) }
            return WeekSummary(
                isoWeek = today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR),
                dumbbellCount = workoutDates.count { it in week },
                swimCount = swimDates.count { it in week },
                days = week.map { DayMark(it, it in workoutDates, it in swimDates, it == today) },
            )
        }
    }
}

fun yearlyCount(today: LocalDate, dates: List<LocalDate>): Int = dates.count { it.year == today.year }

private const val COMEBACK_AFTER_DAYS = 4
private const val LONG_BREAK_DAYS = 14

/** Null when there is nothing to come back from. */
fun comebackMessage(today: LocalDate, lastActivity: LocalDate?): String? {
    val daysOff = ChronoUnit.DAYS.between(lastActivity ?: return null, today)
    return when {
        daysOff < COMEBACK_AFTER_DAYS -> null
        daysOff < LONG_BREAK_DAYS -> "隔几天再练也算数，动起来就赢了"
        else -> "欢迎回来，先来 5 分钟就很棒"
    }
}
