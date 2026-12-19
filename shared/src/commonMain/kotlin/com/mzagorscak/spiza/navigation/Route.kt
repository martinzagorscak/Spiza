package com.mzagorscak.spiza.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

@Serializable
sealed interface Route : NavKey {
    @Serializable
    data object Login : Route

    @Serializable
    data class CreateHousehold(
        val householdId: String? = null,
        val householdName: String? = null,
        val householdDescription: String? = null,
    ) : Route

    /** The intro carousel: after the first sign-in on a device, or replayed from settings when [isReplay] is set. */
    @Serializable
    data class Onboarding(
        val isReplay: Boolean = false,
    ) : Route

    @Serializable
    data object ShoppingList : Route

    @Serializable
    data object Settings : Route

    @Serializable
    data object HouseholdManagement : Route

    @Serializable
    data object SuggestionsSavingSettings : Route

    @Serializable
    data object LoyaltyCards : Route

    @Serializable
    data class LoyaltyCardDetails(
        val cardId: Long,
    ) : Route

    /** Adds a new card, or edits the card with [cardId] when it is set. */
    @Serializable
    data class AddLoyaltyCard(
        val cardId: Long? = null,
    ) : Route

    @Serializable
    data object Recipes : Route

    /** [householdId] is the household the recipe was opened from, so a later household switch does not change the screen. */
    @Serializable
    data class RecipeDetails(
        val householdId: String,
        val recipeId: String,
    ) : Route

    /** Creates a recipe in [householdId], or edits the recipe with [recipeId] when it is set. */
    @Serializable
    data class RecipeEditor(
        val householdId: String,
        val recipeId: String? = null,
    ) : Route

    /** The weekly meal plan of the selected household (a bottom tab). */
    @Serializable
    data object MealPlan : Route
}

// Every new Route must be registered here so the back stack can be saved/restored on all platforms.
val routeSerializersModule =
    SerializersModule {
        polymorphic(NavKey::class) {
            subclass(Route.Login::class)
            subclass(Route.CreateHousehold::class)
            subclass(Route.Onboarding::class)
            subclass(Route.ShoppingList::class)
            subclass(Route.Settings::class)
            subclass(Route.HouseholdManagement::class)
            subclass(Route.SuggestionsSavingSettings::class)
            subclass(Route.LoyaltyCards::class)
            subclass(Route.LoyaltyCardDetails::class)
            subclass(Route.AddLoyaltyCard::class)
            subclass(Route.Recipes::class)
            subclass(Route.RecipeDetails::class)
            subclass(Route.RecipeEditor::class)
            subclass(Route.MealPlan::class)
        }
    }
