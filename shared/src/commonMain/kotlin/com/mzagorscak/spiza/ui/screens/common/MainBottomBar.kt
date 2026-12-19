package com.mzagorscak.spiza.ui.screens.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import com.mzagorscak.spiza.domain.model.FeatureFlags
import com.mzagorscak.spiza.ui.components.BottomNavigationBar
import com.mzagorscak.spiza.ui.components.BottomNavigationBarItem
import com.mzagorscak.spiza.ui.components.animatable.animatedicons.rememberAnimatedLoyaltyCardPainter
import com.mzagorscak.spiza.ui.components.animatable.animatedicons.rememberAnimatedMealPlanPainter
import com.mzagorscak.spiza.ui.components.animatable.animatedicons.rememberAnimatedRecipesPainter
import com.mzagorscak.spiza.ui.components.animatable.animatedicons.rememberAnimatedShoppingListPainter
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import spiza.shared.generated.resources.Res
import spiza.shared.generated.resources.bottom_navigation_loyalty_cards
import spiza.shared.generated.resources.bottom_navigation_meal_plan
import spiza.shared.generated.resources.bottom_navigation_recipes
import spiza.shared.generated.resources.bottom_navigation_shopping_list

enum class MainTab { ShoppingList, LoyaltyCards, Recipes, MealPlan }

/** The tabs to show for [featureFlags]; while they are unknown (null) every tab, like the Remote Config defaults. */
fun mainTabs(featureFlags: FeatureFlags?): List<MainTab> =
    MainTab.entries.filter { tab ->
        when (tab) {
            MainTab.ShoppingList, MainTab.LoyaltyCards -> true
            MainTab.Recipes -> featureFlags?.isRecipesEnabled ?: true
            MainTab.MealPlan -> featureFlags?.isMealPlanEnabled ?: true
        }
    }

/** [tabs] are the tabs to show (see [mainTabs]), in their display order. */
@Composable
fun MainBottomBar(
    tabs: List<MainTab>,
    selectedTab: MainTab,
    onTabClick: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    BottomNavigationBar(
        items = tabs.map { tab ->
            val isSelected = tab == selectedTab
            BottomNavigationBarItem(
                icon = tab.icon(isSelected = isSelected),
                label = stringResource(tab.label),
                isSelected = isSelected,
                onClick = { if (tab != selectedTab) onTabClick(tab) },
            )
        },
        modifier = modifier,
    )
}

@Composable
private fun MainTab.icon(isSelected: Boolean): Painter =
    when (this) {
        MainTab.ShoppingList -> rememberAnimatedShoppingListPainter(isSelected = isSelected)
        MainTab.LoyaltyCards -> rememberAnimatedLoyaltyCardPainter(isSelected = isSelected)
        MainTab.Recipes -> rememberAnimatedRecipesPainter(isSelected = isSelected)
        MainTab.MealPlan -> rememberAnimatedMealPlanPainter(isSelected = isSelected)
    }

private val MainTab.label: StringResource
    get() = when (this) {
        MainTab.ShoppingList -> Res.string.bottom_navigation_shopping_list
        MainTab.LoyaltyCards -> Res.string.bottom_navigation_loyalty_cards
        MainTab.Recipes -> Res.string.bottom_navigation_recipes
        MainTab.MealPlan -> Res.string.bottom_navigation_meal_plan
    }
