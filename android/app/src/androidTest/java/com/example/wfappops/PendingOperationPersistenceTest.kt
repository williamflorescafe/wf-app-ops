package com.example.wfappops

import androidx.test.platform.app.InstrumentationRegistry
import com.example.wfappops.orders.data.TableStore
import com.example.wfappops.orders.model.OrderLine
import com.example.wfappops.orders.model.TableService
import com.example.wfappops.orders.model.TableVisit
import java.io.File
import java.util.UUID
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PendingOperationPersistenceTest {
    @Test fun restoresDraftAndExactPendingRequestsAcrossStorageInstances() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val scope = "persistence-test-${UUID.randomUUID()}"
        val file = File(app.noBackupFilesDir, "ops-mesas-$scope.json")
        val request = """{"client_operation_id":"${UUID.randomUUID()}","expected_version":1}"""
        val draft = TableVisit(UUID.randomUUID().toString(), 1, apiBacked = true,
            locationId = "1", remoteTableId = "1", draft = listOf(OrderLine("Producto de prueba", 2, 900)))
        val scenarios = listOf(
            draft.copy(pendingSend = request),
            draft.copy(pendingCancellation = request),
            draft.copy(pendingPreparation = request),
            draft.copy(pendingClose = request)
        )
        try {
            for (visit in scenarios) {
                val saved = TableStore(app, scope).update { TableService(listOf(visit)) }
                val restored = TableStore(app, scope).read()
                assertEquals(saved, restored)
                assertEquals(draft.draft, restored.visits.single().draft)
            }
        } finally {
            file.delete()
        }
    }

    @Test fun malformedStoredDataRaisesErrorInsteadOfBecomingAnEmptyOrderList() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val scope = "corruption-test-${UUID.randomUUID()}"
        val file = File(app.noBackupFilesDir, "ops-mesas-$scope.json")
        try {
            file.writeText("{")
            assertThrows(JSONException::class.java) { TableStore(app, scope).read() }
        } finally {
            file.delete()
        }
    }
}
