package com.example.wfappops.orders.data

import com.example.wfappops.orders.model.*
import java.time.Instant
import java.util.UUID
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CancelOrderUnitsTest {
    private val orderId = UUID.randomUUID().toString()
    private val selected = UUID.randomUUID().toString()
    private val other = UUID.randomUUID().toString()
    private fun visit(status: KitchenItemStatus = KitchenItemStatus.IN_PREPARATION) = TableVisit(
        "visit", 1, remoteOrderId = orderId, remoteVersion = 7,
        dispatches = listOf(OrderDispatch(Instant.EPOCH, "Colaborador", listOf(
            OrderLine("Café", 1, 1450, kitchenStatus = status, remoteUnitIds = listOf(selected)),
            OrderLine("Postre", 1, 900, kitchenStatus = KitchenItemStatus.SENT, remoteUnitIds = listOf(other))
        )))
    )
    @Test fun capturesOnlySelectedUnitsWithReasonAndViewedVersion() {
        val body = JSONObject(captureUnitCancellation(visit(), 0, setOf(0), "  Cliente desistió  ", 7))
        assertEquals(listOf(selected), (0 until body.getJSONArray("unit_ids").length()).map { body.getJSONArray("unit_ids").getString(it) })
        assertEquals("Cliente desistió", body.getString("reason"))
        assertEquals(7, body.getInt("expected_version"))
        UUID.fromString(body.getString("client_operation_id"))
    }
    @Test fun rejectsServedCanceledMissingIdsAndStaleVersion() {
        listOf(KitchenItemStatus.DELIVERED, KitchenItemStatus.CANCELED).forEach { status ->
            assertThrows(IllegalArgumentException::class.java) { captureUnitCancellation(visit(status), 0, setOf(0), "Motivo", 7) }
        }
        assertThrows(IllegalArgumentException::class.java) { captureUnitCancellation(visit(), 0, setOf(0), "Motivo", 6) }
        assertThrows(IllegalArgumentException::class.java) { captureUnitCancellation(visit(), 0, setOf(0), "no", 7) }
        assertThrows(IllegalArgumentException::class.java) { captureUnitCancellation(visit(), 0, emptySet(), "Motivo", 7) }
    }
    @Test fun replayReceiptAcceptsOriginalDecisionWithoutDependingOnUnitFields() {
        val body = JSONObject(captureUnitCancellation(visit(), 0, setOf(0), "Motivo", 7))
        val data = JSONObject().put("operation_id", body.getString("client_operation_id"))
            .put("order_id", orderId).put("order_version", 8).put("changed", true).put("replayed", true)
            .put("units", org.json.JSONArray().put(JSONObject()))
        assertEquals(8, validateCancellationReceipt(JSONObject().put("data", data).toString(), body, orderId))
        data.put("operation_id", UUID.randomUUID().toString())
        assertEquals(8, validateCancellationReceipt(JSONObject().put("data", data).toString(), body, orderId))
        data.put("order_id", UUID.randomUUID().toString())
        assertThrows(IllegalArgumentException::class.java) { validateCancellationReceipt(JSONObject().put("data", data).toString(), body, orderId) }
    }
}
