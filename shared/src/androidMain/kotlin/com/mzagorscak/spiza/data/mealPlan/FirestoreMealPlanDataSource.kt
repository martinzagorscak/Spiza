package com.mzagorscak.spiza.data.mealPlan

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.crash.withOperation
import com.mzagorscak.spiza.data.dataCall
import com.mzagorscak.spiza.data.household.HouseholdFields
import com.mzagorscak.spiza.data.mealPlan.model.MealPlanEntryDto
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreMealPlanDataSource(
    private val crashLogger: CrashLogger,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : MealPlanDataSource {
    private fun mealPlan(householdId: String): CollectionReference =
        firestore
            .collection(HouseholdFields.COLLECTION_HOUSEHOLDS)
            .document(householdId)
            .collection(MealPlanFields.MEAL_PLAN)

    // A range on a single field only needs the automatic single-field index.
    override fun observeEntries(
        householdId: String,
        fromDate: String,
        untilDate: String,
    ): Flow<List<MealPlanEntryDto>> =
        callbackFlow {
            val registration =
                mealPlan(householdId)
                    .whereGreaterThanOrEqualTo(MealPlanFields.DATE, fromDate)
                    .whereLessThan(MealPlanFields.DATE, untilDate)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error.withOperation("listen households/$householdId/mealPlan where $fromDate <= date < $untilDate"))
                        } else if (snapshot != null) {
                            trySend(
                                snapshot.documents.mapNotNull { document ->
                                    // A malformed document is skipped instead of failing the whole plan, but logged so it is noticed.
                                    val entry = document.toMealPlanEntryDto()
                                    if (entry == null) {
                                        crashLogger.logWarning(message = "Skipped malformed meal plan document ${document.id}")
                                    }
                                    entry
                                },
                            )
                        }
                    }
            awaitClose { registration.remove() }
        }

    override suspend fun addEntry(
        householdId: String,
        recipeId: String,
        date: String,
        position: Double,
    ) {
        val document = mealPlan(householdId).document()
        dataCall("set households/$householdId/mealPlan/${document.id}") {
            document
                .set(
                    mapOf(
                        MealPlanFields.RECIPE_ID to recipeId,
                        MealPlanFields.DATE to date,
                        MealPlanFields.POSITION to position,
                    ),
                ).await()
        }
    }

    override suspend fun moveEntry(
        householdId: String,
        entryId: String,
        date: String,
        position: Double,
    ) {
        dataCall("update households/$householdId/mealPlan/$entryId") {
            mealPlan(householdId)
                .document(entryId)
                .update(
                    mapOf(
                        MealPlanFields.DATE to date,
                        MealPlanFields.POSITION to position,
                    ),
                ).await()
        }
    }

    override suspend fun deleteEntry(
        householdId: String,
        entryId: String,
    ) {
        dataCall("delete households/$householdId/mealPlan/$entryId") {
            mealPlan(householdId).document(entryId).delete().await()
        }
    }

    override suspend fun deleteEntriesBefore(
        householdId: String,
        date: String,
    ) {
        val pastEntries =
            dataCall("query households/$householdId/mealPlan where date < $date") {
                mealPlan(householdId)
                    .whereLessThan(MealPlanFields.DATE, date)
                    .get()
                    .await()
                    .documents
            }
        if (pastEntries.isEmpty()) return
        val batch = firestore.batch()
        pastEntries.forEach { batch.delete(it.reference) }
        dataCall("batch delete past meal plan entries of household $householdId") { batch.commit().await() }
    }
}

// Not getString() / getDouble(): they throw on a field of another type, which would fail the whole plan instead of skipping one document.
private fun DocumentSnapshot.toMealPlanEntryDto(): MealPlanEntryDto? {
    val recipeId = get(MealPlanFields.RECIPE_ID) as? String ?: return null
    val date = get(MealPlanFields.DATE) as? String ?: return null
    val position = (get(MealPlanFields.POSITION) as? Number)?.toDouble() ?: return null
    return MealPlanEntryDto(id = id, recipeId = recipeId, date = date, position = position)
}
