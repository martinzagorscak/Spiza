package com.mzagorscak.spiza.data.recipe

import com.mzagorscak.spiza.data.recipe.model.RecipeDto

/**
 * Recipes of a household (`households/{householdId}/recipes/{recipeId}`), fetched on demand rather than observed.
 * Suspend calls throw on failure.
 */
interface RecipeDataSource {
    /** Unordered: sorting is a domain concern. */
    suspend fun getRecipes(householdId: String): List<RecipeDto>

    /**
     * A random id for a new recipe, generated locally without I/O, so the caller knows the id before the write
     * completes (offline it completes only once the device is back online).
     */
    fun newRecipeId(householdId: String): String

    /** Creates the recipe [recipeId] from [newRecipeId]. An empty [link] / [note] means "none". */
    suspend fun addRecipe(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
    )

    suspend fun updateRecipe(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
    )

    suspend fun deleteRecipe(
        householdId: String,
        recipeId: String,
    )
}

/** Subcollection of `HouseholdFields.COLLECTION_HOUSEHOLDS`. */
object RecipeFields {
    const val RECIPES = "recipes"
    const val NAME = "name"
    const val LINK = "link"
    const val NOTE = "note"
}
