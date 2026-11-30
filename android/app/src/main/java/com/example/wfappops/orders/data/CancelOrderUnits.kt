package com.example.wfappops.orders.data

import com.example.wfappops.orders.model.KitchenItemStatus
import com.example.wfappops.orders.model.TableVisit
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Captura persistente: un reintento conserva versión, motivo, unidades y UUID. */
internal fun captureUnitCancellation(visit: TableVisit, dispatchIndex: Int, indices: Set<Int>, reason: String, version: Int): String {
    require(!visit.closed && visit.remoteOrderId != null && visit.remoteVersion == version && visit.pendingSend == null)
    require(reason.trim().length in 3..255 && indices.isNotEmpty())
    val dispatch = visit.dispatches[dispatchIndex]
    require(dispatch.canceledAt == null)
    val ids = indices.sorted().flatMap { index ->
        val line = dispatch.lines[index]
        require(line.dispatchStatus !in setOf(KitchenItemStatus.DELIVERED, KitchenItemStatus.CANCELED))
        require(line.remoteUnitIds.size == line.quantity)
        line.remoteUnitIds
    }
    require(ids.size in 1..3000 && ids.distinct().size == ids.size)
    ids.forEach { require(UUID.fromString(it).toString().equals(it, ignoreCase = true)) }
    return JSONObject().put("client_operation_id", UUID.randomUUID().toString())
        .put("expected_version", version).put("unit_ids", JSONArray(ids)).put("reason", reason.trim()).toString()
}

internal fun validateCancellationReceipt(payload: String, body: JSONObject, orderId: String): Int {
    val data = JSONObject(payload).getJSONObject("data")
    UUID.fromString(body.getString("client_operation_id"))
    UUID.fromString(data.getString("operation_id"))
    require(data.getString("order_id") == orderId && data.getInt("order_version") >= 1)
    if (body.has("expected_version")) require(data.getInt("order_version") >= body.getInt("expected_version"))
    data.getBoolean("replayed")
    data.getBoolean("changed")
    data.getJSONArray("units") // Los campos internos aún no forman parte del contrato recibido.
    return data.getInt("order_version")
}
