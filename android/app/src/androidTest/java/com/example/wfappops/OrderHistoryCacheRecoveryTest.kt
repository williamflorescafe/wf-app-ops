package com.example.wfappops

import androidx.test.platform.app.InstrumentationRegistry
import com.example.wfappops.core.model.ApiException
import com.example.wfappops.home.viewmodel.*
import com.example.wfappops.orders.domain.OrderHistorySource
import com.example.wfappops.orders.domain.TrackingRefreshException
import com.example.wfappops.orders.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class OrderHistoryCacheRecoveryTest {
    @Test fun automaticResumeReusesRecentRefreshButManualAndColdLoadsQueryAgain() = runBlocking<Unit> {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var elapsed = 0L
        var calls = 0
        val source = object : OrderHistorySource {
            override suspend fun refreshOrders(locationId: String, force: Boolean) { calls++ }
            override fun <T> observe(select: (TableService) -> T): Flow<T> = flowOf(select(TableService()))
        }
        val scope = OrderHistoryScope("business", "worker", "1")
        lateinit var model: OrderHistoryViewModel
        suspend fun waitForRefresh() {
            withTimeout(5000) { model.uiState.first { !it.refreshing && it.result?.isSuccess == true } }
        }
        instrumentation.runOnMainSync {
            model = OrderHistoryViewModel(repository = { source }, elapsedMillis = { elapsed })
            model.load(scope, refresh = true, automatic = true)
        }
        try {
            waitForRefresh()
            instrumentation.runOnMainSync {
                assertEquals(1, calls)
                elapsed = 1_000
                model.load(scope, refresh = true, automatic = true)
                assertEquals(1, calls)
                model.load(scope, refresh = true)
            }
            waitForRefresh()
            instrumentation.runOnMainSync {
                assertEquals(2, calls)
                elapsed = 32_000
                model.load(scope, refresh = true, automatic = true)
            }
            waitForRefresh()
            instrumentation.runOnMainSync {
                assertEquals(3, calls)
                model.clear()
                model.load(scope, refresh = true, automatic = true)
            }
            waitForRefresh()
            instrumentation.runOnMainSync { assertEquals(4, calls) }
        } finally {
            instrumentation.runOnMainSync { model.clear() }
        }
    }

    private class Source : OrderHistorySource {
        val content = MutableStateFlow(TableService(listOf(TableVisit("draft", 50, apiBacked = true, locationId = "1",
            localDraftNumber = 1, openedAt = Instant.now(), openedBy = TableWorker("worker", "Colaborador"),
            draft = listOf(OrderLine("Café", 1, 1400))))))
        val failure = CompletableDeferred<Exception>()
        override suspend fun refreshOrders(locationId: String, force: Boolean) { throw failure.await() }
        override fun <T> observe(select: (TableService) -> T): Flow<T> = content.map(select)
    }
    @Test fun cacheAppearsBeforeNetworkAndKeepsObservingAfterFailure() = runBlocking<Unit> {
        val source = Source()
        lateinit var model: OrderHistoryViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            model = OrderHistoryViewModel(repository = { source })
            model.load(OrderHistoryScope("business", "worker", "1"))
        }
        try {
            val initial = withTimeout(5000) { model.uiState.first { it.result?.isSuccess == true } }
            assertTrue(initial.refreshing)
            assertTrue(initial.orders(true)!!.getOrThrow().isNotEmpty())
            source.failure.complete(ApiException(503))
            val failed = withTimeout(5000) { model.uiState.first { it.refreshWarning && !it.refreshing } }
            assertTrue(failed.result!!.isSuccess)
            assertTrue(failed.remoteRefreshFailed)
            source.content.value = source.content.value.copy(visits = source.content.value.visits.map {
                it.copy(draft = listOf(OrderLine("Café", 3, 1400)))
            })
            withTimeout(5000) { model.uiState.first { it.orders(true)?.getOrNull()?.firstOrNull()?.draftProducts?.sumOf { line -> line.quantity } == 3L } }
        } finally { InstrumentationRegistry.getInstrumentation().runOnMainSync { model.clear() } }
    }
    @Test fun preparation403DoesNotInvalidateCachedOrdersOrOccupancy() = runBlocking<Unit> {
        val source = Source(); source.failure.complete(TrackingRefreshException(ApiException(403)))
        lateinit var model: OrderHistoryViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            model = OrderHistoryViewModel(repository = { source }); model.load(OrderHistoryScope("business", "worker", "1"))
        }
        try {
            val state = withTimeout(5000) { model.uiState.first { it.result?.isSuccess == true && it.refreshWarning } }
            assertFalse(state.remoteRefreshFailed)
        } finally { InstrumentationRegistry.getInstrumentation().runOnMainSync { model.clear() } }
    }
    @Test fun unauthenticatedStillDeniesCachedOrders() = runBlocking<Unit> {
        val source = Source(); source.failure.complete(ApiException(401))
        lateinit var model: OrderHistoryViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            model = OrderHistoryViewModel(repository = { source }); model.load(OrderHistoryScope("business", "worker", "1"))
        }
        try { withTimeout(5000) { model.uiState.first { it.result?.isFailure == true } } }
        finally { InstrumentationRegistry.getInstrumentation().runOnMainSync { model.clear() } }
    }
}
