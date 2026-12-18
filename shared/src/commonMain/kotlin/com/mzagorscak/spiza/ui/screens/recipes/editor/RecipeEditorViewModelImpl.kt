package com.mzagorscak.spiza.ui.screens.recipes.editor

import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.domain.model.RecipeValidationError
import com.mzagorscak.spiza.domain.model.RecipeValidationResult
import com.mzagorscak.spiza.domain.model.SaveRecipeResult
import com.mzagorscak.spiza.domain.usecase.AddRecipeUseCase
import com.mzagorscak.spiza.domain.usecase.DeleteRecipeUseCase
import com.mzagorscak.spiza.domain.usecase.GetRecipeLimitsUseCase
import com.mzagorscak.spiza.domain.usecase.GetRecipeUseCase
import com.mzagorscak.spiza.domain.usecase.UpdateRecipeUseCase
import com.mzagorscak.spiza.domain.usecase.ValidateRecipeUseCase
import com.mzagorscak.spiza.ui.screens.common.launchSafely
import com.mzagorscak.spiza.ui.screens.recipes.editor.RecipeEditorState.Body
import com.mzagorscak.spiza.ui.screens.recipes.editor.RecipeEditorState.Dialog
import com.mzagorscak.spiza.ui.screens.recipes.editor.RecipeEditorState.Navigation
import com.mzagorscak.spiza.ui.screens.recipes.editor.RecipeEditorState.Snackbar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

private val NAME_ERRORS = setOf(RecipeValidationError.NameBlank, RecipeValidationError.NameTooLong)
private val LINK_ERRORS =
    setOf(RecipeValidationError.LinkInvalid, RecipeValidationError.LinkTooLong, RecipeValidationError.LinkOrNoteRequired)

// Neither a link nor a note: marked on both fields, since either one fixes it.
private val NOTE_ERRORS = setOf(RecipeValidationError.NoteTooLong, RecipeValidationError.LinkOrNoteRequired)

