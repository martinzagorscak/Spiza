package com.mzagorscak.spiza.data.recipe

import com.mzagorscak.spiza.data.BridgeError

/** Implemented in Swift (iosApp), which owns FirebaseFirestore. Field names are in [RecipeFields]. */
interface IosRecipeBridge {
    /** Default source: online it reads the server, offline it falls back to the cache. */
    fun getRecipes(
        householdId: String,
        onComplete: (recipes: List<IosRecipeDocument>, error: BridgeError?) -> Unit,
    )

    /** Synchronous: Firestore generates the auto-id locally without I/O. */
    fun newRecipeId(householdId: String): String

    fun addRecipe(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
        category: String,
        onComplete: (error: BridgeError?) -> Unit,
    )

    fun updateRecipe(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
        category: String,
        onComplete: (error: BridgeError?) -> Unit,
    )

    /** Deletes the recipe and its meal plan entries (`MealPlanFields`) in one batch. */
    fun deleteRecipe(
        householdId: String,
        recipeId: String,
        onComplete: (error: BridgeError?) -> Unit,
    )
}

/**
 * A `recipes` document as Swift read it, before validation. A field is null when it is missing or not a string,
 * so Kotlin decides (and logs) which documents are malformed exactly like the Android data source.
 */
data class IosRecipeDocument(
    val id: String,
    val name: String?,
    val link: String?,
    val note: String?,
    val category: String?,
)
