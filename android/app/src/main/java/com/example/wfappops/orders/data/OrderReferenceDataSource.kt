package com.example.wfappops.orders.data

import android.content.Context
import com.example.wfappops.auth.data.AccountRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Catalog and table reads have no responsibility for mutating an order. */
internal class OrderReferenceDataSource(context: Context, private val businessId: String, private val access: OrderSessionAccess) {
    private val account = AccountRepository(context.applicationContext)
    suspend fun tableLocations() = withContext(Dispatchers.IO) {
        val context = checkNotNull(access.current().verifiedBusiness).context
        check("pos.tables.view" in context.permissions)
        context.locations
    }
    suspend fun menuLocations() = withContext(Dispatchers.IO) {
        checkNotNull(access.current().verifiedBusiness).context.locations
    }
    suspend fun tables(locationId: String, refresh: Boolean) = withContext(Dispatchers.IO) {
        access.withSession { account.tables(it, businessId, locationId, refresh) }
    }
    suspend fun menu(locationId: String, refresh: Boolean) = withContext(Dispatchers.IO) {
        access.withSession { account.menu(it, businessId, locationId, refresh) }
    }
}