/** [recipeId] is the recipe to edit in [householdId], or `null` to create a new one. */
internal class RecipeEditorViewModelImpl(
    private val householdId: String,
    private val recipeId: String?,
    getRecipeLimits: GetRecipeLimitsUseCase,
    private val getRecipe: GetRecipeUseCase,
    private val validateRecipe: ValidateRecipeUseCase,
    private val addRecipe: AddRecipeUseCase,
    private val updateRecipe: UpdateRecipeUseCase,
    private val deleteRecipe: DeleteRecipeUseCase,
    private val crashLogger: CrashLogger,
) : RecipeEditorViewModel() {
    private val state = MutableStateFlow(RecipeEditorState(isEditing = recipeId != null, limits = getRecipeLimits()))

    // What the form started with (empty when creating): unsaved changes are differences from it.
    private var initialInput = Input()

    // The recipe's saved name, for the delete confirmation.
    private var savedName = ""

    // Errors appear only once the user tried to save, so a half-typed form is not marked red while typing.
    private var hasAttemptedSave = false

    init {
        loadRecipe()
    }

    override fun state(): StateFlow<RecipeEditorState> = state.asStateFlow()

    override fun onNameChange(name: String) = updateForm { it.copy(name = name) }

    override fun onLinkChange(link: String) = updateForm { it.copy(link = link) }

    override fun onNoteChange(note: String) = updateForm { it.copy(note = note) }

    override fun onSaveClick() {
        val form = editableForm() ?: return
        hasAttemptedSave = true
        // Invalid input never reaches the repository: the errors are shown right away, without a round trip.
        val validation = validate(form.input)
        if (validation is RecipeValidationResult.Invalid) {
            updateFormState { it.withErrors(validation.errors) }
            return
        }
        updateFormState { it.withErrors(emptySet()).copy(isSaving = true) }
        launchSafely(
            crashLogger = crashLogger,
            context = if (recipeId == null) "Adding recipe failed" else "Updating recipe failed",
            // The form stays filled in so the user can retry instead of losing the recipe.
            onError = { showSaveResult(form = null, snackbar = Snackbar.SaveFailed) },
        ) {
            val input = form.input
            val result =
                if (recipeId == null) {
                    addRecipe(householdId = householdId, name = input.name, link = input.link, note = input.note)
                } else {
                    updateRecipe(householdId = householdId, recipeId = recipeId, name = input.name, link = input.link, note = input.note)
                }
            handleSaveResult(result)
        }
    }

    private fun handleSaveResult(result: SaveRecipeResult) {
        when (result) {
            is SaveRecipeResult.Saved -> {
                val navigation = if (recipeId == null) Navigation.ToDetails(recipeId = result.recipeId) else Navigation.Back
                leave(navigation)
            }
            // Validation already passed here, but the use case validates again; its errors win.
            is SaveRecipeResult.Invalid -> showSaveResult(form = { it.withErrors(result.errors) })
            is SaveRecipeResult.LimitReached -> showSaveResult(dialog = Dialog.LimitReached(limit = result.limit))
            SaveRecipeResult.NotFound -> showSaveResult(dialog = Dialog.DeletedMeanwhile)
            // The repository already recorded it; for the user it is a failed save.
            SaveRecipeResult.NotSignedIn -> showSaveResult(snackbar = Snackbar.SaveFailed)
        }
    }

    // One update, so the form is never idle with unsaved changes and no navigation (which would ask to discard on back).
    private fun leave(navigation: Navigation) {
        state.update { current ->
            val form = current.body as? Body.Form
            current.copy(
                body = form?.copy(isSaving = false, isDeleting = false) ?: current.body,
                navigation = navigation,
            )
        }
    }

    private fun showSaveResult(
        form: ((Body.Form) -> Body.Form)? = null,
        dialog: Dialog? = null,
        snackbar: Snackbar? = null,
    ) {
        updateFormState { (form?.invoke(it) ?: it).copy(isSaving = false) }
        state.update { it.copy(dialog = dialog ?: it.dialog, snackbar = snackbar ?: it.snackbar) }
    }

    override fun onBackClick() {
        val current = state.value
        val form = current.body as? Body.Form
        when {
            form?.isBusy == true -> Unit
            current.shouldConfirmDiscard -> state.update { it.copy(dialog = Dialog.DiscardChanges) }
            else -> state.update { it.copy(navigation = Navigation.Back) }
        }
    }

    override fun onDiscardConfirm() {
        state.update { it.copy(dialog = null, navigation = Navigation.Back) }
    }

    override fun onDeleteClick() {
        if (recipeId == null || editableForm() == null) return
        state.update { it.copy(dialog = Dialog.DeleteConfirmation(name = savedName)) }
    }

    override fun onDeleteConfirm() {
        val id = recipeId ?: return
        state.update { it.copy(dialog = null) }
        if (editableForm() == null) return
        updateFormState { it.copy(isDeleting = true) }
        launchSafely(
            crashLogger = crashLogger,
            context = "Deleting recipe failed",
            onError = {
                updateFormState { it.copy(isDeleting = false) }
                state.update { it.copy(snackbar = Snackbar.DeleteFailed) }
            },
        ) {
            deleteRecipe(householdId = householdId, recipeId = id)
            leave(Navigation.ToList)
        }
    }

    override fun onDismissDialog() {
        val dialog = state.value.dialog
        state.update {
            it.copy(
                dialog = null,
                navigation = if (dialog == Dialog.DeletedMeanwhile) Navigation.ToList else it.navigation,
            )
        }
    }

    override fun onRetry() {
        if (state.value.body != Body.Error) return
        state.update { it.copy(body = Body.Loading) }
        loadRecipe()
    }

    override fun onBackToListClick() {
        state.update { it.copy(navigation = Navigation.ToList) }
    }

    override fun onErrorShown() {
        state.update { it.copy(snackbar = null) }
    }

    override fun onNavigationHandled() {
        state.update { it.copy(navigation = null) }
    }

    private fun loadRecipe() {
        val id = recipeId ?: return
        launchSafely(
            crashLogger = crashLogger,
            context = "Loading recipe to edit failed",
            // Blocking: an empty edit form could overwrite the recipe on save.
            onError = { state.update { it.copy(body = Body.Error) } },
        ) {
            val recipe = getRecipe(householdId = householdId, recipeId = id)
            if (recipe == null) {
                crashLogger.logWarning(message = "Recipe $id of household $householdId to edit not found")
                state.update { it.copy(body = Body.NotFound) }
                return@launchSafely
            }
            initialInput = Input(name = recipe.name, link = recipe.link.orEmpty(), note = recipe.note.orEmpty())
            savedName = recipe.name
            state.update {
                it.copy(body = Body.Form(name = initialInput.name, link = initialInput.link, note = initialInput.note))
            }
        }
    }

    // Input is ignored while a write runs: the inputs are disabled then, and a late change would not be saved.
    private fun updateForm(change: (Body.Form) -> Body.Form) {
        if (editableForm() == null) return
        updateFormState { form ->
            val changed = change(form)
            val input = changed.input
            val errors =
                if (hasAttemptedSave) {
                    (validate(input) as? RecipeValidationResult.Invalid)?.errors.orEmpty()
                } else {
                    emptySet()
                }
            changed.withErrors(errors).copy(hasChanges = input != initialInput)
        }
    }

    private fun updateFormState(change: (Body.Form) -> Body.Form) {
        state.update { current ->
            val form = current.body as? Body.Form ?: return@update current
            current.copy(body = change(form))
        }
    }

    private fun editableForm(): Body.Form? = (state.value.body as? Body.Form)?.takeIf { it.isBusy.not() }

    private fun validate(input: Input): RecipeValidationResult = validateRecipe(name = input.name, link = input.link, note = input.note)

    private data class Input(
        val name: String = "",
        val link: String = "",
        val note: String = "",
    )

    private val Body.Form.input: Input
        get() = Input(name = name, link = link, note = note)

    private fun Body.Form.withErrors(errors: Set<RecipeValidationError>): Body.Form =
        copy(
            nameError = errors.firstOrNull { it in NAME_ERRORS },
            linkError = errors.firstOrNull { it in LINK_ERRORS },
            noteError = errors.firstOrNull { it in NOTE_ERRORS },
        )
}
