package com.mzagorscak.spiza.data.mealPlan

import com.mzagorscak.spiza.data.mealPlan.model.MealPlanEntryDto
import kotlinx.coroutines.flow.Flow

/**
 * The meal plan of a household (`households/{householdId}/mealPlan/{entryId}`), observed live. Dates are `YYYY-MM-DD` strings,
 * which sort like the dates they stand for. Streams fail with an exception on listener errors; suspend calls throw on failure.
 */
interface MealPlanDataSource {
    /** Entries with [fromDate] <= date < [untilDate]; unordered. Malformed documents are skipped (and logged). */
    fun observeEntries(
        householdId: String,
        fromDate: String,
        untilDate: String,
    ): Flow<List<MealPlanEntryDto>>

    suspend fun addEntry(
        householdId: String,
        recipeId: String,
        date: String,
        position: Double,
    )

    /** Updates [date] and [position] of the entry. */
    suspend fun moveEntry(
        householdId: String,
        entryId: String,
        date: String,
        position: Double,
    )

    suspend fun deleteEntry(
        householdId: String,
        entryId: String,
    )

    /** Deletes every entry with a date before [date] in one batch. */
    suspend fun deleteEntriesBefore(
        householdId: String,
        date: String,
    )
}

/**
 * Subcollection of `HouseholdFields.COLLECTION_HOUSEHOLDS`. Entries of a deleted recipe are deleted in the same batch as the recipe;
 * the whole subcollection is deleted with its household.
 */
object MealPlanFields {
    const val MEAL_PLAN = "mealPlan"
    const val RECIPE_ID = "recipeId"
    const val DATE = "date"
    const val POSITION = "position"
}
