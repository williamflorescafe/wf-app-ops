package com.example.wfappops.orders.data

import com.example.wfappops.orders.model.KitchenItemStatus
import com.example.wfappops.orders.model.TableService
import org.json.JSONObject

/** Server detail can settle an earlier decision without issuing a new write. */
internal fun TableService.applyRemoteOrderDetail(visitId: String, order: OpsOrder, locationName: String): TableService {
    val previous = visits.first { it.id == visitId }
    require(previous.locationId == order.locationId && previous.remoteOrderId == order.id)
    val send = previous.pendingSend?.let(PendingOrderSend::decode)
    val merged = if (send != null && order.rounds?.any { it.clientRoundId == send.roundId } == true)
        acknowledgeSend(visitId, send, order, locationName) else mergeOrder(order, locationName)
    return merged.copy(visits = merged.visits.map { visit ->
        if (visit.id != visitId) visit else visit.copy(
            pendingCancellation = previous.pendingCancellation?.takeUnless { order.confirmsCancellation(JSONObject(it)) },
            pendingClose = previous.pendingClose?.takeUnless {
                order.status == "closed" && order.version.toLong() >= JSONObject(it).getLong("expected_version")
            }
        )
    })
}

internal fun OpsOrder.confirmsCancellation(body: JSONObject): Boolean {
    if (version < body.getInt("expected_version") || rounds == null) return false
    val ids = body.getJSONArray("unit_ids")
    val canceled = rounds.flatMap { it.lines }.filter { it.dispatchStatus == KitchenItemStatus.CANCELED }
        .flatMap { it.remoteUnitIds }.toSet()
    return ids.length() > 0 && (0 until ids.length()).all { ids.getString(it) in canceled }
}
