package com.mzagorscak.spiza.fakes

import com.mzagorscak.spiza.domain.model.MealPlanEntry
import com.mzagorscak.spiza.domain.model.PlanRecipeResult
import com.mzagorscak.spiza.domain.repository.MealPlanRepository
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

/**
 * Plan entries of every household (the fake ignores the household id), observed like the real query: only the entries in the
 * requested date range. Every write is recorded as an attempt **before** a failure applies; successful writes are reflected in
 * [entries]. The per-day limit and the sign-in check live in the real repository: use [planResult] to get their results.
 */
class FakeMealPlanRepository : MealPlanRepository {
    val entries = MutableStateFlow<List<MealPlanEntry>>(emptyList())

    /** When set, [observeEntries] fails with it (checked each time the stream is collected). */
    var observeFailure: Throwable? = null

    /** When set, [addEntry], [moveEntry] and [removeEntry] throw it. */
    var writeFailure: Throwable? = null

    /** When set, [deleteEntriesBefore] throws it (separate from [writeFailure], so the plan can still be edited). */
    var deleteEntriesBeforeFailure: Throwable? = null

    /** Writes never complete, like a write that is still waiting for the server. */
    var neverCompleteWrites = false

    /** When set, [addEntry] and [moveEntry] return it without writing anything. */
    var planResult: PlanRecipeResult? = null

    data class ObservedRange(
        val householdId: String,
        val from: LocalDate,
        val until: LocalDate,
    )

    /** One per collection of [observeEntries] (one per started listener). */
    val observedRanges = mutableListOf<ObservedRange>()

    data class WrittenEntry(
        val householdId: String,
        val id: String,
        val date: LocalDate,
        val position: Double,
        val dayRecipeCount: Int,
    )

    /** [WrittenEntry.id] is the recipe id. */
    val addedEntries = mutableListOf<WrittenEntry>()

    /** [WrittenEntry.id] is the entry id. */
    val movedEntries = mutableListOf<WrittenEntry>()

    /** Household id to entry id of every [removeEntry] call. */
    val removedEntries = mutableListOf<Pair<String, String>>()

    /** Household id to date of every [deleteEntriesBefore] call. */
    val deletedBefore = mutableListOf<Pair<String, LocalDate>>()

    private var nextEntryId = 0

    override fun observeEntries(
        householdId: String,
        from: LocalDate,
        until: LocalDate,
    ): Flow<List<MealPlanEntry>> =
        flow {
            observedRanges += ObservedRange(householdId = householdId, from = from, until = until)
            observeFailure?.let { throw it }
            emitAll(entries.map { all -> all.filter { it.date >= from && it.date < until } })
        }

    override suspend fun addEntry(
        householdId: String,
        recipeId: String,
        date: LocalDate,
        position: Double,
        dayRecipeCount: Int,
    ): PlanRecipeResult {
        addedEntries +=
            WrittenEntry(householdId = householdId, id = recipeId, date = date, position = position, dayRecipeCount = dayRecipeCount)
        write()
        planResult?.let { return it }
        entries.value += MealPlanEntry(id = "entry-new-${++nextEntryId}", recipeId = recipeId, date = date, position = position)
        return PlanRecipeResult.Planned
    }

    override suspend fun moveEntry(
        householdId: String,
        entryId: String,
        date: LocalDate,
        position: Double,
        dayRecipeCount: Int,
    ): PlanRecipeResult {
        movedEntries +=
            WrittenEntry(householdId = householdId, id = entryId, date = date, position = position, dayRecipeCount = dayRecipeCount)
        write()
        planResult?.let { return it }
        entries.value = entries.value.map { if (it.id == entryId) it.copy(date = date, position = position) else it }
        return PlanRecipeResult.Planned
    }

    override suspend fun removeEntry(
        householdId: String,
        entryId: String,
    ) {
        removedEntries += householdId to entryId
        write()
        entries.value = entries.value.filterNot { it.id == entryId }
    }

    override suspend fun deleteEntriesBefore(
        householdId: String,
        date: LocalDate,
    ) {
        deletedBefore += householdId to date
        deleteEntriesBeforeFailure?.let { throw it }
        entries.value = entries.value.filterNot { it.date < date }
    }

    private suspend fun write() {
        writeFailure?.let { throw it }
        if (neverCompleteWrites) awaitCancellation()
    }
}
