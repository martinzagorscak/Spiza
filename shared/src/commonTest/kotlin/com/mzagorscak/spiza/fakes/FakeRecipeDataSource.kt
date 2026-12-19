package com.mzagorscak.spiza.fakes

import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.data.recipe.RecipeDataSource
import com.mzagorscak.spiza.data.recipe.model.RecipeDto
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation

/**
 * In-memory `households/{householdId}/recipes`. Every call is recorded as an attempt **before** [readFailure] / [writeFailure] /
 * [neverAcknowledgeWrites] apply; successful writes are reflected in [recipes] like the real subcollection.
 */
class FakeRecipeDataSource : RecipeDataSource {
    /** Household id -> its recipe documents, in stored order: Firestore does not sort them. */
    val recipes = mutableMapOf<String, List<RecipeDto>>()

    /** When set, [getRecipes] throws it. */
    var readFailure: Throwable? = null

    /** When set, every write throws it (like a write rejected by the rules). */
    var writeFailure: Throwable? = null

    /** Writes never complete, like Firestore writes while offline (they wait for a server acknowledgement). */
    var neverAcknowledgeWrites = false

    /** When set, writes wait for it after recording the attempt, like a slow server acknowledgement; then [writeFailure] applies. */
    var writeGate: CompletableDeferred<Unit>? = null

    /** The household id of every [getRecipes] call. */
    val readHouseholdIds = mutableListOf<String>()

    data class WrittenRecipe(
        val householdId: String,
        val recipeId: String,
        val name: String,
        val link: String,
        val note: String,
        val category: String,
    )

    val addedRecipes = mutableListOf<WrittenRecipe>()
    val updatedRecipes = mutableListOf<WrittenRecipe>()

    /** Household id to recipe id of every [deleteRecipe] call. */
    val deletedRecipes = mutableListOf<Pair<String, String>>()

    private var nextRecipeId = 0

    private suspend fun write() {
        writeGate?.await()
        writeFailure?.let { throw it }
        if (neverAcknowledgeWrites) awaitCancellation()
    }

    override suspend fun getRecipes(householdId: String): List<RecipeDto> {
        readHouseholdIds += householdId
        readFailure?.let { throw it }
        return recipes[householdId].orEmpty()
    }

    override fun newRecipeId(householdId: String): String = "recipe-new-${++nextRecipeId}"

    override suspend fun addRecipe(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
        category: String,
    ) {
        addedRecipes +=
            WrittenRecipe(householdId = householdId, recipeId = recipeId, name = name, link = link, note = note, category = category)
        write()
        recipes[householdId] =
            recipes[householdId].orEmpty() + RecipeDto(id = recipeId, name = name, link = link, note = note, category = category)
    }

    // Like Firestore `update()`, which fails with NOT_FOUND when the document does not exist.
    override suspend fun updateRecipe(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
        category: String,
    ) {
        updatedRecipes +=
            WrittenRecipe(householdId = householdId, recipeId = recipeId, name = name, link = link, note = note, category = category)
        write()
        val stored = recipes[householdId].orEmpty()
        if (stored.none { it.id == recipeId }) {
            throw DataException(DataException.Reason.NotFound, "update households/$householdId/recipes/$recipeId")
        }
        recipes[householdId] =
            stored.map {
                if (it.id == recipeId) RecipeDto(id = recipeId, name = name, link = link, note = note, category = category) else it
            }
    }

    override suspend fun deleteRecipe(
        householdId: String,
        recipeId: String,
    ) {
        deletedRecipes += householdId to recipeId
        write()
        recipes[householdId] = recipes[householdId].orEmpty().filterNot { it.id == recipeId }
    }
}
