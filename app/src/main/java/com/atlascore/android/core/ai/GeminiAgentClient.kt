package com.atlascore.android.core.ai

import com.atlascore.android.core.model.AiChatMessage
import com.atlascore.android.core.model.AiProviderKind
import com.atlascore.android.core.model.DeviceSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.coroutineContext

/**
 * Multi-provider HTTPS AI client for Lilith (Gemini, Groq, and OpenAI-compatible).
 * Zero hardcoded keys: user API keys are read on-demand from Android Keystore (`AiApiKeyStore`),
 * sent ONLY via HTTPS headers (`x-goog-api-key` for Gemini, `Authorization: Bearer` for OpenAI/Groq),
 * and supports SSE streaming, cancellation, connection testing, and honest error reporting.
 */
object GeminiAgentClient {

    private val activeConnection = AtomicReference<HttpURLConnection?>(null)

    fun cancelActiveRequest() {
        activeConnection.getAndSet(null)?.let { conn ->
            runCatching { conn.disconnect() }
        }
    }

    fun buildSystemInstruction(snapshot: DeviceSnapshot?, includeTelemetry: Boolean = true): String =
        buildString {
            append("Eres Lilith dentro de Atlas Core, una asistente clara, amable y honesta. ")
            append("Responde en español sencillo sin tecnicismos innecesarios salvo que te los pidan. ")
            if (includeTelemetry && snapshot != null) {
                append("Resumen opcional del teléfono: batería ${snapshot.batteryPct}% (${if (snapshot.charging) "cargando" else "sin cargar"}), ")
                append("temperatura ${snapshot.tempCelsius} °C, memoria ${snapshot.ramUsedMb}/${snapshot.ramTotalMb} MB. ")
            } else {
                append("No recibes telemetría ni identificadores personales del teléfono. ")
            }
            append("Nunca afirmes haber cambiado ajustes por tu cuenta; cualquier acción requiere confirmación del usuario.")
        }

    fun buildEndpointUrl(
        provider: AiProviderKind,
        modelName: String,
        customBaseUrl: String,
        streaming: Boolean
    ): Result<String> {
        val model = modelName.trim().ifBlank { provider.defaultModel }
        if (model.any { it.isWhitespace() || it == '?' || it == '&' || it == '#' }) {
            return Result.failure(IllegalArgumentException("Nombre de modelo inválido."))
        }
        return when (provider) {
            AiProviderKind.GEMINI -> {
                val action = if (streaming) "streamGenerateContent?alt=sse" else "generateContent"
                Result.success("https://generativelanguage.googleapis.com/v1beta/models/$model:$action")
            }
            AiProviderKind.GROQ -> {
                Result.success("https://api.groq.com/openai/v1/chat/completions")
            }
            AiProviderKind.OPENAI_COMPATIBLE -> {
                val clean = customBaseUrl.trim().trimEnd('/')
                if (!clean.startsWith("https://")) {
                    Result.failure(IllegalArgumentException("Solo se permiten direcciones seguras HTTPS."))
                } else if (clean.endsWith("/chat/completions")) {
                    Result.success(clean)
                } else {
                    Result.success("$clean/chat/completions")
                }
            }
        }
    }

    fun buildRequestBody(
        provider: AiProviderKind,
        modelName: String,
        systemInstruction: String,
        history: List<AiChatMessage>,
        streaming: Boolean
    ): String {
        val recent = history.takeLast(16).filter { it.text.isNotBlank() && it.errorMessage == null }
        return when (provider) {
            AiProviderKind.GEMINI -> {
                val contents = recent.joinToString(",") { msg ->
                    val role = if (msg.role == "user") "user" else "model"
                    "{\"role\":\"$role\",\"parts\":[{\"text\":\"${escapeJson(msg.text)}\"}]}"
                }
                "{\"system_instruction\":{\"parts\":[{\"text\":\"${escapeJson(systemInstruction)}\"}]},\"contents\":[$contents]}"
            }
            AiProviderKind.GROQ, AiProviderKind.OPENAI_COMPATIBLE -> {
                val model = modelName.trim().ifBlank { provider.defaultModel }
                val msgs = buildList {
                    add("{\"role\":\"system\",\"content\":\"${escapeJson(systemInstruction)}\"}")
                    recent.forEach { msg ->
                        val role = if (msg.role == "user") "user" else "assistant"
                        add("{\"role\":\"$role\",\"content\":\"${escapeJson(msg.text)}\"}")
                    }
                }.joinToString(",")
                "{\"model\":\"${escapeJson(model)}\",\"stream\":$streaming,\"messages\":[$msgs]}"
            }
        }
    }

