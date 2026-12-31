package com.imnotseyren.automaticquiz

import android.content.Context
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class PracticeAnswer(val answer: String, val explanation: String, val confidence: String)

object GeminiBackendClient {
    private const val PREFS = "automatic_quiz_settings"
    private const val URL_KEY = "backend_url"

    fun savedBaseUrl(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(URL_KEY, "") ?: ""

    fun saveBaseUrl(context: Context, value: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(URL_KEY, value.trim().trimEnd('/')).apply()
    }

    fun checkHealth(baseUrl: String): Boolean {
        val response = request(baseUrl.trim().trimEnd('/') + "/health", "GET", null)
        if (!response.optBoolean("ok")) throw IOException("Backend health check failed.")
        return response.optBoolean("configured")
    }

    fun solve(baseUrl: String, question: String, choices: Map<String, String>): PracticeAnswer {
        val options = JSONObject()
        choices.forEach { (letter, value) -> options.put(letter, value) }
        val body = JSONObject().put("question", question).put("choices", options)
        val result = request(baseUrl.trim().trimEnd('/') + "/solve", "POST", body.toString())
        val answer = result.optString("answer", "UNCERTAIN").uppercase()
        val confidence = result.optString("confidence", "low").lowercase()
        val explanation = result.optString("explanation", "").trim()
        if (answer !in setOf("A", "B", "C", "D", "UNCERTAIN")) {
            throw IOException("Backend returned an invalid answer label.")
        }
        if (confidence !in setOf("high", "medium", "low")) {
            throw IOException("Backend returned an invalid confidence value.")
        }
        if (explanation.isBlank()) {
            throw IOException("Backend returned no explanation. Please retry.")
        }
        return PracticeAnswer(answer, explanation.take(1600), confidence)
    }

    private fun request(endpoint: String, method: String, body: String?): JSONObject {
        if (!endpoint.startsWith("https://")) throw IOException("Use the HTTPS URL of your deployed backend.")
        val connection = URL(endpoint).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 10_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("Accept", "application/json")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = try { JSONObject(raw) } catch (_: Exception) {
                throw IOException("Backend returned an invalid response (HTTP $status).")
            }
            if (status !in 200..299) {
                throw IOException(json.optString("error").ifBlank { "Backend request failed (HTTP $status)." })
            }
            return json
        } finally {
            connection.disconnect()
        }
    }
}
