package com.mzagorscak.spiza.domain.usecase

import com.mzagorscak.spiza.domain.constraints.ConstraintsManager
import com.mzagorscak.spiza.domain.model.MealPlan
import com.mzagorscak.spiza.domain.model.MealPlanCalendar
import com.mzagorscak.spiza.domain.model.MealPlanJoining
import com.mzagorscak.spiza.domain.model.MealPlanPeriod
import com.mzagorscak.spiza.domain.model.PlanRecipeResult
import com.mzagorscak.spiza.domain.model.Recipe
import com.mzagorscak.spiza.domain.model.RecipeOrdering
import com.mzagorscak.spiza.domain.model.RemovePlannedRecipeResult
import com.mzagorscak.spiza.domain.repository.MealPlanRepository
import com.mzagorscak.spiza.domain.repository.RecipeRepository
import com.mzagorscak.spiza.domain.time.DateProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

/** The weeks the meal plan shows today: the current week and the next one, Monday first. */
interface GetMealPlanPeriodUseCase {
    operator fun invoke(): MealPlanPeriod
}

class GetMealPlanPeriodUseCaseImpl(
    private val dateProvider: DateProvider,
) : GetMealPlanPeriodUseCase {
    override operator fun invoke(): MealPlanPeriod = MealPlanCalendar.period(today = dateProvider.today())
}

/** Emits whenever a new local day starts, when the meal plan has to move "today" (and on Monday, the weeks). */
interface ObserveDayChangesUseCase {
    operator fun invoke(): Flow<LocalDate>
}

class ObserveDayChangesUseCaseImpl(
    private val dateProvider: DateProvider,
) : ObserveDayChangesUseCase {
    override operator fun invoke(): Flow<LocalDate> = dateProvider.dayChanges()
}

/** How many recipes one day of the meal plan can have. */
interface GetMealPlanDayLimitUseCase {
    operator fun invoke(): Int
}

class GetMealPlanDayLimitUseCaseImpl(
    private val constraintsManager: ConstraintsManager,
) : GetMealPlanDayLimitUseCase {
    override operator fun invoke(): Int = constraintsManager.maxRecipesPerMealPlanDay
}

/**
 * The live meal plan of [period], joined with the household's recipes. The recipes are fetched once; when an entry refers to a
 * recipe they do not contain (e.g. another member has just added it), they are fetched again, once per unknown recipe, so a
 * recipe that stays unknown does not cause a fetch on every change of the plan. Entries still unknown after that are hidden.
 * Only the first fetch fails the stream: a failed re-fetch keeps the previous recipes and is reported in
 * [MealPlan.recipeRefreshFailure].
 */
interface ObserveMealPlanUseCase {
    operator fun invoke(
        householdId: String,
        period: MealPlanPeriod,
    ): Flow<MealPlan>
}

class ObserveMealPlanUseCaseImpl(
    private val mealPlanRepository: MealPlanRepository,
    private val recipeRepository: RecipeRepository,
) : ObserveMealPlanUseCase {
    override operator fun invoke(
        householdId: String,
        period: MealPlanPeriod,
    ): Flow<MealPlan> =
        flow {
            var recipes = fetchRecipes(householdId)
            val refetchedFor = mutableSetOf<String>()
            val plans =
                mealPlanRepository
                    .observeEntries(householdId = householdId, from = period.start, until = period.end)
                    .map { entries ->
                        val plan = MealPlanJoining.join(period = period, entries = entries, recipes = recipes)
                        if (refetchedFor.containsAll(plan.unknownRecipeIds)) return@map plan
                        refetchedFor += plan.unknownRecipeIds
                        try {
                            recipes = fetchRecipes(householdId)
                        } catch (cancellation: CancellationException) {
                            throw cancellation
                        } catch (error: Exception) {
                            // The plan is still right for every recipe already known; the new one shows after the next refresh.
                            return@map plan.copy(recipeRefreshFailure = error)
                        }
                        MealPlanJoining.join(period = period, entries = entries, recipes = recipes)
                    }
            emitAll(plans)
        }

    private suspend fun fetchRecipes(householdId: String): List<Recipe> = RecipeOrdering.sort(recipeRepository.getRecipes(householdId))
}

/**
 * Plans [recipeId] at the end of [date] in [plan] (the plan the user sees). A recipe can be on several days, but only once per day:
 * a second time is [PlanRecipeResult.AlreadyPlanned]. A past day is read-only ([PlanRecipeResult.PastDay], see
 * [MealPlanCalendar.isPast]); "today" is read when the action runs, so a drop that crosses midnight is judged by the new day.
 * A day that is not in [plan] is [PlanRecipeResult.Unchanged].
 */
