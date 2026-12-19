package com.mzagorscak.spiza.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import assertk.assertThat
import assertk.assertions.containsExactly
import com.mzagorscak.spiza.domain.model.FeatureFlags
import kotlin.test.Test

class FeatureRoutesTest {
    private val allEnabled = FeatureFlags(isRecipesEnabled = true, isMealPlanEnabled = true)
    private val recipesOnly = FeatureFlags(isRecipesEnabled = true, isMealPlanEnabled = false)

    private val recipeDetails = Route.RecipeDetails(householdId = "household", recipeId = "recipe")
    private val recipeEditor = Route.RecipeEditor(householdId = "household", recipeId = "recipe")

    @Test
    fun withoutDisabledRoutes_keepsTheBackStack_whenEveryFeatureIsEnabled() {
        val backStack = listOf(Route.ShoppingList, Route.MealPlan, recipeDetails, recipeEditor)

        assertThat(backStack.withoutDisabledRoutes(allEnabled)).containsExactly(*backStack.toTypedArray())
    }

    @Test
    fun withoutDisabledRoutes_fallsBackToTheShoppingList_whenTheCurrentTabIsDisabled() {
        val backStack = listOf(Route.ShoppingList, Route.Recipes, recipeDetails, recipeEditor)

        assertThat(backStack.withoutDisabledRoutes(FeatureFlags.AllDisabled)).containsExactly(Route.ShoppingList)
    }

    @Test
    fun withoutDisabledRoutes_removesOnlyTheMealPlan_whenOnlyRecipesAreEnabled() {
        // A recipe opened from the meal plan stays reachable; back from it returns to the shopping list.
        val backStack = listOf(Route.ShoppingList, Route.MealPlan, recipeDetails)

        assertThat(backStack.withoutDisabledRoutes(recipesOnly)).containsExactly(Route.ShoppingList, recipeDetails)
    }

    @Test
    fun withoutDisabledRoutes_keepsTheAlwaysAvailableRoutes_whenEverythingIsDisabled() {
        val backStack = listOf(Route.ShoppingList, Route.LoyaltyCards, Route.LoyaltyCardDetails(cardId = 7L), Route.Settings)

        assertThat(backStack.withoutDisabledRoutes(FeatureFlags.AllDisabled)).containsExactly(*backStack.toTypedArray())
    }

    @Test
    fun removeDisabledRoutes_leavesTheBackStackUntouched_whenNothingIsDisabled() {
        val backStack = NavBackStack<NavKey>(Route.ShoppingList, Route.Recipes, recipeDetails)

        backStack.removeDisabledRoutes(featureFlags = recipesOnly, startRoute = Route.ShoppingList)

        assertThat(backStack.toList()).containsExactly(Route.ShoppingList, Route.Recipes, recipeDetails)
    }

    @Test
    fun removeDisabledRoutes_fallsBackToTheShoppingList_whenTheTabOnTopIsDisabled() {
        val backStack = NavBackStack<NavKey>(Route.ShoppingList, Route.MealPlan)

        backStack.removeDisabledRoutes(featureFlags = recipesOnly, startRoute = Route.ShoppingList)

        assertThat(backStack.toList()).containsExactly(Route.ShoppingList)
    }

    @Test
    fun removeDisabledRoutes_fallsBackToTheStartRoute_whenEveryRouteIsDisabled() {
        // Cannot happen with the app's stacks (the root is always available), but the back stack must never end up empty.
        val backStack = NavBackStack<NavKey>(Route.Recipes, recipeDetails)

        backStack.removeDisabledRoutes(featureFlags = FeatureFlags.AllDisabled, startRoute = Route.Onboarding())

        assertThat(backStack.toList()).containsExactly(Route.Onboarding())
    }
}