    fun mapHttpError(code: Int, rawBody: String): String {
        val preview = rawBody.take(180).replace("\n", " ").trim()
        return when (code) {
            400 -> "Petición rechazada por el proveedor (HTTP 400). Revisa el modelo elegido."
            401, 403 -> "Clave de acceso rechazada o sin permisos (HTTP $code). Verifica tu clave en Ajustes de Lilith."
            404 -> "Modelo o dirección no encontrada (HTTP 404). Comprueba el nombre del modelo."
            429 -> "Límite temporal de consultas alcanzado (HTTP 429). Espera unos segundos o revisa tu cuota."
            in 500..599 -> "El servidor del proveedor tuvo un fallo temporal (HTTP $code)."
            else -> if (preview.isNotBlank()) "Error HTTP $code: $preview" else "Error HTTP $code."
        }
    }

    fun parseStreamSseLine(provider: AiProviderKind, rawLine: String): String? {
        val line = rawLine.trim()
        if (!line.startsWith("data:")) return null
        val payload = line.removePrefix("data:").trim()
        if (payload.isEmpty() || payload == "[DONE]") return null
        return when (provider) {
            AiProviderKind.GEMINI -> extractGeminiText(payload)
            AiProviderKind.GROQ, AiProviderKind.OPENAI_COMPATIBLE -> extractOpenAiDeltaText(payload)
        }.takeIf { it.isNotEmpty() }
    }

    fun extractFullReply(provider: AiProviderKind, rawJson: String): String = when (provider) {
        AiProviderKind.GEMINI -> extractGeminiText(rawJson)
        AiProviderKind.GROQ, AiProviderKind.OPENAI_COMPATIBLE -> extractOpenAiChoiceText(rawJson)
    }

    suspend fun testConnection(
        provider: AiProviderKind,
        apiKey: String?,
        modelName: String,
        customBaseUrl: String
    ): Result<String> {
        val probeMsg = AiChatMessage(
            id = "probe_1",
            role = "user",
            text = "Responde únicamente: OK",
            timestampIso = ""
        )
        return sendConversation(
            provider = provider,
            apiKey = apiKey,
            modelName = modelName,
            customBaseUrl = customBaseUrl,
            history = listOf(probeMsg),
            snapshot = null,
            includeTelemetry = false,
            stream = false,
            onDelta = {}
        ).map { reply ->
            "Conexión comprobada con ${provider.displayName} (${modelName.ifBlank { provider.defaultModel }}): «${reply.take(60)}»."
        }
    }

