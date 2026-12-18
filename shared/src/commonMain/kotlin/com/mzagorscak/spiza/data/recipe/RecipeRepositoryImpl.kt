package com.mzagorscak.spiza.data.recipe

import com.mzagorscak.spiza.auth.AuthService
import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.crash.dataErrorReason
import com.mzagorscak.spiza.data.recipe.model.toDomain
import com.mzagorscak.spiza.domain.constraints.ConstraintsManager
import com.mzagorscak.spiza.domain.model.AddRecipeResult
import com.mzagorscak.spiza.domain.model.Recipe
import com.mzagorscak.spiza.domain.model.RecipeDraft
import com.mzagorscak.spiza.domain.model.UpdateRecipeResult
import com.mzagorscak.spiza.domain.repository.RecipeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

// Firestore completes writes only once the server acknowledged them, which never happens while offline. Offline the
// write is already applied locally and synced later, so a timeout is not a failure.
private const val WRITE_TIMEOUT_MS = 10_000L

internal class RecipeRepositoryImpl(
    private val dataSource: RecipeDataSource,
    private val authService: AuthService,
    private val constraintsManager: ConstraintsManager,
    private val crashLogger: CrashLogger,
) : RecipeRepository {
    override suspend fun getRecipes(householdId: String): List<Recipe> {
        authService.currentUser?.uid
            ?: recordNonAuthenticatedError(message = "User tried to get recipes of household $householdId")
                .let { return emptyList() }

        return dataSource.getRecipes(householdId).map { it.toDomain() }
    }

    // There is no single-document read: the list comes from the Firestore cache when it is fresh, so it is cheap.
    override suspend fun getRecipe(
        householdId: String,
        recipeId: String,
    ): Recipe? {
        authService.currentUser?.uid
            ?: recordNonAuthenticatedError(message = "User tried to get recipe $recipeId of household $householdId")
                .let { return null }

        return dataSource.getRecipes(householdId).firstOrNull { it.id == recipeId }?.toDomain()
    }

    override suspend fun addRecipe(
        householdId: String,
        draft: RecipeDraft,
    ): AddRecipeResult {
        val userId = authService.currentUser?.uid
            ?: recordNonAuthenticatedError(message = "User tried to add a recipe to household $householdId")
                .let { return AddRecipeResult.NotSignedIn }

        // Constraint verification on a fresh count: another member may have added recipes since the list was shown.
        val recipeCount = dataSource.getRecipes(householdId).size
        if (constraintsManager.canAddRecipeToHousehold(recipeCount = recipeCount).not()) {
            crashLogger.logWarning(
                message = "User $userId tried to add a recipe to household $householdId, it already has the max number of recipes",
            )
            return AddRecipeResult.LimitReached(limit = constraintsManager.maxRecipesPerHousehold)
        }

        // The id is generated before the write, so it is known even when the write times out offline.
        val recipeId = dataSource.newRecipeId(householdId)
        withTimeoutOrNull(WRITE_TIMEOUT_MS.milliseconds) {
            dataSource.addRecipe(
                householdId = householdId,
                recipeId = recipeId,
                name = draft.name,
                link = draft.link.orEmpty(),
                note = draft.note.orEmpty(),
            )
        }
            ?: crashLogger.logWarning(
                message = "Adding recipe $recipeId of household $householdId timed out, it will sync when online",
            )
        return AddRecipeResult.Added(recipeId = recipeId)
    }

    override suspend fun updateRecipe(
        householdId: String,
        recipeId: String,
        draft: RecipeDraft,
    ): UpdateRecipeResult {
        // NotFound rather than Updated: a signed-out update is never written, so it must not be reported as saved.
        authService.currentUser?.uid
            ?: recordNonAuthenticatedError(message = "User tried to update recipe $recipeId of household $householdId")
                .let { return UpdateRecipeResult.NotFound }

        try {
            // Like household updates, see WRITE_TIMEOUT_MS.
            withTimeoutOrNull(WRITE_TIMEOUT_MS.milliseconds) {
                dataSource.updateRecipe(
                    householdId = householdId,
                    recipeId = recipeId,
                    name = draft.name,
                    link = draft.link.orEmpty(),
                    note = draft.note.orEmpty(),
                )
            }
                ?: crashLogger.logWarning(
                    message = "Updating recipe $recipeId of household $householdId timed out, it will sync when online",
                )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            // Another member deleted the recipe since it was opened: an expected outcome, not an error.
            if (error.dataErrorReason() != DataException.Reason.NotFound) throw error
            crashLogger.logWarning(message = "Recipe $recipeId of household $householdId was not found when updating it")
            return UpdateRecipeResult.NotFound
        }
        return UpdateRecipeResult.Updated
    }

    // Deleting a missing recipe succeeds in Firestore, so a recipe another member already deleted needs no special case.
    override suspend fun deleteRecipe(
        householdId: String,
        recipeId: String,
    ) {
        authService.currentUser?.uid
            ?: recordNonAuthenticatedError(message = "User tried to delete recipe $recipeId of household $householdId")
                .let { return }

        // Like adding and updating, see WRITE_TIMEOUT_MS: offline the recipe is already gone from the local cache.
        withTimeoutOrNull(WRITE_TIMEOUT_MS.milliseconds) {
            dataSource.deleteRecipe(householdId = householdId, recipeId = recipeId)
        }
            ?: crashLogger.logWarning(
                message = "Deleting recipe $recipeId of household $householdId timed out, it will sync when online",
            )
    }

    private fun recordNonAuthenticatedError(message: String) =
        crashLogger.recordException(Throwable(message = "Non-authenticated user error: $message"))
}
