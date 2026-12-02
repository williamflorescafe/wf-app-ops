package com.example.wfappops.orders.viewmodel

import com.example.wfappops.orders.domain.TrackingWarning
import com.example.wfappops.orders.model.ClosureReadiness
import com.example.wfappops.orders.model.TableVisit
import com.example.wfappops.tables.TableAttention
import com.example.wfappops.tables.TableReference

internal enum class OrderErrorSource { OPERATION, REFRESH, DRAFT_NOTE, DRAFT_COMMENT, ADD_PRODUCT }

internal data class OrderUiState(
    val table: Int?,
    val visit: TableVisit? = null,
    val openTables: Set<Int>? = null,
    val busy: Boolean = false,
    val updatingUnitIds: Set<String> = emptySet(),
    val storageError: Boolean = false,
    val errorSource: OrderErrorSource = OrderErrorSource.OPERATION,
    val trackingWarning: TrackingWarning? = null,
    val canUpdateLines: Boolean = false,
    val addedProducts: Int = 0,
    val savedNotes: Int = 0,
    val savedComments: Int = 0,
    val kitchenUnavailable: Boolean = false,
    val locations: List<com.example.wfappops.auth.model.TeamLocation> = emptyList(),
    val selectedLocationId: String? = null,
    val apiTables: Result<com.example.wfappops.tables.LocationTables>? = null,
    val tablesLoading: Boolean = false,
    val tablesUserRefreshing: Boolean = false,
    val attentions: Map<TableReference, TableAttention> = emptyMap(),
    val openingSelectedTable: Boolean = false,
    val workerName: String = "",
    val menuLocations: List<com.example.wfappops.auth.model.TeamLocation> = emptyList(),
    val menuLocationId: String? = null,
    val menuLoading: Boolean = false,
    val productSelectionChanged: Boolean = false,
    val sessionExpired: Boolean = false,
    val canSend: Boolean = false,
    val canCancelOrder: Boolean = false,
    val operationMessage: String? = null,
    val canSimulateLineStatus: Boolean = false,
    val closureReadiness: ClosureReadiness? = null,
    val refreshing: Boolean = false
)

