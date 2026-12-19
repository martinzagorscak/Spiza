package com.mzagorscak.spiza.ui.screens.mealPlan

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.domain.constraints.ConstraintsManagerImpl
import com.mzagorscak.spiza.domain.model.PlanRecipeResult
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.domain.usecase.AddRecipeToMealPlanUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.DeletePastMealPlanEntriesUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.FilterRecipesUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetMealPlanDayLimitUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetMealPlanPeriodUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.MoveMealPlanEntryUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveDayChangesUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveHouseholdSelectionUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveMealPlanUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.RemoveMealPlanEntryUseCaseImpl
import com.mzagorscak.spiza.fakes.FakeCrashLogger
import com.mzagorscak.spiza.fakes.FakeDateProvider
import com.mzagorscak.spiza.fakes.FakeHouseholdRepository
import com.mzagorscak.spiza.fakes.FakeMealPlanRepository
import com.mzagorscak.spiza.fakes.FakeRecipeRepository
import com.mzagorscak.spiza.fakes.FakeSettingsRepository
import com.mzagorscak.spiza.fakes.household
import com.mzagorscak.spiza.fakes.mealPlanEntry
import com.mzagorscak.spiza.fakes.recipe
import com.mzagorscak.spiza.ui.model.PresentableMealPlanDay
import com.mzagorscak.spiza.ui.model.PresentablePlannedRecipe
import com.mzagorscak.spiza.ui.screens.mealPlan.MealPlanState.Body
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private const val HOUSEHOLD_ID = "household-1"
private const val OTHER_HOUSEHOLD_ID = "household-2"

@OptIn(ExperimentalCoroutinesApi::class)
class MealPlanViewModelImplTest {
    private val households = FakeHouseholdRepository()
    private val settings = FakeSettingsRepository()
    private val recipes = FakeRecipeRepository()
    private val mealPlans = FakeMealPlanRepository()
    private val dateProvider = FakeDateProvider(today = LocalDate(2026, 12, 22))
    private val logger = FakeCrashLogger()

    private val monday = LocalDate(2026, 12, 21)
    private val tuesday = LocalDate(2026, 12, 22)
    private val friday = LocalDate(2026, 12, 25)
    private val nextMonday = LocalDate(2026, 12, 28)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        households.households.value = listOf(household(id = HOUSEHOLD_ID, name = "Home"))
        recipes.recipes += listOf(recipe(id = "soup", name = "Soup"), recipe(id = "cake", name = "Cake", category = RecipeCategory.Sweet))
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() =
        MealPlanViewModelImpl(
            observeHouseholdSelection = ObserveHouseholdSelectionUseCaseImpl(households, settings),
            getMealPlanPeriod = GetMealPlanPeriodUseCaseImpl(dateProvider = dateProvider),
            getMealPlanDayLimit = GetMealPlanDayLimitUseCaseImpl(constraintsManager = ConstraintsManagerImpl),
            observeDayChanges = ObserveDayChangesUseCaseImpl(dateProvider = dateProvider),
            observeMealPlan = ObserveMealPlanUseCaseImpl(mealPlanRepository = mealPlans, recipeRepository = recipes),
            addRecipeToMealPlan = AddRecipeToMealPlanUseCaseImpl(repository = mealPlans, dateProvider = dateProvider),
            moveMealPlanEntry = MoveMealPlanEntryUseCaseImpl(repository = mealPlans, dateProvider = dateProvider),
            removeMealPlanEntry = RemoveMealPlanEntryUseCaseImpl(repository = mealPlans, dateProvider = dateProvider),
            deletePastMealPlanEntries = DeletePastMealPlanEntriesUseCaseImpl(repository = mealPlans),
            filterRecipes = FilterRecipesUseCaseImpl(),
            crashLogger = logger,
        )

    private fun MealPlanState.content() = body as Body.Content

    private fun MealPlanState.day(date: LocalDate): PresentableMealPlanDay = content().weeks.flatMap { it.days }.first { it.date == date }

    private fun MealPlanState.recipeIdsOn(date: LocalDate) = day(date).recipes.map { it.recipeId }

