package com.mzagorscak.spiza.domain.model

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** Weeks of the meal plan: they start on Monday, and the plan shows the current week and the next one. */
object MealPlanCalendar {
    const val DAYS_PER_WEEK = 7
    const val VISIBLE_WEEK_COUNT = 2

    /**
     * Weeks before the current one whose entries are kept. The current week is decided by each device's own clock and time zone,
     * so a member who is still in the previous week (behind in time zone, or a wrong clock) must not lose what they see.
     */
    const val KEPT_PAST_WEEK_COUNT = 1

    /** The Monday of the week [date] is in ([date] itself on a Monday). */
    fun weekStart(date: LocalDate): LocalDate = date.minus(date.dayOfWeek.isoDayNumber - DayOfWeek.MONDAY.isoDayNumber, DateTimeUnit.DAY)

    /** The Monday after the week that starts on [weekStart]. */
    fun nextWeekStart(weekStart: LocalDate): LocalDate = weekStart.plus(DAYS_PER_WEEK, DateTimeUnit.DAY)

    /** Monday to Sunday of the week that starts on [weekStart]. */
    fun weekDates(weekStart: LocalDate): List<LocalDate> = List(DAYS_PER_WEEK) { weekStart.plus(it, DateTimeUnit.DAY) }

    /**
     * Days before [today] are read-only: nothing is planned, moved or removed on them (moving a recipe out of one would remove it).
     * Enforced by the use cases only, not by firestore.rules: "today" is each device's local date, which the rules can not know
     * (`request.time` is UTC and the rules have no time zone of the member), so a rule would wrongly reject members in other zones.
     */
    fun isPast(
        date: LocalDate,
        today: LocalDate,
    ): Boolean = date < today

    /** Entries before this day are never shown again on any member's device and can be deleted. */
    fun deletableBefore(period: MealPlanPeriod): LocalDate = period.start.minus(KEPT_PAST_WEEK_COUNT * DAYS_PER_WEEK, DateTimeUnit.DAY)

    fun period(today: LocalDate): MealPlanPeriod =
        MealPlanPeriod(
            today = today,
            weekStarts = generateSequence(weekStart(today)) { nextWeekStart(it) }.take(VISIBLE_WEEK_COUNT).toList(),
        )
}
