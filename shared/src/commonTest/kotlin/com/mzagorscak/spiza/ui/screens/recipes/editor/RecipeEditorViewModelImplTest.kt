package com.mzagorscak.spiza.ui.screens.recipes.editor

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.mzagorscak.spiza.domain.model.AddRecipeResult
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.domain.model.RecipeDraft
import com.mzagorscak.spiza.domain.model.RecipeLimits
import com.mzagorscak.spiza.domain.model.RecipeValidationError
import com.mzagorscak.spiza.domain.usecase.AddRecipeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.CanSaveRecipeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.DeleteRecipeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetRecipeLimitsUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetRecipeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.UpdateRecipeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ValidateRecipeUseCaseImpl
import com.mzagorscak.spiza.fakes.FakeConstraintsManager
import com.mzagorscak.spiza.fakes.FakeCrashLogger
import com.mzagorscak.spiza.fakes.FakeRecipeRepository
import com.mzagorscak.spiza.fakes.recipe
import com.mzagorscak.spiza.ui.screens.recipes.editor.RecipeEditorState.Body
import com.mzagorscak.spiza.ui.screens.recipes.editor.RecipeEditorState.Dialog
import com.mzagorscak.spiza.ui.screens.recipes.editor.RecipeEditorState.Navigation
import com.mzagorscak.spiza.ui.screens.recipes.editor.RecipeEditorState.Snackbar
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private const val HOUSEHOLD_ID = "household-1"
private const val RECIPE_ID = "pasta"

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeEditorViewModelImplTest {
    private val recipes = FakeRecipeRepository()
    private val logger = FakeCrashLogger()

    // Small, distinct limits: the state must carry each field's own limit.
    private val constraints = FakeConstraintsManager(maxRecipeNameLength = 30, maxRecipeLinkLength = 60, maxRecipeNoteLength = 50)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        recipes.recipes +=
            recipe(id = RECIPE_ID, name = "Pasta", link = "https://example.com/pasta", note = null, category = RecipeCategory.Sweet)
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(recipeId: String? = null): RecipeEditorViewModel {
        val validate = ValidateRecipeUseCaseImpl(constraintsManager = constraints)
        return RecipeEditorViewModelImpl(
            householdId = HOUSEHOLD_ID,
            recipeId = recipeId,
            getRecipeLimits = GetRecipeLimitsUseCaseImpl(constraintsManager = constraints),
            getRecipe = GetRecipeUseCaseImpl(repository = recipes),
            validateRecipe = validate,
            canSaveRecipe = CanSaveRecipeUseCaseImpl(),
            addRecipe = AddRecipeUseCaseImpl(repository = recipes, validateRecipe = validate),
            updateRecipe = UpdateRecipeUseCaseImpl(repository = recipes, validateRecipe = validate),
            deleteRecipe = DeleteRecipeUseCaseImpl(repository = recipes),
            crashLogger = logger,
        )
    }

    private fun editViewModel() = viewModel(recipeId = RECIPE_ID)

    private fun RecipeEditorViewModel.form(): Body.Form = state().value.body as Body.Form

    private fun RecipeEditorViewModel.fillValidForm() {
        onNameChange("Soup")
        onNoteChange("Boil")
    }

    @Test
    fun createMode_startsWithAnEmptyForm_andTheFieldLimits_withoutLoading() =
        runTest {
            val state = viewModel().state().value

            assertThat(state).isEqualTo(
                RecipeEditorState(
                    isEditing = false,
                    limits = RecipeLimits(maxNameLength = 30, maxLinkLength = 60, maxNoteLength = 50),
                    body = Body.Form(),
                ),
            )
            assertThat(recipes.getRecipeRequests).isEmpty()
        }

    @Test
    fun editMode_showsLoading_thenTheFormPrefilledWithTheRecipe() =
        runTest {
            val gate = CompletableDeferred<Unit>().also { recipes.getGates[HOUSEHOLD_ID] = it }
            val viewModel = editViewModel()

            assertThat(viewModel.state().value.body).isEqualTo(Body.Loading)

            gate.complete(Unit)

            assertThat(viewModel.state().value.body).isEqualTo(
                Body.Form(
                    name = "Pasta",
                    link = "https://example.com/pasta",
                    note = "",
                    category = RecipeCategory.Sweet,
                    canSave = true,
                ),
            )
            assertThat(recipes.getRecipeRequests).containsExactly(HOUSEHOLD_ID to RECIPE_ID)
        }

    @Test
    fun editMode_showsNotFound_andLogsAWarning_whenTheRecipeIsMissing() =
        runTest {
            recipes.recipes.clear()

            val viewModel = editViewModel()

            assertThat(viewModel.state().value.body).isEqualTo(Body.NotFound)
            assertThat(logger.warnings).hasSize(1)
            assertThat(logger.exceptions).isEmpty()
        }

    @Test
    fun typing_marksChanges_withoutErrors_beforeTheFirstSave() =
        runTest {
            val viewModel = viewModel()

            // Invalid so far (no link or note), but not marked while the user is still typing.
            viewModel.onNameChange("Sou")

            assertThat(viewModel.form()).isEqualTo(Body.Form(name = "Sou", hasChanges = true))
        }

    @Test
    fun typing_clearsChanges_whenTheInputIsBackToTheLoadedRecipe() =
        runTest {
            val viewModel = editViewModel()

            viewModel.onNameChange("Pasta al forno")
            viewModel.onNameChange("Pasta")

            assertThat(viewModel.form().hasChanges).isFalse()
        }

    @Test
    fun onCategoryChange_marksChanges_andTheSaveWritesTheCategory() =
        runTest {
            val viewModel = viewModel()
            viewModel.fillValidForm()

            viewModel.onCategoryChange(RecipeCategory.Sweet)

            assertThat(viewModel.form().category).isEqualTo(RecipeCategory.Sweet)

            viewModel.onSaveClick()

            assertThat(
                recipes.addedDrafts
                    .single()
                    .second.category,
            ).isEqualTo(RecipeCategory.Sweet)
        }

    @Test
    fun onCategoryChange_clearsChanges_whenBackToTheLoadedCategory() =
        runTest {
            val viewModel = editViewModel()

            viewModel.onCategoryChange(RecipeCategory.Savory)

            assertThat(viewModel.form().hasChanges).isTrue()

            viewModel.onCategoryChange(RecipeCategory.Sweet)

            assertThat(viewModel.form().hasChanges).isFalse()
        }

    @Test
    fun canSave_isFalse_forAnEmptyNewRecipe() =
        runTest {
            assertThat(viewModel().form().canSave).isFalse()
        }

    @Test
    fun canSave_isTrue_withANameAndALink() =
        runTest {
            val viewModel = viewModel()

            viewModel.onNameChange("Soup")
            viewModel.onLinkChange("example.com/soup")

            assertThat(viewModel.form().canSave).isTrue()
        }

    @Test
    fun canSave_isTrue_withANameAndANote() =
        runTest {
            val viewModel = viewModel()

            viewModel.onNameChange("Soup")
            viewModel.onNoteChange("Boil")

            assertThat(viewModel.form().canSave).isTrue()
        }

    @Test
    fun canSave_isFalse_whenTheFieldsAreOnlyWhitespace() =
        runTest {
            val viewModel = viewModel()

            viewModel.onNameChange("  ")
            viewModel.onLinkChange(" ")
            viewModel.onNoteChange("\n\t")

            assertThat(viewModel.form().canSave).isFalse()
        }

    @Test
    fun canSave_isFalse_whenTheNameIsClearedAgain() =
        runTest {
            val viewModel = viewModel()
            viewModel.fillValidForm()

            viewModel.onNameChange(" ")

            assertThat(viewModel.form().canSave).isFalse()
        }

    @Test
    fun onSaveClick_createMode_addsTheValidatedRecipe_andOpensItsDetails() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNameChange(" Soup ")
            viewModel.onNoteChange("Boil")

            viewModel.onSaveClick()

            // A new recipe is savory unless the user picks another category.
            assertThat(recipes.addedDrafts).containsExactly(
                HOUSEHOLD_ID to RecipeDraft(name = "Soup", link = null, note = "Boil", category = RecipeCategory.Savory),
            )
            val newRecipeId = recipes.recipes.single { it.name == "Soup" }.id
            assertThat(viewModel.state().value.navigation).isEqualTo(Navigation.ToDetails(recipeId = newRecipeId))
            // Stays busy while the editor leaves, so it never looks editable again.
            assertThat(viewModel.form().isSaving).isTrue()
            assertThat(viewModel.state().value.shouldConfirmDiscard).isFalse()
        }

    @Test
    fun onSaveClick_editMode_updatesTheRecipe_andGoesBack() =
        runTest {
            val viewModel = editViewModel()
            viewModel.onNoteChange("Boil")

            viewModel.onSaveClick()

            val draft = RecipeDraft(name = "Pasta", link = "https://example.com/pasta", note = "Boil", category = RecipeCategory.Sweet)
            assertThat(recipes.updatedRecipes)
                .containsExactly(FakeRecipeRepository.UpdatedRecipe(householdId = HOUSEHOLD_ID, recipeId = RECIPE_ID, draft = draft))
            assertThat(viewModel.state().value.navigation).isEqualTo(Navigation.Back)
            assertThat(viewModel.form().isSaving).isTrue()
        }

    @Test
    fun whileSaving_inputAndSaveAreIgnored() =
        runTest {
            recipes.neverCompleteWrites = true
            val viewModel = viewModel()
            viewModel.fillValidForm()
            viewModel.onSaveClick()

            viewModel.onNameChange("Changed")
            viewModel.onSaveClick()

            assertThat(viewModel.form().isSaving).isTrue()
            assertThat(viewModel.form().name).isEqualTo("Soup")
            assertThat(recipes.addedDrafts).hasSize(1)
            assertThat(viewModel.state().value.navigation).isNull()
        }

    // The repository finishes the write without the editor, so there is nothing to discard and nothing to wait for.
    @Test
    fun onBackClick_whileSaving_goesBackWithoutADialog_andTheLaterResultDoesNotNavigateAgain() =
        runTest {
            val acknowledgement = CompletableDeferred<Unit>().also { recipes.writeGate = it }
            val viewModel = viewModel()
            viewModel.fillValidForm()
            viewModel.onSaveClick()

            viewModel.onBackClick()

            assertThat(viewModel.state().value.dialog).isNull()
            assertThat(viewModel.state().value.navigation).isEqualTo(Navigation.Back)

            viewModel.onNavigationHandled()
            acknowledgement.complete(Unit)

            assertThat(recipes.recipes.map { it.name }).contains("Soup")
            assertThat(viewModel.state().value.navigation).isNull()
        }

    @Test
    fun onBackClick_whileDeleting_goesToTheList_andTheLaterResultDoesNotNavigateAgain() =
        runTest {
            val acknowledgement = CompletableDeferred<Unit>().also { recipes.writeGate = it }
            val viewModel = editViewModel()
            viewModel.onDeleteClick()
            viewModel.onDeleteConfirm()

            viewModel.onBackClick()

            // Not Back: that would show the details of the recipe being deleted.
            assertThat(viewModel.state().value.navigation).isEqualTo(Navigation.ToList)

            viewModel.onNavigationHandled()
            acknowledgement.complete(Unit)

            assertThat(recipes.recipes).isEmpty()
            assertThat(viewModel.state().value.navigation).isNull()
        }

    @Test
    fun onBackClick_goesBack_whenThereAreNoChanges() =
        runTest {
            val viewModel = editViewModel()

            viewModel.onBackClick()

            assertThat(viewModel.state().value.navigation).isEqualTo(Navigation.Back)
            assertThat(viewModel.state().value.dialog).isNull()
        }

    @Test
    fun onBackClick_asksToDiscard_whenThereAreChanges() =
        runTest {
            val viewModel = editViewModel()
            viewModel.onNameChange("Pasta al forno")

            viewModel.onBackClick()

            assertThat(viewModel.state().value.dialog).isEqualTo(Dialog.DiscardChanges)
            assertThat(viewModel.state().value.navigation).isNull()
        }

    @Test
    fun onDiscardConfirm_closesTheDialog_andGoesBackWithoutSaving() =
        runTest {
            val viewModel = editViewModel()
            viewModel.onNameChange("Pasta al forno")
            viewModel.onBackClick()

            viewModel.onDiscardConfirm()

            assertThat(viewModel.state().value.dialog).isNull()
            assertThat(viewModel.state().value.navigation).isEqualTo(Navigation.Back)
            assertThat(recipes.updatedRecipes).isEmpty()
        }

    @Test
    fun onDeleteClick_asksToConfirm_withTheSavedName() =
        runTest {
            val viewModel = editViewModel()
            viewModel.onNameChange("Pasta al forno")

            viewModel.onDeleteClick()

            assertThat(viewModel.state().value.dialog).isEqualTo(Dialog.DeleteConfirmation(name = "Pasta"))
        }

    @Test
    fun onDeleteConfirm_deletesTheRecipe_andGoesToTheList() =
        runTest {
            val viewModel = editViewModel()
            viewModel.onDeleteClick()

            viewModel.onDeleteConfirm()

            assertThat(recipes.deletedRecipes).containsExactly(HOUSEHOLD_ID to RECIPE_ID)
            assertThat(recipes.recipes).isEmpty()
            assertThat(viewModel.state().value.dialog).isNull()
            assertThat(viewModel.state().value.navigation).isEqualTo(Navigation.ToList)
            assertThat(viewModel.form().isDeleting).isTrue()
        }

    @Test
    fun onDismissDialog_closesTheDeleteConfirmation_withoutDeleting() =
        runTest {
            val viewModel = editViewModel()
            viewModel.onDeleteClick()

            viewModel.onDismissDialog()

            assertThat(viewModel.state().value.dialog).isNull()
            assertThat(viewModel.state().value.navigation).isNull()
            assertThat(recipes.deletedRecipes).isEmpty()
        }

    @Test
    fun onBackToListClick_goesToTheList() =
        runTest {
            recipes.recipes.clear()
            val viewModel = editViewModel()

            viewModel.onBackToListClick()

            assertThat(viewModel.state().value.navigation).isEqualTo(Navigation.ToList)
        }

    @Test
    fun onNavigationHandled_clearsTheNavigation() =
        runTest {
            val viewModel = editViewModel()
            viewModel.onBackClick()

            viewModel.onNavigationHandled()

            assertThat(viewModel.state().value.navigation).isNull()
        }

    // The editor stays on screen during its exit transition, after the navigation was handled.
    @Test
    fun afterSaving_saveAndBackAreIgnored_whileTheEditorLeaves() =
        runTest {
            val viewModel = viewModel()
            viewModel.fillValidForm()
            viewModel.onSaveClick()
            viewModel.onNavigationHandled()

            viewModel.onSaveClick()
            viewModel.onBackClick()

            assertThat(recipes.addedDrafts).hasSize(1)
            assertThat(recipes.recipes.filter { it.name == "Soup" }).hasSize(1)
            assertThat(viewModel.state().value.navigation).isNull()
            assertThat(viewModel.state().value.dialog).isNull()
            assertThat(viewModel.state().value.shouldConfirmDiscard).isFalse()
        }

    @Test
    fun afterDeleting_deleteIsIgnored_whileTheEditorLeaves() =
        runTest {
            val viewModel = editViewModel()
            viewModel.onDeleteClick()
            viewModel.onDeleteConfirm()
            viewModel.onNavigationHandled()

            viewModel.onDeleteClick()

            assertThat(viewModel.state().value.dialog).isNull()
            assertThat(viewModel.state().value.navigation).isNull()
        }

    @Test
    fun afterDiscarding_saveAndBackAreIgnored_whileTheEditorLeaves() =
        runTest {
            val viewModel = editViewModel()
            viewModel.onNameChange("Pasta al forno")
            viewModel.onBackClick()
            viewModel.onDiscardConfirm()
            viewModel.onNavigationHandled()

            viewModel.onSaveClick()
            viewModel.onBackClick()

            assertThat(recipes.updatedRecipes).isEmpty()
            assertThat(viewModel.state().value.dialog).isNull()
            assertThat(viewModel.state().value.navigation).isNull()
        }

    // region Error handling

    // The user already left: a snackbar would show on a screen that is going away.
    @Test
    fun onSaveClick_showsNoSnackbar_whenTheWriteFailsAfterTheUserLeft() =
        runTest {
            val acknowledgement = CompletableDeferred<Unit>().also { recipes.writeGate = it }
            recipes.writeFailure = IllegalStateException("rejected")
            val viewModel = viewModel()
            viewModel.fillValidForm()
            viewModel.onSaveClick()
            viewModel.onBackClick()
            viewModel.onNavigationHandled()

            acknowledgement.complete(Unit)

            assertThat(viewModel.state().value.snackbar).isNull()
            assertThat(viewModel.state().value.navigation).isNull()
            // Still recorded, once.
            assertThat(logger.exceptions).hasSize(1)
        }

    @Test
    fun editMode_showsError_andRecordsIt_andRetryShowsLoadingThenTheForm_whenLoadingFails() =
        runTest {
            val failure = IllegalStateException("fetch failed")
            recipes.getFailure = failure
            val viewModel = editViewModel()

            assertThat(viewModel.state().value.body).isEqualTo(Body.Error)
            assertThat(
                logger.exceptions
                    .single()
                    .cause
                    ?.message,
            ).isEqualTo(failure.message)

            recipes.getFailure = null
            val gate = CompletableDeferred<Unit>().also { recipes.getGates[HOUSEHOLD_ID] = it }
            viewModel.onRetry()

            assertThat(viewModel.state().value.body).isEqualTo(Body.Loading)

            gate.complete(Unit)

            assertThat(viewModel.state().value.body).isEqualTo(
                Body.Form(
                    name = "Pasta",
                    link = "https://example.com/pasta",
                    note = "",
                    category = RecipeCategory.Sweet,
                    canSave = true,
                ),
            )
        }

    @Test
    fun onSaveClick_marksEachFieldWithItsOwnError_andWritesNothing_whenInputIsInvalid() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNameChange(" ")
            viewModel.onLinkChange("not a link")
            viewModel.onNoteChange("a".repeat(constraints.maxRecipeNoteLength + 1))

            viewModel.onSaveClick()

            val form = viewModel.form()
            assertThat(form.nameError).isEqualTo(RecipeValidationError.NameBlank)
            assertThat(form.linkError).isEqualTo(RecipeValidationError.LinkInvalid)
            assertThat(form.noteError).isEqualTo(RecipeValidationError.NoteTooLong)
            assertThat(form.isSaving).isFalse()
            assertThat(recipes.addedDrafts).isEmpty()
            assertThat(viewModel.state().value.navigation).isNull()
        }

    @Test
    fun onSaveClick_marksBothLinkAndNote_whenNeitherIsFilledIn() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNameChange("Soup")

            viewModel.onSaveClick()

            val form = viewModel.form()
            assertThat(form.nameError).isNull()
            assertThat(form.linkError).isEqualTo(RecipeValidationError.LinkOrNoteRequired)
            assertThat(form.noteError).isEqualTo(RecipeValidationError.LinkOrNoteRequired)
            assertThat(recipes.addedDrafts).isEmpty()
        }

    @Test
    fun typing_updatesErrorsLive_afterAFailedSave() =
        runTest {
            val viewModel = viewModel()
            viewModel.onSaveClick()

            viewModel.onNameChange("Soup")

            assertThat(viewModel.form().nameError).isNull()
            assertThat(viewModel.form().noteError).isEqualTo(RecipeValidationError.LinkOrNoteRequired)

            viewModel.onNoteChange("Boil")

            assertThat(viewModel.form()).isEqualTo(Body.Form(name = "Soup", note = "Boil", hasChanges = true, canSave = true))
        }

    @Test
    fun onSaveClick_showsTheLimitDialog_andKeepsTheForm_whenTheLimitIsReached() =
        runTest {
            recipes.addResult = AddRecipeResult.LimitReached(limit = 7)
            val viewModel = viewModel()
            viewModel.fillValidForm()

            viewModel.onSaveClick()

            assertThat(viewModel.state().value.dialog).isEqualTo(Dialog.LimitReached(limit = 7))
            assertThat(viewModel.form()).isEqualTo(Body.Form(name = "Soup", note = "Boil", hasChanges = true, canSave = true))
            assertThat(viewModel.state().value.navigation).isNull()
        }

    @Test
    fun onSaveClick_showsDeletedMeanwhile_andConfirmingGoesToTheList_whenTheRecipeWasDeleted() =
        runTest {
            val viewModel = editViewModel()
            viewModel.onNoteChange("Boil")
            recipes.recipes.clear()

            viewModel.onSaveClick()

            assertThat(viewModel.state().value.dialog).isEqualTo(Dialog.DeletedMeanwhile)
            assertThat(viewModel.form().isSaving).isFalse()
            assertThat(viewModel.state().value.navigation).isNull()

            viewModel.onDismissDialog()

            assertThat(viewModel.state().value.dialog).isNull()
            assertThat(viewModel.state().value.navigation).isEqualTo(Navigation.ToList)
        }

    @Test
    fun onSaveClick_showsSaveFailed_andKeepsTheForm_whenNotSignedIn() =
        runTest {
            recipes.addResult = AddRecipeResult.NotSignedIn
            val viewModel = viewModel()
            viewModel.fillValidForm()

            viewModel.onSaveClick()

            assertThat(viewModel.state().value.snackbar).isEqualTo(Snackbar.SaveFailed)
            assertThat(viewModel.form()).isEqualTo(Body.Form(name = "Soup", note = "Boil", hasChanges = true, canSave = true))
            assertThat(viewModel.state().value.navigation).isNull()
        }

    @Test
    fun onSaveClick_showsSaveFailed_untilItIsShown_andRecordsIt_andKeepsTheForm_whenTheWriteFails() =
        runTest {
            val failure = IllegalStateException("write failed")
            recipes.writeFailure = failure
            val viewModel = viewModel()
            viewModel.fillValidForm()

            viewModel.onSaveClick()

            assertThat(viewModel.state().value.snackbar).isEqualTo(Snackbar.SaveFailed)
            assertThat(viewModel.form()).isEqualTo(Body.Form(name = "Soup", note = "Boil", hasChanges = true, canSave = true))
            assertThat(
                logger.exceptions
                    .single()
                    .cause
                    ?.message,
            ).isEqualTo(failure.message)

            viewModel.onErrorShown()

            assertThat(viewModel.state().value.snackbar).isNull()
        }

    @Test
    fun onDeleteConfirm_showsDeleteFailed_andRecordsIt_andStaysInTheEditor_whenDeletingFails() =
        runTest {
            val failure = IllegalStateException("delete failed")
            recipes.writeFailure = failure
            val viewModel = editViewModel()
            viewModel.onDeleteClick()

            viewModel.onDeleteConfirm()

            assertThat(viewModel.state().value.snackbar).isEqualTo(Snackbar.DeleteFailed)
            assertThat(viewModel.form().isDeleting).isFalse()
            assertThat(viewModel.state().value.navigation).isNull()
            assertThat(
                logger.exceptions
                    .single()
                    .cause
                    ?.message,
            ).isEqualTo(failure.message)
        }

    // endregion
}
