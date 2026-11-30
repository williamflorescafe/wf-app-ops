package com.example.wfappops.orders.model

internal enum class FulfillmentAction(val needsReason: Boolean = false) {
    START, READY, REOPEN(true), DELIVER, UNDO(true), CONFIRM_LEGACY(true), REVOKE_LEGACY(true)
}

internal val FulfillmentAction.isWaiterAction: Boolean get() = when (this) {
    FulfillmentAction.DELIVER, FulfillmentAction.UNDO, FulfillmentAction.CONFIRM_LEGACY,
    FulfillmentAction.REVOKE_LEGACY -> true
    else -> false
}

/** The decision refers to exactly the snapshot that the employee reviewed. */
internal data class FulfillmentRequest(
    val snapshot: TableVisit,
    val line: OrderLine,
    val action: FulfillmentAction,
    val reason: String = "",
    val confirmed: Boolean = false
)
