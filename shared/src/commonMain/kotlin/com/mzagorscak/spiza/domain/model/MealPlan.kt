package com.mzagorscak.spiza.domain.model

import kotlinx.datetime.LocalDate

/** One recipe planned on a day of the household's meal plan. [date] is a local date; [position] orders the entries of one day. */
data class MealPlanEntry(
    val id: String,
    val recipeId: String,
    val date: LocalDate,
    val position: Double,
)

/**
 * The days the meal plan shows: the week of [today] and the week after it, each from Monday to Sunday (past weeks are never shown).
 * [weekStarts] are the Mondays of those weeks; [start] is the first day shown and [end] the day after the last one (exclusive).
 */
data class MealPlanPeriod(
    val today: LocalDate,
    val weekStarts: List<LocalDate>,
) {
    val start: LocalDate get() = weekStarts.first()

    val end: LocalDate get() = MealPlanCalendar.nextWeekStart(weekStarts.last())
}

/** [entryId] is the plan entry, so the same recipe can be planned on several days. */
data class PlannedRecipe(
    val entryId: String,
    val recipe: Recipe,
    val position: Double,
)

/**
 * [recipes] are the shown recipes in plan order (by position). [entries] are every entry of the day, also those of recipes the
 * household does not have (hidden): the per-day limit, the duplicate check and the next position count them all.
 */
data class PlannedDay(
    val date: LocalDate,
    val recipes: List<PlannedRecipe>,
    val entries: List<MealPlanEntry>,
)

/** Seven [days], Monday first. */
data class MealPlanWeek(
    val days: List<PlannedDay>,
) {
    val start: LocalDate get() = days.first().date
}

/**
 * The plan of a household for [period]: one [MealPlanWeek] per week of it. [recipes] are every recipe of the household in
 * alphabetical order (what can be planned). [unknownRecipeIds] are recipes that entries refer to but the household does not have
 * (e.g. deleted by an app version that did not delete its plan entries): those entries are hidden.
 * [recipeRefreshFailure] is set on the one plan whose re-fetch of the recipes failed (the previous recipes are kept), so the
 * caller can log it; the use case can not.
 */
data class MealPlan(
    val period: MealPlanPeriod,
    val weeks: List<MealPlanWeek>,
    val recipes: List<Recipe>,
    val unknownRecipeIds: Set<String>,
    val recipeRefreshFailure: Throwable? = null,
) {
    fun day(date: LocalDate): PlannedDay? = weeks.firstNotNullOfOrNull { week -> week.days.firstOrNull { it.date == date } }

    /** The day [entryId] is planned on, null when it is not shown (any more). */
    fun dayOf(entryId: String): PlannedDay? =
        weeks.firstNotNullOfOrNull { week -> week.days.firstOrNull { day -> day.recipes.any { it.entryId == entryId } } }
}

/** Outcome of planning a recipe on a day or moving a planned recipe to another day; failed writes are thrown. */
sealed interface PlanRecipeResult {
    data object Planned : PlanRecipeResult

    /** The day already has that recipe; nothing was written. */
    data object AlreadyPlanned : PlanRecipeResult

    /** The day already has [limit] recipes; nothing was written. */
    data class LimitReached(
        val limit: Int,
    ) : PlanRecipeResult

    data object NotSignedIn : PlanRecipeResult

    /** The day, or the day the recipe is moved out of, is in the past and read-only; nothing was written. */
    data object PastDay : PlanRecipeResult

    /** Nothing to do: dropped on the day it is already on, or the day / entry is no longer shown. */
    data object Unchanged : PlanRecipeResult
}

/** Outcome of removing a planned recipe from its day; failed writes are thrown. */
sealed interface RemovePlannedRecipeResult {
    data object Removed : RemovePlannedRecipeResult

    /** The recipe is on a past, read-only day; nothing was written. */
    data object PastDay : RemovePlannedRecipeResult

    /** Nothing to do: the entry is no longer shown. */
    data object Unchanged : RemovePlannedRecipeResult
}
