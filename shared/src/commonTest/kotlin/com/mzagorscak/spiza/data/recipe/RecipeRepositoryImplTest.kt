package com.mzagorscak.spiza.data.recipe

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.prop
import com.mzagorscak.spiza.coroutines.ApplicationScope
import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.data.recipe.model.RecipeDto
import com.mzagorscak.spiza.domain.constraints.ConstraintsManagerImpl
import com.mzagorscak.spiza.domain.model.AddRecipeResult
import com.mzagorscak.spiza.domain.model.Recipe
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.domain.model.RecipeDraft
import com.mzagorscak.spiza.domain.model.UpdateRecipeResult
import com.mzagorscak.spiza.fakes.FakeAuthService
import com.mzagorscak.spiza.fakes.FakeCrashLogger
import com.mzagorscak.spiza.fakes.FakeRecipeDataSource
import com.mzagorscak.spiza.fakes.FakeRecipeDataSource.WrittenRecipe
import com.mzagorscak.spiza.fakes.recipeDto
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private const val HOUSEHOLD_ID = "household-1"

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeRepositoryImplTest {
    private val dataSource = FakeRecipeDataSource()
    private val authService = FakeAuthService()
    private val logger = FakeCrashLogger()

    private val maxRecipes = ConstraintsManagerImpl.maxRecipesPerHousehold

    private val repository =
        RecipeRepositoryImpl(
            dataSource = dataSource,
            authService = authService,
            constraintsManager = ConstraintsManagerImpl,
            // On the test scheduler (runTest shares the Main test dispatcher's), so write timeouts run in virtual time.
            applicationScope = ApplicationScope(CoroutineScope(SupervisorJob() + Dispatchers.Main)),
            crashLogger = logger,
        )

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val sarma = RecipeDraft(name = "Sarma", link = null, note = "Note", category = RecipeCategory.Savory)

    private fun storeRecipes(count: Int) {
        dataSource.recipes[HOUSEHOLD_ID] = List(count) { recipeDto(id = "recipe-$it") }
    }

    @Test
    fun getRecipes_mapsEmptyLinkAndNoteToNull_andTheCategory() =
        runTest {
            dataSource.recipes[HOUSEHOLD_ID] =
                listOf(
                    RecipeDto(id = "1", name = "Sarma", link = "", note = "Pola sata", category = "savory"),
                    RecipeDto(id = "2", name = "Krempita", link = "https://kuhar.hr", note = "", category = "sweet"),
                )
            dataSource.recipes["household-2"] = listOf(recipeDto(id = "3"))

            val recipes = repository.getRecipes(HOUSEHOLD_ID)

            assertThat(recipes).containsExactly(
                Recipe(id = "1", name = "Sarma", link = null, note = "Pola sata", category = RecipeCategory.Savory),
                Recipe(id = "2", name = "Krempita", link = "https://kuhar.hr", note = null, category = RecipeCategory.Sweet),
            )
            assertThat(logger.warnings).isEmpty()
        }

    // Documents stored before categories existed have none: expected, so not logged.
    @Test
    fun getRecipes_readsMissingCategoryAsSavory_withoutLogging() =
        runTest {
            dataSource.recipes[HOUSEHOLD_ID] = listOf(recipeDto(id = "1", category = null))

            val recipes = repository.getRecipes(HOUSEHOLD_ID)

            assertThat(recipes.map { it.category }).containsExactly(RecipeCategory.Savory)
            assertThat(logger.warnings).isEmpty()
        }

    @Test
    fun getRecipe_returnsTheRecipeWithTheId() =
        runTest {
            dataSource.recipes[HOUSEHOLD_ID] = listOf(recipeDto(id = "1", name = "Sarma"), recipeDto(id = "2", name = "Burek"))

            val recipe = repository.getRecipe(householdId = HOUSEHOLD_ID, recipeId = "2")

            assertThat(recipe).isEqualTo(Recipe(id = "2", name = "Burek", link = null, note = "note", category = RecipeCategory.Savory))
        }

    @Test
    fun getRecipe_returnsNull_whenRecipeDoesNotExist() =
        runTest {
            dataSource.recipes[HOUSEHOLD_ID] = listOf(recipeDto(id = "1"))

            assertThat(repository.getRecipe(householdId = HOUSEHOLD_ID, recipeId = "2")).isNull()
        }

    @Test
    fun addRecipe_writesTheDraftWithTheGeneratedId_whenHouseholdIsBelowTheLimit() =
        runTest {
            storeRecipes(count = maxRecipes - 1)

            val result = repository.addRecipe(
                householdId = HOUSEHOLD_ID,
                draft = RecipeDraft(name = "Krempita", link = null, note = "Pola sata", category = RecipeCategory.Sweet),
            )

            assertThat(result).isEqualTo(AddRecipeResult.Added(recipeId = "recipe-new-1"))
            // A missing link is written as "", because the rules require every field.
            assertThat(dataSource.addedRecipes).containsExactly(
                WrittenRecipe(
                    householdId = HOUSEHOLD_ID,
                    recipeId = "recipe-new-1",
                    name = "Krempita",
                    link = "",
                    note = "Pola sata",
                    category = "sweet",
                ),
            )
            assertThat(dataSource.recipes.getValue(HOUSEHOLD_ID)).hasSize(maxRecipes)
            assertThat(logger.warnings).isEmpty()
        }

    @Test
    fun updateRecipe_writesTheDraftToTheRecipe() =
        runTest {
            storeRecipes(count = 1)

            val result =
                repository.updateRecipe(
                    householdId = HOUSEHOLD_ID,
                    recipeId = "recipe-0",
                    draft = RecipeDraft(name = "Krempita", link = "https://kuhar.hr", note = null, category = RecipeCategory.Sweet),
                )

            assertThat(result).isEqualTo(UpdateRecipeResult.Updated)
            assertThat(dataSource.updatedRecipes).containsExactly(
                WrittenRecipe(
                    householdId = HOUSEHOLD_ID,
                    recipeId = "recipe-0",
                    name = "Krempita",
                    link = "https://kuhar.hr",
                    note = "",
                    category = "sweet",
                ),
            )
        }

    // The user may leave the editor while a write runs: leaving cancels the caller, never the write.
    @Test
    fun addRecipe_finishesTheWrite_whenTheCallerIsCancelledWhileItRuns() =
        runTest {
            val acknowledgement = CompletableDeferred<Unit>().also { dataSource.writeGate = it }
            val caller = launch { repository.addRecipe(householdId = HOUSEHOLD_ID, draft = sarma) }
            runCurrent()

            caller.cancel()
            acknowledgement.complete(Unit)
            runCurrent()

            assertThat(caller.isCancelled).isTrue()
            assertThat(dataSource.recipes.getValue(HOUSEHOLD_ID).map { it.name }).containsExactly("Sarma")
            assertThat(logger.exceptions).isEmpty()
        }

    @Test
    fun deleteRecipe_finishesTheDelete_whenTheCallerIsCancelledWhileItRuns() =
        runTest {
            storeRecipes(count = 1)
            val acknowledgement = CompletableDeferred<Unit>().also { dataSource.writeGate = it }
            val caller = launch { repository.deleteRecipe(householdId = HOUSEHOLD_ID, recipeId = "recipe-0") }
            runCurrent()

            caller.cancel()
            acknowledgement.complete(Unit)
            runCurrent()

            assertThat(dataSource.recipes.getValue(HOUSEHOLD_ID)).isEmpty()
        }

    @Test
    fun deleteRecipe_deletesTheRecipeOfTheHousehold() =
        runTest {
            storeRecipes(count = 1)

            repository.deleteRecipe(householdId = HOUSEHOLD_ID, recipeId = "recipe-0")

            assertThat(dataSource.deletedRecipes).containsExactly(HOUSEHOLD_ID to "recipe-0")
            assertThat(dataSource.recipes.getValue(HOUSEHOLD_ID)).isEmpty()
        }

    // region Error handling

    // Nobody waits for the result any more, so the repository is the only place that can record the failure.
    @Test
    fun updateRecipe_recordsTheFailure_whenTheWriteFailsAfterTheCallerWasCancelled() =
        runTest {
            storeRecipes(count = 1)
            val failure = IllegalStateException("rejected")
            val acknowledgement = CompletableDeferred<Unit>().also { dataSource.writeGate = it }
            dataSource.writeFailure = failure
            val caller = launch { repository.updateRecipe(householdId = HOUSEHOLD_ID, recipeId = "recipe-0", draft = sarma) }
            runCurrent()

            caller.cancel()
            acknowledgement.complete(Unit)
            runCurrent()

            assertThat(
                logger.exceptions
                    .single()
                    .cause
                    ?.message,
            ).isEqualTo(failure.message)
        }

    @Test
    fun addRecipe_recordsTheFailureOnce_withItsContext_whenTheWriteFailsAfterTheCallerWasCancelled() =
        runTest {
            val acknowledgement = CompletableDeferred<Unit>().also { dataSource.writeGate = it }
            dataSource.writeFailure = IllegalStateException("rejected")
            val caller = launch { repository.addRecipe(householdId = HOUSEHOLD_ID, draft = sarma) }
            runCurrent()

            caller.cancel()
            acknowledgement.complete(Unit)
            runCurrent()

            assertThat(logger.exceptions.single().message)
                .isEqualTo("Adding a recipe to household $HOUSEHOLD_ID failed after the caller left; rejected")
        }

    @Test
    fun deleteRecipe_recordsTheFailureOnce_withItsContext_whenTheDeleteFailsAfterTheCallerWasCancelled() =
        runTest {
            storeRecipes(count = 1)
            val acknowledgement = CompletableDeferred<Unit>().also { dataSource.writeGate = it }
            dataSource.writeFailure = IllegalStateException("rejected")
            val caller = launch { repository.deleteRecipe(householdId = HOUSEHOLD_ID, recipeId = "recipe-0") }
            runCurrent()

            caller.cancel()
            acknowledgement.complete(Unit)
            runCurrent()

            assertThat(logger.exceptions.single().message)
                .isEqualTo("Deleting recipe recipe-0 of household $HOUSEHOLD_ID failed after the caller left; rejected")
        }

    // A write cancelled on its own (e.g. a cancelled Play services Task) while the caller waits is a failed write: as a
    // cancellation the caller would silently stop and its form would stay saving.
    @Test
    fun addRecipe_failsWithANonCancellationError_whenTheWriteItselfIsCancelledWhileTheCallerWaits() =
        runTest {
            dataSource.writeFailure = CancellationException("task cancelled")

            assertFailure {
                repository.addRecipe(householdId = HOUSEHOLD_ID, draft = sarma)
            }.isInstanceOf<IllegalStateException>()
                .prop(Throwable::message)
                .isEqualTo("Write was cancelled")
        }

    // The waiting caller records it (launchSafely); recording it here too would log every failure twice.
    @Test
    fun updateRecipe_rethrowsTheFailure_withoutRecordingIt_whenTheCallerStillWaits() =
        runTest {
            storeRecipes(count = 1)
            dataSource.writeFailure = IllegalStateException("rejected")

            assertFailure {
                repository.updateRecipe(householdId = HOUSEHOLD_ID, recipeId = "recipe-0", draft = sarma)
            }.isInstanceOf<IllegalStateException>()
            assertThat(logger.exceptions).isEmpty()
        }

    // E.g. written by a newer app version: the recipe still shows, and the warning names the document but not the value.
    @Test
    fun getRecipes_readsUnknownCategoryAsSavory_andLogsAWarning() =
        runTest {
            dataSource.recipes[HOUSEHOLD_ID] = listOf(recipeDto(id = "1", category = "dessert"), recipeDto(id = "2", category = "sweet"))

            val recipes = repository.getRecipes(HOUSEHOLD_ID)

            assertThat(recipes.map { it.category }).containsExactly(RecipeCategory.Savory, RecipeCategory.Sweet)
            assertThat(logger.warnings).containsExactly(
                "Recipe 1 of household $HOUSEHOLD_ID has an unknown category, read as savory",
            )
        }

    @Test
    fun getRecipes_returnsEmptyWithoutReadingAndRecordsError_whenUserIsNotSignedIn() =
        runTest {
            storeRecipes(count = 1)
            authService.user.value = null

            assertThat(repository.getRecipes(HOUSEHOLD_ID)).isEmpty()
            assertThat(dataSource.readHouseholdIds).isEmpty()
            assertThat(logger.exceptions).hasSize(1)
        }

    @Test
    fun getRecipe_returnsNullWithoutReadingAndRecordsError_whenUserIsNotSignedIn() =
        runTest {
            storeRecipes(count = 1)
            authService.user.value = null

            assertThat(repository.getRecipe(householdId = HOUSEHOLD_ID, recipeId = "recipe-0")).isNull()
            assertThat(dataSource.readHouseholdIds).isEmpty()
            assertThat(logger.exceptions).hasSize(1)
        }

    @Test
    fun getRecipes_propagatesTheFailure_whenReadFails() =
        runTest {
            dataSource.readFailure = DataException(DataException.Reason.PermissionDenied, "denied")

            assertFailure { repository.getRecipes(HOUSEHOLD_ID) }
                .isInstanceOf<DataException>()
                .prop(DataException::reason)
                .isEqualTo(DataException.Reason.PermissionDenied)
        }

    @Test
    fun addRecipe_returnsNotSignedInWithoutWritingAndRecordsError_whenUserIsNotSignedIn() =
        runTest {
            authService.user.value = null

            val result = repository.addRecipe(
                householdId = HOUSEHOLD_ID,
                draft = RecipeDraft(name = "Sarma", link = null, note = "Note", category = RecipeCategory.Savory),
            )

            assertThat(result).isEqualTo(AddRecipeResult.NotSignedIn)
            assertThat(dataSource.readHouseholdIds).isEmpty()
            assertThat(dataSource.addedRecipes).isEmpty()
            assertThat(logger.exceptions).hasSize(1)
        }

    @Test
    fun addRecipe_returnsLimitReachedWithoutWriting_whenHouseholdReachedTheLimit() =
        runTest {
            storeRecipes(count = maxRecipes)

            val result = repository.addRecipe(
                householdId = HOUSEHOLD_ID,
                draft = RecipeDraft(name = "Sarma", link = null, note = "Note", category = RecipeCategory.Savory),
            )

            assertThat(result).isEqualTo(AddRecipeResult.LimitReached(limit = maxRecipes))
            assertThat(dataSource.addedRecipes).isEmpty()
            assertThat(logger.warnings).hasSize(1)
            assertThat(logger.exceptions).isEmpty()
        }

    @Test
    fun addRecipe_returnsAddedWithTheId_whenServerNeverAcknowledgesTheWrite() =
        runTest {
            dataSource.neverAcknowledgeWrites = true

            val result = repository.addRecipe(
                householdId = HOUSEHOLD_ID,
                draft = RecipeDraft(name = "Sarma", link = null, note = "Note", category = RecipeCategory.Savory),
            )

            assertThat(result).isEqualTo(AddRecipeResult.Added(recipeId = dataSource.addedRecipes.single().recipeId))
            assertThat(logger.warnings).hasSize(1)
            assertThat(logger.exceptions).isEmpty()
        }

    @Test
    fun addRecipe_propagatesTheFailure_whenWriteIsRejected() =
        runTest {
            dataSource.writeFailure = DataException(DataException.Reason.PermissionDenied, "denied")

            assertFailure {
                repository.addRecipe(
                    householdId = HOUSEHOLD_ID,
                    draft = RecipeDraft(name = "Sarma", link = null, note = "Note", category = RecipeCategory.Savory),
                )
            }.isInstanceOf<DataException>()
        }

    @Test
    fun updateRecipe_returnsNotFoundWithoutWritingAndRecordsError_whenUserIsNotSignedIn() =
        runTest {
            storeRecipes(count = 1)
            authService.user.value = null

            val result =
                repository.updateRecipe(
                    householdId = HOUSEHOLD_ID,
                    recipeId = "recipe-0",
                    draft = RecipeDraft(name = "Sarma", link = null, note = "Note", category = RecipeCategory.Savory),
                )

            assertThat(result).isEqualTo(UpdateRecipeResult.NotFound)
            assertThat(dataSource.updatedRecipes).isEmpty()
            assertThat(logger.exceptions).hasSize(1)
        }

    @Test
    fun updateRecipe_returnsUpdated_whenServerNeverAcknowledgesTheWrite() =
        runTest {
            storeRecipes(count = 1)
            dataSource.neverAcknowledgeWrites = true

            val result =
                repository.updateRecipe(
                    householdId = HOUSEHOLD_ID,
                    recipeId = "recipe-0",
                    draft = RecipeDraft(name = "Sarma", link = null, note = "Note", category = RecipeCategory.Savory),
                )

            assertThat(result).isEqualTo(UpdateRecipeResult.Updated)
            assertThat(dataSource.updatedRecipes).hasSize(1)
            assertThat(logger.warnings).hasSize(1)
            assertThat(logger.exceptions).isEmpty()
        }

    @Test
    fun updateRecipe_returnsNotFoundAndLogsWarning_whenRecipeWasDeletedMeanwhile() =
        runTest {
            val result =
                repository.updateRecipe(
                    householdId = HOUSEHOLD_ID,
                    recipeId = "recipe-0",
                    draft = RecipeDraft(name = "Sarma", link = null, note = "Note", category = RecipeCategory.Savory),
                )

            assertThat(result).isEqualTo(UpdateRecipeResult.NotFound)
            assertThat(logger.warnings).hasSize(1)
            assertThat(logger.exceptions).isEmpty()
        }

    @Test
    fun updateRecipe_propagatesTheFailure_whenWriteFailsForAnotherReason() =
        runTest {
            storeRecipes(count = 1)
            dataSource.writeFailure = DataException(DataException.Reason.PermissionDenied, "denied")

            assertFailure {
                repository.updateRecipe(
                    householdId = HOUSEHOLD_ID,
                    recipeId = "recipe-0",
                    draft = RecipeDraft(name = "Sarma", link = null, note = "Note", category = RecipeCategory.Savory),
                )
            }.isInstanceOf<DataException>()
                .prop(DataException::reason)
                .isEqualTo(DataException.Reason.PermissionDenied)
            assertThat(logger.warnings).isEmpty()
        }

    // The cause would classify as NotFound: only rethrowing cancellation first keeps it from being reported as "not found".
    // The caller still waits, so the cancelled write reaches it as a failure (see addRecipe_failsWithANonCancellationError...).
    @Test
    fun updateRecipe_failsInsteadOfReportingNotFound_whenTheWriteIsCancelledWithANotFoundCause() =
        runTest {
            storeRecipes(count = 1)
            dataSource.writeFailure = CancellationException("cancelled", DataException(DataException.Reason.NotFound, "gone"))

            assertFailure {
                repository.updateRecipe(
                    householdId = HOUSEHOLD_ID,
                    recipeId = "recipe-0",
                    draft = RecipeDraft(name = "Sarma", link = null, note = "Note", category = RecipeCategory.Savory),
                )
            }.isInstanceOf<IllegalStateException>()
            assertThat(logger.warnings).isEmpty()
        }

    @Test
    fun deleteRecipe_returnsAndLogsWarning_whenServerNeverAcknowledgesTheDelete() =
        runTest {
            storeRecipes(count = 1)
            dataSource.neverAcknowledgeWrites = true

            repository.deleteRecipe(householdId = HOUSEHOLD_ID, recipeId = "recipe-0")

            assertThat(dataSource.deletedRecipes).containsExactly(HOUSEHOLD_ID to "recipe-0")
            assertThat(logger.warnings).hasSize(1)
            assertThat(logger.exceptions).isEmpty()
        }

    @Test
    fun deleteRecipe_propagatesTheFailure_whenDeleteIsRejected() =
        runTest {
            storeRecipes(count = 1)
            dataSource.writeFailure = DataException(DataException.Reason.PermissionDenied, "denied")

            assertFailure {
                repository.deleteRecipe(householdId = HOUSEHOLD_ID, recipeId = "recipe-0")
            }.isInstanceOf<DataException>()
            assertThat(dataSource.recipes.getValue(HOUSEHOLD_ID)).hasSize(1)
        }

    @Test
    fun deleteRecipe_doesNotDeleteAndRecordsError_whenUserIsNotSignedIn() =
        runTest {
            storeRecipes(count = 1)
            authService.user.value = null

            repository.deleteRecipe(householdId = HOUSEHOLD_ID, recipeId = "recipe-0")

            assertThat(dataSource.deletedRecipes).isEmpty()
            assertThat(dataSource.recipes.getValue(HOUSEHOLD_ID)).hasSize(1)
            assertThat(logger.exceptions).hasSize(1)
        }

    // endregion
}
