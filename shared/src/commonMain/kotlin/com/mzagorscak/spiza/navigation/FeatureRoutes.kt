package com.mzagorscak.spiza.navigation

import androidx.compose.runtime.snapshots.Snapshot
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.mzagorscak.spiza.domain.model.FeatureFlags

/** Whether [featureFlags] allow this route; exhaustive so every new route has to decide which feature it belongs to. */
internal fun Route.isEnabled(featureFlags: FeatureFlags): Boolean =
    when (this) {
        Route.Recipes, is Route.RecipeDetails, is Route.RecipeEditor -> featureFlags.isRecipesEnabled

        Route.MealPlan -> featureFlags.isMealPlanEnabled

        Route.Login, is Route.CreateHousehold, is Route.Onboarding, Route.ShoppingList, Route.Settings, Route.HouseholdManagement,
        Route.SuggestionsSavingSettings, Route.LoyaltyCards, is Route.LoyaltyCardDetails, is Route.AddLoyaltyCard,
        -> true
    }

/**
 * The back stack without the routes of disabled features. Optional features only sit above the always available root
 * (see [switchTab]), so removing them falls back to the screen below, normally the shopping list.
 */
internal fun List<NavKey>.withoutDisabledRoutes(featureFlags: FeatureFlags): List<NavKey> =
    filterNot { it is Route && it.isEnabled(featureFlags).not() }

/** Removes the routes of disabled features; [startRoute] is the fallback if nothing would be left (the root is always available). */
internal fun NavBackStack<NavKey>.removeDisabledRoutes(
    featureFlags: FeatureFlags,
    startRoute: Route,
) {
    val enabledRoutes = withoutDisabledRoutes(featureFlags)
    if (enabledRoutes.size == size) return
    // One atomic change, so nothing observes (or saves) the briefly empty stack between clear and addAll.
    Snapshot.withMutableSnapshot {
        clear()
        addAll(enabledRoutes.ifEmpty { listOf(startRoute) })
    }
}
