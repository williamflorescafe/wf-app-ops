package com.example.wfappops.orders.data

import com.example.wfappops.orders.model.FulfillmentAction
import com.example.wfappops.orders.model.isWaiterAction
import com.example.wfappops.orders.model.KitchenItemStatus
import com.example.wfappops.orders.model.OrderLine
import com.example.wfappops.orders.model.TableVisit
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

internal fun TableVisit.waiterActions(line: OrderLine): List<FulfillmentAction> = fulfillmentActions(line).filter { it.isWaiterAction }

internal data class PreparationCommand(val orderId: String, val action: FulfillmentAction, val body: String, val acknowledgedVersion: Int? = null) {
    fun encode(): String = JSONObject().put("order", orderId).put("action", action.name).put("body", JSONObject(body)).put("acknowledged_version", acknowledgedVersion ?: JSONObject.NULL).toString()
    companion object {
        fun decode(value: String): PreparationCommand = JSONObject(value).let {
            PreparationCommand(it.getString("order"), FulfillmentAction.valueOf(it.getString("action")), it.getJSONObject("body").toString(),
                if (it.isNull("acknowledged_version")) null else it.getInt("acknowledged_version").also { version -> require(version > 0) })
        }
    }
}

internal fun TableVisit.preparationAction(line: OrderLine): FulfillmentAction? {
    val action = when (line.dispatchStatus) {
        KitchenItemStatus.READY -> FulfillmentAction.DELIVER
        else -> return null
    }
    return action.takeIf { it in waiterActions(line) }
}

internal fun TableVisit.fulfillmentActions(line: OrderLine): List<FulfillmentAction> {
    if (closed || pendingSend != null || pendingCancellation != null || pendingPreparation != null || pendingClose != null || line.isCanceled ||
        line.remoteUnitIds.size !in 1..100 || line.remoteUnitIds.size != line.quantity || line.remoteUnitIds.distinct().size != line.quantity) return emptyList()
    return FulfillmentAction.entries.filter { action -> line.remoteUnitIds.all { id ->
        remoteFulfillment[id]?.let(::FulfillmentUnit)?.let { unit ->
            unit.orderId == remoteOrderId && (action.legacy || unit.version != null) && unit.allows(action.capability) &&
                unit.status != KitchenItemStatus.CANCELED && (action.correction == null || unit.correctionId(action) != null)
        } == true
    } }
}

/** Cada acción usa la revisión de su registro: seguimiento o confirmación de entrega anterior. */
internal fun capturePreparation(visit: TableVisit, line: OrderLine, requested: FulfillmentAction? = null,
                                reason: String = "", confirmed: Boolean = false): PreparationCommand {
    val action = requireNotNull(requested ?: visit.preparationAction(line)) { "Actualiza el producto: esta acción no está disponible." }
    require(action in visit.fulfillmentActions(line))
    if (action.needsReason) require(reason.trim().length in 3..1000 && confirmed) { "Escribe el motivo y confirma la corrección o entrega observada." }
    val units = JSONArray(line.remoteUnitIds.map { id ->
        val unit = FulfillmentUnit(checkNotNull(visit.remoteFulfillment[id]))
        JSONObject().put("unit_id", id).put("expected_version", unit.versionFor(action) ?: JSONObject.NULL).also { entry ->
            action.correction?.let { entry.put(if (action == FulfillmentAction.REVOKE_LEGACY) "corrects_operation_id" else "corrects_event_id", unit.correctionId(action)) }
        }
    })
    val body = JSONObject().put("client_operation_id", UUID.randomUUID().toString()).put("units", units)
    if (action.needsReason) body.put("reason", reason.trim()).put(
        if (action == FulfillmentAction.CONFIRM_LEGACY) "confirm_observed_delivery" else "confirm_recording_error", true)
    return PreparationCommand(checkNotNull(visit.remoteOrderId), action, body.toString())
}

internal fun validatePreparation(visit: TableVisit, command: PreparationCommand) {
    require(!visit.closed && visit.remoteOrderId == command.orderId && visit.pendingSend == null && visit.pendingCancellation == null && visit.pendingClose == null)
    val body = JSONObject(command.body)
    UUID.fromString(body.getString("client_operation_id"))
    if (command.action.needsReason) {
        require(body.getString("reason").trim().length in 3..1000)
        require(body.getBoolean(if (command.action == FulfillmentAction.CONFIRM_LEGACY) "confirm_observed_delivery" else "confirm_recording_error"))
    }
    val units = body.getJSONArray("units")
    require(units.length() in 1..100)
    val seen = mutableSetOf<String>()
    for (index in 0 until units.length()) {
        val selection = units.getJSONObject(index)
        val id = selection.getString("unit_id")
        require(seen.add(id))
        val current = FulfillmentUnit(checkNotNull(visit.remoteFulfillment[id]))
        val expected = if (selection.isNull("expected_version")) null else selection.getInt("expected_version")
        require((command.action.legacy || expected != null) && current.orderId == command.orderId && current.versionFor(command.action) == expected &&
            current.allows(command.action.capability) && current.status != KitchenItemStatus.CANCELED) {
            "El producto cambió. Actualízalo antes de confirmar."
        }
        command.action.correction?.let {
            val key = if (command.action == FulfillmentAction.REVOKE_LEGACY) "corrects_operation_id" else "corrects_event_id"
            require(selection.getString(key) == current.correctionId(command.action))
        }
    }
}

private fun FulfillmentUnit.versionFor(action: FulfillmentAction): Int? =
    if (action.legacy) legacyVersion else version

private fun FulfillmentUnit.correctionId(action: FulfillmentAction): String? {
    val json = JSONObject(payload)
    val value = if (action == FulfillmentAction.REVOKE_LEGACY)
        json.optJSONObject("legacy_confirmation")?.optString("confirmation_operation_id")
        else action.correction?.let { if (json.isNull(it)) null else json.getString(it) }
    return value?.takeIf { runCatching { UUID.fromString(it).toString().equals(it, true) }.getOrDefault(false) }
}
