package com.mzagorscak.spiza.data

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isSameInstanceAs
import assertk.assertions.prop
import com.mzagorscak.spiza.crash.DataException
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test

class DataCallTest {
    @Test
    fun dataCall_returnsResult_whenBlockSucceeds() {
        val result = dataCall("get users/u1") { 42 }

        assertThat(result).isEqualTo(42)
    }

    // region Error handling

    // A FirebaseFirestoreException can not be created on the JVM host (its initializer needs the Android runtime), so the
    // Firestore classification is covered by IOException here and by the DataException-based tests in commonTest.
    @Test
    fun dataCall_tagsFailureWithOperation_keepingReasonAndCause() {
        val offline = IOException("no network")

        val failure = assertFailure { dataCall("get users/u1") { throw offline } }

        failure.isInstanceOf<DataException>().prop(DataException::reason).isEqualTo(DataException.Reason.Offline)
        failure.prop(Throwable::message).isEqualTo("get users/u1: no network")
        failure.prop(Throwable::cause).isSameInstanceAs(offline)
    }

    @Test
    fun dataCall_rethrowsCancellationUnchanged() {
        val cancellation = CancellationException("cancelled")

        val failure = assertFailure { dataCall("get users/u1") { throw cancellation } }

        failure.isSameInstanceAs(cancellation)
    }

    // endregion
}