    suspend fun sendConversation(
        provider: AiProviderKind,
        apiKey: String?,
        modelName: String,
        customBaseUrl: String,
        history: List<AiChatMessage>,
        snapshot: DeviceSnapshot?,
        includeTelemetry: Boolean,
        stream: Boolean = true,
        onDelta: (String) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey?.trim().orEmpty()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("No hay clave de acceso guardada para ${provider.displayName}. Agrega una en Ajustes de Lilith.")
            )
        }
        val endpoint = buildEndpointUrl(provider, modelName, customBaseUrl, streaming = stream).getOrElse {
            return@withContext Result.failure(it)
        }

        runCatching {
            val sys = buildSystemInstruction(snapshot, includeTelemetry)
            val body = buildRequestBody(provider, modelName, sys, history, streaming = stream)
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 45_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", if (stream) "text/event-stream, application/json" else "application/json")
                if (provider == AiProviderKind.GEMINI) {
                    setRequestProperty("x-goog-api-key", cleanKey)
                } else {
                    setRequestProperty("Authorization", "Bearer $cleanKey")
                }
            }
            activeConnection.set(conn)
            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(body)
                    writer.flush()
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val errText = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    throw IllegalStateException(mapHttpError(code, errText))
                }

                if (!stream) {
                    val fullJson = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val reply = extractFullReply(provider, fullJson)
                    if (reply.isBlank()) {
                        throw IllegalStateException("El proveedor respondió sin texto legible.")
                    }
                    reply
                } else {
                    val accumulated = StringBuilder()
                    val rawFallback = StringBuilder()
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                        var line = reader.readLine()
                        while (line != null && coroutineContext.isActive) {
                            rawFallback.append(line).append('\n')
                            val delta = parseStreamSseLine(provider, line)
                            if (delta != null) {
                                accumulated.append(delta)
                                onDelta(accumulated.toString())
                            }
                            line = reader.readLine()
                        }
                    }
                    if (!coroutineContext.isActive) {
                        throw IllegalStateException("Generación detenida por el usuario.")
                    }
                    val finalStr = accumulated.toString().ifBlank {
                        extractFullReply(provider, rawFallback.toString())
                    }
                    if (finalStr.isBlank()) {
                        throw IllegalStateException("La respuesta llegó vacía del proveedor.")
                    }
                    finalStr
                }
            } finally {
                activeConnection.compareAndSet(conn, null)
                runCatching { conn.disconnect() }
            }
        }.recoverCatching { err ->
            when (err) {
                is UnknownHostException -> throw IllegalStateException("Sin conexión a internet para contactar con ${provider.displayName}.")
                is SocketTimeoutException -> throw IllegalStateException("Tiempo de espera agotado al esperar respuesta de ${provider.displayName}.")
                else -> throw err
            }
        }
    }

    /**
     * Backward-compatible wrapper retained for any existing callers.
     */
    suspend fun requestPlanOrReply(
        endpointUrl: String,
        apiKey: String?,
        modelName: String,
        userPrompt: String,
        snapshot: DeviceSnapshot? = null
    ): Result<String> {
        val provider = when {
            "groq.com" in endpointUrl -> AiProviderKind.GROQ
            "generativelanguage.googleapis.com" in endpointUrl -> AiProviderKind.GEMINI
            else -> AiProviderKind.OPENAI_COMPATIBLE
        }
        val msg = AiChatMessage("legacy", "user", userPrompt, "")
        return sendConversation(
            provider = provider,
            apiKey = apiKey,
            modelName = modelName,
            customBaseUrl = endpointUrl,
            history = listOf(msg),
            snapshot = snapshot,
            includeTelemetry = snapshot != null,
            stream = false
        )
    }

    private fun extractGeminiText(rawJson: String): String {
        val matches = Regex("\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").findAll(rawJson).toList()
        if (matches.isEmpty()) return ""
        return matches.joinToString("") { unescapeJson(it.groupValues[1]) }
    }

    private fun extractOpenAiDeltaText(rawJson: String): String {
        val deltaMatch = Regex("\"delta\"\\s*:\\s*\\{[^}]*\"content\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(rawJson)
        if (deltaMatch != null) return unescapeJson(deltaMatch.groupValues[1])
        val contentMatch = Regex("\"content\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(rawJson)
        return contentMatch?.let { unescapeJson(it.groupValues[1]) }.orEmpty()
    }

    private fun extractOpenAiChoiceText(rawJson: String): String {
        val msgMatch = Regex("\"message\"\\s*:\\s*\\{[^}]*\"content\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(rawJson)
        if (msgMatch != null) return unescapeJson(msgMatch.groupValues[1])
        val contentMatch = Regex("\"content\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(rawJson)
        return contentMatch?.let { unescapeJson(it.groupValues[1]) }.orEmpty()
    }

    private fun escapeJson(s: String): String = s
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "")
        .replace("\t", "\\t")

    private fun unescapeJson(s: String): String = s
        .replace("\\n", "\n")
        .replace("\\t", "\t")
        .replace("\\\"", "\"")
        .replace("\\\\", "\\")
}
