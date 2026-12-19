package com.mzagorscak.spiza.ui.screens.mealPlan

import androidx.lifecycle.ViewModel
import com.mzagorscak.spiza.ui.model.PresentableMealPlanWeek
import com.mzagorscak.spiza.ui.model.PresentableRecipe
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate

/**
 * [householdName] is the selected household, null while unknown or when the user has none. [picker] is the open recipe picker
 * of one day (the accessible alternative to dragging), null when closed. [snackbar] is a transient message, cleared by
 * [MealPlanViewModel.onSnackbarShown].
 */
data class MealPlanState(
    val householdName: String? = null,
    val body: Body = Body.Loading,
    val picker: Picker? = null,
    val snackbar: Snackbar? = null,
) {
    sealed interface Snackbar {
        /** A day can not have more than [limit] recipes. */
        data class LimitReached(
            val limit: Int,
        ) : Snackbar

        /** The recipe is already on the day it was dropped on. */
        data object AlreadyPlanned : Snackbar

        data object WriteFailed : Snackbar
    }

    sealed interface Body {
        data object Loading : Body

        data object Error : Body

        data object NoHousehold : Body

        /**
         * [weeks] are the current and the next week of [householdId]'s plan. [recipes] are every recipe of the household in
         * alphabetical order, the ones that can be planned; empty when it has none. A day takes at most [maxRecipesPerDay].
         */
        data class Content(
            val householdId: String,
            val weeks: List<PresentableMealPlanWeek>,
            val recipes: List<PresentableRecipe>,
            val maxRecipesPerDay: Int,
        ) : Body
    }

    /** Picks a recipe for [date]: [query] is the search as typed, [recipes] the household's recipes that match it. */
    data class Picker(
        val date: LocalDate,
        val query: String,
        val recipes: List<PickerRecipe>,
    )

    /** [isPlanned] when the recipe is already on the picker's day, so it can not be picked again. */
    data class PickerRecipe(
        val recipe: PresentableRecipe,
        val isPlanned: Boolean,
    )
}

abstract class MealPlanViewModel : ViewModel() {
    abstract fun state(): StateFlow<MealPlanState>

    /**
     * Called every time the screen starts. A later start (returning to the screen or to the app) fetches the recipes again, so
     * renamed recipes show up, and moves on to the next week when a new week has started in the meantime.
     */
    abstract fun onScreenVisible()

    abstract fun onRetry()

    /** A recipe from the tray was dropped on [date]. */
    abstract fun onRecipeDropped(
        recipeId: String,
        date: LocalDate,
    )

    /** The planned recipe [entryId] was dragged to [date]. */
    abstract fun onEntryDropped(
        entryId: String,
        date: LocalDate,
    )

    abstract fun onRemoveEntry(entryId: String)

    /** Opens the recipe picker for [date]. */
    abstract fun onAddClick(date: LocalDate)

    abstract fun onPickerQueryChange(query: String)

    /** Plans [recipeId] on the picker's day and closes the picker. */
    abstract fun onPickerRecipeClick(recipeId: String)

    abstract fun onPickerDismiss()

    abstract fun onSnackbarShown()
}
