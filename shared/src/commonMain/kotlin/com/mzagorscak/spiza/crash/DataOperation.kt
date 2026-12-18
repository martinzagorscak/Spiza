package com.mzagorscak.spiza.crash

import kotlin.coroutines.cancellation.CancellationException

/**
 * Wraps this data source failure in a [DataException] whose message starts with the [operation] that failed,
 * e.g. `listen households/abc123/items: PERMISSION_DENIED: Missing or insufficient permissions.`
 *
 * Firestore never says which security rule denied a request, so the operation (verb + path or query, mirroring the
 * `match` paths in firestore.rules) is what lets a logged denial be mapped to a rule. The wrapper keeps the original
 * [dataErrorReason] (so `PermissionDenied`, `Offline`, `QuotaExceeded`, ... still classify the same) and keeps `this` as cause.
 *
 * [operation] must not contain PII: user ids and household ids are fine; emails, names, item text and join keys are not
 * (a join key is the document id in `joinKeys/{joinKey}`, write it as `joinKeys/<key>`).
 *
 * A [CancellationException] is returned unchanged: it is not a failure, and wrapping it would turn a cancelled
 * coroutine into an error. Returning `this` (instead of throwing) keeps the helper safe inside listener callbacks
 * and `close(...)` / `resumeWithException(...)`, which all accept any [Throwable].
 */
fun Throwable.withOperation(operation: String): Throwable =
    if (this is CancellationException) {
        this
    } else {
        DataException(
            reason = dataErrorReason(),
            message = message?.let { "$operation: $it" } ?: operation,
            cause = this,
        )
    }
