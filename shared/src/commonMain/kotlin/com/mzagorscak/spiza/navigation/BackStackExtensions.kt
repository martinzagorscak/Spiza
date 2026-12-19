package com.mzagorscak.spiza.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.mzagorscak.spiza.ui.screens.common.MainTab
import com.mzagorscak.spiza.ui.screens.recipes.editor.RecipeEditorState

// Only acts while the editor is on top, so a repeated request cannot pop another screen.
internal fun NavBackStack<NavKey>.leaveRecipeEditor(
    editor: Route.RecipeEditor,
    navigation: RecipeEditorState.Navigation,
) {
    if (lastOrNull() != editor) return
    popIfTop(editor)
    when (navigation) {
        RecipeEditorState.Navigation.Back -> Unit
        is RecipeEditorState.Navigation.ToDetails ->
            add(Route.RecipeDetails(householdId = editor.householdId, recipeId = navigation.recipeId))
        // The editor of an existing recipe is opened from its details, which would only show "not found" now.
        RecipeEditorState.Navigation.ToList ->
            editor.recipeId?.let { popIfTop(Route.RecipeDetails(householdId = editor.householdId, recipeId = it)) }
    }
}

internal fun NavBackStack<NavKey>.resetRootTo(route: Route) {
    if (firstOrNull() != route) {
        clear()
        add(route)
    }
}

internal fun NavBackStack<NavKey>.popIfTop(route: Route) {
    if (size > 1 && lastOrNull() == route) {
        removeLastOrNull()
    }
}

// The other tabs sit on top of the shopping list instead of replacing it, so system back on them returns to the start tab.
// Switching between two of them replaces the top one, so the stack never grows beyond one tab above the shopping list.
internal fun NavBackStack<NavKey>.switchTab(tab: MainTab) {
    if (lastOrNull() in tabRoutesAboveShoppingList && size > 1) removeLastOrNull()
    if (lastOrNull() != Route.ShoppingList) return
    when (tab) {
        MainTab.ShoppingList -> Unit
        MainTab.LoyaltyCards -> add(Route.LoyaltyCards)
        MainTab.Recipes -> add(Route.Recipes)
        MainTab.MealPlan -> add(Route.MealPlan)
    }
}

private val tabRoutesAboveShoppingList: Set<NavKey> = setOf(Route.LoyaltyCards, Route.Recipes, Route.MealPlan)
