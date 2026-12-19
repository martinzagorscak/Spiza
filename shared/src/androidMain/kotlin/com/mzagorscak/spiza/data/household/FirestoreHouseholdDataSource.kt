package com.mzagorscak.spiza.data.household

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FieldValue.arrayUnion
import com.google.firebase.firestore.FirebaseFirestore
import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.crash.withOperation
import com.mzagorscak.spiza.data.dataCall
import com.mzagorscak.spiza.data.household.model.ArticleItemDto
import com.mzagorscak.spiza.data.household.model.HouseholdDto
import com.mzagorscak.spiza.data.mealPlan.MealPlanFields
import com.mzagorscak.spiza.data.recipe.RecipeFields
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreHouseholdDataSource(
    private val crashLogger: CrashLogger,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : HouseholdDataSource {
    private val households: CollectionReference get() = firestore.collection(HouseholdFields.COLLECTION_HOUSEHOLDS)
    private val householdJoinKeys: CollectionReference get() = firestore.collection(HouseholdFields.COLLECTION_JOIN_KEYS)

    private fun items(householdId: String) = households.document(householdId).collection(HouseholdFields.ITEMS)

    private fun recipes(householdId: String) = households.document(householdId).collection(RecipeFields.RECIPES)

    private fun mealPlan(householdId: String) = households.document(householdId).collection(MealPlanFields.MEAL_PLAN)

    // A document missing required fields is skipped instead of failing the whole snapshot, but logged so it is noticed.
    private fun <T : Any> List<DocumentSnapshot>.mapValid(
        kind: String,
        transform: (DocumentSnapshot) -> T?,
    ): List<T> =
        mapNotNull { document ->
            transform(document) ?: null.also { crashLogger.logWarning(message = "Skipped malformed $kind document ${document.id}") }
        }

    private fun ownJoinKeys(userId: String) = householdJoinKeys.whereEqualTo(HouseholdFields.USER_ID, userId)

    private fun ownJoinKeysOperation(userId: String) = "query joinKeys where userId == $userId"

    // A user has at most one join key: creating a new one replaces the previous ones in the same batch.
    override suspend fun createHouseholdJoinKey(userId: String): String {
        val generatedKey = generateJoinKey()
        val previousKeys = dataCall(ownJoinKeysOperation(userId)) { ownJoinKeys(userId).get().await().documents }
        val batch = firestore.batch()
        previousKeys.forEach { batch.delete(it.reference) }
        dataCall("batch replace join key of user $userId") {
            batch
                .set(householdJoinKeys.document(generatedKey), mapOf(HouseholdFields.USER_ID to userId))
                .commit()
                .await()
        }
        return generatedKey
    }

    private fun generateJoinKey(): String = UUID.randomUUID().toString()

    override suspend fun deleteHouseholdJoinKey(userId: String) {
        val keys = dataCall(ownJoinKeysOperation(userId)) { ownJoinKeys(userId).get().await().documents }
        if (keys.isEmpty()) return
        val batch = firestore.batch()
        keys.forEach { batch.delete(it.reference) }
        dataCall("batch delete join keys of user $userId") { batch.commit().await() }
    }

    override fun getHouseholdJoinKey(userId: String): Flow<String?> =
        flow {
            val joinKey =
                dataCall(ownJoinKeysOperation(userId)) {
                    ownJoinKeys(userId)
                        .limit(1)
                        .get()
                        .await()
                        .documents
                        .firstOrNull()
                        ?.id
                }
            emit(joinKey)
        }

    // The join key is a document id but also a secret, so it is never part of the operation.
    override suspend fun getJoinKeyUserId(joinKey: String): String? =
        dataCall("get joinKeys/<key>") {
            householdJoinKeys
                .document(joinKey)
                .get()
                .await()
                .getString(HouseholdFields.USER_ID)
        }

    override suspend fun addMemberToHousehold(
        householdId: String,
        userId: String,
        joinKey: String,
    ) {
        // Adding the member and consuming their join key is one atomic write, so it never half-succeeds.
        dataCall("batch add member $userId to household $householdId and delete joinKeys/<key>") {
            firestore
                .batch()
                .update(households.document(householdId), HouseholdFields.JOINED_MEMBERS, arrayUnion(userId))
                .delete(householdJoinKeys.document(joinKey))
                .commit()
                .await()
        }
    }

    override suspend fun removeMemberFromHousehold(
        householdId: String,
        memberId: String,
    ) {
        dataCall("update households/$householdId remove member $memberId") {
            households
                .document(householdId)
                .update(
                    HouseholdFields.JOINED_MEMBERS,
                    FieldValue.arrayRemove(memberId),
                ).await()
        }
    }

    // Firestore does not delete subcollections, so the items, recipes and meal plan go in the same batch as the household
    // (a batch allows 500 writes, above the 100 items + 100 recipes + 105 meal plan entries (the two shown weeks and one kept past
    // week, 5 per day) + 1 household that ConstraintsManager allows; older entries are deleted whenever the plan is opened).
    override suspend fun deleteHousehold(householdId: String) {
        val batch = firestore.batch()
        dataCall("query households/$householdId/items") { items(householdId).get().await().documents }
            .forEach { batch.delete(it.reference) }
        dataCall("query households/$householdId/recipes") { recipes(householdId).get().await().documents }
            .forEach { batch.delete(it.reference) }
        dataCall("query households/$householdId/mealPlan") { mealPlan(householdId).get().await().documents }
            .forEach { batch.delete(it.reference) }
        dataCall("batch delete household $householdId") {
            batch.delete(households.document(householdId)).commit().await()
        }
    }

    override fun observeHouseholds(userId: String): Flow<List<HouseholdDto>> =
        callbackFlow {
            val registration =
                households
                    .whereArrayContains(HouseholdFields.JOINED_MEMBERS, userId)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error.withOperation("listen households where joinedMembers contains $userId"))
                        } else if (snapshot != null) {
                            trySend(snapshot.documents.mapValid(kind = "household") { it.toHouseholdDto() })
                        }
                    }
            awaitClose { registration.remove() }
        }

    override fun observeItems(householdId: String): Flow<List<ArticleItemDto>> =
        callbackFlow {
            val registration =
                items(householdId).addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error.withOperation("listen households/$householdId/items"))
                    } else if (snapshot != null) {
                        trySend(snapshot.documents.mapValid(kind = "item") { it.toArticleItemDto() })
                    }
                }
            awaitClose { registration.remove() }
        }

    override suspend fun createHousehold(
        ownerId: String,
        name: String,
        description: String,
    ): String {
        val document = households.document()
        dataCall("set households/${document.id} (owner $ownerId)") {
            document
                .set(
                    mapOf(
                        HouseholdFields.NAME to name,
                        HouseholdFields.DESCRIPTION to description,
                        HouseholdFields.OWNER_ID to ownerId,
                        HouseholdFields.JOINED_MEMBERS to listOf(ownerId),
                    ),
                ).await()
        }
        return document.id
    }

    override suspend fun updateHousehold(
        householdId: String,
        name: String,
        description: String,
    ) {
        dataCall("update households/$householdId") {
            households
                .document(householdId)
                .update(
                    mapOf(
                        HouseholdFields.NAME to name,
                        HouseholdFields.DESCRIPTION to description,
                    ),
                ).await()
        }
    }

    override suspend fun addItem(
        householdId: String,
        text: String,
        position: Double,
    ) {
        val document = items(householdId).document()
        dataCall("set households/$householdId/items/${document.id}") {
            document
                .set(
                    mapOf(
                        HouseholdFields.TEXT to text,
                        HouseholdFields.IS_CHECKED to false,
                        HouseholdFields.POSITION to position,
                    ),
                ).await()
        }
    }

    override suspend fun updateItemText(
        householdId: String,
        itemId: String,
        text: String,
    ) {
        dataCall("update households/$householdId/items/$itemId") {
            items(householdId).document(itemId).update(HouseholdFields.TEXT, text).await()
        }
    }

    override suspend fun setItemChecked(
        householdId: String,
        itemId: String,
        isChecked: Boolean,
        position: Double,
    ) {
        dataCall("update households/$householdId/items/$itemId") {
            items(householdId)
                .document(itemId)
                .update(
                    mapOf(
                        HouseholdFields.IS_CHECKED to isChecked,
                        HouseholdFields.POSITION to position,
                    ),
                ).await()
        }
    }

    override suspend fun moveItem(
        householdId: String,
        itemId: String,
        position: Double,
    ) {
        dataCall("update households/$householdId/items/$itemId") {
            items(householdId).document(itemId).update(HouseholdFields.POSITION, position).await()
        }
    }

    override suspend fun deleteItem(
        householdId: String,
        itemId: String,
    ) {
        dataCall("delete households/$householdId/items/$itemId") {
            items(householdId).document(itemId).delete().await()
        }
    }

    override suspend fun clearCheckedItems(householdId: String) {
        val checkedItems =
            dataCall("query households/$householdId/items where isChecked == true") {
                items(householdId)
                    .whereEqualTo(HouseholdFields.IS_CHECKED, true)
                    .get()
                    .await()
                    .documents
            }
        if (checkedItems.isEmpty()) return
        val batch = firestore.batch()
        checkedItems.forEach { batch.delete(it.reference) }
        dataCall("batch clear checked items of household $householdId") { batch.commit().await() }
    }
}

@Suppress("UNCHECKED_CAST")
private fun DocumentSnapshot.stringList(field: String): List<String> = (get(field) as? List<String>).orEmpty()

private fun DocumentSnapshot.toHouseholdDto(): HouseholdDto? {
    val name = getString(HouseholdFields.NAME) ?: return null
    return HouseholdDto(
        id = id,
        name = name,
        description = getString(HouseholdFields.DESCRIPTION).orEmpty(),
        ownerId = getString(HouseholdFields.OWNER_ID).orEmpty(),
        joinedMembers = stringList(HouseholdFields.JOINED_MEMBERS),
    )
}

private fun DocumentSnapshot.toArticleItemDto(): ArticleItemDto? {
    val position = getDouble(HouseholdFields.POSITION) ?: return null
    return ArticleItemDto(
        id = id,
        text = getString(HouseholdFields.TEXT).orEmpty(),
        isChecked = getBoolean(HouseholdFields.IS_CHECKED) ?: false,
        position = position,
    )
}
