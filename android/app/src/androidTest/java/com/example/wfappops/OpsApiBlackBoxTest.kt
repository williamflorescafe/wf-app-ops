package com.example.wfappops

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.PowerManager
import androidx.test.platform.app.InstrumentationRegistry
import com.example.wfappops.auth.data.SessionStore
import java.io.File
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import java.time.Instant
import java.util.Collections
import javax.net.ssl.HttpsURLConnection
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

/** Diagnóstico explícito de respuestas HTTP de staging. Todas las peticiones son de lectura. */
class OpsApiBlackBoxTest {
    @Test fun inspectErrorsAndRateLimit() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("ops.runBlackBox") == "true")
        assertTrue(BuildConfig.ENVIRONMENT == "STG")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext
        val session = checkNotNull(SessionStore(app).read())
        val context = checkNotNull(session.verifiedBusiness).context
        val root = "ops/locations/${context.locations.first().id}/orders"
        val samples = Collections.synchronizedList(mutableListOf<JSONObject>())
        fun read(path: String, phase: String, client: Int): JSONObject {
            val started = System.nanoTime()
            val sample = JSONObject().put("at_utc", Instant.now().toString())
                .put("phase", phase).put("client", client).put("path", path)
            val power = checkNotNull(app.getSystemService(PowerManager::class.java))
            val connectivity = checkNotNull(app.getSystemService(ConnectivityManager::class.java))
            val network = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
            sample.put("interactive", power.isInteractive).put("device_idle", power.isDeviceIdleMode)
                .put("network_validated", network?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true)
            val connection = URL("${BuildConfig.API_BASE_URL}/$path").openConnection() as HttpsURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 15_000
                connection.readTimeout = 15_000
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("Accept-Language", "es")
                connection.setRequestProperty("Authorization", "Bearer ${session.token}")
                connection.setRequestProperty("X-Business-Id", context.businessId)
                val status = connection.responseCode
                sample.put("status", status)
                val headers = JSONObject()
                for (name in listOf("Server", "Content-Type", "Content-Length", "Retry-After",
                    "X-RateLimit-Limit", "X-RateLimit-Remaining", "X-RateLimit-Reset",
                    "X-Request-ID", "CF-Ray", "Via", "Date", "Age", "Cache-Control", "X-Cache",
                    "X-Hcdn-Cache-Status", "X-Hcdn-Request-ID", "X-Hcdn-Upstream-RT")) {
                    connection.getHeaderField(name)?.let { headers.put(name, it.take(512)) }
                }
                sample.put("headers", headers)
                sample.put("header_names", JSONArray(connection.headerFields.keys.filterNotNull()))
                val input = if (status >= 400) connection.errorStream else connection.inputStream
                val bytes = input?.use { it.readBytes() } ?: byteArrayOf()
                sample.put("bytes", bytes.size)
                if (status >= 400) {
                    val raw = bytes.toString(Charsets.UTF_8)
                    val body = JSONObject().put("sha256", MessageDigest.getInstance("SHA-256")
                        .digest(bytes).joinToString("") { "%02x".format(it) })
                    val json = runCatching { JSONObject(raw) }.getOrNull()
                    if (json != null) {
                        body.put("format", "json").put("keys", json.names() ?: JSONArray())
                        for (key in listOf("message", "code", "error", "exception", "request_id")) {
                            val value = json.opt(key)
                            if (value is String) body.put(key, sanitize(value, session.token))
                        }
                    } else {
                        body.put("format", if (raw.contains("<html", true)) "html" else "text")
                        val title = Regex("<title[^>]*>(.*?)</title>", setOf(
                            RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(raw)?.groupValues?.get(1)
                        if (title != null) body.put("title", sanitize(title, session.token))
                        else if (!raw.contains("<")) body.put("preview", sanitize(raw, session.token))
                    }
                    sample.put("body", body)
                }
            } catch (failure: IOException) {
                sample.put("transport_error", failure.javaClass.simpleName)
            } finally {
                connection.disconnect()
                sample.put("millis", (System.nanoTime() - started) / 1_000_000)
            }
            samples += sample
            return sample
        }
        val file = File(app.cacheDir, "ops-api-blackbox.json")
        fun save() {
            file.writeText(JSONObject().put("requests", JSONArray(samples.toList())).toString(2))
        }
        suspend fun burst(phase: String, clients: Int) {
            coroutineScope {
                repeat(clients) { client ->
                    launch(Dispatchers.IO) {
                        read(root, phase, client)
                    }
                }
            }
            save()
            instrumentation.sendStatus(0, android.os.Bundle().apply {
                putString("stream", "Fase $phase: ${samples.filter { it.optString("phase") == phase }.groupingBy { it.optInt("status", -1) }.eachCount()}\n")
            })
        }
        var baseline = read(root, "baseline", 0)
        save()
        if (baseline.optInt("status") == 429 ||
            baseline.optJSONObject("headers")?.optString("X-RateLimit-Remaining")?.toIntOrNull()?.let { it < 25 } == true) {
            val wait = baseline.optJSONObject("headers")?.optString("Retry-After")?.toLongOrNull() ?: 60
            delay((wait.coerceIn(1, 60) + 1) * 1_000)
            baseline = read(root, "fresh-baseline", 0)
            save()
        }
        assertTrue("Se requiere cuota disponible para aislar la concurrencia.", baseline.optInt("status") == 200 &&
            (baseline.optJSONObject("headers")?.optString("X-RateLimit-Remaining")?.toIntOrNull() ?: 0) >= 25)
        burst("available-quota-20", 20)
        var exhausted: JSONObject? = null
        var drained = 0
        while (exhausted == null && drained < 65) {
            val result = read(root, "serial-drain", 0)
            if (result.optInt("status") == 429) exhausted = result
            drained++
            delay(100)
        }
        save()
        assertTrue("La cuota no se agotó dentro del máximo de consultas autorizado.", exhausted != null)
        repeat(3) { read(root, "exhausted-serial-before", 0); delay(500) }
        burst("exhausted-quota-5", 5)
        burst("exhausted-quota-20", 20)
        repeat(3) { read(root, "exhausted-serial-after", 0); delay(500) }
        save()
        val latestRejection = samples.lastOrNull { it.optInt("status") == 429 }
        val waitSeconds = (latestRejection?.optJSONObject("headers")?.optString("Retry-After")
            ?.toLongOrNull() ?: 60).coerceIn(1, 60) + 1
        instrumentation.sendStatus(0, android.os.Bundle().apply {
            putString("stream", "Esperando $waitSeconds segundos para comprobar recuperación\n")
        })
        delay(waitSeconds * 1_000)
        read(root, "recovery", 0)
        save()
        val counts = samples.groupingBy { it.optInt("status", -1) }.eachCount()
        instrumentation.sendStatus(0, android.os.Bundle().apply {
            putString("stream", "Respuestas por estado: $counts\n")
        })
    }

    private fun sanitize(value: String, token: String): String = value.replace(token, "[credential]")
        .replace(Regex("""(?i)Bearer\s+\S+"""), "Bearer [credential]")
        .replace(Regex("""[\w.+-]+@[\w.-]+\.[A-Za-z]{2,}"""), "[email]")
        .replace(Regex("""(?i)(password|secret|authorization|token)["'\s:=]+[^,\s"']+"""), "[credential]")
        .take(1_024)
}
