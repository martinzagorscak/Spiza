package com.mzagorscak.spiza.ui.screens.mealPlan

import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.ui.model.PresentableMealPlanDay
import com.mzagorscak.spiza.ui.model.PresentablePlannedRecipe
import kotlinx.datetime.LocalDate
import kotlin.test.Test

class MealPlanDragItemTest {
    private val friday = LocalDate(2026, 12, 25)
    private val saturday = LocalDate(2026, 12, 26)

    private fun day(
        date: LocalDate = saturday,
        isFull: Boolean = false,
        isPast: Boolean = false,
        recipeIds: List<String> = emptyList(),
    ) = PresentableMealPlanDay(
        date = date,
        isToday = false,
        isPast = isPast,
        isFull = isFull,
        recipes = recipeIds.map {
            PresentablePlannedRecipe(entryId = "entry-$it", recipeId = it, name = it, category = RecipeCategory.Savory)
        },
    )

    private val trayRecipe = MealPlanDragItem.Recipe(recipeId = "soup", name = "Soup", category = RecipeCategory.Savory)
    private val plannedSoup =
        MealPlanDragItem.Entry(
            entryId = "entry-soup",
            fromDate = friday,
            recipeId = "soup",
            name = "Soup",
            category = RecipeCategory.Savory,
        )

    @Test
    fun canDropOn_isTrue_forADayWithRoomThatDoesNotHaveTheRecipe() {
        assertThat(trayRecipe.canDropOn(day(recipeIds = listOf("cake")))).isTrue()
        assertThat(plannedSoup.canDropOn(day(recipeIds = listOf("cake")))).isTrue()
    }

    // region Error handling

    @Test
    fun canDropOn_isFalse_forThePlannedRecipesOwnDay() {
        assertThat(plannedSoup.canDropOn(day(date = friday, recipeIds = listOf("soup")))).isFalse()
    }

    @Test
    fun canDropOn_isFalse_forAFullDay() {
        assertThat(trayRecipe.canDropOn(day(isFull = true))).isFalse()
        assertThat(plannedSoup.canDropOn(day(isFull = true))).isFalse()
    }

    @Test
    fun canDropOn_isFalse_forADayThatAlreadyHasTheRecipe() {
        assertThat(trayRecipe.canDropOn(day(recipeIds = listOf("soup")))).isFalse()
        assertThat(plannedSoup.canDropOn(day(recipeIds = listOf("soup")))).isFalse()
    }

    @Test
    fun canDropOn_isFalse_forAPastDay() {
        assertThat(trayRecipe.canDropOn(day(isPast = true))).isFalse()
        assertThat(plannedSoup.canDropOn(day(isPast = true))).isFalse()
    }

    // endregion
}