    @Test
    fun state_showsTheCurrentAndNextWeekOfTheHouseholdsPlan_andItsRecipesAlphabetically() =
        runTest {
            mealPlans.entries.value = listOf(mealPlanEntry(id = "entry-1", recipeId = "soup", date = friday))

            val state = viewModel().state().value

            assertThat(state.householdName).isEqualTo("Home")
            val content = state.content()
            assertThat(content.householdId).isEqualTo(HOUSEHOLD_ID)
            assertThat(content.maxRecipesPerDay).isEqualTo(ConstraintsManagerImpl.maxRecipesPerMealPlanDay)
            assertThat(content.weeks.map { it.start }).containsExactly(monday, nextMonday)
            assertThat(content.weeks.map { it.isCurrentWeek }).containsExactly(true, false)
            assertThat(content.recipes.map { it.name }).containsExactly("Cake", "Soup")
            assertThat(state.day(friday).recipes).containsExactly(
                PresentablePlannedRecipe(entryId = "entry-1", recipeId = "soup", name = "Soup", category = RecipeCategory.Savory),
            )
            assertThat(state.day(tuesday).isToday).isTrue()
            assertThat(state.day(monday).isPast).isTrue()
        }

    @Test
    fun state_marksADayFull_atTheLimit() =
        runTest {
            val limit = ConstraintsManagerImpl.maxRecipesPerMealPlanDay
            recipes.recipes += List(limit) { recipe(id = "r$it") }
            mealPlans.entries.value = List(limit) { mealPlanEntry(id = "e$it", recipeId = "r$it", date = friday) }

            val state = viewModel().state().value

            assertThat(state.day(friday).isFull).isTrue()
            assertThat(state.day(tuesday).isFull).isEqualTo(false)
        }

    @Test
    fun state_showsNoHousehold_whenTheUserHasNone() =
        runTest {
            households.households.value = emptyList()

            assertThat(viewModel().state().value.body).isEqualTo(Body.NoHousehold)
        }

    @Test
    fun init_deletesTheEntriesBeforeTheWeekBeforeTheCurrentOne() =
        runTest {
            viewModel()

            assertThat(mealPlans.deletedBefore).containsExactly(HOUSEHOLD_ID to LocalDate(2026, 12, 14))
        }

    @Test
    fun householdSwitch_showsTheLoader_andClosesThePicker() =
        runTest {
            households.households.value =
                listOf(household(id = HOUSEHOLD_ID, name = "Home"), household(id = OTHER_HOUSEHOLD_ID, name = "Cottage"))
            val viewModel = viewModel()
            viewModel.onAddClick(date = friday)
            recipes.getGates[OTHER_HOUSEHOLD_ID] = CompletableDeferred()

            settings.selectedId.value = OTHER_HOUSEHOLD_ID

            val state = viewModel.state().value
            assertThat(state.householdName).isEqualTo("Cottage")
            assertThat(state.body).isEqualTo(Body.Loading)
            assertThat(state.picker).isNull()
        }

    @Test
    fun dayRollover_movesToday_atLocalMidnight_whileTheScreenStaysOpen() =
        runTest {
            dateProvider.today = LocalDate(2026, 12, 27)
            val viewModel = viewModel()
            assertThat(
                viewModel
                    .state()
                    .value
                    .content()
                    .weeks
                    .map { it.start },
            ).containsExactly(monday, nextMonday)

            dateProvider.startNewDay(nextMonday)

            assertThat(
                viewModel
                    .state()
                    .value
                    .content()
                    .weeks
                    .map { it.start },
            ).containsExactly(nextMonday, LocalDate(2027, 1, 4))
            assertThat(
                viewModel
                    .state()
                    .value
                    .day(nextMonday)
                    .isToday,
            ).isTrue()
        }

