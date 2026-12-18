package com.mzagorscak.spiza.data.account

import com.mzagorscak.spiza.data.BridgeError

/** Implemented in Swift (iosApp), which owns FirebaseFirestore. Must behave like `FirestoreAccountDataSource`. */
interface IosAccountBridge {
    /**
     * See [AccountDataSource.deleteAccountData]: `.server` reads, then one batch per owned household and a final batch.
     * [error] is the first failure (nothing after it is attempted), null when everything was deleted.
     *
     * Known difference from Android, accepted: the Swift callback chain can not be cancelled, so when the caller's timeout
     * (`DELETE_ACCOUNT_DATA_TIMEOUT_MS`) cancels the coroutine, the remaining batches still run and may finish deleting the data
     * after the user was told the deletion failed. The auth user is kept either way, and the deletion is idempotent, so a retry
     * completes it.
     */
    fun deleteAccountData(
        userId: String,
        onComplete: (error: BridgeError?) -> Unit,
    )
}
