package com.example.wfappops.orders.data

import com.example.wfappops.orders.model.*
import java.time.Instant
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class OpsFulfillmentTest {
    private val order = UUID.randomUUID().toString()
    private val round = UUID.randomUUID().toString()
    private val station = UUID.randomUUID().toString()
    private val first = UUID.randomUUID().toString()
    private val second = UUID.randomUUID().toString()
    private fun unit(id: String = first, preparation: String = "ready", delivery: String = "pending", version: Int = 2) = JSONObject()
        .put("id", id).put("order", JSONObject().put("id", order).put("number", 12))
        .put("round", JSONObject().put("id", round).put("sequence", 1))
        .put("station", JSONObject().put("id", station).put("name_at_send", "Cocina"))
        .put("order_item_status", "sent").put("preparation_status", preparation).put("delivery_status", delivery)
        .put("fulfillment_version", JSONObject.NULL).put("fulfillment", JSONObject()
            .put("version", version).put("preparation_status", preparation).put("delivery_status", delivery)
            .put("ready_at", "2026-11-27T23:41:15.399Z"))
    private fun page(data: JSONArray, next: String? = null) = JSONObject().put("data", data)
        .put("meta", JSONObject().put("per_page", 25).put("next_cursor", next ?: JSONObject.NULL).put("prev_cursor", JSONObject.NULL))
        .put("summary", JSONObject().put("all_delivered", true).put("active_units", 0)).toString()
    private fun service() = TableService(listOf(TableVisit("visit", 1, apiBacked = true, locationId = "1",
        remoteOrderId = order, remoteVersion = 7, orderNumber = 12, remoteTotalMinor = 2800,
        dispatches = listOf(OrderDispatch(Instant.EPOCH, "Colaborador", listOf(
            OrderLine("Café", 2, 1400, kitchenStatus = KitchenItemStatus.SENT, remoteUnitIds = listOf(first, second))
        ), remoteId = round)))))

    @Test fun parsesStationsAndCursorWithoutTreatingSummaryAsUnitState() {
        val result = parseStations(page(JSONArray().put(JSONObject().put("id", station).put("name", "Cocina").put("is_active", true)), "a+/=?"))
        assertEquals("Cocina", result.data.single().name)
        assertEquals("a+/=?", result.next)
        assertTrue(parseFulfillmentUnits(page(JSONArray())).data.isEmpty())
    }
    @Test fun preparationAndDeliveryRemainIndependent() {
        val ready = parseFulfillmentUnits(page(JSONArray().put(unit())), stationId = station).data.single()
        assertEquals(KitchenItemStatus.READY, ready.status)
        assertEquals(2, ready.version)
        assertEquals(KitchenItemStatus.DELIVERED, parseFulfillmentUnits(page(JSONArray().put(unit(delivery = "delivered"))), orderId = order).data.single().status)
    }
    @Test fun rejectsCrossStationCrossOrderAndContradictoryVersions() {
        assertThrows(IllegalArgumentException::class.java) { parseFulfillmentUnits(page(JSONArray().put(unit())), stationId = UUID.randomUUID().toString()) }
        assertThrows(IllegalArgumentException::class.java) { parseFulfillmentUnits(page(JSONArray().put(unit())), orderId = UUID.randomUUID().toString()) }
        assertThrows(IllegalArgumentException::class.java) { parseFulfillmentUnits(page(JSONArray().put(unit().put("fulfillment_version", 3)))) }
    }
    @Test fun readsAllPagesAndRejectsCursorCycles() {
        val seen = mutableListOf<String?>()
        assertEquals(listOf(1, 2), readAllPages { cursor -> seen += cursor; OpsPage(listOf(if (cursor == null) 1 else 2), if (cursor == null) "next" else null, null, 25, "{}") })
        assertEquals(listOf(null, "next"), seen)
        assertThrows(IllegalStateException::class.java) { readAllPages { OpsPage(emptyList<Int>(), "loop", null, 25, "{}") } }
    }
    @Test fun splitsMixedUnitStatesWithoutChangingMoneyAndSelectsCorrectCancellationIds() {
        val units = parseFulfillmentUnits(page(JSONArray().put(unit()).put(unit(second, delivery = "delivered")))).data
        val displayed = service().mergeFulfillment("1", units).withRemoteFulfillment().visits.single()
        val lines = displayed.dispatches.single().lines
        assertEquals(listOf(KitchenItemStatus.READY, KitchenItemStatus.DELIVERED), lines.map { it.dispatchStatus })
        assertEquals(2800L, lines.sumOf { it.totalInCents })
        assertEquals(12, displayed.orderNumber)
        val capture = JSONObject(captureUnitCancellation(displayed, 0, setOf(0), "Cliente desistió", 7))
        assertEquals(first, capture.getJSONArray("unit_ids").getString(0))
        assertEquals(1, capture.getJSONArray("unit_ids").length())
        assertThrows(IllegalArgumentException::class.java) { captureUnitCancellation(displayed, 0, setOf(1), "Cliente desistió", 7) }
    }
    @Test fun ignoresOlderFulfillmentAndOtherLocations() {
        val newer = parseFulfillmentUnits(page(JSONArray().put(unit(delivery = "delivered", version = 4)))).data
        val older = parseFulfillmentUnits(page(JSONArray().put(unit(version = 3)))).data
        val saved = service().mergeFulfillment("1", newer).mergeFulfillment("1", older)
        assertEquals(KitchenItemStatus.DELIVERED, saved.withRemoteFulfillment().visits.single().dispatches.single().lines.first().dispatchStatus)
        assertTrue(service().mergeFulfillment("2", newer).visits.single().remoteFulfillment.isEmpty())
    }
    @Test fun legacyConfirmationUsesItsOwnVersionAndCannotOverwriteTrackedState() {
        fun legacy(version: Int, confirmed: Boolean) = FulfillmentUnit(unit()
            .put("fulfillment", JSONObject.NULL)
            .put("legacy_confirmation", JSONObject().put("version", version).put("confirmed", confirmed)).toString())
        val saved = service().mergeFulfillment("1", listOf(legacy(1, false)))
            .mergeFulfillment("1", listOf(legacy(2, true)))
            .mergeFulfillment("1", listOf(legacy(1, false)))
        assertEquals(KitchenItemStatus.DELIVERED, FulfillmentUnit(saved.visits.single().remoteFulfillment.getValue(first)).status)
        val revoked = saved.mergeFulfillment("1", listOf(legacy(3, false)))
        assertEquals(KitchenItemStatus.READY, FulfillmentUnit(revoked.visits.single().remoteFulfillment.getValue(first)).status)
        val tracked = revoked.mergeFulfillment("1", listOf(FulfillmentUnit(unit(version = 4).toString())))
            .mergeFulfillment("1", listOf(legacy(9, true)))
        assertEquals(4, FulfillmentUnit(tracked.visits.single().remoteFulfillment.getValue(first)).version)
    }

}
