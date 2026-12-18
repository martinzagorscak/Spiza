package com.mzagorscak.spiza.ui.screens.recipes

import androidx.lifecycle.ViewModel
import com.mzagorscak.spiza.ui.model.PresentableRecipe
import kotlinx.coroutines.flow.StateFlow

/**
 * [householdName] is the selected household, null while unknown or when the user has none.
 * [isRefreshing] is only set by pull-to-refresh; [snackbar] is a transient message, cleared by [RecipesViewModel.onErrorShown].
 */
data class RecipesState(
    val householdName: String? = null,
    val body: Body = Body.Loading,
    val isRefreshing: Boolean = false,
    val snackbar: Snackbar? = null,
) {
    enum class Snackbar { RefreshFailed, LinkOpenFailed }

    sealed interface Body {
        data object Loading : Body

        data object Error : Body

        data object NoHousehold : Body

        /** [householdId] is the household that has no recipes, so a new recipe is added to the household that was shown. */
        data class Empty(
            val householdId: String,
        ) : Body

        /** [householdId] is the household [recipes] were fetched from, so a recipe opens in the household it is listed in. */
        data class Content(
            val householdId: String,
            val recipes: List<PresentableRecipe>,
        ) : Body
    }
}

abstract class RecipesViewModel : ViewModel() {
    abstract fun state(): StateFlow<RecipesState>

    /** Called every time the screen starts; fetches again when it is shown again, e.g. after returning from another screen. */
    abstract fun onScreenVisible()

    abstract fun onRefresh()

    abstract fun onRetry()

    /** Called when the link of a recipe could not be opened, e.g. no app on the device can open it. */
    abstract fun onLinkOpenFailed(error: Throwable)

    abstract fun onErrorShown()
}
