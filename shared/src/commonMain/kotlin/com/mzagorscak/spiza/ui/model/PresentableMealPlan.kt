package com.mzagorscak.spiza.ui.model

import com.mzagorscak.spiza.domain.model.MealPlan
import com.mzagorscak.spiza.domain.model.PlannedDay
import com.mzagorscak.spiza.domain.model.RecipeCategory
import kotlinx.datetime.LocalDate

/** [start] is its Monday, [end] its Sunday. [isCurrentWeek] is the week of today. */
data class PresentableMealPlanWeek(
    val start: LocalDate,
    val end: LocalDate,
    val isCurrentWeek: Boolean,
    val days: List<PresentableMealPlanDay>,
)

/** [isPast] is a day of the current week before today; [isFull] means no more recipes can be planned on it. */
data class PresentableMealPlanDay(
    val date: LocalDate,
    val isToday: Boolean,
    val isPast: Boolean,
    val isFull: Boolean,
    val recipes: List<PresentablePlannedRecipe>,
) {
    fun hasRecipe(recipeId: String): Boolean = recipes.any { it.recipeId == recipeId }
}

/** A recipe on a day of the plan; [entryId] identifies this occurrence (the same recipe can be on several days). */
data class PresentablePlannedRecipe(
    val entryId: String,
    val recipeId: String,
    val name: String,
    val category: RecipeCategory,
)

fun MealPlan.toPresentableWeeks(maxRecipesPerDay: Int): List<PresentableMealPlanWeek> =
    weeks.mapIndexed { index, week ->
        PresentableMealPlanWeek(
            start = week.start,
            end = week.days.last().date,
            isCurrentWeek = index == 0,
            days = week.days.map { it.toPresentable(today = period.today, maxRecipesPerDay = maxRecipesPerDay) },
        )
    }

private fun PlannedDay.toPresentable(
    today: LocalDate,
    maxRecipesPerDay: Int,
): PresentableMealPlanDay =
    PresentableMealPlanDay(
        date = date,
        isToday = date == today,
        isPast = date < today,
        // Hidden entries (unknown recipes) count too, like the limit the repository enforces.
        isFull = entries.size >= maxRecipesPerDay,
        recipes = recipes.map {
            PresentablePlannedRecipe(
                entryId = it.entryId,
                recipeId = it.recipe.id,
                name = it.recipe.name,
                category = it.recipe.category,
            )
        },
    )
