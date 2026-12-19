package com.mzagorscak.spiza.domain.usecase

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsOnly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isNull
import com.mzagorscak.spiza.domain.model.MealPlan
import com.mzagorscak.spiza.domain.model.MealPlanCalendar
import com.mzagorscak.spiza.domain.model.MealPlanEntry
import com.mzagorscak.spiza.domain.model.MealPlanJoining
import com.mzagorscak.spiza.domain.model.PlanRecipeResult
import com.mzagorscak.spiza.domain.model.RemovePlannedRecipeResult
import com.mzagorscak.spiza.fakes.FakeDateProvider
import com.mzagorscak.spiza.fakes.FakeMealPlanRepository
import com.mzagorscak.spiza.fakes.FakeMealPlanRepository.WrittenEntry
import com.mzagorscak.spiza.fakes.FakeRecipeRepository
import com.mzagorscak.spiza.fakes.mealPlanEntry
import com.mzagorscak.spiza.fakes.recipe
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test

private const val HOUSEHOLD_ID = "household-1"

class MealPlanUseCasesTest {
    private val mealPlans = FakeMealPlanRepository()
    private val recipes = FakeRecipeRepository()
    private val today = LocalDate(2026, 12, 30)
    private val period = MealPlanCalendar.period(today = today)
    private val friday = LocalDate(2027, 1, 1)
    private val saturday = LocalDate(2027, 1, 2)
    private val soup = recipe(id = "soup", name = "Soup")
    private val monday = LocalDate(2026, 12, 28)
    private val dateProvider = FakeDateProvider(today = today)
    private val addRecipe = AddRecipeToMealPlanUseCaseImpl(repository = mealPlans, dateProvider = dateProvider)
    private val moveEntry = MoveMealPlanEntryUseCaseImpl(repository = mealPlans, dateProvider = dateProvider)
    private val removeEntry = RemoveMealPlanEntryUseCaseImpl(repository = mealPlans, dateProvider = dateProvider)
    private val cake = recipe(id = "cake", name = "Cake")

    private fun plan(vararg entries: MealPlanEntry): MealPlan =
        MealPlanJoining.join(period = period, entries = entries.toList(), recipes = listOf(cake, soup))

    @Test
    fun getMealPlanPeriod_startsOnTheMondayOfTheProvidersToday() {
        val result = GetMealPlanPeriodUseCaseImpl(dateProvider = FakeDateProvider(today = today))()

        assertThat(result).isEqualTo(MealPlanCalendar.period(today = today))
        assertThat(result.start).isEqualTo(LocalDate(2026, 12, 28))
    }

    // region ObserveMealPlan

