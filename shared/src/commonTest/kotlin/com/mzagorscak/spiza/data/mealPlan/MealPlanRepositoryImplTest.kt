package com.mzagorscak.spiza.data.mealPlan

import app.cash.turbine.test
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEmpty
import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.domain.constraints.ConstraintsManagerImpl
import com.mzagorscak.spiza.domain.model.MealPlanEntry
import com.mzagorscak.spiza.domain.model.PlanRecipeResult
import com.mzagorscak.spiza.fakes.FakeAuthService
import com.mzagorscak.spiza.fakes.FakeCrashLogger
import com.mzagorscak.spiza.fakes.FakeMealPlanDataSource
import com.mzagorscak.spiza.fakes.FakeMealPlanDataSource.Query
import com.mzagorscak.spiza.fakes.FakeMealPlanDataSource.WrittenEntry
import com.mzagorscak.spiza.fakes.mealPlanEntryDto
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test

private const val HOUSEHOLD_ID = "household-1"

class MealPlanRepositoryImplTest {
    private val dataSource = FakeMealPlanDataSource()
    private val authService = FakeAuthService()
    private val logger = FakeCrashLogger()
    private val maxPerDay = ConstraintsManagerImpl.maxRecipesPerMealPlanDay

    private val repository =
        MealPlanRepositoryImpl(
            dataSource = dataSource,
            authService = authService,
            constraintsManager = ConstraintsManagerImpl,
            crashLogger = logger,
        )

    private val from = LocalDate(2026, 12, 28)
    private val until = LocalDate(2027, 1, 11)
    private val friday = LocalDate(2027, 1, 1)

