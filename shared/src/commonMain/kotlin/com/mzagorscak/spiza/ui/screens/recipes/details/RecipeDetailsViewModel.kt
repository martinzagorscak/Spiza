package com.mzagorscak.spiza.ui.screens.recipes.details

import androidx.lifecycle.ViewModel
import com.mzagorscak.spiza.ui.model.PresentableRecipeDetails
import kotlinx.coroutines.flow.StateFlow

/** [snackbar] is a transient message, cleared by [RecipeDetailsViewModel.onErrorShown]. */
data class RecipeDetailsState(
    val body: Body = Body.Loading,
    val snackbar: Snackbar? = null,
) {
    enum class Snackbar { LinkOpenFailed }

    sealed interface Body {
        data object Loading : Body

        data object Error : Body

        /** Another member deleted the recipe. */
        data object NotFound : Body

        data class Content(
            val recipe: PresentableRecipeDetails,
        ) : Body
    }
}

abstract class RecipeDetailsViewModel : ViewModel() {
    abstract fun state(): StateFlow<RecipeDetailsState>

    /** Called every time the screen starts; fetches again when it is shown again, e.g. after returning from another screen. */
    abstract fun onScreenVisible()

    abstract fun onRetry()

    /** Called when the link of the recipe could not be opened, e.g. no app on the device can open it. */
    abstract fun onLinkOpenFailed(error: Throwable)

    abstract fun onErrorShown()
}
