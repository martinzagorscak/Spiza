package com.mzagorscak.spiza.ui.screens.mealPlan

import androidx.lifecycle.viewModelScope
import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.crash.ExpectedErrors
import com.mzagorscak.spiza.crash.catchAndRecord
import com.mzagorscak.spiza.crash.recordError
import com.mzagorscak.spiza.domain.model.MealPlan
import com.mzagorscak.spiza.domain.model.MealPlanCalendar
import com.mzagorscak.spiza.domain.model.MealPlanPeriod
import com.mzagorscak.spiza.domain.model.PlanRecipeResult
import com.mzagorscak.spiza.domain.model.RecipeFilter
import com.mzagorscak.spiza.domain.usecase.AddRecipeToMealPlanUseCase
import com.mzagorscak.spiza.domain.usecase.DeletePastMealPlanEntriesUseCase
import com.mzagorscak.spiza.domain.usecase.FilterRecipesUseCase
import com.mzagorscak.spiza.domain.usecase.GetMealPlanDayLimitUseCase
import com.mzagorscak.spiza.domain.usecase.GetMealPlanPeriodUseCase
import com.mzagorscak.spiza.domain.usecase.MoveMealPlanEntryUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveDayChangesUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveHouseholdSelectionUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveMealPlanUseCase
import com.mzagorscak.spiza.domain.usecase.RemoveMealPlanEntryUseCase
import com.mzagorscak.spiza.ui.model.toPresentable
import com.mzagorscak.spiza.ui.model.toPresentableWeeks
import com.mzagorscak.spiza.ui.screens.common.launchSafely
import com.mzagorscak.spiza.ui.screens.mealPlan.MealPlanState.Body
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

private const val INITIAL_COUNT = 0