    @Test
    fun observeEntries_queriesTheRangeAsIsoDates_andMapsTheEntries() =
        runTest {
            dataSource.entries.value =
                mapOf(HOUSEHOLD_ID to listOf(mealPlanEntryDto(id = "1", recipeId = "soup", date = "2027-01-01", position = 2.0)))

            repository.observeEntries(householdId = HOUSEHOLD_ID, from = from, until = until).test {
                assertThat(awaitItem()).containsExactly(MealPlanEntry(id = "1", recipeId = "soup", date = friday, position = 2.0))
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(dataSource.queries).containsExactly(
                Query(householdId = HOUSEHOLD_ID, fromDate = "2026-12-28", untilDate = "2027-01-11"),
            )
        }

    @Test
    fun addEntry_writesTheIsoDateAndPosition_whenTheDayHasRoom() =
        runTest {
            val result =
                repository.addEntry(
                    householdId = HOUSEHOLD_ID,
                    recipeId = "soup",
                    date = friday,
                    position = 3.0,
                    dayRecipeCount = maxPerDay - 1,
                )

            assertThat(result).isEqualTo(PlanRecipeResult.Planned)
            assertThat(dataSource.addedEntries).containsExactly(
                WrittenEntry(householdId = HOUSEHOLD_ID, id = "soup", date = "2027-01-01", position = 3.0),
            )
        }

    @Test
    fun moveEntry_updatesDateAndPosition_whenTheTargetDayHasRoom() =
        runTest {
            dataSource.entries.value = mapOf(HOUSEHOLD_ID to listOf(mealPlanEntryDto(id = "1", date = "2026-12-30")))

            val result =
                repository.moveEntry(
                    householdId = HOUSEHOLD_ID,
                    entryId = "1",
                    date = friday,
                    position = 2.0,
                    dayRecipeCount = maxPerDay - 1,
                )

            assertThat(result).isEqualTo(PlanRecipeResult.Planned)
            assertThat(dataSource.movedEntries).containsExactly(
                WrittenEntry(householdId = HOUSEHOLD_ID, id = "1", date = "2027-01-01", position = 2.0),
            )
        }

    @Test
    fun removeEntry_deletesTheEntryOfTheHousehold() =
        runTest {
            repository.removeEntry(householdId = HOUSEHOLD_ID, entryId = "entry-1")

            assertThat(dataSource.deletedEntries).containsExactly(HOUSEHOLD_ID to "entry-1")
        }

    @Test
    fun deleteEntriesBefore_passesTheIsoDate() =
        runTest {
            repository.deleteEntriesBefore(householdId = HOUSEHOLD_ID, date = from)

            assertThat(dataSource.deletedBefore).containsExactly(HOUSEHOLD_ID to "2026-12-28")
        }

    // region Error handling

    @Test
    fun observeEntries_skipsAnEntryWithAnImpossibleDate_andLogsIt() =
        runTest {
            dataSource.entries.value =
                mapOf(
                    HOUSEHOLD_ID to listOf(
                        mealPlanEntryDto(id = "valid", date = "2027-01-01"),
                        mealPlanEntryDto(id = "invalid", date = "2027-01-00"),
                    ),
                )

            repository.observeEntries(householdId = HOUSEHOLD_ID, from = from, until = until).test {
                assertThat(awaitItem().map { it.id }).containsExactly("valid")
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(logger.warnings).hasSize(1)
        }

    @Test
    fun observeEntries_failsAfterRetries_whenTheListenerKeepsFailing() =
        runTest {
            dataSource.observeFailure = DataException(DataException.Reason.Unknown, "listen failed")

            repository.observeEntries(householdId = HOUSEHOLD_ID, from = from, until = until).test {
                assertThat(awaitError()).isInstanceOf<DataException>()
            }
            // Every failed listener is logged; the stream fails only after it was retried.
            assertThat(dataSource.queries.size).isGreaterThan(1)
            assertThat(logger.warnings).hasSize(dataSource.queries.size)
        }

    @Test
    fun observeEntries_doesNotRetry_whenTheQuotaIsUsedUp() =
        runTest {
            dataSource.observeFailure = DataException(DataException.Reason.QuotaExceeded, "quota")

            repository.observeEntries(householdId = HOUSEHOLD_ID, from = from, until = until).test {
                assertThat(awaitError()).isInstanceOf<DataException>()
            }
            assertThat(dataSource.queries).hasSize(1)
        }

    @Test
    fun observeEntries_emitsAnEmptyPlanAndRecordsIt_whenNotSignedIn() =
        runTest {
            authService.user.value = null

            repository.observeEntries(householdId = HOUSEHOLD_ID, from = from, until = until).test {
                assertThat(awaitItem()).isEmpty()
                awaitComplete()
            }
            assertThat(dataSource.queries).isEmpty()
            assertThat(logger.exceptions).hasSize(1)
        }

    @Test
    fun addEntry_returnsLimitReached_andDoesNotWrite_whenTheDayIsFull() =
        runTest {
            val result =
                repository.addEntry(
                    householdId = HOUSEHOLD_ID,
                    recipeId = "soup",
                    date = friday,
                    position = 3.0,
                    dayRecipeCount = maxPerDay,
                )

            assertThat(result).isEqualTo(PlanRecipeResult.LimitReached(limit = maxPerDay))
            assertThat(dataSource.addedEntries).isEmpty()
            assertThat(logger.warnings).hasSize(1)
        }

    @Test
    fun moveEntry_returnsLimitReached_andDoesNotWrite_whenTheTargetDayIsFull() =
        runTest {
            val result =
                repository.moveEntry(
                    householdId = HOUSEHOLD_ID,
                    entryId = "1",
                    date = friday,
                    position = 2.0,
                    dayRecipeCount = maxPerDay,
                )

            assertThat(result).isEqualTo(PlanRecipeResult.LimitReached(limit = maxPerDay))
            assertThat(dataSource.movedEntries).isEmpty()
        }

    @Test
    fun addEntry_returnsNotSignedIn_andRecordsIt_whenNotSignedIn() =
        runTest {
            authService.user.value = null

            val result =
                repository.addEntry(householdId = HOUSEHOLD_ID, recipeId = "soup", date = friday, position = 1.0, dayRecipeCount = 0)

            assertThat(result).isEqualTo(PlanRecipeResult.NotSignedIn)
            assertThat(dataSource.addedEntries).isEmpty()
            assertThat(logger.exceptions).hasSize(1)
        }

    @Test
    fun addEntry_returnsPlanned_andLogsAWarning_whenTheServerDoesNotAcknowledgeInTime() =
        runTest {
            dataSource.neverAcknowledgeWrites = true

            val result =
                repository.addEntry(householdId = HOUSEHOLD_ID, recipeId = "soup", date = friday, position = 1.0, dayRecipeCount = 0)

            assertThat(result).isEqualTo(PlanRecipeResult.Planned)
            assertThat(dataSource.addedEntries).hasSize(1)
            assertThat(logger.warnings).isNotEmpty()
            assertThat(logger.exceptions).isEmpty()
        }

    @Test
    fun moveEntry_returnsUnchanged_andLogsAWarning_whenAnotherMemberRemovedTheEntry() =
        runTest {
            val result =
                repository.moveEntry(householdId = HOUSEHOLD_ID, entryId = "gone", date = friday, position = 1.0, dayRecipeCount = 0)

            assertThat(result).isEqualTo(PlanRecipeResult.Unchanged)
            assertThat(logger.warnings).hasSize(1)
            assertThat(logger.exceptions).isEmpty()
        }

    @Test
    fun moveEntry_throws_whenTheWriteIsRejected() =
        runTest {
            dataSource.entries.value = mapOf(HOUSEHOLD_ID to listOf(mealPlanEntryDto(id = "1")))
            dataSource.writeFailure = DataException(DataException.Reason.PermissionDenied, "denied")

            assertFailure {
                repository.moveEntry(householdId = HOUSEHOLD_ID, entryId = "1", date = friday, position = 1.0, dayRecipeCount = 0)
            }.isInstanceOf<DataException>()
        }

    // endregion
}
