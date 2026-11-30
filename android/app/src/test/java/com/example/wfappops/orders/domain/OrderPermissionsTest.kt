package com.example.wfappops.orders.domain

import com.example.wfappops.orders.model.TableVisit
import org.junit.Assert.*
import org.junit.Test

class OrderPermissionsTest {
    private val send = "pos.orders.send_to_kitchen"
    @Test fun creatingAndAddingToAnExistingOrderRequireDifferentPermissions() {
        val draft = TableVisit("draft", 1)
        val existing = draft.copy(remoteOrderId = "official-order")
        assertTrue(canSendToKitchen(setOf(send, "pos.orders.create"), draft))
        assertFalse(canSendToKitchen(setOf(send, "pos.orders.create"), existing))
        assertTrue(canSendToKitchen(setOf(send, "pos.orders.update"), existing))
        assertFalse(canSendToKitchen(setOf(send, "pos.orders.update"), draft))
        assertFalse(canSendToKitchen(setOf("pos.orders.create", "pos.orders.update"), existing))
    }
}
