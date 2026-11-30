package com.example.wfappops.orders.domain

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RefreshOrderSnapshotTest {
    @Test fun savesTheOrderBeforeAttemptingOptionalTracking() = runBlocking {
        val events = mutableListOf<String>()
        val result = refreshOrderSnapshot(
            loadOrder = { events += "fetch-order"; "order" },
            saveOrder = { events += "save-$it" },
            loadTracking = { events += "fetch-tracking"; throw IOException("denied") },
            saveTracking = { _: Nothing -> fail("No tracking to persist") },
            classifyFailure = { TrackingWarning.ACCESS_DENIED }
        )
        assertEquals(listOf("fetch-order", "save-order", "fetch-tracking"), events)
        assertEquals(TrackingWarning.ACCESS_DENIED, result.trackingWarning)
    }

    @Test fun successfulTrackingClearsTheWarning() = runBlocking {
        var stored = ""
        val result = refreshOrderSnapshot(
            loadOrder = { "order" }, saveOrder = {}, loadTracking = { "served" },
            saveTracking = { stored = it }, classifyFailure = { error("Unexpected failure") }
        )
        assertEquals("served", stored)
        assertNull(result.trackingWarning)
    }

    @Test fun aStorageFailureIsNotMisreportedAsAReadWarning() {
        assertThrows(IOException::class.java) { runBlocking {
            refreshOrderSnapshot(loadOrder = { 1 }, saveOrder = { throw IOException("disk") },
                loadTracking = { fail("Must not request tracking"); 1 }, saveTracking = {},
                classifyFailure = { error("Must not hide disk failure") })
        } }
    }

    @Test fun cancellationIsPropagatedWithoutAnAvailabilityWarning() {
        assertThrows(CancellationException::class.java) { runBlocking {
            refreshOrderSnapshot(loadOrder = { 1 }, saveOrder = {},
                loadTracking = { throw CancellationException() }, saveTracking = { _: Nothing -> },
                classifyFailure = { error("Must not hide cancellation") })
        } }
    }

    @Test fun authenticationFailureCanInvalidateTheSession() {
        class AuthenticationFailure : IOException()
        assertThrows(AuthenticationFailure::class.java) { runBlocking {
            refreshOrderSnapshot(loadOrder = { 1 }, saveOrder = {},
                loadTracking = { throw AuthenticationFailure() }, saveTracking = { _: Nothing -> },
                classifyFailure = { throw it })
        } }
    }
}
