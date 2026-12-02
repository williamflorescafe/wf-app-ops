package com.example.wfappops

import android.app.NotificationManager
import androidx.test.platform.app.InstrumentationRegistry
import com.example.wfappops.auth.ActiveOpsAccess
import com.example.wfappops.auth.OpsAccess
import com.example.wfappops.notifications.*
import com.example.wfappops.orders.data.TableStore
import com.example.wfappops.orders.model.*
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class ReadyNotificationFlowTest {
    @Test
    fun readyTransitionPostsOncePersistsAndClearsAfterServing() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val manager = app.getSystemService(NotificationManager::class.java)!!
        val notifier = ReadyProductNotifier(app)
        assumeTrue("Android debe permitir notificaciones para comprobar la publicación", notifier.enabled())
        val business = "notice-test-${UUID.randomUUID()}"
        val recipient = ReadyNotificationRecipient(business, "test-worker", "Prueba")
        val preferences = app.getSharedPreferences("ready-product-notifications", 0)
        val previousRecipient = preferences.getString("active-recipient", null)
        val previousAccess = ActiveOpsAccess.current
        ActiveOpsAccess.current = OpsAccess(business)
        notifier.selectRecipient(recipient)
        try {
            val worker = TableWorker(recipient.employeeId, recipient.name)
            val unitId = UUID.randomUUID().toString()
            val line = OrderLine("Producto de prueba", 1, 100, kitchenStatus = KitchenItemStatus.SENT,
                remoteUnitIds = listOf(unitId), remoteLineNumber = 1)
            val dispatch = OrderDispatch(Instant.now(), worker.name, listOf(line),
                employeeId = worker.id, remoteId = UUID.randomUUID().toString())
            val visit = TableVisit(UUID.randomUUID().toString(), 1, apiBacked = true,
                remoteOrderId = UUID.randomUUID().toString(), orderNumber = 1, dispatches = listOf(dispatch))
            val store = TableStore(app, business)
            store.update { TableService(listOf(visit)) }
            assertTrue(store.read().readyNoticesFor(worker.id).isEmpty())
            store.update { TableService(listOf(visit.copy(dispatches = listOf(
                dispatch.copy(lines = listOf(line.copy(kitchenStatus = KitchenItemStatus.READY)))
            )))) }
            val notices = TableStore(app, business).read().readyNoticesFor(worker.id)
            assertEquals(1, notices.size)
            notifier.sync(recipient, notices)
            withTimeout(5000) {
                while (manager.activeNotifications.none { it.tag == recipient.tag }) delay(50)
            }
            val posted = manager.activeNotifications.single { it.tag == recipient.tag }
            notifier.sync(recipient, notices)
            assertEquals(posted.postTime, manager.activeNotifications.single { it.tag == recipient.tag }.postTime)
            val history = NotificationHistoryStore(app, recipient)
            assertEquals(1, history.read().entries.size)
            val reminderAt = history.read().firstSeen.values.single().plusSeconds(300)
            notifier.sync(recipient, notices, reminderAt)
            assertEquals(2, history.read().entries.size)
            assertEquals(LocalNotificationKind.SERVE_REMINDER, history.read().entries.last().kind)
            store.update { TableService(listOf(visit.copy(dispatches = listOf(
                dispatch.copy(lines = listOf(line.copy(kitchenStatus = KitchenItemStatus.DELIVERED)))
            )))) }
            val served = TableStore(app, business).read().readyNoticesFor(worker.id)
            assertTrue(served.isEmpty())
            notifier.sync(recipient, served)
            assertEquals(2, NotificationHistoryStore(app, recipient).read().entries.size)
            withTimeout(5000) {
                while (manager.activeNotifications.any { it.tag == recipient.tag }) delay(50)
            }
        } finally {
            ActiveOpsAccess.current = previousAccess
            manager.activeNotifications.filter { it.tag == recipient.tag }.forEach { manager.cancel(it.tag, it.id) }
            preferences.edit().remove(recipient.tag).remove("posted/${recipient.tag}")
                .putString("active-recipient", previousRecipient).commit()
            app.noBackupFilesDir.listFiles().orEmpty().filter { it.name.contains(business) }.forEach { it.delete() }
        }
    }
}
