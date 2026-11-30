package com.example.wfappops.orders.data

import android.content.Context
import com.example.wfappops.auth.ActiveOpsAccess
import com.example.wfappops.auth.data.AccountRepository
import com.example.wfappops.auth.data.AuthApi
import com.example.wfappops.auth.data.SessionStore
import com.example.wfappops.auth.data.StoredSession
import com.example.wfappops.auth.hasOpsAccess
import com.example.wfappops.core.model.ApiException

/** One scoped authorization check for every order request and response. */
internal class OrderSessionAccess(
    context: Context,
    private val businessId: String,
    private val employeeId: String?
) {
    private val app = context.applicationContext
    private val sessions = SessionStore(app)

    fun current(): StoredSession {
        val active = checkNotNull(sessions.read())
        val context = checkNotNull(active.verifiedBusiness).context
        check(app.hasOpsAccess(businessId) && active.businessId == businessId &&
            context.businessId == businessId && context.employeeId == employeeId)
        return active
    }

    private fun verify(active: StoredSession) {
        val current = current()
        check(current.token == active.token && current.verifiedBusiness?.context == active.verifiedBusiness?.context)
    }

    suspend fun <T> withSession(action: suspend (StoredSession) -> T): T {
        val active = current()
        try {
            return action(active)
        } catch (error: ApiException) {
            if (error.status == 401 && sessions.read()?.token == active.token) {
                ActiveOpsAccess.current = null
                AccountRepository(app).clearSession()
            }
            throw error
        }
    }

    suspend fun <T> authorized(
        locationId: String, required: Set<String>,
        action: suspend (AuthApi, String, String, () -> Unit) -> T
    ): T = withSession { active ->
        val context = checkNotNull(active.verifiedBusiness).context
        if (!context.permissions.containsAll(required)) throw ApiException(403)
        val location = checkNotNull(context.locations.firstOrNull { it.id == locationId })
        action(AuthApi(app), active.token, location.name) { verify(active) }
    }
}