interface AddRecipeToMealPlanUseCase {
    suspend operator fun invoke(
        householdId: String,
        recipeId: String,
        date: LocalDate,
        plan: MealPlan,
    ): PlanRecipeResult
}

class AddRecipeToMealPlanUseCaseImpl(
    private val repository: MealPlanRepository,
    private val dateProvider: DateProvider,
) : AddRecipeToMealPlanUseCase {
    override suspend operator fun invoke(
        householdId: String,
        recipeId: String,
        date: LocalDate,
        plan: MealPlan,
    ): PlanRecipeResult {
        if (MealPlanCalendar.isPast(date = date, today = dateProvider.today())) return PlanRecipeResult.PastDay
        val day = plan.day(date) ?: return PlanRecipeResult.Unchanged
        if (day.entries.any { it.recipeId == recipeId }) return PlanRecipeResult.AlreadyPlanned
        return repository.addEntry(
            householdId = householdId,
            recipeId = recipeId,
            date = date,
            position = MealPlanJoining.appendPosition(day),
            dayRecipeCount = day.entries.size,
        )
    }
}

/**
 * Moves the planned recipe [entryId] to the end of [date] in [plan] (the plan the user sees). Like adding, the target day may have
 * each recipe only once and must not be past. A recipe on a past day can not be moved either (that would remove it from a
 * read-only day): both are [PlanRecipeResult.PastDay]. Dropping it on its own day, or on a day or an entry that is no longer
 * shown, is [PlanRecipeResult.Unchanged].
 */
interface MoveMealPlanEntryUseCase {
    suspend operator fun invoke(
        householdId: String,
        entryId: String,
        date: LocalDate,
        plan: MealPlan,
    ): PlanRecipeResult
}

class MoveMealPlanEntryUseCaseImpl(
    private val repository: MealPlanRepository,
    private val dateProvider: DateProvider,
) : MoveMealPlanEntryUseCase {
    override suspend operator fun invoke(
        householdId: String,
        entryId: String,
        date: LocalDate,
        plan: MealPlan,
    ): PlanRecipeResult {
        val fromDay = plan.dayOf(entryId) ?: return PlanRecipeResult.Unchanged
        if (fromDay.date == date) return PlanRecipeResult.Unchanged
        val today = dateProvider.today()
        if (MealPlanCalendar.isPast(date = fromDay.date, today = today) || MealPlanCalendar.isPast(date = date, today = today)) {
            return PlanRecipeResult.PastDay
        }
        val targetDay = plan.day(date) ?: return PlanRecipeResult.Unchanged
        val recipeId = fromDay.recipes
            .first { it.entryId == entryId }
            .recipe.id
        if (targetDay.entries.any { it.recipeId == recipeId }) return PlanRecipeResult.AlreadyPlanned
        return repository.moveEntry(
            householdId = householdId,
            entryId = entryId,
            date = date,
            position = MealPlanJoining.appendPosition(targetDay),
            dayRecipeCount = targetDay.entries.size,
        )
    }
}

/** Removes the planned recipe [entryId] of [plan] (the plan the user sees) from its day, unless that day is past (read-only). */
interface RemoveMealPlanEntryUseCase {
    suspend operator fun invoke(
        householdId: String,
        entryId: String,
        plan: MealPlan,
    ): RemovePlannedRecipeResult
}

class RemoveMealPlanEntryUseCaseImpl(
    private val repository: MealPlanRepository,
    private val dateProvider: DateProvider,
) : RemoveMealPlanEntryUseCase {
    override suspend operator fun invoke(
        householdId: String,
        entryId: String,
        plan: MealPlan,
    ): RemovePlannedRecipeResult {
        val day = plan.dayOf(entryId) ?: return RemovePlannedRecipeResult.Unchanged
        if (MealPlanCalendar.isPast(date = day.date, today = dateProvider.today())) return RemovePlannedRecipeResult.PastDay
        repository.removeEntry(householdId = householdId, entryId = entryId)
        return RemovePlannedRecipeResult.Removed
    }
}

/**
 * Deletes the entries that no member shows any more ([MealPlanCalendar.deletableBefore]: one week of slack before [period]), so
 * the plan does not grow forever.
 */
interface DeletePastMealPlanEntriesUseCase {
    suspend operator fun invoke(
        householdId: String,
        period: MealPlanPeriod,
    )
}

class DeletePastMealPlanEntriesUseCaseImpl(
    private val repository: MealPlanRepository,
) : DeletePastMealPlanEntriesUseCase {
    override suspend operator fun invoke(
        householdId: String,
        period: MealPlanPeriod,
    ) = repository.deleteEntriesBefore(householdId = householdId, date = MealPlanCalendar.deletableBefore(period))
}
