package com.atlascore.android.core.ai

import com.atlascore.android.core.model.DeviceSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Optional HTTPS client for user-configured Gemini (gemini-2.5-flash / gemini-2.5-pro)
 * or OpenAI-compatible endpoints. Never ships hardcoded API keys; keys are retrieved from
 * Android Keystore (KeystoreCrypto) on demand and falls back gracefully to OfflineRuleAndLlmEngine.
 */
object GeminiAgentClient {

    fun buildSystemInstruction(snapshot: DeviceSnapshot?): String =
        buildString {
            append("Eres Atlas Core v4.2.0, asistente opcional. Responde en español conciso. ")
            if (snapshot != null) {
                append("Estado del dispositivo: temp=${snapshot.tempCelsius}C, bat=${snapshot.batteryPct}%, ")
                append("ram=${snapshot.ramUsedMb}/${snapshot.ramTotalMb}MB, hz=${snapshot.refreshRateHz}. ")
            } else {
                append("No recibes telemetría ni identificadores del dispositivo. ")
            }
            append("No ejecutes acciones; ofrece solo orientación.")
        }

    suspend fun requestPlanOrReply(
        endpointUrl: String,
        apiKey: String?,
        modelName: String,
        userPrompt: String,
        snapshot: DeviceSnapshot? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        if (apiKey.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("Clave API no configurada en Keystore. Usando motor offline."))
        }
        val cleanUrl = endpointUrl.trim()
        if (!cleanUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Solo se permiten endpoints HTTPS."))
        }
        runCatching {
            val isGemini = "generativelanguage.googleapis.com" in cleanUrl
            require(Regex("""https://generativelanguage\.googleapis\.com/v1beta/models/[A-Za-z0-9._-]+:generateContent""").matches(cleanUrl)) {
                "Endpoint Gemini no permitido."
            }
            val finalUrl = if (isGemini && "key=" !in cleanUrl) {
                val sep = if ("?" in cleanUrl) "&" else "?"
                "$cleanUrl${sep}key=$apiKey"
            } else cleanUrl

            val conn = (URL(finalUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                if (!isGemini) {
                    setRequestProperty("Authorization", "Bearer $apiKey")
                }
            }

            val escapedSys = escapeJson(buildSystemInstruction(snapshot))
            val escapedPrompt = escapeJson(userPrompt)
            val body = if (isGemini) {
                "{\"system_instruction\":{\"parts\":[{\"text\":\"$escapedSys\"}]},\"contents\":[{\"parts\":[{\"text\":\"$escapedPrompt\"}]}]}"
            } else {
                "{\"model\":\"${escapeJson(modelName)}\",\"messages\":[{\"role\":\"system\",\"content\":\"$escapedSys\"},{\"role\":\"user\",\"content\":\"$escapedPrompt\"}]}"
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body)
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            conn.disconnect()

            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code: ${text.take(200)}")
            }
            extractTextReply(text).ifBlank { text.take(400) }
        }
    }

    private fun extractTextReply(rawJson: String): String {
        val textMatch = Regex("\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(rawJson)
        if (textMatch != null) return unescapeJson(textMatch.groupValues[1])
        val contentMatch = Regex("\"content\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(rawJson)
        if (contentMatch != null) return unescapeJson(contentMatch.groupValues[1])
        return ""
    }

    private fun escapeJson(s: String): String = s
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "")

    private fun unescapeJson(s: String): String = s
        .replace("\\n", "\n")
        .replace("\\\"", "\"")
        .replace("\\\\", "\\")
}
