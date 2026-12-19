package com.mzagorscak.spiza.ui.screens.recipes

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.domain.usecase.FilterRecipesUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetRecipesUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveHouseholdSelectionUseCaseImpl
import com.mzagorscak.spiza.fakes.FakeCrashLogger
import com.mzagorscak.spiza.fakes.FakeHouseholdRepository
import com.mzagorscak.spiza.fakes.FakeRecipeRepository
import com.mzagorscak.spiza.fakes.FakeSettingsRepository
import com.mzagorscak.spiza.fakes.household
import com.mzagorscak.spiza.fakes.recipe
import com.mzagorscak.spiza.ui.model.PresentableRecipe
import com.mzagorscak.spiza.ui.screens.recipes.RecipesState.Body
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
private const val OTHER_HOUSEHOLD_ID = "household-2"

@OptIn(ExperimentalCoroutinesApi::class)
class RecipesViewModelImplTest {
    private val households = FakeHouseholdRepository()
    private val settings = FakeSettingsRepository()
    private val recipes = FakeRecipeRepository()
    private val logger = FakeCrashLogger()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        households.households.value = listOf(household(id = HOUSEHOLD_ID, name = "Home"))
        recipes.recipes += recipe(id = "pasta", name = "Pasta")
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() =
        RecipesViewModelImpl(
            observeHouseholdSelection = ObserveHouseholdSelectionUseCaseImpl(households, settings),
            getRecipes = GetRecipesUseCaseImpl(repository = recipes),
            filterRecipes = FilterRecipesUseCaseImpl(),
            crashLogger = logger,
        )

    /** The next fetch of [householdId] waits until the returned gate is completed. */
    private fun gateFetch(householdId: String = HOUSEHOLD_ID): CompletableDeferred<Unit> =
        CompletableDeferred<Unit>().also { recipes.getGates[householdId] = it }

    private fun content(vararg names: String) =
        Body.Content(
            householdId = HOUSEHOLD_ID,
            recipes = names.map {
                PresentableRecipe(id = it.lowercase(), name = it, notePreview = "note", link = null, category = RecipeCategory.Savory)
            },
        )

    private fun RecipesState.recipeNames() = (body as Body.Content).recipes.map { it.name }

    @Test
    fun state_showsLoading_thenTheHouseholdsRecipesAlphabetically() =
        runTest {
            recipes.recipes.clear()
            recipes.recipes +=
                listOf(
                    recipe(id = "soup", name = "Soup", link = "https://example.com/soup", note = null),
                    recipe(id = "cake", name = "Cake", category = RecipeCategory.Sweet),
                )
            val gate = gateFetch()
            val viewModel = viewModel()

            assertThat(viewModel.state().value).isEqualTo(RecipesState(householdName = "Home", body = Body.Loading))

            gate.complete(Unit)

            assertThat(viewModel.state().value).isEqualTo(
                RecipesState(
                    householdName = "Home",
                    body =
                        Body.Content(
                            householdId = HOUSEHOLD_ID,
                            recipes =
                                listOf(
                                    PresentableRecipe(
                                        id = "cake",
                                        name = "Cake",
                                        notePreview = "note",
                                        link = null,
                                        category = RecipeCategory.Sweet,
                                    ),
                                    PresentableRecipe(
                                        id = "soup",
                                        name = "Soup",
                                        notePreview = null,
                                        link = "https://example.com/soup",
                                        category = RecipeCategory.Savory,
                                    ),
                                ),
                        ),
                ),
            )
            assertThat(recipes.getRecipesRequests).containsExactly(HOUSEHOLD_ID)
        }

    @Test
    fun state_showsEmpty_withTheHousehold_whenItHasNoRecipes() =
        runTest {
            recipes.recipes.clear()

            val state = viewModel().state().value

            assertThat(state.body).isEqualTo(Body.Empty(householdId = HOUSEHOLD_ID))
        }

    @Test
    fun state_showsNoHousehold_withoutFetching_whenUserHasNoHousehold() =
        runTest {
            households.households.value = emptyList()

            val state = viewModel().state().value

            assertThat(state).isEqualTo(RecipesState(householdName = null, body = Body.NoHousehold))
            assertThat(recipes.getRecipesRequests).isEmpty()
        }

