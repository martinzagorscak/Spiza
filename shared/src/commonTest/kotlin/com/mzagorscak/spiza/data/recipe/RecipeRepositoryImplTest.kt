package com.mzagorscak.spiza.data.recipe

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.prop
import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.data.recipe.model.RecipeDto
import com.mzagorscak.spiza.domain.constraints.ConstraintsManagerImpl
import com.mzagorscak.spiza.domain.model.AddRecipeResult
import com.mzagorscak.spiza.domain.model.Recipe
import com.mzagorscak.spiza.domain.model.RecipeDraft
import com.mzagorscak.spiza.domain.model.UpdateRecipeResult
import com.mzagorscak.spiza.fakes.FakeAuthService
import com.mzagorscak.spiza.fakes.FakeCrashLogger
import com.mzagorscak.spiza.fakes.FakeRecipeDataSource
import com.mzagorscak.spiza.fakes.FakeRecipeDataSource.WrittenRecipe
import com.mzagorscak.spiza.fakes.recipeDto
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test

private const val HOUSEHOLD_ID = "household-1"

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
            crashLogger = logger,
        )

    private fun storeRecipes(count: Int) {
        dataSource.recipes[HOUSEHOLD_ID] = List(count) { recipeDto(id = "recipe-$it") }
    }

    @Test
    fun getRecipes_mapsEmptyLinkAndNoteToNull() =
        runTest {
            dataSource.recipes[HOUSEHOLD_ID] =
                listOf(
                    RecipeDto(id = "1", name = "Sarma", link = "", note = "Pola sata"),
                    RecipeDto(id = "2", name = "Burek", link = "https://kuhar.hr", note = ""),
                )
            dataSource.recipes["household-2"] = listOf(recipeDto(id = "3"))

            val recipes = repository.getRecipes(HOUSEHOLD_ID)

            assertThat(recipes).containsExactly(
                Recipe(id = "1", name = "Sarma", link = null, note = "Pola sata"),
                Recipe(id = "2", name = "Burek", link = "https://kuhar.hr", note = null),
            )
        }

    @Test
    fun getRecipe_returnsTheRecipeWithTheId() =
        runTest {
            dataSource.recipes[HOUSEHOLD_ID] = listOf(recipeDto(id = "1", name = "Sarma"), recipeDto(id = "2", name = "Burek"))

            val recipe = repository.getRecipe(householdId = HOUSEHOLD_ID, recipeId = "2")

            assertThat(recipe).isEqualTo(Recipe(id = "2", name = "Burek", link = null, note = "note"))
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
                draft = RecipeDraft(name = "Sarma", link = null, note = "Pola sata"),
            )

            assertThat(result).isEqualTo(AddRecipeResult.Added(recipeId = "recipe-new-1"))
            // A missing link is written as "", because the rules require every field.
            assertThat(dataSource.addedRecipes).containsExactly(
                WrittenRecipe(householdId = HOUSEHOLD_ID, recipeId = "recipe-new-1", name = "Sarma", link = "", note = "Pola sata"),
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
                    draft = RecipeDraft(name = "Sarma", link = "https://kuhar.hr", note = null),
                )

            assertThat(result).isEqualTo(UpdateRecipeResult.Updated)
            assertThat(dataSource.updatedRecipes).containsExactly(
                WrittenRecipe(householdId = HOUSEHOLD_ID, recipeId = "recipe-0", name = "Sarma", link = "https://kuhar.hr", note = ""),
            )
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

            val result = repository.addRecipe(householdId = HOUSEHOLD_ID, draft = RecipeDraft(name = "Sarma", link = null, note = "Note"))

            assertThat(result).isEqualTo(AddRecipeResult.NotSignedIn)
            assertThat(dataSource.readHouseholdIds).isEmpty()
            assertThat(dataSource.addedRecipes).isEmpty()
            assertThat(logger.exceptions).hasSize(1)
        }

    @Test
    fun addRecipe_returnsLimitReachedWithoutWriting_whenHouseholdReachedTheLimit() =
        runTest {
            storeRecipes(count = maxRecipes)

            val result = repository.addRecipe(householdId = HOUSEHOLD_ID, draft = RecipeDraft(name = "Sarma", link = null, note = "Note"))

            assertThat(result).isEqualTo(AddRecipeResult.LimitReached(limit = maxRecipes))
            assertThat(dataSource.addedRecipes).isEmpty()
            assertThat(logger.warnings).hasSize(1)
            assertThat(logger.exceptions).isEmpty()
        }

    @Test
    fun addRecipe_returnsAddedWithTheId_whenServerNeverAcknowledgesTheWrite() =
        runTest {
            dataSource.neverAcknowledgeWrites = true

            val result = repository.addRecipe(householdId = HOUSEHOLD_ID, draft = RecipeDraft(name = "Sarma", link = null, note = "Note"))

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
                    draft = RecipeDraft(name = "Sarma", link = null, note = "Note"),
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
                    draft = RecipeDraft(name = "Sarma", link = null, note = "Note"),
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
                    draft = RecipeDraft(name = "Sarma", link = null, note = "Note"),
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
                    draft = RecipeDraft(name = "Sarma", link = null, note = "Note"),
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
                    draft = RecipeDraft(name = "Sarma", link = null, note = "Note"),
                )
            }.isInstanceOf<DataException>()
                .prop(DataException::reason)
                .isEqualTo(DataException.Reason.PermissionDenied)
            assertThat(logger.warnings).isEmpty()
        }

    // The cause would classify as NotFound: only rethrowing cancellation first keeps it from being reported as "not found".
    @Test
    fun updateRecipe_propagatesCancellation_evenWhenItsCauseIsNotFound() =
        runTest {
            storeRecipes(count = 1)
            dataSource.writeFailure = CancellationException("cancelled", DataException(DataException.Reason.NotFound, "gone"))

            assertFailure {
                repository.updateRecipe(
                    householdId = HOUSEHOLD_ID,
                    recipeId = "recipe-0",
                    draft = RecipeDraft(name = "Sarma", link = null, note = "Note"),
                )
            }.isInstanceOf<CancellationException>()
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
