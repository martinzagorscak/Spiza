package com.mzagorscak.spiza.domain.model

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsOnly
import assertk.assertions.isEqualTo
import kotlinx.datetime.LocalDate
import kotlin.test.Test

class MealPlanCalendarTest {
    @Test
    fun weekStart_isTheMondayOfTheWeek_forEveryDayFromMondayToSunday() {
        val monday = LocalDate(2026, 12, 21)
        val week = (21..27).map { LocalDate(2026, 12, it) }

        assertThat(week.map { MealPlanCalendar.weekStart(it) }.toSet()).containsOnly(monday)
    }

    @Test
    fun weekStart_goesBackAcrossMonthAndYear() {
        assertThat(MealPlanCalendar.weekStart(LocalDate(2027, 1, 3))).isEqualTo(LocalDate(2026, 12, 28))
        assertThat(MealPlanCalendar.weekStart(LocalDate(2026, 3, 1))).isEqualTo(LocalDate(2026, 2, 23))
    }

    @Test
    fun weekDates_areMondayToSunday_acrossTheYearBoundary() {
        val dates = MealPlanCalendar.weekDates(LocalDate(2026, 12, 28))

        assertThat(dates).containsExactly(
            LocalDate(2026, 12, 28),
            LocalDate(2026, 12, 29),
            LocalDate(2026, 12, 30),
            LocalDate(2026, 12, 31),
            LocalDate(2027, 1, 1),
            LocalDate(2027, 1, 2),
            LocalDate(2027, 1, 3),
        )
    }

    @Test
    fun period_isTheCurrentAndTheNextWeek_withAnExclusiveEnd() {
        val period = MealPlanCalendar.period(today = LocalDate(2026, 12, 31))

        assertThat(period.today).isEqualTo(LocalDate(2026, 12, 31))
        assertThat(period.weekStarts).containsExactly(LocalDate(2026, 12, 28), LocalDate(2027, 1, 4))
        assertThat(period.start).isEqualTo(LocalDate(2026, 12, 28))
        assertThat(period.end).isEqualTo(LocalDate(2027, 1, 11))
    }

    @Test
    fun period_onASunday_stillStartsOnThatWeeksMonday() {
        val period = MealPlanCalendar.period(today = LocalDate(2026, 12, 27))

        assertThat(period.weekStarts).containsExactly(LocalDate(2026, 12, 21), LocalDate(2026, 12, 28))
    }
}
