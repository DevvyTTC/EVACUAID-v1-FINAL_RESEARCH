package com.application.optimizedevacuaid.core

import com.application.optimizedevacuaid.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

/** Shared safe research endpoint. All network I/O is off the UI thread. */
class ResearchBackend(private val baseUrl: String = BuildConfig.RESEARCH_SERVER_URL) {
    private suspend fun request(method: String, path: String, payload: JSONObject? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val connection = (URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection)
            try {
                connection.requestMethod = method
                connection.connectTimeout = 6_000
                connection.readTimeout = 6_000
                connection.setRequestProperty("Accept", "application/json")
                if (payload != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                if (code !in 200..299) throw IOException("Research server returned HTTP $code")
                JSONObject(text)
            } finally {
                connection.disconnect()
            }
        }

    suspend fun submitSimulatedSos(sessionId: String): String {
        val payload = JSONObject()
            .put("session_id", sessionId)
            .put("request_id", UUID.randomUUID().toString())
            .put("scenario", "earthquake-drill-v1")
            .put("latitude", TaskFixtures.SOS_LATITUDE)
            .put("longitude", TaskFixtures.SOS_LONGITUDE)
            .put("location_source", "synthetic")
        val response = request("POST", "/api/v1/sos", payload)
        if (!response.optBoolean("acknowledged") || response.optBoolean("dispatched", true) ||
            response.optString("status") != "simulated" || response.optString("session_id") != sessionId ||
            !SIMULATED_ID.matches(response.optString("alert_id"))) {
            throw IOException("No safe simulated acknowledgement from research server")
        }
        return "SOS accepted by test server (simulation only). No emergency contact or responder notified. Alert ID: " +
            response.getString("alert_id")
    }

    suspend fun fetchAlerts(sessionId: String, expectedAlertId: String? = null): List<TaskFixtures.Entry> {
        val encoded = URLEncoder.encode(sessionId, "UTF-8")
        val response = request("GET", "/api/v1/alerts?session_id=$encoded&limit=3")
        if (!response.optBoolean("simulation") || response.optString("session_id") != sessionId) {
            throw IOException("Unexpected research alert session")
        }
        val rows = response.getJSONArray("alerts")
        val entries = List(rows.length()) { index ->
            val entry = rows.getJSONObject(index)
            TaskFixtures.Entry(entry.getString("id"), entry.getString("title"), entry.getString("detail"))
        }
        if (response.optInt("count", -1) != entries.size || entries.any { it.title.isBlank() || it.detail.isBlank() }) {
            throw IOException("Incomplete research alert response")
        }
        if (expectedAlertId != null && !matchesPreparedAlerts(expectedAlertId, entries)) {
            throw IOException("Alerts do not match the independent test-session preparation")
        }
        return entries
    }
}

private val SIMULATED_ID = Regex("sim-[0-9a-f]{32}")

internal fun matchesPreparedAlerts(expectedId: String, entries: List<TaskFixtures.Entry>): Boolean =
    SIMULATED_ID.matches(expectedId) && entries.map { it.id } == listOf(expectedId, "fixture-2", "fixture-1")
