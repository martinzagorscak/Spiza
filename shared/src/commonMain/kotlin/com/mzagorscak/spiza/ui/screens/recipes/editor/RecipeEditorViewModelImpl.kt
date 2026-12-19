package com.mzagorscak.spiza.ui.screens.recipes.editor

import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.domain.model.RecipeValidationError
import com.mzagorscak.spiza.domain.model.RecipeValidationResult
import com.mzagorscak.spiza.domain.model.SaveRecipeResult
import com.mzagorscak.spiza.domain.usecase.AddRecipeUseCase
import com.mzagorscak.spiza.domain.usecase.CanSaveRecipeUseCase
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
    private val canSaveRecipe: CanSaveRecipeUseCase,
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

    // Set once the editor decided to leave. It stays on screen during its exit transition, after the navigation was handled:
    // a Save tap then would add the recipe a second time (with a new id), so every action is ignored from here on, and so is
    // the result of a save or delete the user left while it ran (it must not navigate a second time).
    private var hasLeft = false

    init {
        loadRecipe()
    }

    override fun state(): StateFlow<RecipeEditorState> = state.asStateFlow()

    override fun onNameChange(name: String) = updateForm { it.copy(name = name) }

    override fun onLinkChange(link: String) = updateForm { it.copy(link = link) }

    override fun onNoteChange(note: String) = updateForm { it.copy(note = note) }

    override fun onCategoryChange(category: RecipeCategory) = updateForm { it.copy(category = category) }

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
            onError = { if (hasLeft.not()) showSaveResult(form = null, snackbar = Snackbar.SaveFailed) },
        ) {
            val input = form.input
            val result =
                if (recipeId == null) {
                    addRecipe(
                        householdId = householdId,
                        name = input.name,
                        link = input.link,
                        note = input.note,
                        category = input.category,
                    )
                } else {
                    updateRecipe(
                        householdId = householdId,
                        recipeId = recipeId,
                        name = input.name,
                        link = input.link,
                        note = input.note,
                        category = input.category,
                    )
                }
            handleSaveResult(result)
        }
    }

    private fun handleSaveResult(result: SaveRecipeResult) {
        if (hasLeft) return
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

    // A saved or deleted form stays busy: it must not look editable or ask to discard on back while the editor leaves.
    // Only the first decision navigates.
    private fun leave(navigation: Navigation) {
        if (hasLeft) return
        hasLeft = true
        state.update { it.copy(dialog = null, navigation = navigation) }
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
            hasLeft -> Unit
            // The write is already on its way and finishes without the editor (the repository runs it in the application
            // scope), so there is nothing to discard: leave right away instead of waiting, offline up to the write timeout.
            // A recipe being deleted goes back to the list, not to its details.
            form?.isDeleting == true -> leave(Navigation.ToList)
            form?.isSaving == true -> leave(Navigation.Back)
            current.shouldConfirmDiscard -> state.update { it.copy(dialog = Dialog.DiscardChanges) }
            else -> leave(Navigation.Back)
        }
    }

    override fun onDiscardConfirm() = leave(Navigation.Back)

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
                if (hasLeft.not()) {
                    updateFormState { it.copy(isDeleting = false) }
                    state.update { it.copy(snackbar = Snackbar.DeleteFailed) }
                }
            },
        ) {
            deleteRecipe(householdId = householdId, recipeId = id)
            leave(Navigation.ToList)
        }
    }

    override fun onDismissDialog() {
        if (state.value.dialog == Dialog.DeletedMeanwhile) {
            leave(Navigation.ToList)
        } else {
            state.update { it.copy(dialog = null) }
        }
    }

    override fun onRetry() {
        if (state.value.body != Body.Error) return
        state.update { it.copy(body = Body.Loading) }
        loadRecipe()
    }

    override fun onBackToListClick() = leave(Navigation.ToList)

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
            initialInput =
                Input(name = recipe.name, link = recipe.link.orEmpty(), note = recipe.note.orEmpty(), category = recipe.category)
            savedName = recipe.name
            state.update {
                it.copy(
                    body = Body.Form(
                        name = initialInput.name,
                        link = initialInput.link,
                        note = initialInput.note,
                        category = initialInput.category,
                        canSave = canSave(initialInput),
                    ),
                )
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
            changed.withErrors(errors).copy(hasChanges = input != initialInput, canSave = canSave(input))
        }
    }

    private fun updateFormState(change: (Body.Form) -> Body.Form) {
        state.update { current ->
            val form = current.body as? Body.Form ?: return@update current
            current.copy(body = change(form))
        }
    }

    private fun editableForm(): Body.Form? = (state.value.body as? Body.Form)?.takeIf { hasLeft.not() && it.isBusy.not() }

    private fun validate(input: Input): RecipeValidationResult =
        validateRecipe(name = input.name, link = input.link, note = input.note, category = input.category)

    private fun canSave(input: Input): Boolean = canSaveRecipe(name = input.name, link = input.link, note = input.note)

    // A new recipe starts as savory, the same default as Body.Form.
    private data class Input(
        val name: String = "",
        val link: String = "",
        val note: String = "",
        val category: RecipeCategory = RecipeCategory.Savory,
    )

    private val Body.Form.input: Input
        get() = Input(name = name, link = link, note = note, category = category)

    private fun Body.Form.withErrors(errors: Set<RecipeValidationError>): Body.Form =
        copy(
            nameError = errors.firstOrNull { it in NAME_ERRORS },
            linkError = errors.firstOrNull { it in LINK_ERRORS },
            noteError = errors.firstOrNull { it in NOTE_ERRORS },
        )
}
