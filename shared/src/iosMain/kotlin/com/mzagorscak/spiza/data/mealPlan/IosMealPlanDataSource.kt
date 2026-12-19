package com.mzagorscak.spiza.data.mealPlan

import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.crash.withOperation
import com.mzagorscak.spiza.data.BridgeError
import com.mzagorscak.spiza.data.mealPlan.model.MealPlanEntryDto
import com.mzagorscak.spiza.data.toDataException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class IosMealPlanDataSource(
    private val bridge: IosMealPlanBridge,
    private val crashLogger: CrashLogger,
) : MealPlanDataSource {
    override fun observeEntries(
        householdId: String,
        fromDate: String,
        untilDate: String,
    ): Flow<List<MealPlanEntryDto>> =
        callbackFlow {
            val handle =
                bridge.observeEntries(
                    householdId = householdId,
                    fromDate = fromDate,
                    untilDate = untilDate,
                    onChange = { documents ->
                        trySend(
                            documents.mapNotNull { document ->
                                // A malformed document is skipped instead of failing the whole plan, but logged so it is noticed.
                                val entry = document.toMealPlanEntryDto()
                                if (entry == null) crashLogger.logWarning(message = "Skipped malformed meal plan document ${document.id}")
                                entry
                            },
                        )
                    },
                    onError = {
                        close(
                            it.toDataException().withOperation(
                                "listen households/$householdId/mealPlan where $fromDate <= date < $untilDate",
                            ),
                        )
                    },
                )
            awaitClose { handle.remove() }
        }

    override suspend fun addEntry(
        householdId: String,
        recipeId: String,
        date: String,
        position: Double,
    ) = write(operation = "set households/$householdId/mealPlan/<new>") {
        bridge.addEntry(householdId, recipeId, date, position, it)
    }

    override suspend fun moveEntry(
        householdId: String,
        entryId: String,
        date: String,
        position: Double,
    ) = write(operation = "update households/$householdId/mealPlan/$entryId") {
        bridge.moveEntry(householdId, entryId, date, position, it)
    }

    override suspend fun deleteEntry(
        householdId: String,
        entryId: String,
    ) = write(operation = "delete households/$householdId/mealPlan/$entryId") {
        bridge.deleteEntry(householdId, entryId, it)
    }

    // The bridge runs the query and the batch in one Swift call, so the operation names both.
    override suspend fun deleteEntriesBefore(
        householdId: String,
        date: String,
    ) = write(
        operation = "query households/$householdId/mealPlan where date < $date " +
            "+ batch delete past meal plan entries of household $householdId",
    ) { bridge.deleteEntriesBefore(householdId, date, it) }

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

private fun IosMealPlanEntryDocument.toMealPlanEntryDto(): MealPlanEntryDto? {
    val recipeId = recipeId ?: return null
    val date = date ?: return null
    if (hasPosition.not()) return null
    return MealPlanEntryDto(id = id, recipeId = recipeId, date = date, position = position)
}
