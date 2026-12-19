package com.mzagorscak.spiza.data.mealPlan

import com.mzagorscak.spiza.data.BridgeError
import com.mzagorscak.spiza.data.household.IosListenerHandle

/** Implemented in Swift (iosApp), which owns FirebaseFirestore. Field names are in [MealPlanFields]. */
interface IosMealPlanBridge {
    /** Listens to the entries with [fromDate] <= date < [untilDate]. */
    fun observeEntries(
        householdId: String,
        fromDate: String,
        untilDate: String,
        onChange: (List<IosMealPlanEntryDocument>) -> Unit,
        onError: (error: BridgeError) -> Unit,
    ): IosListenerHandle

    fun addEntry(
        householdId: String,
        recipeId: String,
        date: String,
        position: Double,
        onComplete: (error: BridgeError?) -> Unit,
    )

    /** Updates the date and the position of the entry. */
    fun moveEntry(
        householdId: String,
        entryId: String,
        date: String,
        position: Double,
        onComplete: (error: BridgeError?) -> Unit,
    )

    fun deleteEntry(
        householdId: String,
        entryId: String,
        onComplete: (error: BridgeError?) -> Unit,
    )

    /** Queries the entries with a date before [date] and deletes them in one batch. */
    fun deleteEntriesBefore(
        householdId: String,
        date: String,
        onComplete: (error: BridgeError?) -> Unit,
    )
}

/**
 * A `mealPlan` document as Swift read it, before validation. A field is null when it is missing or not a string; [position] is
 * only valid when [hasPosition] (the field is a number). Not a nullable Double, which would cross to Swift as a boxed
 * `KotlinDouble`. Kotlin decides (and logs) which documents are malformed exactly like the Android data source.
 */
data class IosMealPlanEntryDocument(
    val id: String,
    val recipeId: String?,
    val date: String?,
    val position: Double,
    val hasPosition: Boolean,
)
