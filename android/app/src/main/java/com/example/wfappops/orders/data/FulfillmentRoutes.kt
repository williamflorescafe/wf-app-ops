package com.example.wfappops.orders.data

import com.example.wfappops.orders.model.FulfillmentAction

internal val FulfillmentAction.route: String get() = when (this) {
    FulfillmentAction.START -> "preparation/start"
    FulfillmentAction.READY -> "preparation/ready"
    FulfillmentAction.REOPEN -> "preparation/reopen"
    FulfillmentAction.DELIVER -> "delivery/deliver"
    FulfillmentAction.UNDO -> "delivery/undo"
    FulfillmentAction.CONFIRM_LEGACY -> "delivery/confirm-legacy"
    FulfillmentAction.REVOKE_LEGACY -> "delivery/revoke-legacy"
}
internal val FulfillmentAction.capability: String get() = when (this) {
    FulfillmentAction.START -> "can_start"
    FulfillmentAction.READY -> "can_mark_ready"
    FulfillmentAction.REOPEN -> "can_reopen"
    FulfillmentAction.DELIVER -> "can_deliver"
    FulfillmentAction.UNDO -> "can_undo_delivery"
    FulfillmentAction.CONFIRM_LEGACY -> "can_confirm_legacy_delivery"
    FulfillmentAction.REVOKE_LEGACY -> "can_revoke_legacy_delivery"
}
internal val FulfillmentAction.correction: String? get() = when (this) {
    FulfillmentAction.REOPEN -> "last_preparation_event_id"
    FulfillmentAction.UNDO -> "last_delivery_event_id"
    FulfillmentAction.REVOKE_LEGACY -> "confirmation_operation_id"
    else -> null
}
internal val FulfillmentAction.legacy: Boolean get() =
    this == FulfillmentAction.CONFIRM_LEGACY || this == FulfillmentAction.REVOKE_LEGACY
