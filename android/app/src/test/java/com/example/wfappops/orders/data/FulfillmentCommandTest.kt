package com.example.wfappops.orders.data

import com.example.wfappops.orders.model.*
import java.time.Instant
import java.util.UUID
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class FulfillmentCommandTest {
    @Test fun waiterNeverReceivesKitchenActionsEvenWhenBackendAllowsThem() {
        assertEquals(setOf(FulfillmentAction.DELIVER, FulfillmentAction.UNDO, FulfillmentAction.CONFIRM_LEGACY,
            FulfillmentAction.REVOKE_LEGACY), visit().waiterActions(line()).toSet())
        assertNull(visit().preparationAction(line()))
        assertNull(visit().preparationAction(line().copy(kitchenStatus = KitchenItemStatus.IN_PREPARATION)))
        val ready = visit().copy(remoteFulfillment = visit().remoteFulfillment.mapValues {
            JSONObject(it.value).put("preparation_status", "ready").toString()
        })
        assertEquals(FulfillmentAction.DELIVER, ready.preparationAction(line().copy(kitchenStatus = KitchenItemStatus.READY)))
        assertFalse(FulfillmentAction.START.isWaiterAction)
        assertFalse(FulfillmentAction.READY.isWaiterAction)
        assertFalse(FulfillmentAction.REOPEN.isWaiterAction)
    }
    private val order = UUID.randomUUID().toString()
    private val first = UUID.randomUUID().toString()
    private val second = UUID.randomUUID().toString()
    private val event = UUID.randomUUID().toString()
    private val legacyOperation = UUID.randomUUID().toString()
    private fun payload(id: String, version: Int? = 3): String = JSONObject().put("id", id)
        .put("order", JSONObject().put("id", order)).put("round", JSONObject().put("id", order))
        .put("order_item_status", "sent").put("preparation_status", "queued").put("delivery_status", "pending")
        .put("fulfillment_version", version ?: JSONObject.NULL)
        .put("last_preparation_event_id", event).put("last_delivery_event_id", event)
        .put("legacy_confirmation", JSONObject().put("confirmed", false).put("confirmation_operation_id", legacyOperation))
        .put("capabilities", JSONObject().also { caps -> FulfillmentAction.entries.forEach { caps.put(it.capability, true) } }).toString()
    private fun visit() = TableVisit("visit", 1, remoteOrderId = order, remoteVersion = 88,
        remoteFulfillment = mapOf(first to payload(first, 3), second to payload(second, 9)))
    private fun line() = OrderLine("Café", 2, 1400, kitchenStatus = KitchenItemStatus.SENT, remoteUnitIds = listOf(first, second))

    @Test fun startAndReadyUseEachUnitVersionAndRetainExactRetry() {
        listOf(FulfillmentAction.START, FulfillmentAction.READY, FulfillmentAction.DELIVER).forEach { action ->
            val command = capturePreparation(visit(), line(), action)
            val body = JSONObject(command.body)
            assertEquals(3, body.getJSONArray("units").getJSONObject(0).getInt("expected_version"))
            assertEquals(9, body.getJSONArray("units").getJSONObject(1).getInt("expected_version"))
            assertEquals(command, PreparationCommand.decode(command.encode()))
            validatePreparation(visit(), command)
        }
    }
    @Test fun correctionsRequireReasonExplicitConfirmationAndCorrectEvent() {
        listOf(FulfillmentAction.REOPEN, FulfillmentAction.UNDO, FulfillmentAction.REVOKE_LEGACY).forEach { action ->
            assertThrows(IllegalArgumentException::class.java) { capturePreparation(visit(), line(), action, "Motivo", false) }
            assertThrows(IllegalArgumentException::class.java) { capturePreparation(visit(), line(), action, "no", true) }
            val command = capturePreparation(visit(), line(), action, "Error al registrar", true)
            val body = JSONObject(command.body)
            assertTrue(body.getBoolean("confirm_recording_error"))
            val key = if (action == FulfillmentAction.REVOKE_LEGACY) "corrects_operation_id" else "corrects_event_id"
            assertEquals(if (action == FulfillmentAction.REVOKE_LEGACY) legacyOperation else event,
                body.getJSONArray("units").getJSONObject(0).getString(key))
            validatePreparation(visit(), command)
        }
    }
    @Test fun legacyActionsUseConfirmationRevisionInsteadOfFulfillmentRevision() {
        val units = mapOf(first to payload(first, null), second to payload(second, 9)).mapValues { (_, value) ->
            val json = JSONObject(value)
            json.getJSONObject("legacy_confirmation").put("version", 1)
            json.toString()
        }
        val source = visit().copy(remoteFulfillment = units)
        listOf(FulfillmentAction.CONFIRM_LEGACY, FulfillmentAction.REVOKE_LEGACY).forEach { action ->
            val command = capturePreparation(source, line(), action, "Corrección observada", true)
            val body = JSONObject(command.body).getJSONArray("units")
            assertEquals(1, body.getJSONObject(0).getInt("expected_version"))
            assertEquals(1, body.getJSONObject(1).getInt("expected_version"))
            validatePreparation(source, command)
        }
    }

    @Test fun rejectsChangedLegacyRevisionWhileFulfillmentIsStillNull() {
        val json = JSONObject(payload(first, null))
        json.getJSONObject("legacy_confirmation").put("version", 1)
        val source = visit().copy(remoteFulfillment = mapOf(first to json.toString()))
        val selected = line().copy(quantity = 1, remoteUnitIds = listOf(first))
        val command = capturePreparation(source, selected, FulfillmentAction.REVOKE_LEGACY, "Error al registrar", true)
        json.getJSONObject("legacy_confirmation").put("version", 2)
        val newer = source.copy(remoteFulfillment = mapOf(first to json.toString()))
        assertThrows(IllegalArgumentException::class.java) { validatePreparation(newer, command) }
    }

    @Test fun legacyPreservesNullVersionAndUsesObservedDeliveryConfirmation() {
        val source = visit().copy(remoteFulfillment = mapOf(first to payload(first, null), second to payload(second, null)))
        val command = capturePreparation(source, line(), FulfillmentAction.CONFIRM_LEGACY, "Entrega observada", true)
        val body = JSONObject(command.body)
        assertTrue(body.getBoolean("confirm_observed_delivery"))
        assertTrue(body.getJSONArray("units").getJSONObject(0).isNull("expected_version"))
        validatePreparation(source, command)
        assertFalse(FulfillmentAction.START in source.fulfillmentActions(line()))
    }
    @Test fun rejectsChangedVersionChangedEventAndUnavailableCapability() {
        val command = capturePreparation(visit(), line(), FulfillmentAction.REOPEN, "Error al registrar", true)
        val newer = visit().copy(remoteFulfillment = visit().remoteFulfillment + (first to payload(first, 4)))
        assertThrows(IllegalArgumentException::class.java) { validatePreparation(newer, command) }
        val changed = JSONObject(payload(first)).put("last_preparation_event_id", UUID.randomUUID().toString()).toString()
        assertThrows(IllegalArgumentException::class.java) { validatePreparation(visit().copy(remoteFulfillment = visit().remoteFulfillment + (first to changed)), command) }
        val blocked = JSONObject(payload(first)).put("capabilities", JSONObject()).toString()
        assertFalse(FulfillmentAction.START in visit().copy(remoteFulfillment = visit().remoteFulfillment + (first to blocked)).fulfillmentActions(line()))
    }
    @Test fun missingCorrectionEventAndDuplicateUnitsDoNotExposeActions() {
        val noEvent = JSONObject(payload(first)).put("last_preparation_event_id", JSONObject.NULL).toString()
        assertFalse(FulfillmentAction.REOPEN in visit().copy(remoteFulfillment = visit().remoteFulfillment + (first to noEvent)).fulfillmentActions(line()))
        assertTrue(visit().fulfillmentActions(line().copy(remoteUnitIds = listOf(first, first))).isEmpty())
    }
    private fun readiness(canClose: Boolean, blockers: List<String> = emptyList()): String = JSONObject().put("data", JSONObject()
        .put("order_id", order).put("order_version", 9876543210L).put("can_close", canClose)
        .put("blockers", org.json.JSONArray(blockers)).put("delivery_summary", JSONObject())).toString()
    @Test fun closeRequiresAuthoritativeReadinessAndKeepsLargeVersion() {
        val ready = parseClosureReadiness(readiness(true), order)
        val capture = JSONObject(captureClosure(ready))
        assertEquals(9876543210L, capture.getLong("expected_version"))
        assertTrue(capture.getBoolean("confirm_attention_finished"))
        assertThrows(IllegalArgumentException::class.java) { captureClosure(parseClosureReadiness(readiness(false), order)) }
        assertThrows(IllegalArgumentException::class.java) { captureClosure(parseClosureReadiness(readiness(true, listOf("pending_delivery")), order)) }
    }
    @Test fun closeReceiptMustMatchDecisionOrderAndClosedStatus() {
        val body = JSONObject(captureClosure(parseClosureReadiness(readiness(true), order)))
        val data = JSONObject().put("closure_id", body.getString("client_close_id")).put("order_id", order)
            .put("order_version", 9876543211L).put("status", "closed").put("closed_at", Instant.EPOCH.toString())
            .put("replayed", true).put("released_table_id", "1")
        assertEquals(9876543211L, validateClosureReceipt(JSONObject().put("data", data).toString(), body, order))
        data.put("closure_id", UUID.randomUUID().toString())
        assertEquals(9876543211L, validateClosureReceipt(JSONObject().put("data", data).toString(), body, order))
        data.put("order_id", UUID.randomUUID().toString())
        assertThrows(IllegalArgumentException::class.java) { validateClosureReceipt(JSONObject().put("data", data).toString(), body, order) }
    }
    @Test fun acknowledgedOperationSurvivesCacheRoundTrip() {
        val command = PreparationCommand(java.util.UUID.randomUUID().toString(), FulfillmentAction.DELIVER, "{}", 8)
        assertEquals(command, PreparationCommand.decode(command.encode()))
        val legacy = org.json.JSONObject(command.encode()).also { it.remove("acknowledged_version") }
        assertNull(PreparationCommand.decode(legacy.toString()).acknowledgedVersion)
    }

}