    @Test
    fun observeMealPlan_joinsThePeriodsEntriesWithTheRecipesInAlphabeticalOrder() =
        runTest {
            recipes.recipes += listOf(soup, cake)
            mealPlans.entries.value = listOf(mealPlanEntry(id = "1", recipeId = "soup", date = friday))

            ObserveMealPlanUseCaseImpl(mealPlanRepository = mealPlans, recipeRepository = recipes)(HOUSEHOLD_ID, period).test {
                val plan = awaitItem()
                assertThat(plan.recipes.map { it.name }).containsExactly("Cake", "Soup")
                assertThat(plan.day(friday)?.recipes?.map { it.recipe }).isEqualTo(listOf(soup))
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(mealPlans.observedRanges).containsExactly(
                FakeMealPlanRepository.ObservedRange(householdId = HOUSEHOLD_ID, from = period.start, until = period.end),
            )
        }

    @Test
    fun observeMealPlan_fetchesTheRecipesAgain_whenAnEntryRefersToARecipeAddedMeanwhile() =
        runTest {
            recipes.recipes += soup
            ObserveMealPlanUseCaseImpl(mealPlanRepository = mealPlans, recipeRepository = recipes)(HOUSEHOLD_ID, period).test {
                awaitItem()

                // Another member adds a recipe and plans it.
                recipes.recipes += cake
                mealPlans.entries.value = listOf(mealPlanEntry(id = "1", recipeId = "cake", date = friday))

                val plan = awaitItem()
                assertThat(plan.day(friday)?.recipes?.map { it.recipe }).isEqualTo(listOf(cake))
                assertThat(plan.unknownRecipeIds).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(recipes.getRecipesRequests).containsExactly(HOUSEHOLD_ID, HOUSEHOLD_ID)
        }

    @Test
    fun observeMealPlan_keepsThePlan_whenRefetchingFails() =
        runTest {
            recipes.recipes += soup
            mealPlans.entries.value = listOf(mealPlanEntry(id = "1", recipeId = "soup", date = friday))
            ObserveMealPlanUseCaseImpl(mealPlanRepository = mealPlans, recipeRepository = recipes)(HOUSEHOLD_ID, period).test {
                assertThat(awaitItem().recipeRefreshFailure).isNull()

                val failure = IllegalStateException("fetch failed")
                recipes.getFailure = failure
                mealPlans.entries.value += mealPlanEntry(id = "2", recipeId = "cake", date = saturday)

                val plan = awaitItem()
                assertThat(plan.day(friday)?.recipes?.map { it.recipe }).isEqualTo(listOf(soup))
                assertThat(plan.day(saturday)?.recipes).isEqualTo(emptyList())
                assertThat(plan.recipeRefreshFailure?.message).isEqualTo(failure.message)

                // The stream goes on: the next change is joined with the recipes known so far.
                recipes.getFailure = null
                mealPlans.entries.value += mealPlanEntry(id = "3", recipeId = "soup", date = saturday)
                val next = awaitItem()
                assertThat(next.day(saturday)?.recipes?.map { it.entryId }).isEqualTo(listOf("3"))
                assertThat(next.recipeRefreshFailure).isNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun observeMealPlan_fetchesOnlyOnceForARecipeThatStaysUnknown_andHidesItsEntries() =
        runTest {
            recipes.recipes += soup
            mealPlans.entries.value = listOf(mealPlanEntry(id = "1", recipeId = "deleted", date = friday))

            ObserveMealPlanUseCaseImpl(mealPlanRepository = mealPlans, recipeRepository = recipes)(HOUSEHOLD_ID, period).test {
                val plan = awaitItem()
                assertThat(plan.day(friday)?.recipes).isEqualTo(emptyList())
                assertThat(plan.unknownRecipeIds).containsOnly("deleted")

                mealPlans.entries.value += mealPlanEntry(id = "2", recipeId = "soup", date = saturday)
                awaitItem()
                cancelAndIgnoreRemainingEvents()
            }
            // The first fetch, then one more for "deleted" only.
            assertThat(recipes.getRecipesRequests).containsExactly(HOUSEHOLD_ID, HOUSEHOLD_ID)
        }

    // endregion

    // region AddRecipeToMealPlan

    @Test
    fun addRecipeToMealPlan_appendsTheRecipeToTheDay_withTheDaysCount() =
        runTest {
            val plan = plan(mealPlanEntry(id = "1", recipeId = "soup", date = friday, position = 4.0))

            val result = addRecipe(HOUSEHOLD_ID, "cake", friday, plan)

            assertThat(result).isEqualTo(PlanRecipeResult.Planned)
            val added = mealPlans.addedEntries.single()
            assertThat(added.copy(position = 0.0)).isEqualTo(
                WrittenEntry(householdId = HOUSEHOLD_ID, id = "cake", date = friday, position = 0.0, dayRecipeCount = 1),
            )
            assertThat(added.position).isGreaterThan(4.0)
        }

    @Test
    fun addRecipeToMealPlan_countsHiddenEntriesOfUnknownRecipes_forTheLimitAndThePosition() =
        runTest {
            val plan =
                plan(
                    mealPlanEntry(id = "1", recipeId = "soup", date = friday, position = 1.0),
                    mealPlanEntry(id = "2", recipeId = "deleted", date = friday, position = 6.0),
                )

            addRecipe(HOUSEHOLD_ID, "cake", friday, plan)

            val added = mealPlans.addedEntries.single()
            assertThat(added.dayRecipeCount).isEqualTo(2)
            assertThat(added.position).isGreaterThan(6.0)
        }

    @Test
    fun addRecipeToMealPlan_allowsTheSameRecipeOnAnotherDay() =
        runTest {
            val plan = plan(mealPlanEntry(id = "1", recipeId = "soup", date = friday))

            val result = addRecipe(HOUSEHOLD_ID, "soup", saturday, plan)

            assertThat(result).isEqualTo(PlanRecipeResult.Planned)
            assertThat(mealPlans.addedEntries.map { it.date }).containsExactly(saturday)
        }

    @Test
    fun addRecipeToMealPlan_returnsTheRepositorysLimitResult() =
        runTest {
            mealPlans.planResult = PlanRecipeResult.LimitReached(limit = 5)

            val result = addRecipe(HOUSEHOLD_ID, "soup", friday, plan())

            assertThat(result).isEqualTo(PlanRecipeResult.LimitReached(limit = 5))
        }

    // region Error handling

    @Test
    fun addRecipeToMealPlan_doesNotWrite_whenTheRecipeIsAlreadyOnThatDay() =
        runTest {
            val plan = plan(mealPlanEntry(id = "1", recipeId = "soup", date = friday))

            val result = addRecipe(HOUSEHOLD_ID, "soup", friday, plan)

            assertThat(result).isEqualTo(PlanRecipeResult.AlreadyPlanned)
            assertThat(mealPlans.addedEntries).isEmpty()
        }

    @Test
    fun addRecipeToMealPlan_doesNotWrite_whenTheDayIsNotShown() =
        runTest {
            val result = addRecipe(HOUSEHOLD_ID, "soup", LocalDate(2027, 2, 1), plan())

            assertThat(result).isEqualTo(PlanRecipeResult.Unchanged)
            assertThat(mealPlans.addedEntries).isEmpty()
        }

    // endregion

    // endregion

    // region MoveMealPlanEntry

    @Test
    fun moveMealPlanEntry_movesItToTheEndOfTheTargetDay_withTheTargetDaysCount() =
        runTest {
            val plan =
                plan(
                    mealPlanEntry(id = "1", recipeId = "soup", date = friday),
                    mealPlanEntry(id = "2", recipeId = "cake", date = saturday, position = 9.0),
                )

            val result = moveEntry(HOUSEHOLD_ID, "1", saturday, plan)

            assertThat(result).isEqualTo(PlanRecipeResult.Planned)
            val moved = mealPlans.movedEntries.single()
            assertThat(moved.copy(position = 0.0)).isEqualTo(
                WrittenEntry(householdId = HOUSEHOLD_ID, id = "1", date = saturday, position = 0.0, dayRecipeCount = 1),
            )
            assertThat(moved.position).isGreaterThan(9.0)
        }

    // region Error handling

    @Test
    fun moveMealPlanEntry_doesNotWrite_whenDroppedOnItsOwnDay() =
        runTest {
            val plan = plan(mealPlanEntry(id = "1", recipeId = "soup", date = friday))

            val result = moveEntry(HOUSEHOLD_ID, "1", friday, plan)

            assertThat(result).isEqualTo(PlanRecipeResult.Unchanged)
            assertThat(mealPlans.movedEntries).isEmpty()
        }

    @Test
    fun moveMealPlanEntry_doesNotWrite_whenTheTargetDayAlreadyHasTheRecipe() =
        runTest {
            val plan =
                plan(
                    mealPlanEntry(id = "1", recipeId = "soup", date = friday),
                    mealPlanEntry(id = "2", recipeId = "soup", date = saturday),
                )

            val result = moveEntry(HOUSEHOLD_ID, "1", saturday, plan)

            assertThat(result).isEqualTo(PlanRecipeResult.AlreadyPlanned)
            assertThat(mealPlans.movedEntries).isEmpty()
        }

    @Test
    fun moveMealPlanEntry_countsHiddenEntriesOfTheTargetDay() =
        runTest {
            val plan =
                plan(
                    mealPlanEntry(id = "1", recipeId = "soup", date = friday),
                    mealPlanEntry(id = "2", recipeId = "deleted", date = saturday),
                )

            moveEntry(HOUSEHOLD_ID, "1", saturday, plan)

            assertThat(mealPlans.movedEntries.single().dayRecipeCount).isEqualTo(1)
        }

    @Test
    fun moveMealPlanEntry_doesNotWrite_whenTheEntryIsNoLongerShown() =
        runTest {
            val result = moveEntry(HOUSEHOLD_ID, "gone", saturday, plan())

            assertThat(result).isEqualTo(PlanRecipeResult.Unchanged)
            assertThat(mealPlans.movedEntries).isEmpty()
        }

    // endregion

    // endregion

    // region Past days (read-only)

    @Test
    fun addRecipeToMealPlan_doesNotWrite_onAPastDay() =
        runTest {
            val result = addRecipe(HOUSEHOLD_ID, "soup", monday, plan())

            assertThat(result).isEqualTo(PlanRecipeResult.PastDay)
            assertThat(mealPlans.addedEntries).isEmpty()
        }

    @Test
    fun addRecipeToMealPlan_allowsToday() =
        runTest {
            val result = addRecipe(HOUSEHOLD_ID, "soup", today, plan())

            assertThat(result).isEqualTo(PlanRecipeResult.Planned)
        }

    @Test
    fun addRecipeToMealPlan_judgesTheDayByTheCurrentDate_whenMidnightPassedSinceThePlanWasShown() =
        runTest {
            val plan = plan()
            dateProvider.today = LocalDate(2026, 12, 31)

            val result = addRecipe(HOUSEHOLD_ID, "soup", today, plan)

            assertThat(result).isEqualTo(PlanRecipeResult.PastDay)
            assertThat(mealPlans.addedEntries).isEmpty()
        }

    @Test
    fun moveMealPlanEntry_doesNotWrite_onAPastTargetDay() =
        runTest {
            val plan = plan(mealPlanEntry(id = "1", recipeId = "soup", date = friday))

            val result = moveEntry(HOUSEHOLD_ID, "1", monday, plan)

            assertThat(result).isEqualTo(PlanRecipeResult.PastDay)
            assertThat(mealPlans.movedEntries).isEmpty()
        }

    @Test
    fun moveMealPlanEntry_doesNotWrite_outOfAPastDay() =
        runTest {
            val plan = plan(mealPlanEntry(id = "1", recipeId = "soup", date = monday))

            val result = moveEntry(HOUSEHOLD_ID, "1", friday, plan)

            assertThat(result).isEqualTo(PlanRecipeResult.PastDay)
            assertThat(mealPlans.movedEntries).isEmpty()
        }

    @Test
    fun removeMealPlanEntry_removesARecipeOfToday() =
        runTest {
            val plan = plan(mealPlanEntry(id = "1", recipeId = "soup", date = today))

            val result = removeEntry(HOUSEHOLD_ID, "1", plan)

            assertThat(result).isEqualTo(RemovePlannedRecipeResult.Removed)
            assertThat(mealPlans.removedEntries).containsExactly(HOUSEHOLD_ID to "1")
        }

    @Test
    fun removeMealPlanEntry_doesNotWrite_onAPastDay() =
        runTest {
            val plan = plan(mealPlanEntry(id = "1", recipeId = "soup", date = monday))

            val result = removeEntry(HOUSEHOLD_ID, "1", plan)

            assertThat(result).isEqualTo(RemovePlannedRecipeResult.PastDay)
            assertThat(mealPlans.removedEntries).isEmpty()
        }

    @Test
    fun removeMealPlanEntry_doesNotWrite_whenTheEntryIsNoLongerShown() =
        runTest {
            val result = removeEntry(HOUSEHOLD_ID, "gone", plan())

            assertThat(result).isEqualTo(RemovePlannedRecipeResult.Unchanged)
            assertThat(mealPlans.removedEntries).isEmpty()
        }

    // endregion

    @Test
    fun deletePastMealPlanEntries_keepsOneWeekBeforeThePeriod() =
        runTest {
            DeletePastMealPlanEntriesUseCaseImpl(repository = mealPlans)(HOUSEHOLD_ID, period)

            // The period starts on 2026-12-28; a member still in the week before must not lose it.
            assertThat(mealPlans.deletedBefore).containsExactly(HOUSEHOLD_ID to LocalDate(2026, 12, 21))
        }
}
