package com.mzagorscak.spiza.data.household

import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.crash.withOperation
import com.mzagorscak.spiza.data.BridgeError
import com.mzagorscak.spiza.data.household.model.ArticleItemDto
import com.mzagorscak.spiza.data.household.model.HouseholdDto
import com.mzagorscak.spiza.data.toDataException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class IosHouseholdDataSource(
    private val bridge: IosHouseholdBridge,
) : HouseholdDataSource {
    // Some bridge methods (join key create/delete, delete household, clear checked items) run a query and a batch in one
    // Swift call, so Kotlin can't tell which step failed: their operations name both as "query ... + batch ...".
    override suspend fun createHouseholdJoinKey(userId: String): String =
        suspendCancellableCoroutine { continuation ->
            bridge.createHouseholdJoinKey(userId) { key, error ->
                if (key != null) {
                    continuation.resume(key)
                } else {
                    val operation = "query joinKeys where userId == $userId + batch replace join key of user $userId"
                    continuation.resumeWithException(error.orUnknown("Creating join key failed").withOperation(operation))
                }
            }
        }

    override suspend fun deleteHouseholdJoinKey(userId: String) =
        suspendCancellableCoroutine { continuation ->
            bridge.deleteHouseholdJoinKey(userId) { error ->
                if (error == null) {
                    continuation.resume(Unit)
                } else {
                    continuation.resumeWithException(
                        error.toDataException().withOperation(
                            "query joinKeys where userId == $userId + batch delete join keys of user $userId",
                        ),
                    )
                }
            }
        }

    override fun getHouseholdJoinKey(userId: String): Flow<String?> =
        flow {
            val key =
                suspendCancellableCoroutine<String?> { continuation ->
                    bridge.getHouseholdJoinKey(userId) { key, error ->
                        if (error == null) {
                            continuation.resume(key)
                        } else {
                            continuation.resumeWithException(
                                error.toDataException().withOperation("query joinKeys where userId == $userId"),
                            )
                        }
                    }
                }
            emit(key)
        }

    override suspend fun getJoinKeyUserId(joinKey: String): String? =
        suspendCancellableCoroutine { continuation ->
            bridge.getJoinKeyUserId(joinKey) { userId, error ->
                if (error == null) {
                    continuation.resume(userId)
                } else {
                    // The join key is a document id but also a secret, so it is never part of the operation.
                    continuation.resumeWithException(error.toDataException().withOperation("get joinKeys/<key>"))
                }
            }
        }

    override suspend fun addMemberToHousehold(
        householdId: String,
        userId: String,
        joinKey: String,
    ) = write(operation = "batch add member $userId to household $householdId and delete joinKeys/<key>") {
        bridge.addMemberToHousehold(householdId, userId, joinKey, it)
    }

    override suspend fun removeMemberFromHousehold(
        householdId: String,
        memberId: String,
    ) = write(operation = "update households/$householdId remove member $memberId") {
        bridge.removeMemberFromHousehold(householdId, memberId, it)
    }

    override suspend fun deleteHousehold(householdId: String) =
        write(
            operation = "query households/$householdId/items, households/$householdId/recipes, households/$householdId/mealPlan " +
                "+ batch delete household $householdId",
        ) { bridge.deleteHousehold(householdId, it) }

    override fun observeHouseholds(userId: String): Flow<List<HouseholdDto>> =
        callbackFlow {
            val handle =
                bridge.observeHouseholds(
                    userId = userId,
                    onChange = { trySend(it) },
                    onError = { close(it.toDataException().withOperation("listen households where joinedMembers contains $userId")) },
                )
            awaitClose { handle.remove() }
        }

    override fun observeItems(householdId: String): Flow<List<ArticleItemDto>> =
        callbackFlow {
            val handle =
                bridge.observeItems(
                    householdId = householdId,
                    onChange = { trySend(it) },
                    onError = { close(it.toDataException().withOperation("listen households/$householdId/items")) },
                )
            awaitClose { handle.remove() }
        }

    override suspend fun createHousehold(
        ownerId: String,
        name: String,
        description: String,
    ): String =
        suspendCancellableCoroutine { continuation ->
            bridge.createHousehold(ownerId, name, description) { id, error ->
                if (id != null) {
                    continuation.resume(id)
                } else {
                    // The id is generated by the bridge and unknown on failure.
                    continuation.resumeWithException(
                        error.orUnknown("Creating household failed").withOperation("set households/<new> (owner $ownerId)"),
                    )
                }
            }
        }

    override suspend fun updateHousehold(
        householdId: String,
        name: String,
        description: String,
    ) = write(operation = "update households/$householdId") { bridge.updateHousehold(householdId, name, description, it) }

    override suspend fun addItem(
        householdId: String,
        text: String,
        position: Double,
    ) = write(operation = "set households/$householdId/items/<new>") { bridge.addItem(householdId, text, position, it) }

    override suspend fun updateItemText(
        householdId: String,
        itemId: String,
        text: String,
    ) = write(operation = "update households/$householdId/items/$itemId") { bridge.updateItemText(householdId, itemId, text, it) }

    override suspend fun setItemChecked(
        householdId: String,
        itemId: String,
        isChecked: Boolean,
        position: Double,
    ) = write(operation = "update households/$householdId/items/$itemId") {
        bridge.setItemChecked(householdId, itemId, isChecked, position, it)
    }

    override suspend fun moveItem(
        householdId: String,
        itemId: String,
        position: Double,
    ) = write(operation = "update households/$householdId/items/$itemId") { bridge.moveItem(householdId, itemId, position, it) }

    override suspend fun deleteItem(
        householdId: String,
        itemId: String,
    ) = write(operation = "delete households/$householdId/items/$itemId") { bridge.deleteItem(householdId, itemId, it) }

    override suspend fun clearCheckedItems(householdId: String) =
        write(
            operation = "query households/$householdId/items where isChecked == true + batch clear checked items of household $householdId",
        ) { bridge.clearCheckedItems(householdId, it) }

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

private fun BridgeError?.orUnknown(message: String): DataException =
    this?.toDataException() ?: DataException(reason = DataException.Reason.Unknown, message = message)
