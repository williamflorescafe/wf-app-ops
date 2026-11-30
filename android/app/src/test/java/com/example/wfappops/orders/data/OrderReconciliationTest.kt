package com.example.wfappops.orders.data

import com.example.wfappops.orders.model.*
import java.time.Instant
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class OrderReconciliationTest {
    private val orderId = UUID.randomUUID().toString()
    private val unitId = UUID.randomUUID().toString()
    private val worker = TableWorker("1", "Colaborador")
    private val body = JSONObject().put("expected_version", 4).put("unit_ids", JSONArray().put(unitId)).toString()
    private fun order(status: KitchenItemStatus = KitchenItemStatus.CANCELED, version: Int = 5) = OpsOrder(
        orderId, UUID.randomUUID().toString(), "1", 2, "2026-11-28", "open", "3", "3", "3", "PEN", 1400, 1,
        Instant.EPOCH, worker, version,
        listOf(OrderDispatch(Instant.EPOCH, worker.name,
            listOf(OrderLine("Café", 1, 1400, kitchenStatus = status, remoteUnitIds = listOf(unitId)))))
    )
    private fun source() = TableService(listOf(TableVisit("visit", 1, apiBacked = true, locationId = "1",
        remoteOrderId = orderId, remoteVersion = 4, pendingCancellation = body,
        draft = listOf(OrderLine("Postre", 2, 900)))))

    @Test fun aConfirmedCancellationIsSettledByReadingWithoutAnotherWrite() {
        val visit = source().applyRemoteOrderDetail("visit", order(), "Local").visits.single()
        assertNull(visit.pendingCancellation)
        assertEquals(5, visit.remoteVersion)
        assertEquals(KitchenItemStatus.CANCELED, visit.dispatches.single().lines.single().dispatchStatus)
        assertEquals("Postre", visit.draft.single().product)
    }

    @Test fun anUnchangedOrOlderSnapshotDoesNotDiscardAPendingDecision() {
        assertEquals(body, source().applyRemoteOrderDetail("visit", order(KitchenItemStatus.SENT), "Local").visits.single().pendingCancellation)
        assertEquals(body, source().applyRemoteOrderDetail("visit", order(version = 3), "Local").visits.single().pendingCancellation)
    }

    @Test fun aSummaryWithoutUnitDetailCannotConfirmCancellation() {
        assertFalse(order().copy(rounds = null).confirmsCancellation(JSONObject(body)))
    }

    @Test fun aClosedServerOrderClearsItsPendingClosureAndRetainsTheDraft() {
        val source = source().copy(visits = source().visits.map { it.copy(pendingClose = JSONObject().put("expected_version", 4).toString()) })
        val visit = source.applyRemoteOrderDetail("visit", order().copy(status = "closed"), "Local").visits.single()
        assertNull(visit.pendingClose)
        assertTrue(visit.closed)
        assertEquals(2, visit.draft.single().quantity)
    }
}
