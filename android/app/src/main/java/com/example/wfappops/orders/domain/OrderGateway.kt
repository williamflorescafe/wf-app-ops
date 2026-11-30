package com.example.wfappops.orders.domain

import com.example.wfappops.auth.model.TeamLocation
import com.example.wfappops.carta.OpsMenu
import com.example.wfappops.orders.model.ClosureReadiness
import com.example.wfappops.orders.model.FulfillmentAction
import com.example.wfappops.orders.model.FulfillmentRequest
import com.example.wfappops.orders.model.OrderLine
import com.example.wfappops.orders.model.TableService
import com.example.wfappops.orders.model.TableVisit
import com.example.wfappops.tables.LocationTables

/** Presentation depends on this port, never on Android storage or HTTP clients. */
internal interface OrderGateway : OrderHistorySource {
    suspend fun permissions(): Set<String>
    suspend fun refreshOrder(visitId: String): OrderRefreshResult
    suspend fun send(visitId: String, quantities: Map<Int, Int>, expectedDraft: List<OrderLine>)
    suspend fun cancel(visitId: String, expectedVersion: Int, reason: String)
    suspend fun cancelUnits(visitId: String, dispatchIndex: Int, indices: Set<Int>, reason: String, version: Int)
    suspend fun prepare(visitId: String, requested: FulfillmentRequest?)
    fun availableActions(visit: TableVisit, line: OrderLine): List<FulfillmentAction>
    suspend fun closureReadiness(visitId: String): ClosureReadiness
    suspend fun closeAttention(visitId: String, readiness: ClosureReadiness?)
    suspend fun tableLocations(): List<TeamLocation>
    suspend fun loadTables(locationId: String, refresh: Boolean = false): LocationTables
    suspend fun menuLocations(): List<TeamLocation>
    suspend fun loadMenu(locationId: String, refresh: Boolean = false): OpsMenu
    suspend fun <T> read(select: (TableService) -> T): T
    suspend fun update(change: (TableService) -> TableService): TableService
}
