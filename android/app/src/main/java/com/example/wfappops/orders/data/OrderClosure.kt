package com.example.wfappops.orders.data

import com.example.wfappops.orders.model.ClosureReadiness
import org.json.JSONObject
import java.time.Instant
import java.util.UUID

internal fun parseClosureReadiness(payload: String, orderId: String): ClosureReadiness {
    val data = JSONObject(payload).getJSONObject("data")
    require(data.getString("order_id") == orderId)
    val version = data.getLong("order_version").also { require(it in 1..9007199254740991L) }
    val array = data.getJSONArray("blockers")
    val blockers = (0 until array.length()).map { array.getString(it) }
    data.getJSONObject("delivery_summary")
    return ClosureReadiness(orderId, version, data.getBoolean("can_close") && blockers.isEmpty(), blockers)
}
internal fun captureClosure(readiness: ClosureReadiness): String {
    require(readiness.canClose && readiness.blockers.isEmpty())
    return JSONObject().put("client_close_id", UUID.randomUUID().toString()).put("expected_version", readiness.version)
        .put("confirm_attention_finished", true).toString()
}
internal fun validateClosureReceipt(payload: String, body: JSONObject, orderId: String): Long {
    val data = JSONObject(payload).getJSONObject("data")
    UUID.fromString(body.getString("client_close_id"))
    UUID.fromString(data.getString("closure_id"))
    require(data.getString("order_id") == orderId)
    require(data.getString("status") == "closed")
    data.getBoolean("replayed")
    Instant.parse(data.getString("closed_at"))
    if (!data.isNull("released_table_id")) require(Regex("[1-9][0-9]*").matches(data.getString("released_table_id")))
    return data.getLong("order_version").also { require(it in 1..9007199254740991L && it >= body.getLong("expected_version")) }
}
