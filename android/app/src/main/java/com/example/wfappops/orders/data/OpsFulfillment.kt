package com.example.wfappops.orders.data

import com.example.wfappops.orders.model.*
import org.json.JSONObject
import java.time.Instant
import java.util.UUID

internal data class OpsPage<T>(val data: List<T>, val next: String?, val previous: String?, val perPage: Int, val summary: String)
internal data class PreparationStation(val id: String, val name: String, val active: Boolean)

/** Conserva el contrato completo, incluidas capabilities y las referencias de estación y eventos. */
internal data class FulfillmentUnit(val payload: String) {
    private val json get() = JSONObject(payload)
    val id get() = json.getString("id")
    val orderId get() = json.getJSONObject("order").getString("id")
    val stationId get() = json.optJSONObject("station")?.getString("id")
    val roundId get() = json.getJSONObject("round").getString("id")
    val version get() = json.optJSONObject("fulfillment")?.optInt("version", 0)?.takeIf { it > 0 }
        ?: if (json.isNull("fulfillment_version")) null else json.getInt("fulfillment_version")
    val legacyVersion get() = json.optJSONObject("legacy_confirmation")?.optInt("version", 0)?.takeIf { it > 0 }
    private fun state(key: String) = json.optJSONObject("fulfillment")?.nullableValue(key) ?: json.nullableValue(key)
    val status: KitchenItemStatus? get() = when {
        json.getString("order_item_status") in setOf("canceled", "cancelled") -> KitchenItemStatus.CANCELED
        version == null && json.optJSONObject("legacy_confirmation")?.optBoolean("confirmed", false) == true -> KitchenItemStatus.DELIVERED
        state("delivery_status") == "delivered" -> KitchenItemStatus.DELIVERED
        state("preparation_status") == "ready" -> KitchenItemStatus.READY
        state("preparation_status") == "in_progress" -> KitchenItemStatus.IN_PREPARATION
        state("preparation_status") == "queued" -> KitchenItemStatus.SENT
        else -> null
    }
    fun time(key: String): Instant? = json.optJSONObject("fulfillment")?.nullableValue(key)?.let(Instant::parse)
    fun allows(capability: String): Boolean = json.optJSONObject("capabilities")?.optBoolean(capability, false) == true
}

internal fun parseStations(payload: String): OpsPage<PreparationStation> = parsePage(payload) {
    PreparationStation(it.uuidValue("id"), it.getString("name"), it.getBoolean("is_active"))
}

internal fun parseFulfillmentUnits(payload: String, stationId: String? = null, orderId: String? = null): OpsPage<FulfillmentUnit> = parsePage(payload) { json ->
    json.uuidValue("id")
    json.getJSONObject("order").uuidValue("id").also { require(orderId == null || it == orderId) }
    json.getJSONObject("round").uuidValue("id")
    val station = json.optJSONObject("station")?.uuidValue("id")
    require(stationId == null || station == stationId)
    val nested = json.optJSONObject("fulfillment")
    val nestedVersion = nested?.optInt("version", 0)?.takeIf { it > 0 }
    val topVersion = if (json.isNull("fulfillment_version")) null else json.getInt("fulfillment_version")
    require(topVersion == null || topVersion > 0)
    require(nestedVersion == null || topVersion == null || nestedVersion == topVersion) { "Versiones de seguimiento contradictorias" }
    listOf("preparation_status", "delivery_status").forEach { key ->
        val top = json.nullableValue(key); val inner = nested?.nullableValue(key)
        require(top == null || inner == null || top == inner) { "Estados de seguimiento contradictorios" }
    }
    FulfillmentUnit(json.toString()).also { unit ->
        listOf("recorded_at", "started_at", "ready_at", "delivered_at").forEach { unit.time(it) }
        unit.status
    }
}

private fun <T> parsePage(payload: String, read: (JSONObject) -> T): OpsPage<T> {
    val root = JSONObject(payload); val array = root.getJSONArray("data"); val meta = root.getJSONObject("meta")
    val perPage = meta.getInt("per_page").also { require(it in setOf(25, 50, 100)) }
    return OpsPage((0 until array.length()).map { read(array.getJSONObject(it)) }, meta.nullableValue("next_cursor"),
        meta.nullableValue("prev_cursor"), perPage, root.getJSONObject("summary").toString())
}
private fun JSONObject.nullableValue(key: String): String? = if (isNull(key)) null else getString(key)
private fun JSONObject.uuidValue(key: String): String = getString(key).also { require(UUID.fromString(it).toString().equals(it, true)) }

internal fun <T> readAllPages(load: (String?) -> OpsPage<T>): List<T> {
    val result = mutableListOf<T>(); val seen = mutableSetOf<String>(); var cursor: String? = null
    do {
        check(seen.size < 1000) { "Demasiadas páginas de seguimiento" }
        val page = load(cursor)
        result.addAll(page.data)
        cursor = page.next
        if (cursor != null) check(seen.add(cursor)) { "Cursor de seguimiento repetido" }
    } while (cursor != null)
    return result
}

/** Solo aplica a unidades conocidas del detalle. Nunca fabrica líneas, precios ni números de comanda. */
internal fun TableService.withRemoteFulfillment() = copy(visits = visits.map { visit ->
    if (visit.closed || visit.remoteFulfillment.isEmpty()) visit else visit.copy(dispatches = visit.dispatches.map { dispatch ->
        dispatch.copy(lines = dispatch.lines.flatMap { line ->
            if (line.isCanceled || line.remoteUnitIds.isEmpty() || line.quantity != line.remoteUnitIds.size) listOf(line)
            else line.remoteUnitIds.groupBy { id ->
                val unit = visit.remoteFulfillment[id]?.let(::FulfillmentUnit)
                if (unit != null && unit.orderId == visit.remoteOrderId && unit.roundId == dispatch.remoteId) unit.status ?: line.dispatchStatus else line.dispatchStatus
            }.map { (status, ids) ->
                val units = ids.mapNotNull { visit.remoteFulfillment[it]?.let(::FulfillmentUnit) }
                line.copy(quantity = ids.size, remoteUnitIds = ids, kitchenStatus = status,
                    preparationStartedAt = units.mapNotNull { it.time("started_at") }.maxOrNull() ?: line.preparationStartedAt,
                    readyAt = units.mapNotNull { it.time("ready_at") }.maxOrNull() ?: line.readyAt,
                    deliveredAt = units.mapNotNull { it.time("delivered_at") }.maxOrNull() ?: line.deliveredAt)
            }
        })
    })
})

internal fun TableService.mergeFulfillment(locationId: String, units: List<FulfillmentUnit>): TableService {
    require(units.map { it.id }.distinct().size == units.size)
    return copy(visits = visits.map { visit ->
        if (visit.locationId != locationId || visit.remoteOrderId == null) visit else {
            val incoming = units.filter { it.orderId == visit.remoteOrderId }
            val saved = visit.remoteFulfillment.toMutableMap()
            incoming.forEach { unit ->
                val previous = saved[unit.id]?.let(::FulfillmentUnit)
                val incomingVersion = unit.version
                val previousVersion = previous?.version
                val canReplace = when {
                    previous == null -> true
                    incomingVersion != null -> previousVersion == null || incomingVersion >= previousVersion
                    previousVersion != null -> false
                    else -> (unit.legacyVersion ?: 0) >= (previous.legacyVersion ?: 0)
                }
                if (canReplace) saved[unit.id] = unit.payload
            }
            visit.copy(remoteFulfillment = saved)
        }
    })
}
