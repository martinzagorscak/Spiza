package com.mzagorscak.spiza.data.recipe

import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.crash.withOperation
import com.mzagorscak.spiza.data.BridgeError
import com.mzagorscak.spiza.data.recipe.model.RecipeDto
import com.mzagorscak.spiza.data.toDataException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class IosRecipeDataSource(
    private val bridge: IosRecipeBridge,
    private val crashLogger: CrashLogger,
) : RecipeDataSource {
    override suspend fun getRecipes(householdId: String): List<RecipeDto> =
        suspendCancellableCoroutine<List<IosRecipeDocument>> { continuation ->
            bridge.getRecipes(householdId) { recipes, error ->
                if (error == null) {
                    continuation.resume(recipes)
                } else {
                    continuation.resumeWithException(
                        error.toDataException().withOperation("query households/$householdId/recipes"),
                    )
                }
            }
        }.mapNotNull { document ->
            // A malformed document is skipped instead of failing the whole list, but logged so it is noticed.
            document.toRecipeDto()
                ?: null.also { crashLogger.logWarning(message = "Skipped malformed recipe document ${document.id}") }
        }

    override fun newRecipeId(householdId: String): String = bridge.newRecipeId(householdId)

    override suspend fun addRecipe(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
        category: String,
    ) = write(operation = "set households/$householdId/recipes/$recipeId") {
        bridge.addRecipe(householdId, recipeId, name, link, note, category, it)
    }

    override suspend fun updateRecipe(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
        category: String,
    ) = write(operation = "update households/$householdId/recipes/$recipeId") {
        bridge.updateRecipe(householdId, recipeId, name, link, note, category, it)
    }

    // The bridge queries the recipe's meal plan entries and deletes them with the recipe in one batch, in one Swift call.
    override suspend fun deleteRecipe(
        householdId: String,
        recipeId: String,
    ) = write(
        operation = "query households/$householdId/mealPlan where recipeId == $recipeId " +
            "+ batch delete recipe $recipeId of household $householdId with its meal plan entries",
    ) { bridge.deleteRecipe(householdId, recipeId, it) }

    private suspend fun write(
        operation: String,
        block: (onComplete: (BridgeError?) -> Unit) -> Unit,
    ) {
        suspendCancellableCoroutine { continuation ->
            block { error ->
                if (error == null) {
                    continuation.resume(Unit)
                } else {
                    continuation.resumeWithException(error.toDataException().withOperation(operation))
                }
            }
        }
    }
}

private fun IosRecipeDocument.toRecipeDto(): RecipeDto? {
    val name = name ?: return null
    return RecipeDto(
        id = id,
        name = name,
        link = link.orEmpty(),
        note = note.orEmpty(),
        category = category,
    )
}