    @Test
    fun householdChange_showsTheNewHouseholdsRecipes_andASlowFetchOfTheOldOneNeverOverwritesThem() =
        runTest {
            households.households.value =
                listOf(household(id = HOUSEHOLD_ID, name = "Home"), household(id = OTHER_HOUSEHOLD_ID, name = "Cottage"))
            val oldFetch = gateFetch(HOUSEHOLD_ID)
            val viewModel = viewModel()

            settings.selectedId.value = OTHER_HOUSEHOLD_ID
            oldFetch.complete(Unit)

            assertThat(viewModel.state().value).isEqualTo(
                RecipesState(
                    householdName = "Cottage",
                    body = content("Pasta").copy(householdId = OTHER_HOUSEHOLD_ID),
                ),
            )
            assertThat(recipes.getRecipesRequests).containsExactly(HOUSEHOLD_ID, OTHER_HOUSEHOLD_ID)
        }

    @Test
    fun householdRename_updatesTheName_withoutFetchingAgain() =
        runTest {
            val viewModel = viewModel()

            households.households.value = listOf(household(id = HOUSEHOLD_ID, name = "Renamed"))

            assertThat(viewModel.state().value).isEqualTo(RecipesState(householdName = "Renamed", body = content("Pasta")))
            assertThat(recipes.getRecipesRequests).containsExactly(HOUSEHOLD_ID)
        }

    @Test
    fun onScreenVisible_doesNotFetchAgain_whenTheScreenStartsForTheFirstTime() =
        runTest {
            val viewModel = viewModel()

            viewModel.onScreenVisible()

            assertThat(recipes.getRecipesRequests).containsExactly(HOUSEHOLD_ID)
        }

    @Test
    fun onScreenVisible_fetchesAgainSilently_whenTheScreenIsShownAgain() =
        runTest {
            val viewModel = viewModel()
            viewModel.onScreenVisible()
            recipes.recipes += recipe(id = "cake", name = "Cake")
            val refetch = gateFetch()

            viewModel.onScreenVisible()

            // While fetching, the shown list stays without a loader or a refresh indicator.
            assertThat(viewModel.state().value).isEqualTo(RecipesState(householdName = "Home", body = content("Pasta")))

            refetch.complete(Unit)

            assertThat(viewModel.state().value).isEqualTo(RecipesState(householdName = "Home", body = content("Cake", "Pasta")))
            assertThat(recipes.getRecipesRequests).containsExactly(HOUSEHOLD_ID, HOUSEHOLD_ID)
        }

    @Test
    fun onRefresh_showsTheRefreshIndicator_untilTheNewRecipesAreShown() =
        runTest {
            val viewModel = viewModel()
            recipes.recipes += recipe(id = "cake", name = "Cake")
            val refetch = gateFetch()

            viewModel.onRefresh()

            assertThat(viewModel.state().value.isRefreshing).isTrue()
            assertThat(viewModel.state().value.body).isEqualTo(content("Pasta"))

            refetch.complete(Unit)

            assertThat(viewModel.state().value).isEqualTo(RecipesState(householdName = "Home", body = content("Cake", "Pasta")))
        }

    @Test
    fun onQueryChange_showsOnlyRecipesWhoseNameMatches_andKeepsTheQueryAsTyped() =
        runTest {
            recipes.recipes += listOf(recipe(id = "pancakes", name = "Pancakes"), recipe(id = "soup", name = "Soup"))
            val viewModel = viewModel()

            viewModel.onQueryChange(" PAN ")

            assertThat(viewModel.state().value).isEqualTo(
                RecipesState(householdName = "Home", query = " PAN ", body = content("Pancakes")),
            )
            assertThat(recipes.getRecipesRequests).containsExactly(HOUSEHOLD_ID)
        }

    @Test
    fun onCategoryFilterChange_combinesWithTheSearch_andAllShowsEveryCategoryAgain() =
        runTest {
            recipes.recipes +=
                listOf(
                    recipe(id = "pancakes", name = "Pancakes", category = RecipeCategory.Sweet),
                    recipe(id = "cake", name = "Cake", category = RecipeCategory.Sweet),
                )
            val viewModel = viewModel()
            viewModel.onQueryChange("pa")

            viewModel.onCategoryFilterChange(RecipeCategory.Sweet)

            assertThat(viewModel.state().value.categoryFilter).isEqualTo(RecipeCategory.Sweet)
            assertThat(viewModel.state().value.recipeNames()).containsExactly("Pancakes")

            viewModel.onCategoryFilterChange(null)

            assertThat(viewModel.state().value.categoryFilter).isNull()
            assertThat(viewModel.state().value.recipeNames()).containsExactly("Pancakes", "Pasta")
        }

