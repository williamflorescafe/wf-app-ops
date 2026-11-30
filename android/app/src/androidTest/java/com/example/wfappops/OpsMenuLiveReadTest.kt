package com.example.wfappops

import androidx.test.platform.app.InstrumentationRegistry
import com.example.wfappops.auth.data.AccountRepository
import com.example.wfappops.auth.data.SessionStore
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** Solo lectura del API real. Nunca imprime token, credenciales o cuerpo de respuesta. */
class OpsMenuLiveReadTest {
    @Test fun currentAccountCanReadItsSalonMenu() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val active = checkNotNull(SessionStore(app).read()) { "Hace falta una sesión real iniciada en OPS" }
        checkNotNull(active.businessId) { "Hace falta seleccionar un negocio en OPS" }
        val repository = AccountRepository(app)
        val (verified, _) = repository.validateBusiness(active)
        val context = checkNotNull(verified.verifiedBusiness).context
        val location = checkNotNull(context.locations.firstOrNull()) { "La cuenta no tiene locales" }
        val menu = repository.menu(verified, context.businessId, location.id, refresh = true)
        val products = menu.collections.flatMap { it.sections }.flatMap { it.products }.distinctBy { it.id }
        println("OPS_MENU_LIVE location=${menu.location.id} menu=${menu.id != null} categories=${menu.collections.size}" +
            " products=${products.size} variants=${products.sumOf { it.variants.size }} modifierGroups=${products.sumOf { it.modifierGroups.size }}")
    }
}
