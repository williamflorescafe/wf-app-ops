package com.example.wfappops.orders.view

import com.example.wfappops.R

internal fun closureBlockerMessage(code: String): Int = when (code) {
    "not_authorized" -> R.string.closure_not_authorized
    "delivery_pending", "pending_delivery" -> R.string.closure_delivery_pending
    "order_not_open" -> R.string.closure_order_not_open
    else -> R.string.closure_blocked
}
