package com.mzagorscak.spiza.fakes

import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.data.mealPlan.MealPlanDataSource
import com.mzagorscak.spiza.data.mealPlan.model.MealPlanEntryDto
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * In-memory `households/{householdId}/mealPlan`, queried like Firestore: dates are compared as strings. Every call is recorded
 * as an attempt **before** [observeFailure] / [writeFailure] / [neverAcknowledgeWrites] apply; successful writes are reflected
 * in [entries] like the real subcollection.
 */
class FakeMealPlanDataSource : MealPlanDataSource {
    /** Household id -> its entry documents, in stored order. */
    val entries = MutableStateFlow<Map<String, List<MealPlanEntryDto>>>(emptyMap())

    /** When set, [observeEntries] fails with it each time it is collected (like a listener error). */
    var observeFailure: Throwable? = null

    /** When set, every write throws it (like a write rejected by the rules). */
    var writeFailure: Throwable? = null

    /** Writes never complete, like Firestore writes while offline (they wait for a server acknowledgement). */
    var neverAcknowledgeWrites = false

    data class Query(
        val householdId: String,
        val fromDate: String,
        val untilDate: String,
    )

    /** One per collection of [observeEntries] (one per started listener, retries included). */
    val queries = mutableListOf<Query>()

    data class WrittenEntry(
        val householdId: String,
        val id: String,
        val date: String,
        val position: Double,
    )

    /** [WrittenEntry.id] is the recipe id. */
    val addedEntries = mutableListOf<WrittenEntry>()

    /** [WrittenEntry.id] is the entry id. */
    val movedEntries = mutableListOf<WrittenEntry>()

    /** Household id to entry id of every [deleteEntry] call. */
    val deletedEntries = mutableListOf<Pair<String, String>>()

    /** Household id to date of every [deleteEntriesBefore] call. */
    val deletedBefore = mutableListOf<Pair<String, String>>()

    private var nextEntryId = 0

    override fun observeEntries(
        householdId: String,
        fromDate: String,
        untilDate: String,
    ): Flow<List<MealPlanEntryDto>> =
        flow {
            queries += Query(householdId = householdId, fromDate = fromDate, untilDate = untilDate)
            observeFailure?.let { throw it }
            emitAll(entries.map { all -> all[householdId].orEmpty().filter { it.date >= fromDate && it.date < untilDate } })
        }

    override suspend fun addEntry(
        householdId: String,
        recipeId: String,
        date: String,
        position: Double,
    ) {
        addedEntries += WrittenEntry(householdId = householdId, id = recipeId, date = date, position = position)
        write()
        val entry = MealPlanEntryDto(id = "entry-new-${++nextEntryId}", recipeId = recipeId, date = date, position = position)
        update(householdId) { it + entry }
    }

    // Like Firestore `update()`, which fails with NOT_FOUND when the document does not exist.
    override suspend fun moveEntry(
        householdId: String,
        entryId: String,
        date: String,
        position: Double,
    ) {
        movedEntries += WrittenEntry(householdId = householdId, id = entryId, date = date, position = position)
        write()
        if (entries.value[householdId].orEmpty().none { it.id == entryId }) {
            throw DataException(DataException.Reason.NotFound, "update households/$householdId/mealPlan/$entryId")
        }
        update(householdId) { all -> all.map { if (it.id == entryId) it.copy(date = date, position = position) else it } }
    }

    override suspend fun deleteEntry(
        householdId: String,
        entryId: String,
    ) {
        deletedEntries += householdId to entryId
        write()
        update(householdId) { all -> all.filterNot { it.id == entryId } }
    }

    override suspend fun deleteEntriesBefore(
        householdId: String,
        date: String,
    ) {
        deletedBefore += householdId to date
        write()
        update(householdId) { all -> all.filterNot { it.date < date } }
    }

    private suspend fun write() {
        writeFailure?.let { throw it }
        if (neverAcknowledgeWrites) awaitCancellation()
    }

    private fun update(
        householdId: String,
        change: (List<MealPlanEntryDto>) -> List<MealPlanEntryDto>,
    ) {
        entries.value += householdId to change(entries.value[householdId].orEmpty())
    }
}
