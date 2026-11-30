package com.example.wfappops.orders.domain

import com.example.wfappops.orders.model.TableService
import kotlinx.coroutines.flow.Flow

internal interface OrderHistorySource {
    suspend fun refreshOrders(locationId: String, force: Boolean = false)
    fun <T> observe(select: (TableService) -> T): Flow<T>
}

internal class TrackingRefreshException(cause: Throwable) : java.io.IOException("No se pudo actualizar preparación; las comandas siguen disponibles.", cause)
