package com.mzagorscak.spiza.ui.screens.recipes.editor

import androidx.lifecycle.ViewModel
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.domain.model.RecipeLimits
import com.mzagorscak.spiza.domain.model.RecipeValidationError
import kotlinx.coroutines.flow.StateFlow

/**
 * [isEditing] means the screen edits an existing recipe instead of creating one; its form is shown only once the recipe is
 * loaded, so a save can never overwrite it with an empty form. [limits] are for the character counters and error messages.
 * [dialog], [snackbar] and [navigation] are one-shot: cleared by [RecipeEditorViewModel.onDismissDialog],
 * [RecipeEditorViewModel.onErrorShown] and [RecipeEditorViewModel.onNavigationHandled].
 */
data class RecipeEditorState(
    val isEditing: Boolean,
    val limits: RecipeLimits,
    val body: Body = if (isEditing) Body.Loading else Body.Form(),
    val dialog: Dialog? = null,
    val snackbar: Snackbar? = null,
    val navigation: Navigation? = null,
) {
    /** System back asks before leaving: there are unsaved changes and nothing is being written. */
    val shouldConfirmDiscard: Boolean
        get() = (body as? Body.Form)?.let { it.hasChanges && it.isBusy.not() } == true && navigation == null

    sealed interface Body {
        data object Loading : Body

        /** Blocking: the recipe to edit could not be loaded; retried with [RecipeEditorViewModel.onRetry]. */
        data object Error : Body

        /** The recipe to edit no longer exists (another member deleted it). */
        data object NotFound : Body

        /**
         * Field errors are shown only after the first save attempt and then follow every change.
         * [RecipeValidationError.LinkOrNoteRequired] is set on both [linkError] and [noteError].
         * A new recipe starts as [RecipeCategory.Savory]. [canSave] means the basic fields are filled in (a name and a link or
         * a note); the formats and lengths are checked only on save.
         */
        data class Form(
            val name: String = "",
            val link: String = "",
            val note: String = "",
            val category: RecipeCategory = RecipeCategory.Savory,
            val canSave: Boolean = false,
            val nameError: RecipeValidationError? = null,
            val linkError: RecipeValidationError? = null,
            val noteError: RecipeValidationError? = null,
            val hasChanges: Boolean = false,
            val isSaving: Boolean = false,
            val isDeleting: Boolean = false,
        ) : Body {
            val isBusy: Boolean
                get() = isSaving || isDeleting
        }
    }

    sealed interface Dialog {
        /** [name] is the recipe's saved name, not the edited one. */
        data class DeleteConfirmation(
            val name: String,
        ) : Dialog

        data object DiscardChanges : Dialog

        data class LimitReached(
            val limit: Int,
        ) : Dialog

        /** Saving found the recipe deleted by another member; confirming leaves to the list. */
        data object DeletedMeanwhile : Dialog
    }

    enum class Snackbar { SaveFailed, DeleteFailed }

    sealed interface Navigation {
        /** Leave the editor, back to the screen it was opened from. */
        data object Back : Navigation

        /** A new recipe was created: replace the editor with its details. */
        data class ToDetails(
            val recipeId: String,
        ) : Navigation

        /** The recipe is gone: leave the editor and its details, back to the list. */
        data object ToList : Navigation
    }
}

abstract class RecipeEditorViewModel : ViewModel() {
    abstract fun state(): StateFlow<RecipeEditorState>

    abstract fun onNameChange(name: String)

    abstract fun onLinkChange(link: String)

    abstract fun onNoteChange(note: String)

    abstract fun onCategoryChange(category: RecipeCategory)

    abstract fun onSaveClick()

    /** Top bar back or system back: asks before discarding unsaved changes; while a save or delete runs it leaves at once. */
    abstract fun onBackClick()

    abstract fun onDiscardConfirm()

    abstract fun onDeleteClick()

    abstract fun onDeleteConfirm()

    /** Closes the dialog; for [RecipeEditorState.Dialog.DeletedMeanwhile] it also leaves to the list. */
    abstract fun onDismissDialog()

    abstract fun onRetry()

    /** "Back to recipes" on [RecipeEditorState.Body.NotFound]. */
    abstract fun onBackToListClick()

    abstract fun onErrorShown()

    abstract fun onNavigationHandled()
}
