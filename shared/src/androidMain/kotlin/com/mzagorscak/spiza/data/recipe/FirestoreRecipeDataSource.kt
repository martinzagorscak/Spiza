package com.mzagorscak.spiza.data.recipe

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.data.dataCall
import com.mzagorscak.spiza.data.household.HouseholdFields
import com.mzagorscak.spiza.data.mealPlan.MealPlanFields
import com.mzagorscak.spiza.data.recipe.model.RecipeDto
import kotlinx.coroutines.tasks.await

class FirestoreRecipeDataSource(
    private val crashLogger: CrashLogger,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : RecipeDataSource {
    private fun recipes(householdId: String): CollectionReference =
        firestore
            .collection(HouseholdFields.COLLECTION_HOUSEHOLDS)
            .document(householdId)
            .collection(RecipeFields.RECIPES)

    private fun mealPlan(householdId: String): CollectionReference =
        firestore
            .collection(HouseholdFields.COLLECTION_HOUSEHOLDS)
            .document(householdId)
            .collection(MealPlanFields.MEAL_PLAN)

    // Default source on purpose: online it reads the server, offline it falls back to the cache (including
    // pending local writes) instead of failing, so the list still shows what the user just added.
    override suspend fun getRecipes(householdId: String): List<RecipeDto> =
        dataCall("query households/$householdId/recipes") { recipes(householdId).get().await().documents }
            .mapNotNull { document ->
                // A malformed document is skipped instead of failing the whole list, but logged so it is noticed.
                document.toRecipeDto()
                    ?: null.also { crashLogger.logWarning(message = "Skipped malformed recipe document ${document.id}") }
            }

    override fun newRecipeId(householdId: String): String = recipes(householdId).document().id

    override suspend fun addRecipe(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
        category: String,
    ) {
        dataCall("set households/$householdId/recipes/$recipeId") {
            recipes(householdId)
                .document(recipeId)
                .set(
                    mapOf(
                        RecipeFields.NAME to name,
                        RecipeFields.LINK to link,
                        RecipeFields.NOTE to note,
                        RecipeFields.CATEGORY to category,
                    ),
                ).await()
        }
    }

    override suspend fun updateRecipe(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
        category: String,
    ) {
        dataCall("update households/$householdId/recipes/$recipeId") {
            recipes(householdId)
                .document(recipeId)
                .update(
                    mapOf(
                        RecipeFields.NAME to name,
                        RecipeFields.LINK to link,
                        RecipeFields.NOTE to note,
                        RecipeFields.CATEGORY to category,
                    ),
                ).await()
        }
    }

    // The recipe's meal plan entries (on any date) go in the same batch, so the plan never refers to a deleted recipe.
    override suspend fun deleteRecipe(
        householdId: String,
        recipeId: String,
    ) {
        val plannedEntries =
            dataCall("query households/$householdId/mealPlan where recipeId == $recipeId") {
                mealPlan(householdId)
                    .whereEqualTo(MealPlanFields.RECIPE_ID, recipeId)
                    .get()
                    .await()
                    .documents
            }
        val batch = firestore.batch()
        plannedEntries.forEach { batch.delete(it.reference) }
        dataCall("batch delete recipe $recipeId of household $householdId with its meal plan entries") {
            batch.delete(recipes(householdId).document(recipeId)).commit().await()
        }
    }
}

// Not getString(): it throws on a field of another type, which would fail the whole list instead of skipping one document.
private fun DocumentSnapshot.toRecipeDto(): RecipeDto? {
    val name = get(RecipeFields.NAME) as? String ?: return null
    return RecipeDto(
        id = id,
        name = name,
        link = (get(RecipeFields.LINK) as? String).orEmpty(),
        note = (get(RecipeFields.NOTE) as? String).orEmpty(),
        category = get(RecipeFields.CATEGORY) as? String,
    )
}