    @Test
    fun householdChange_clearsTheSearchAndTheCategory() =
        runTest {
            households.households.value =
                listOf(household(id = HOUSEHOLD_ID, name = "Home"), household(id = OTHER_HOUSEHOLD_ID, name = "Cottage"))
            val viewModel = viewModel()
            viewModel.onQueryChange("pas")
            viewModel.onCategoryFilterChange(RecipeCategory.Savory)

            settings.selectedId.value = OTHER_HOUSEHOLD_ID

            assertThat(viewModel.state().value).isEqualTo(
                RecipesState(householdName = "Cottage", body = content("Pasta").copy(householdId = OTHER_HOUSEHOLD_ID)),
            )
        }

    // A retry re-emits the same household: what the user typed stays.
    @Test
    fun householdRename_keepsTheSearchAndTheCategory() =
        runTest {
            val viewModel = viewModel()
            viewModel.onQueryChange("pas")
            viewModel.onCategoryFilterChange(RecipeCategory.Savory)

            households.households.value = listOf(household(id = HOUSEHOLD_ID, name = "Renamed"))

            assertThat(viewModel.state().value.query).isEqualTo("pas")
            assertThat(viewModel.state().value.categoryFilter).isEqualTo(RecipeCategory.Savory)
        }

    @Test
    fun filters_showNoResults_insteadOfEmpty_whenNoRecipeMatches() =
        runTest {
            val viewModel = viewModel()

            viewModel.onCategoryFilterChange(RecipeCategory.Sweet)

            assertThat(viewModel.state().value.body).isEqualTo(Body.Content(householdId = HOUSEHOLD_ID, recipes = emptyList()))
        }

    @Test
    fun filters_stayApplied_toTheRecipesOfARefresh() =
        runTest {
            val viewModel = viewModel()
            viewModel.onCategoryFilterChange(RecipeCategory.Savory)
            recipes.recipes +=
                listOf(recipe(id = "cake", name = "Cake", category = RecipeCategory.Sweet), recipe(id = "soup", name = "Soup"))

            viewModel.onRefresh()

            assertThat(viewModel.state().value.recipeNames()).containsExactly("Pasta", "Soup")
            assertThat(viewModel.state().value.isRefreshing).isFalse()
        }

    // region Error handling

    @Test
    fun firstFetchFailure_showsError_andRecordsIt_andRetryShowsLoadingThenTheRecipes() =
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

            assertThat(viewModel.state().value).isEqualTo(RecipesState(householdName = "Home", body = content("Pasta")))
        }

    @Test
    fun onRefresh_keepsTheList_andShowsRefreshFailed_untilItIsShown_whenFetchFails() =
        runTest {
            val failure = IllegalStateException("fetch failed")
            val viewModel = viewModel()
            recipes.getFailure = failure

            viewModel.onRefresh()

            assertThat(viewModel.state().value).isEqualTo(
                RecipesState(householdName = "Home", body = content("Pasta"), snackbar = RecipesState.Snackbar.RefreshFailed),
            )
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
    fun onScreenVisible_keepsTheList_withoutSnackbar_andLogsAsExpected_whenSilentFetchIsDenied() =
        runTest {
            val viewModel = viewModel()
            viewModel.onScreenVisible()
            // Removed from the household meanwhile: the fetch is denied, which is expected like for a listener.
            recipes.getFailure = DataException(DataException.Reason.PermissionDenied, "denied")

            viewModel.onScreenVisible()

            assertThat(viewModel.state().value).isEqualTo(RecipesState(householdName = "Home", body = content("Pasta")))
            assertThat(logger.warnings).hasSize(1)
            assertThat(logger.exceptions).isEmpty()
        }

    @Test
    fun householdStreamFailure_showsError_withoutHouseholdName_andRetryRecovers() =
        runTest {
            households.householdsFailure = DataException(DataException.Reason.Unknown, "listener failed")
            val viewModel = viewModel()

            assertThat(viewModel.state().value).isEqualTo(RecipesState(householdName = null, body = Body.Error))
            assertThat(logger.exceptions).hasSize(1)

            households.householdsFailure = null
            viewModel.onRetry()

            assertThat(viewModel.state().value).isEqualTo(RecipesState(householdName = "Home", body = content("Pasta")))
        }

    @Test
    fun onLinkOpenFailed_showsLinkOpenFailed_andLogsAWarningWithoutTheLink() =
        runTest {
            val link = "https://example.com/secret-recipe"
            val viewModel = viewModel()

            viewModel.onLinkOpenFailed(IllegalArgumentException("No app can open $link"))

            assertThat(viewModel.state().value.snackbar).isEqualTo(RecipesState.Snackbar.LinkOpenFailed)
            assertThat(logger.warnings.single()).doesNotContain(link)
            assertThat(logger.exceptions).isEmpty()
        }

    // endregion
}