    @Test
    fun onRecipeDropped_plansTheRecipeOnThatDay() =
        runTest {
            val viewModel = viewModel()

            viewModel.onRecipeDropped(recipeId = "cake", date = friday)

            assertThat(mealPlans.addedEntries.map { it.householdId to it.id }).containsExactly(HOUSEHOLD_ID to "cake")
            assertThat(viewModel.state().value.recipeIdsOn(friday)).containsExactly("cake")
            assertThat(viewModel.state().value.snackbar).isNull()
        }

    @Test
    fun onRecipeDropped_showsAShortMessageAndDoesNotWrite_whenTheDayAlreadyHasTheRecipe() =
        runTest {
            mealPlans.entries.value = listOf(mealPlanEntry(id = "entry-1", recipeId = "soup", date = friday))
            val viewModel = viewModel()

            viewModel.onRecipeDropped(recipeId = "soup", date = friday)

            assertThat(mealPlans.addedEntries).isEmpty()
            assertThat(viewModel.state().value.snackbar).isEqualTo(MealPlanState.Snackbar.AlreadyPlanned)
        }

    @Test
    fun onRecipeDropped_showsTheLimit_whenTheDayIsFull() =
        runTest {
            mealPlans.planResult = PlanRecipeResult.LimitReached(limit = 5)
            val viewModel = viewModel()

            viewModel.onRecipeDropped(recipeId = "soup", date = friday)

            assertThat(viewModel.state().value.snackbar).isEqualTo(MealPlanState.Snackbar.LimitReached(limit = 5))
        }

    @Test
    fun onSnackbarShown_clearsTheMessage() =
        runTest {
            mealPlans.entries.value = listOf(mealPlanEntry(id = "entry-1", recipeId = "soup", date = friday))
            val viewModel = viewModel()
            viewModel.onRecipeDropped(recipeId = "soup", date = friday)

            viewModel.onSnackbarShown()

            assertThat(viewModel.state().value.snackbar).isNull()
        }

    @Test
    fun onEntryDropped_movesThePlannedRecipeToTheOtherDay() =
        runTest {
            mealPlans.entries.value = listOf(mealPlanEntry(id = "entry-1", recipeId = "soup", date = friday))
            val viewModel = viewModel()

            viewModel.onEntryDropped(entryId = "entry-1", date = nextMonday)

            assertThat(mealPlans.movedEntries.map { it.id to it.date }).containsExactly("entry-1" to nextMonday)
            assertThat(viewModel.state().value.recipeIdsOn(friday)).isEmpty()
            assertThat(viewModel.state().value.recipeIdsOn(nextMonday)).containsExactly("soup")
        }

    @Test
    fun onRemoveEntry_removesThePlannedRecipe() =
        runTest {
            mealPlans.entries.value = listOf(mealPlanEntry(id = "entry-1", recipeId = "soup", date = friday))
            val viewModel = viewModel()

            viewModel.onRemoveEntry(entryId = "entry-1")

            assertThat(mealPlans.removedEntries).containsExactly(HOUSEHOLD_ID to "entry-1")
            assertThat(viewModel.state().value.recipeIdsOn(friday)).isEmpty()
        }

    @Test
    fun onAddClick_opensThePickerWithEveryRecipe_markingTheOnesOnThatDay() =
        runTest {
            mealPlans.entries.value = listOf(mealPlanEntry(id = "entry-1", recipeId = "soup", date = friday))
            val viewModel = viewModel()

            viewModel.onAddClick(date = friday)

            val picker = viewModel.state().value.picker
            assertThat(picker?.date).isEqualTo(friday)
            assertThat(picker?.recipes?.map { it.recipe.name to it.isPlanned }).isEqualTo(listOf("Cake" to false, "Soup" to true))
        }

    @Test
    fun onPickerQueryChange_narrowsThePickersRecipes() =
        runTest {
            val viewModel = viewModel()
            viewModel.onAddClick(date = friday)

            viewModel.onPickerQueryChange(" so")

            assertThat(
                viewModel
                    .state()
                    .value.picker
                    ?.recipes
                    ?.map { it.recipe.name },
            ).isEqualTo(listOf("Soup"))
        }

