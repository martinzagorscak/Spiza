package com.mzagorscak.spiza.ui.screens.recipes.details

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.domain.usecase.GetRecipeUseCaseImpl
import com.mzagorscak.spiza.fakes.FakeCrashLogger
import com.mzagorscak.spiza.fakes.FakeRecipeRepository
import com.mzagorscak.spiza.fakes.recipe
import com.mzagorscak.spiza.ui.model.PresentableRecipeDetails
import com.mzagorscak.spiza.ui.screens.recipes.details.RecipeDetailsState.Body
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
class RecipeDetailsViewModelImplTest {
    private val recipes = FakeRecipeRepository()
    private val logger = FakeCrashLogger()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        recipes.recipes += recipe(id = RECIPE_ID, name = "Pasta", link = "https://example.com/pasta", note = "Boil")
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() =
        RecipeDetailsViewModelImpl(
            householdId = HOUSEHOLD_ID,
            recipeId = RECIPE_ID,
            getRecipe = GetRecipeUseCaseImpl(repository = recipes),
            crashLogger = logger,
        )

    private fun gateFetch(): CompletableDeferred<Unit> = CompletableDeferred<Unit>().also { recipes.getGates[HOUSEHOLD_ID] = it }

    private val pastaContent =
        Body.Content(
            recipe =
                PresentableRecipeDetails(
                    name = "Pasta",
                    link = PresentableRecipeDetails.Link(url = "https://example.com/pasta", label = "example.com/pasta"),
                    note = "Boil",
                    category = RecipeCategory.Savory,
                ),
        )

    @Test
    fun state_showsLoading_thenTheRecipeOfTheHousehold() =
        runTest {
            val gate = gateFetch()
            val viewModel = viewModel()

            assertThat(viewModel.state().value.body).isEqualTo(Body.Loading)

            gate.complete(Unit)

            assertThat(viewModel.state().value).isEqualTo(RecipeDetailsState(body = pastaContent))
            assertThat(recipes.getRecipeRequests).containsExactly(HOUSEHOLD_ID to RECIPE_ID)
        }

    @Test
    fun state_showsNotFound_whenTheRecipeIsMissing() =
        runTest {
            recipes.recipes.clear()

            val state = viewModel().state().value

            assertThat(state.body).isEqualTo(Body.NotFound)
        }

    @Test
    fun onScreenVisible_doesNotFetchAgain_whenTheScreenStartsForTheFirstTime() =
        runTest {
            val viewModel = viewModel()

            viewModel.onScreenVisible()

            assertThat(recipes.getRecipeRequests).hasSize(1)
        }

    @Test
    fun onScreenVisible_showsTheEditedRecipe_whenTheScreenIsShownAgain() =
        runTest {
            val viewModel = viewModel()
            viewModel.onScreenVisible()
            recipes.recipes[0] = recipe(id = RECIPE_ID, name = "Pasta al forno", link = null, note = "Bake")

            viewModel.onScreenVisible()

            assertThat(viewModel.state().value.body).isEqualTo(
                Body.Content(
                    recipe = PresentableRecipeDetails(
                        name = "Pasta al forno",
                        link = null,
                        note = "Bake",
                        category = RecipeCategory.Savory,
                    ),
                ),
            )
        }

    @Test
    fun onScreenVisible_showsNotFound_whenTheShownRecipeWasDeletedMeanwhile() =
        runTest {
            val viewModel = viewModel()
            viewModel.onScreenVisible()
            recipes.recipes.clear()

            viewModel.onScreenVisible()

            assertThat(viewModel.state().value.body).isEqualTo(Body.NotFound)
        }

    // region Error handling

    @Test
    fun fetchFailure_showsError_andRecordsIt_andRetryShowsLoadingThenTheRecipe() =
        runTest {
            val failure = IllegalStateException("fetch failed")
            recipes.getFailure = failure
            val viewModel = viewModel()

            assertThat(viewModel.state().value.body).isEqualTo(Body.Error)
            assertThat(
                logger.exceptions
                    .single()
                    .cause
                    ?.message,
            ).isEqualTo(failure.message)

            recipes.getFailure = null
            val retryFetch = gateFetch()
            viewModel.onRetry()

            assertThat(viewModel.state().value.body).isEqualTo(Body.Loading)

            retryFetch.complete(Unit)

            assertThat(viewModel.state().value.body).isEqualTo(pastaContent)
        }

    @Test
    fun onScreenVisible_keepsTheRecipe_andLogsIt_whenSilentFetchFails() =
        runTest {
            val failure = DataException(DataException.Reason.Unknown, "fetch failed")
            val viewModel = viewModel()
            viewModel.onScreenVisible()
            recipes.getFailure = failure

            viewModel.onScreenVisible()

            assertThat(viewModel.state().value).isEqualTo(RecipeDetailsState(body = pastaContent))
            assertThat(
                logger.exceptions
                    .single()
                    .cause
                    ?.message,
            ).isEqualTo(failure.message)
        }

    @Test
    fun onLinkOpenFailed_showsLinkOpenFailed_untilItIsShown_andLogsAWarningWithoutTheLink() =
        runTest {
            val link = "https://example.com/pasta"
            val viewModel = viewModel()

            viewModel.onLinkOpenFailed(IllegalArgumentException("No app can open $link"))

            assertThat(viewModel.state().value.snackbar).isEqualTo(RecipeDetailsState.Snackbar.LinkOpenFailed)
            assertThat(logger.warnings.single()).doesNotContain(link)
            assertThat(logger.exceptions).isEmpty()

            viewModel.onErrorShown()

            assertThat(viewModel.state().value.snackbar).isNull()
        }

    // endregion
}
