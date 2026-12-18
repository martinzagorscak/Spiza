package com.mzagorscak.spiza.crash

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import assertk.assertions.prop
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test

class DataOperationTest {
    // DataException as the original error: dataErrorReason() is platform-specific, but classifies it the same on JVM and iOS.
    private fun failure(reason: DataException.Reason) = DataException(reason = reason, message = "${reason.name} failure")

    @Test
    fun withOperation_prefixesMessageWithOperation() {
        val original = DataException(DataException.Reason.PermissionDenied, "PERMISSION_DENIED: Missing or insufficient permissions.")

        val wrapped = original.withOperation("listen households/abc123/items")

        assertThat(wrapped.message)
            .isEqualTo("listen households/abc123/items: PERMISSION_DENIED: Missing or insufficient permissions.")
    }

    @Test
    fun withOperation_usesOperationAsMessage_whenOriginalHasNoMessage() {
        val original = DataException(reason = DataException.Reason.Unknown, message = null)

        val wrapped = original.withOperation("get users/u1")

        assertThat(wrapped.message).isEqualTo("get users/u1")
    }

    @Test
    fun withOperation_keepsOriginalAsCause() {
        val original = failure(DataException.Reason.Unknown)

        val wrapped = original.withOperation("get users/u1")

        assertThat(wrapped.cause).isSameInstanceAs(original)
    }

    @Test
    fun withOperation_preservesReason_forEveryReason() {
        DataException.Reason.entries.forEach { reason ->
            val wrapped = failure(reason).withOperation("update households/h1")

            assertThat(wrapped).isInstanceOf<DataException>().prop(DataException::reason).isEqualTo(reason)
            assertThat(wrapped.dataErrorReason()).isEqualTo(reason)
        }
    }

    @Test
    fun withOperation_keepsQuotaDetection() {
        assertThat(failure(DataException.Reason.QuotaExceeded).withOperation("set households/h1/items/i1").isQuotaExceeded()).isTrue()
        assertThat(failure(DataException.Reason.Offline).withOperation("set households/h1/items/i1").isQuotaExceeded()).isFalse()
    }

    @Test
    fun withOperation_returnsCancellationUnchanged() {
        val cancellation = CancellationException("cancelled")

        val result = cancellation.withOperation("listen households/h1/items")

        assertThat(result).isSameInstanceAs(cancellation)
    }
}
