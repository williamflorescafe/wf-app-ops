package com.example.wfappops.orders.data

import com.example.wfappops.orders.model.KitchenItemStatus
import com.example.wfappops.orders.model.LocalKitchenStatus
import java.time.Instant
import org.json.JSONObject

/** Reads legacy local test state without making it a source of server fulfillment status. */
internal fun readLocalKitchenStatus(json: JSONObject) = LocalKitchenStatus(
    if (json.isNull("version")) null else json.getInt("version"),
    KitchenItemStatus.valueOf(json.getString("serverStatus")),
    KitchenItemStatus.valueOf(json.getString("status")),
    json.localInstant("preparing"), json.localInstant("ready"), json.localInstant("served")
)

internal fun LocalKitchenStatus.toJson(): JSONObject = JSONObject()
    .put("version", version ?: JSONObject.NULL).put("serverStatus", serverStatus.name).put("status", status.name)
    .put("preparing", preparationStartedAt?.toEpochMilli() ?: JSONObject.NULL)
    .put("ready", readyAt?.toEpochMilli() ?: JSONObject.NULL)
    .put("served", deliveredAt?.toEpochMilli() ?: JSONObject.NULL)

private fun JSONObject.localInstant(key: String) = if (isNull(key)) null else Instant.ofEpochMilli(getLong(key))
