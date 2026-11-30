package com.example.wfappops.orders.domain

import com.example.wfappops.orders.model.TableVisit

internal fun canSendToKitchen(permissions: Set<String>, visit: TableVisit?): Boolean =
    "pos.orders.send_to_kitchen" in permissions &&
        (if (visit?.remoteOrderId == null) "pos.orders.create" else "pos.orders.update") in permissions
