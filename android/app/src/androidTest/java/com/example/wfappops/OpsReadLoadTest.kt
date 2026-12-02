package com.example.wfappops

import androidx.test.platform.app.InstrumentationRegistry
import com.example.wfappops.auth.data.AuthApi
import com.example.wfappops.auth.data.SessionStore
import com.example.wfappops.core.model.ApiException
import java.io.File
import java.io.IOException
import java.util.Collections
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Carga de lectura explícita en staging usando la sesión del dispositivo, sin exportar credenciales. */
class OpsReadLoadTest {
    private data class Sample(val endpoint: String, val millis: Long, val bytes: Int, val error: String?)

    @Test fun stagedReadLoad() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val arguments = InstrumentationRegistry.getArguments()
        assumeTrue("Activar explícitamente ops.runLoadTest", arguments.getString("ops.runLoadTest") == "true")
        assertTrue("La carga solo se ejecuta en staging", BuildConfig.ENVIRONMENT == "STG")
        val app = instrumentation.targetContext
        val session = checkNotNull(SessionStore(app).read()) { "Inicia sesión en OPS TEST." }
        val context = checkNotNull(session.verifiedBusiness).context
        val location = context.locations.first()
        val api = AuthApi(app)
        val root = "ops/locations/${location.id}/orders"
        val list = api.ordersRequest(session.token, context.businessId, root)
        val orderId = arguments.getString("ops.orderId")
            ?: JSONObject(list).getJSONArray("data").optJSONObject(0)?.getString("id")
        val requests = mutableListOf<Pair<String, () -> String>>(
            "orders" to { api.ordersRequest(session.token, context.businessId, root) }
        )
        if (orderId != null) {
            requests += "detail" to { api.ordersRequest(session.token, context.businessId, "$root/$orderId") }
            requests += "delivery-units" to {
                api.fulfillmentRequest(session.token, context.businessId, location.id, orderId = orderId)
            }
        }
        val stages = JSONArray()
        val report = JSONObject().put("clients_share_one_session", true)
            .put("round_interval_seconds", 30).put("rounds_per_client", 2)
            .put("stages", stages)
        val output = File(app.cacheDir, "ops-read-load.json")
        val clientStages = arguments.getString("ops.clients", "1,5,10,20").split(",").map(String::toInt)
        require(clientStages.all { it in 1..20 })
        val rounds = arguments.getString("ops.rounds", "2").toInt().also { require(it in 1..2) }
        val interval = arguments.getString("ops.intervalSeconds", "30").toLong().also { require(it in 1..30) }
        report.put("round_interval_seconds", interval).put("rounds_per_client", rounds)
        for (clients in clientStages) {
            val samples = Collections.synchronizedList(mutableListOf<Sample>())
            coroutineScope {
                repeat(clients) { client ->
                    launch(Dispatchers.IO) {
                        delay(client * 100L)
                        repeat(rounds) {
                            val roundStarted = System.nanoTime()
                            for ((endpoint, request) in requests) {
                                val started = System.nanoTime()
                                var bytes = 0
                                val error = try {
                                    val response = request()
                                    bytes = response.toByteArray(Charsets.UTF_8).size
                                    if (JSONObject(response).has("data")) null else "invalid_schema"
                                } catch (failure: ApiException) {
                                    if (failure.status == -1) "invalid_http_response"
                                    else "HTTP_${failure.status ?: "unknown"}"
                                } catch (_: IOException) {
                                    "transport"
                                } catch (_: org.json.JSONException) {
                                    "invalid_json"
                                }
                                samples += Sample(endpoint, (System.nanoTime() - started) / 1_000_000, bytes, error)
                            }
                            val elapsed = (System.nanoTime() - roundStarted) / 1_000_000
                            delay((interval * 1_000 - elapsed).coerceAtLeast(0))
                        }
                    }
                }
            }
            val endpoints = JSONObject()
            for ((endpoint, values) in samples.groupBy { it.endpoint }) {
                val times = values.map { it.millis }.sorted()
                fun percentile(value: Double) = times[(ceil(times.size * value).toInt() - 1).coerceAtLeast(0)]
                endpoints.put(endpoint, JSONObject()
                    .put("requests", times.size).put("p50_ms", percentile(0.50))
                    .put("p95_ms", percentile(0.95)).put("max_ms", times.last())
                    .put("response_body_bytes", values.sumOf { it.bytes.toLong() })
                    .put("errors", JSONArray(values.mapNotNull { it.error })))
            }
            val stage = JSONObject().put("clients", clients).put("endpoints", endpoints)
            stages.put(stage)
            output.writeText(report.toString(2))
            instrumentation.sendStatus(0, android.os.Bundle().apply {
                putString("stream", "Carga OPS $stage\n")
            })
            assertTrue("Se detiene el incremento de carga por errores. Consulta ops-read-load.json.",
                samples.count { it.error != null } <= samples.size * 0.10)
        }
    }
}