    @Test
    fun onPickerRecipeClick_plansTheRecipeOnThePickersDay_andClosesIt() =
        runTest {
            val viewModel = viewModel()
            viewModel.onAddClick(date = friday)

            viewModel.onPickerRecipeClick(recipeId = "cake")

            assertThat(viewModel.state().value.picker).isNull()
            assertThat(viewModel.state().value.recipeIdsOn(friday)).containsExactly("cake")
        }

    @Test
    fun onPickerDismiss_closesThePicker() =
        runTest {
            val viewModel = viewModel()
            viewModel.onAddClick(date = friday)

            viewModel.onPickerDismiss()

            assertThat(viewModel.state().value.picker).isNull()
        }

    @Test
    fun onScreenVisible_fetchesTheRecipesAgain_onlyWhenReturningToTheScreen() =
        runTest {
            val viewModel = viewModel()
            viewModel.onScreenVisible()
            assertThat(recipes.getRecipesRequests).hasSize(1)

            recipes.recipes[0] = recipe(id = "soup", name = "Fish soup")
            mealPlans.entries.value = listOf(mealPlanEntry(id = "entry-1", recipeId = "soup", date = friday))
            viewModel.onScreenVisible()

            assertThat(recipes.getRecipesRequests).hasSize(2)
            assertThat(
                viewModel
                    .state()
                    .value
                    .day(friday)
                    .recipes
                    .map { it.name },
            ).containsExactly("Fish soup")
        }

    @Test
    fun onScreenVisible_movesOnToTheNewWeek_andDeletesTheWeekThatEnded() =
        runTest {
            val viewModel = viewModel()
            viewModel.onScreenVisible()

            dateProvider.today = LocalDate(2026, 12, 29)
            viewModel.onScreenVisible()

            assertThat(
                viewModel
                    .state()
                    .value
                    .content()
                    .weeks
                    .map { it.start },
            ).containsExactly(nextMonday, LocalDate(2027, 1, 4))
            assertThat(mealPlans.deletedBefore).containsExactly(HOUSEHOLD_ID to LocalDate(2026, 12, 14), HOUSEHOLD_ID to monday)
        }

    @Test
    fun dayRollover_closesThePicker_whenItsDayBecomesPast() =
        runTest {
            val viewModel = viewModel()
            viewModel.onAddClick(date = tuesday)
            assertThat(
                viewModel
                    .state()
                    .value.picker
                    ?.date,
            ).isEqualTo(tuesday)

            dateProvider.startNewDay(LocalDate(2026, 12, 23))

            assertThat(viewModel.state().value.picker).isNull()
            assertThat(
                viewModel
                    .state()
                    .value
                    .day(tuesday)
                    .isPast,
            ).isTrue()
        }

    @Test
    fun dayRollover_keepsThePicker_ofADayThatIsNotPast() =
        runTest {
            val viewModel = viewModel()
            viewModel.onAddClick(date = friday)

            dateProvider.startNewDay(LocalDate(2026, 12, 23))

            assertThat(
                viewModel
                    .state()
                    .value.picker
                    ?.date,
            ).isEqualTo(friday)
        }

    @Test
    fun onAddClick_doesNotOpenThePicker_forAPastDay() =
        runTest {
            val viewModel = viewModel()

            viewModel.onAddClick(date = monday)

            assertThat(viewModel.state().value.picker).isNull()
        }

    @Test
    fun onRemoveEntry_keepsARecipeOfAPastDay_silently() =
        runTest {
            mealPlans.entries.value = listOf(mealPlanEntry(id = "entry-1", recipeId = "soup", date = monday))
            val viewModel = viewModel()

            viewModel.onRemoveEntry(entryId = "entry-1")

            assertThat(mealPlans.removedEntries).isEmpty()
            assertThat(viewModel.state().value.recipeIdsOn(monday)).containsExactly("soup")
            assertThat(viewModel.state().value.snackbar).isNull()
        }

    // region Error handling