internal class MealPlanViewModelImpl(
    private val observeHouseholdSelection: ObserveHouseholdSelectionUseCase,
    private val getMealPlanPeriod: GetMealPlanPeriodUseCase,
    getMealPlanDayLimit: GetMealPlanDayLimitUseCase,
    private val observeDayChanges: ObserveDayChangesUseCase,
    private val observeMealPlan: ObserveMealPlanUseCase,
    private val addRecipeToMealPlan: AddRecipeToMealPlanUseCase,
    private val moveMealPlanEntry: MoveMealPlanEntryUseCase,
    private val removeMealPlanEntry: RemoveMealPlanEntryUseCase,
    private val deletePastMealPlanEntries: DeletePastMealPlanEntriesUseCase,
    private val filterRecipes: FilterRecipesUseCase,
    private val crashLogger: CrashLogger,
) : MealPlanViewModel() {
    private val state = MutableStateFlow(MealPlanState())
    private val retryTrigger = MutableStateFlow(INITIAL_COUNT)
    private val refreshTrigger = MutableStateFlow(INITIAL_COUNT)
    private val period = MutableStateFlow(getMealPlanPeriod())
    private val pickerInput = MutableStateFlow<PickerInput?>(null)
    private val maxRecipesPerDay = getMealPlanDayLimit()

    // The plan the user sees: drops and picks are checked against it (the day they were made on, its recipes).
    private var latest: Loaded.Plan? = null

    // Past entries are deleted once per household and week, not on every refresh.
    private var cleanedUp: Pair<String, LocalDate>? = null
    private var loggedUnknownRecipeIds: Set<String> = emptySet()

    // The screen starts right after it is opened, while the first load is already running: only later starts refresh.
    private var isFirstVisible = true

    init {
        combine(observeLoaded(), pickerInput) { loaded, picker -> render(loaded = loaded, picker = picker) }
            .launchIn(viewModelScope)
        followDayRollover()
    }

    override fun state(): StateFlow<MealPlanState> = state.asStateFlow()

    override fun onScreenVisible() {
        if (isFirstVisible) {
            isFirstVisible = false
            return
        }
        updatePeriod()
        refreshTrigger.update { it + 1 }
    }

    // Resubscribing re-emits the household, which observes its plan again: covers a failed household stream, a failed recipe
    // fetch and a failed plan listener.
    override fun onRetry() {
        state.update { it.copy(body = Body.Loading) }
        retryTrigger.update { it + 1 }
    }

    override fun onRecipeDropped(
        recipeId: String,
        date: LocalDate,
    ) {
        val loaded = latest ?: return
        launchPlanning(context = "Planning a recipe failed") {
            addRecipeToMealPlan(householdId = loaded.householdId, recipeId = recipeId, date = date, plan = loaded.plan)
        }
    }

    override fun onEntryDropped(
        entryId: String,
        date: LocalDate,
    ) {
        val loaded = latest ?: return
        launchPlanning(context = "Moving a meal plan entry failed") {
            moveMealPlanEntry(householdId = loaded.householdId, entryId = entryId, date = date, plan = loaded.plan)
        }
    }

    override fun onRemoveEntry(entryId: String) {
        val loaded = latest ?: return
        launchAction(context = "Removing a meal plan entry failed") {
            // PastDay is silent like Unchanged: a past day shows no remove button, so it only happens around midnight.
            removeMealPlanEntry(householdId = loaded.householdId, entryId = entryId, plan = loaded.plan)
        }
    }

    override fun onAddClick(date: LocalDate) {
        // A past day shows no add button; a stale click around midnight is ignored.
        if (MealPlanCalendar.isPast(date = date, today = period.value.today)) return
        pickerInput.value = PickerInput(date = date, query = "")
    }

    override fun onPickerQueryChange(query: String) {
        pickerInput.update { it?.copy(query = query) }
    }

    override fun onPickerRecipeClick(recipeId: String) {
        val input = pickerInput.value ?: return
        pickerInput.value = null
        onRecipeDropped(recipeId = recipeId, date = input.date)
    }

    override fun onPickerDismiss() {
        pickerInput.value = null
    }

    override fun onSnackbarShown() {
        state.update { it.copy(snackbar = null) }
    }

    // A household change (not a rename or a member change) shows the loader; a new week or a refresh observes the plan again
    // but keeps showing the current one until the new one arrives.
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeLoaded(): Flow<Loaded> =
        retryTrigger.flatMapLatest {
            observeHouseholdSelection()
                .map { it.current }
                .onEach { household -> state.update { it.copy(householdName = household?.name) } }
                .map { it?.id }
                .distinctUntilChanged()
                .flatMapLatest { householdId ->
                    // A picker belongs to a day of the previous household's plan.
                    pickerInput.value = null
                    if (householdId == null) {
                        flowOf(Loaded.NoHousehold)
                    } else {
                        combine(period, refreshTrigger) { currentPeriod, _ -> currentPeriod }
                            .flatMapLatest { currentPeriod -> observePlan(householdId = householdId, period = currentPeriod) }
                            .onStart { emit(Loaded.Loading) }
                    }
                }.catchAndRecord(crashLogger = crashLogger, context = "Meal plan stream failed") {
                    state.update { it.copy(householdName = null) }
                    emit(Loaded.Error)
                }
        }

    private fun observePlan(
        householdId: String,
        period: MealPlanPeriod,
    ): Flow<Loaded> {
        deletePastEntries(householdId = householdId, period = period)
        return observeMealPlan(householdId = householdId, period = period).map { plan ->
            logUnknownRecipes(householdId = householdId, plan = plan)
            plan.recipeRefreshFailure?.let { error ->
                // Not blocking: the plan is shown with the recipes known so far.
                crashLogger.recordError(
                    context = "Refetching recipes for the meal plan failed",
                    error = error,
                    expected = ExpectedErrors.streams,
                )
            }
            Loaded.Plan(householdId = householdId, plan = plan)
        }
    }

    // "Today" (and on Monday, the weeks) moves at local midnight also while the screen stays open. Re-armed after every day;
    // returning to the app after a sleep through midnight is covered by onScreenVisible.
    private fun followDayRollover() {
        observeDayChanges()
            .onEach { updatePeriod() }
            .catchAndRecord(crashLogger = crashLogger, context = "Meal plan day rollover failed")
            .launchIn(viewModelScope)
    }

    // A picker open for a day that has just become past (read-only) closes; a drag in progress onto or out of such a day is
    // rejected by the use case when it is dropped.
    private fun updatePeriod() {
        val newPeriod = getMealPlanPeriod()
        period.value = newPeriod
        pickerInput.update { input -> input?.takeIf { MealPlanCalendar.isPast(date = it.date, today = newPeriod.today).not() } }
    }

    // Best effort: a failure is only logged (launchSafely), the plan never shows past weeks anyway.
    private fun deletePastEntries(
        householdId: String,
        period: MealPlanPeriod,
    ) {
        val key = householdId to period.start
        if (cleanedUp == key) return
        cleanedUp = key
        launchSafely(crashLogger = crashLogger, context = "Deleting past meal plan entries failed") {
            deletePastMealPlanEntries(householdId = householdId, period = period)
        }
    }

    // Logged once per set of unknown recipes, not on every change of the plan.
    private fun logUnknownRecipes(
        householdId: String,
        plan: MealPlan,
    ) {
        if (plan.unknownRecipeIds.isEmpty() || plan.unknownRecipeIds == loggedUnknownRecipeIds) return
        loggedUnknownRecipeIds = plan.unknownRecipeIds
        crashLogger.logWarning(
            message = "Meal plan of household $householdId hides entries of unknown recipes ${plan.unknownRecipeIds}",
        )
    }

    private fun render(
        loaded: Loaded,
        picker: PickerInput?,
    ) {
        latest = loaded as? Loaded.Plan
        val body = when (loaded) {
            Loaded.Loading -> Body.Loading
            Loaded.Error -> Body.Error
            Loaded.NoHousehold -> Body.NoHousehold
            is Loaded.Plan ->
                Body.Content(
                    householdId = loaded.householdId,
                    weeks = loaded.plan.toPresentableWeeks(maxRecipesPerDay = maxRecipesPerDay),
                    recipes = loaded.plan.recipes.map { it.toPresentable() },
                    maxRecipesPerDay = maxRecipesPerDay,
                )
        }
        state.update { it.copy(body = body, picker = picker?.toPicker(loaded)) }
    }

    // Closed while there is no plan, or when its day is no longer shown (a new week started).
    private fun PickerInput.toPicker(loaded: Loaded): MealPlanState.Picker? {
        val plan = (loaded as? Loaded.Plan)?.plan ?: return null
        if (MealPlanCalendar.isPast(date = date, today = plan.period.today)) return null
        val day = plan.day(date) ?: return null
        val plannedIds = day.recipes.mapTo(HashSet()) { it.recipe.id }
        return MealPlanState.Picker(
            date = date,
            query = query,
            recipes = filterRecipes(recipes = plan.recipes, filter = RecipeFilter(query = query)).map {
                MealPlanState.PickerRecipe(recipe = it.toPresentable(), isPlanned = it.id in plannedIds)
            },
        )
    }

    private fun launchPlanning(
        context: String,
        plan: suspend () -> PlanRecipeResult,
    ) = launchAction(context = context) {
        when (val result = plan()) {
            PlanRecipeResult.AlreadyPlanned -> showSnackbar(MealPlanState.Snackbar.AlreadyPlanned)
            is PlanRecipeResult.LimitReached -> showSnackbar(MealPlanState.Snackbar.LimitReached(limit = result.limit))
            // PastDay is silent like Unchanged: past days are never offered as targets, so it only happens when a drag or a pick
            // crosses midnight, and the dimmed day already shows why nothing changed.
            PlanRecipeResult.Planned, PlanRecipeResult.NotSignedIn, PlanRecipeResult.Unchanged, PlanRecipeResult.PastDay -> Unit
        }
    }

    private fun launchAction(
        context: String,
        block: suspend () -> Unit,
    ) = launchSafely(
        crashLogger = crashLogger,
        context = context,
        onError = { showSnackbar(MealPlanState.Snackbar.WriteFailed) },
    ) { block() }

    private fun showSnackbar(snackbar: MealPlanState.Snackbar) {
        state.update { it.copy(snackbar = snackbar) }
    }

    private data class PickerInput(
        val date: LocalDate,
        val query: String,
    )

    /** What is observed, before it is presented. */
    private sealed interface Loaded {
        data object Loading : Loaded

        data object Error : Loaded

        data object NoHousehold : Loaded

        data class Plan(
            val householdId: String,
            val plan: MealPlan,
        ) : Loaded
    }
}
