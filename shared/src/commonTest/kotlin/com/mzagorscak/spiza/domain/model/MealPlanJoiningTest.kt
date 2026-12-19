package com.mzagorscak.spiza.domain.model

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsOnly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import com.mzagorscak.spiza.fakes.mealPlanEntry
import com.mzagorscak.spiza.fakes.recipe
import kotlinx.datetime.LocalDate
import kotlin.test.Test

class MealPlanJoiningTest {
    private val period = MealPlanCalendar.period(today = LocalDate(2026, 12, 30))
    private val monday = LocalDate(2026, 12, 28)
    private val friday = LocalDate(2027, 1, 1)
    private val nextMonday = LocalDate(2027, 1, 4)
    private val soup = recipe(id = "soup", name = "Soup")
    private val cake = recipe(id = "cake", name = "Cake", category = RecipeCategory.Sweet)

    private fun MealPlan.recipeIdsOn(date: LocalDate) = day(date)?.recipes?.map { it.recipe.id }

    @Test
    fun join_groupsEntriesIntoTheDaysOfBothWeeks() {
        val plan =
            MealPlanJoining.join(
                period = period,
                entries = listOf(
                    mealPlanEntry(id = "1", recipeId = "soup", date = friday),
                    mealPlanEntry(id = "2", recipeId = "cake", date = nextMonday),
                ),
                recipes = listOf(cake, soup),
            )

        assertThat(plan.weeks.map { week -> week.days.map { it.date } }).containsExactly(
            MealPlanCalendar.weekDates(monday),
            MealPlanCalendar.weekDates(nextMonday),
        )
        assertThat(plan.day(friday)?.recipes).isEqualTo(listOf(PlannedRecipe(entryId = "1", recipe = soup, position = 1.0)))
        assertThat(plan.recipeIdsOn(nextMonday)).isEqualTo(listOf("cake"))
        assertThat(plan.recipeIdsOn(monday)).isEqualTo(emptyList())
        assertThat(plan.recipes).containsExactly(cake, soup)
        assertThat(plan.unknownRecipeIds).isEmpty()
    }

    @Test
    fun join_ordersADayByPosition_thenById() {
        val plan =
            MealPlanJoining.join(
                period = period,
                entries = listOf(
                    mealPlanEntry(id = "b", recipeId = "soup", date = friday, position = 2.0),
                    mealPlanEntry(id = "c", recipeId = "cake", date = friday, position = 1.0),
                    mealPlanEntry(id = "a", recipeId = "cake", date = friday, position = 2.0),
                ),
                recipes = listOf(cake, soup),
            )

        assertThat(plan.day(friday)?.recipes?.map { it.entryId }).isEqualTo(listOf("c", "a", "b"))
    }

    @Test
    fun join_ignoresEntriesOutsideThePeriod() {
        val plan =
            MealPlanJoining.join(
                period = period,
                entries = listOf(
                    mealPlanEntry(id = "past", recipeId = "soup", date = LocalDate(2026, 12, 27)),
                    mealPlanEntry(id = "later", recipeId = "ghost", date = LocalDate(2027, 1, 11)),
                ),
                recipes = listOf(soup),
            )

        assertThat(plan.weeks.flatMap { it.days }.flatMap { it.recipes }).isEmpty()
        assertThat(plan.unknownRecipeIds).isEmpty()
    }

    @Test
    fun join_hidesEntriesOfUnknownRecipes_andReportsTheirIds() {
        val plan =
            MealPlanJoining.join(
                period = period,
                entries = listOf(
                    mealPlanEntry(id = "1", recipeId = "soup", date = friday),
                    mealPlanEntry(id = "2", recipeId = "deleted", date = friday),
                ),
                recipes = listOf(soup),
            )

        assertThat(plan.recipeIdsOn(friday)).isEqualTo(listOf("soup"))
        assertThat(plan.unknownRecipeIds).containsOnly("deleted")
    }

    @Test
    fun join_keepsTheHiddenEntriesOfUnknownRecipesInTheDaysEntries() {
        val plan =
            MealPlanJoining.join(
                period = period,
                entries = listOf(
                    mealPlanEntry(id = "1", recipeId = "soup", date = friday),
                    mealPlanEntry(id = "2", recipeId = "deleted", date = friday),
                ),
                recipes = listOf(soup),
            )

        assertThat(plan.day(friday)?.entries?.map { it.id }).isEqualTo(listOf("1", "2"))
    }

    @Test
    fun appendPosition_isAfterTheLastEntryOfTheDay_hiddenOnesIncluded() {
        val plan =
            MealPlanJoining.join(
                period = period,
                entries = listOf(
                    mealPlanEntry(id = "1", recipeId = "soup", date = friday, position = 3.0),
                    mealPlanEntry(id = "2", recipeId = "deleted", date = friday, position = 7.5),
                ),
                recipes = listOf(soup),
            )
        val day = plan.day(friday) ?: error("Friday is in the period")

        assertThat(MealPlanJoining.appendPosition(day)).isGreaterThan(7.5)
    }

    @Test
    fun dayOf_findsTheDayOfAnEntry() {
        val plan =
            MealPlanJoining.join(
                period = period,
                entries = listOf(mealPlanEntry(id = "1", recipeId = "soup", date = nextMonday)),
                recipes = listOf(soup),
            )

        assertThat(plan.dayOf("1")?.date).isEqualTo(nextMonday)
        assertThat(plan.dayOf("missing")).isEqualTo(null)
    }
}