    @Test
    fun state_showsAnErrorAndRecordsIt_whenThePlanListenerFails() =
        runTest {
            val failure = DataException(DataException.Reason.Unknown, "listen failed")
            mealPlans.observeFailure = failure

            val viewModel = viewModel()

            assertThat(viewModel.state().value.body).isEqualTo(Body.Error)
            assertThat(
                logger.exceptions
                    .single()
                    .cause
                    ?.message,
            ).isEqualTo(failure.message)
        }

    @Test
    fun onRetry_showsThePlan_afterAFailure() =
        runTest {
            mealPlans.observeFailure = DataException(DataException.Reason.Offline, "offline")
            val viewModel = viewModel()
            mealPlans.observeFailure = null

            viewModel.onRetry()

            assertThat(viewModel.state().value.body).isInstanceOf<Body.Content>()
            assertThat(viewModel.state().value.householdName).isEqualTo("Home")
        }

    @Test
    fun state_showsAnError_whenTheRecipesCanNotBeFetched() =
        runTest {
            recipes.getFailure = DataException(DataException.Reason.Unknown, "fetch failed")

            assertThat(viewModel().state().value.body).isEqualTo(Body.Error)
        }

    @Test
    fun state_keepsThePlan_andRecordsIt_whenRefetchingTheRecipesFails() =
        runTest {
            val viewModel = viewModel()
            val failure = DataException(DataException.Reason.Unknown, "fetch failed")
            recipes.getFailure = failure

            mealPlans.entries.value = listOf(
                mealPlanEntry(id = "entry-1", recipeId = "soup", date = friday),
                mealPlanEntry(id = "entry-2", recipeId = "new", date = friday),
            )

            assertThat(viewModel.state().value.recipeIdsOn(friday)).containsExactly("soup")
            assertThat(
                logger.exceptions
                    .single()
                    .cause
                    ?.message,
            ).isEqualTo(failure.message)
        }

    @Test
    fun state_hidesEntriesOfUnknownRecipes_andLogsThemOnce() =
        runTest {
            mealPlans.entries.value = listOf(mealPlanEntry(id = "entry-1", recipeId = "deleted", date = friday))
            val viewModel = viewModel()

            mealPlans.entries.value += mealPlanEntry(id = "entry-2", recipeId = "soup", date = friday)

            assertThat(viewModel.state().value.recipeIdsOn(friday)).containsExactly("soup")
            assertThat(logger.warnings).hasSize(1)
        }

    @Test
    fun onRecipeDropped_showsAGenericErrorAndRecordsIt_whenTheWriteFails() =
        runTest {
            val failure = DataException(DataException.Reason.PermissionDenied, "denied")
            mealPlans.writeFailure = failure
            val viewModel = viewModel()

            viewModel.onRecipeDropped(recipeId = "soup", date = friday)

            assertThat(viewModel.state().value.snackbar).isEqualTo(MealPlanState.Snackbar.WriteFailed)
            assertThat(
                logger.exceptions
                    .single()
                    .cause
                    ?.message,
            ).isEqualTo(failure.message)
        }

    @Test
    fun onRemoveEntry_showsAGenericError_whenTheWriteFails() =
        runTest {
            mealPlans.entries.value = listOf(mealPlanEntry(id = "entry-1", recipeId = "soup", date = friday))
            mealPlans.writeFailure = DataException(DataException.Reason.Unknown, "failed")
            val viewModel = viewModel()

            viewModel.onRemoveEntry(entryId = "entry-1")

            assertThat(viewModel.state().value.snackbar).isEqualTo(MealPlanState.Snackbar.WriteFailed)
            assertThat(viewModel.state().value.recipeIdsOn(friday)).containsExactly("soup")
        }

    @Test
    fun init_onlyLogsAFailedCleanup_andStillShowsThePlan() =
        runTest {
            val failure = DataException(DataException.Reason.Unknown, "batch failed")
            mealPlans.deleteEntriesBeforeFailure = failure

            val state = viewModel().state().value

            assertThat(state.body).isInstanceOf<Body.Content>()
            assertThat(state.snackbar).isNull()
            assertThat(
                logger.exceptions
                    .single()
                    .cause
                    ?.message,
            ).isEqualTo(failure.message)
        }

    // endregion
}
