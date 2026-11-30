package com.example.wfappops.orders.domain

import kotlinx.coroutines.CancellationException

internal enum class TrackingWarning { ACCESS_DENIED, UNAVAILABLE }
internal data class OrderRefreshResult(val trackingWarning: TrackingWarning? = null)

/** A valid order must be persisted even if its optional delivery projection is unavailable. */
internal suspend fun <Order, Tracking> refreshOrderSnapshot(
    loadOrder: suspend () -> Order,
    saveOrder: suspend (Order) -> Unit,
    loadTracking: suspend () -> Tracking,
    saveTracking: suspend (Tracking) -> Unit,
    classifyFailure: (Exception) -> TrackingWarning
): OrderRefreshResult {
    saveOrder(loadOrder())
    val tracking = try {
        loadTracking()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        return OrderRefreshResult(classifyFailure(error))
    }
    saveTracking(tracking)
    return OrderRefreshResult()
}
