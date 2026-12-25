package com.atlascore.android.core.ai

import com.atlascore.android.core.data.AtlasRepository
import com.atlascore.android.core.model.AiChatMessage
import com.atlascore.android.core.model.AiProviderKind
import com.atlascore.android.core.model.DeviceSnapshot
import com.atlascore.android.core.security.DiagnosticSanitizer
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

data class GeminiFunctionCall(
    val name: String,
    val args: Map<String, Any?>
)

data class GeminiTurnOutcome(
    val text: String,
    val functionCalls: List<GeminiFunctionCall> = emptyList(),
    val citations: List<LilithCitation> = emptyList(),
    val sourceKind: LilithSourceKind = LilithSourceKind.MODEL_KNOWLEDGE,
    val dataTimestampLabel: String? = null,
    val modelUsed: String = AtlasRepository.DEFAULT_GEMINI_MODEL,
    val rawModelContentJson: String? = null
)

data class GeminiContentTurn(
    val role: String, // "user" | "model"
    val text: String
)

/**
 * Multi-provider HTTPS AI client for Lilith (Gemini, Groq, and OpenAI-compatible).
 *
 * v4.2.7 hardening:
 * - Default Gemini model: `gemini-3.5-flash-lite` (deprecated models automatically migrated).
 * - HTTP 400 root-cause fixes:
 *   1. Strips blank/whitespace-only parts and control characters.
 *   2. Drops leading `model` turns so Gemini `contents[0].role` is always `"user"`.
 *   3. Merges consecutive same-role turns so roles strictly alternate `user` / `model`.
 *   4. Uses canonical camelCase `systemInstruction` and omits it when blank.
 *   5. Validates `functionResponse` as a JSON object under `{ "role": "user", "parts": [{ "functionResponse": ... }] }`.
 *   6. Sanitizes model name (removes `models/` prefix, rejects whitespace/query/invalid names).
 *   7. Never sends unsupported `generationConfig` params (`top_k`, `thinking_budget`, `response_mime_type` with tools).
 *   8. Never blindly retries the exact same HTTP 400 payload; reports clear redacted diagnostic detail.
 * - Supports Gemini `functionDeclarations` + `functionResponse` and `google_search` grounding with cited URLs.
 */
object GeminiAgentClient {

    private val activeConnection = AtomicReference<HttpURLConnection?>(null)

    fun cancelActiveRequest() {
        activeConnection.getAndSet(null)?.let { conn ->
            runCatching { conn.disconnect() }
        }
    }

    fun sanitizeModelName(provider: AiProviderKind, rawModelName: String): String {
        val clean = rawModelName.trim().removePrefix("models/")
        if (provider != AiProviderKind.GEMINI) {
            return clean.ifBlank { provider.defaultModel }
        }
        return AtlasRepository.migrateGeminiModelIfNeeded(
            provider = provider,
            currentModel = clean,
            customized = clean.isNotBlank() && clean != "gemini-2.5-flash"
        )
    }

    fun buildSystemInstruction(
        snapshot: DeviceSnapshot?,
        includeTelemetry: Boolean = true,
        includeToolGuidance: Boolean = true
    ): String = buildString {
        append("Eres Lilith dentro de Atlas Core, una asistente clara, amable y honesta. ")
        append("Responde en español sencillo sin tecnicismos innecesarios salvo que te los pidan. ")
        if (includeTelemetry && snapshot != null) {
            append("Resumen opcional del teléfono: batería ${snapshot.batteryPct}% (${if (snapshot.charging) "cargando" else "sin cargar"}), ")
            append("temperatura ${snapshot.tempCelsius} °C, memoria ${snapshot.ramUsedMb}/${snapshot.ramTotalMb} MB. ")
        } else {
            append("No recibes telemetría ni identificadores personales del teléfono. ")
        }
        if (includeToolGuidance) {
            append("Cuando el usuario pida una acción real dentro de Atlas Core, propón la herramienta interna correspondiente; ")
            append("nunca digas que ya la ejecutaste hasta recibir confirmación del sistema mediante functionResponse. ")
            append("Para clima, noticias o datos en vivo usa búsqueda web cuando esté disponible e indica fuente y fecha/hora. ")
            append("Nunca inventes el clima ni lecturas de sensores si no tienes datos reales. ")
        }
        append("Fecha y hora local actual: ${LilithToolRegistry.formatCurrentTimestampWithZone()}.")
    }

    fun buildEndpointUrl(
        provider: AiProviderKind,
        modelName: String,
        customBaseUrl: String,
        streaming: Boolean
    ): Result<String> {
        val model = sanitizeModelName(provider, modelName)
        if (model.isBlank() || model.any { it.isWhitespace() || it == '?' || it == '&' || it == '#' || it == '/' }) {
            return Result.failure(IllegalArgumentException("Nombre de modelo inválido: '$modelName'."))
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

    /**
     * Normalizes conversation history to satisfy strict Gemini REST rules:
     * - drops error messages and empty/whitespace-only entries
     * - drops leading `model` turns (Gemini requires first turn = `user`)
     * - merges consecutive same-role turns so roles strictly alternate `user`/`model`
     */
    fun normalizeGeminiContents(history: List<AiChatMessage>): List<GeminiContentTurn> {
        val filtered = history
            .filter { it.errorMessage == null && it.role != "action" }
            .mapNotNull { msg ->
                val cleanText = stripControlChars(msg.text).trim()
                if (cleanText.isEmpty()) null
                else GeminiContentTurn(
                    role = if (msg.role == "user") "user" else "model",
                    text = cleanText
                )
            }
            .takeLast(16)

        // Drop leading model turns (e.g. welcome greeting)
        val startIndex = filtered.indexOfFirst { it.role == "user" }
        if (startIndex < 0) return emptyList()
        val fromFirstUser = filtered.subList(startIndex, filtered.size)

        // Merge consecutive same-role turns
        val merged = mutableListOf<GeminiContentTurn>()
        for (turn in fromFirstUser) {
            val prev = merged.lastOrNull()
            if (prev != null && prev.role == turn.role) {
                merged[merged.lastIndex] = prev.copy(text = "${prev.text}\n\n${turn.text}")
            } else {
                merged += turn
            }
        }
        return merged
    }

    /**
     * Pre-flight validator to catch HTTP 400 payload mistakes BEFORE hitting the network.
     */
    fun validateGeminiContents(turns: List<GeminiContentTurn>): Result<Unit> {
        if (turns.isEmpty()) {
            return Result.failure(IllegalArgumentException("El mensaje está vacío; no se envió nada al proveedor."))
        }
        if (turns.first().role != "user") {
            return Result.failure(IllegalArgumentException("El historial sanitizado debe iniciar con el rol 'user'."))
        }
        for (i in turns.indices) {
            if (turns[i].text.isBlank()) {
                return Result.failure(IllegalArgumentException("Hay un turno vacío en la posición $i."))
            }
            if (i > 0 && turns[i].role == turns[i - 1].role) {
                return Result.failure(IllegalArgumentException("Roles no alternados en la posición $i (${turns[i].role})."))
            }
        }
        return Result.success(Unit)
    }

    fun buildRequestBody(
        provider: AiProviderKind,
        modelName: String,
        systemInstruction: String,
        history: List<AiChatMessage>,
        streaming: Boolean,
        enableFunctionTools: Boolean = false,
        enableGoogleSearch: Boolean = false,
        maxOutputTokens: Int? = null
    ): String {
        return when (provider) {
            AiProviderKind.GEMINI -> {
                val turns = normalizeGeminiContents(history)
                require(validateGeminiContents(turns).isSuccess) {
                    "Payload Gemini inválido tras sanitización (vacío o roles no alternados)."
                }
                val contentsJson = turns.joinToString(",") { turn ->
                    "{\"role\":\"${turn.role}\",\"parts\":[{\"text\":\"${escapeJson(turn.text)}\"}]}"
                }
                val fields = mutableListOf<String>()
                val cleanSys = stripControlChars(systemInstruction).trim()
                if (cleanSys.isNotEmpty()) {
                    fields += "\"systemInstruction\":{\"parts\":[{\"text\":\"${escapeJson(cleanSys)}\"}]}"
                }
                fields += "\"contents\":[$contentsJson]"

                val toolsList = mutableListOf<String>()
                if (enableFunctionTools) {
                    toolsList += LilithToolRegistry.buildGeminiFunctionDeclarationsJson()
                }
                if (enableGoogleSearch) {
                    toolsList += "{\"google_search\":{}}"
                }
                if (toolsList.isNotEmpty()) {
                    fields += "\"tools\":[${toolsList.joinToString(",")}]"
                }

                if (maxOutputTokens != null && maxOutputTokens > 0) {
                    fields += "\"generationConfig\":{\"maxOutputTokens\":$maxOutputTokens}"
                }
                "{${fields.joinToString(",")}}"
            }
            AiProviderKind.GROQ, AiProviderKind.OPENAI_COMPATIBLE -> {
                val model = sanitizeModelName(provider, modelName)
                val recent = history
                    .takeLast(16)
                    .filter { it.text.isNotBlank() && it.errorMessage == null && it.role != "action" }
                val msgs = buildList {
                    val cleanSys = stripControlChars(systemInstruction).trim()
                    if (cleanSys.isNotEmpty()) {
                        add("{\"role\":\"system\",\"content\":\"${escapeJson(cleanSys)}\"}")
                    }
                    recent.forEach { msg ->
                        val role = if (msg.role == "user") "user" else "assistant"
                        add("{\"role\":\"$role\",\"content\":\"${escapeJson(stripControlChars(msg.text).trim())}\"}")
                    }
                }.joinToString(",")
                val maxTokPart = if (maxOutputTokens != null && maxOutputTokens > 0) ",\"max_tokens\":$maxOutputTokens" else ""
                "{\"model\":\"${escapeJson(model)}\",\"stream\":$streaming$maxTokPart,\"messages\":[$msgs]}"
            }
        }
    }

    /**
     * Builds the exact Gemini REST continuation body carrying a `functionResponse` object
     * immediately after the model's `functionCall` turn.
     */
    fun buildGeminiFunctionResponseBody(
        systemInstruction: String,
        historyBeforeCall: List<AiChatMessage>,
        functionName: String,
        functionArgsJson: String,
        functionResultJsonObject: String
    ): String {
        val turns = normalizeGeminiContents(historyBeforeCall)
        val contents = mutableListOf<String>()
        turns.forEach { turn ->
            contents += "{\"role\":\"${turn.role}\",\"parts\":[{\"text\":\"${escapeJson(turn.text)}\"}]}"
        }
        val safeArgsObj = ensureJsonObject(functionArgsJson)
        val safeResultObj = ensureJsonObject(functionResultJsonObject)
        contents += "{\"role\":\"model\",\"parts\":[{\"functionCall\":{\"name\":\"${escapeJson(functionName)}\",\"args\":$safeArgsObj}}]}"
        contents += "{\"role\":\"user\",\"parts\":[{\"functionResponse\":{\"name\":\"${escapeJson(functionName)}\",\"response\":$safeResultObj}}]}"

        val cleanSys = stripControlChars(systemInstruction).trim()
        val sysPart = if (cleanSys.isNotEmpty()) {
            "\"systemInstruction\":{\"parts\":[{\"text\":\"${escapeJson(cleanSys)}\"}]},"
        } else ""
        return "{$sysPart\"contents\":[${contents.joinToString(",")}]}"
    }

    fun ensureJsonObject(raw: String): String {
        val t = raw.trim()
        return if (t.startsWith("{") && t.endsWith("}")) t else "{\"result\":\"${escapeJson(t)}\"}"
    }

    fun mapHttpError(code: Int, rawBody: String): String {
        val sanitized = DiagnosticSanitizer.sanitize(rawBody).take(220).replace("\n", " ").trim()
        return when (code) {
            400 -> {
                val hint = when {
                    "model" in sanitized.lowercase() && "not found" in sanitized.lowercase() ->
                        "El nombre del modelo no es válido."
                    "alternat" in sanitized.lowercase() ->
                        "El historial tenía turnos consecutivos del mismo rol."
                    "tool" in sanitized.lowercase() || "google_search" in sanitized.lowercase() ->
                        "Este modelo no admite combinar herramientas y búsqueda web en la misma petición."
                    "api key" in sanitized.lowercase() || "api_key" in sanitized.lowercase() ->
                        "La clave de API de Gemini no es válida."
                    else -> "Revisa el modelo elegido o los parámetros de la consulta."
                }
                if (sanitized.isNotBlank()) "Petición rechazada (HTTP 400): $hint Detalle redactado: $sanitized"
                else "Petición rechazada (HTTP 400): $hint"
            }
            401, 403 -> "Clave de acceso rechazada o sin permisos (HTTP $code). Verifica tu clave en Ajustes de Lilith."
            404 -> "Modelo o dirección no encontrada (HTTP 404). Comprueba el nombre del modelo."
            429 -> "Límite temporal de consultas alcanzado (HTTP 429). Espera unos segundos o revisa tu cuota."
            in 500..599 -> "El servidor del proveedor tuvo un fallo temporal (HTTP $code)."
            else -> if (sanitized.isNotBlank()) "Error HTTP $code: $sanitized" else "Error HTTP $code."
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

    /**
     * Parses Gemini `functionCall` entries from a non-streaming JSON response.
     */
    fun extractGeminiFunctionCalls(rawJson: String): List<GeminiFunctionCall> {
        val calls = mutableListOf<GeminiFunctionCall>()
        val fnBlockRegex = Regex(""""functionCall"\s*:\s*\{\s*"name"\s*:\s*"([^"]+)"(?:\s*,\s*"args"\s*:\s*(\{[^}]*\}))?""")
        for (m in fnBlockRegex.findAll(rawJson)) {
            val name = unescapeJson(m.groupValues[1])
            val argsRaw = m.groupValues.getOrNull(2).orEmpty()
            val argsMap = parseFlatJsonObject(argsRaw)
            calls += GeminiFunctionCall(name = name, args = argsMap)
        }
        return calls
    }

    /**
     * Parses Gemini `groundingMetadata.groundingChunks` web citations (`uri`, `title`).
     */
    fun extractGeminiCitations(rawJson: String): List<LilithCitation> {
        val out = linkedMapOf<String, LilithCitation>()
        val webRegex = Regex(""""web"\s*:\s*\{[^}]*"uri"\s*:\s*"((?:\\.|[^"\\])*)"(?:[^}]*"title"\s*:\s*"((?:\\.|[^"\\])*)")?""")
        for (m in webRegex.findAll(rawJson)) {
            val uri = unescapeJson(m.groupValues[1]).trim()
            if (uri.startsWith("https://") || uri.startsWith("http://")) {
                val title = unescapeJson(m.groupValues.getOrNull(2).orEmpty()).ifBlank { uri }
                out[uri] = LilithCitation(title = title, url = uri)
            }
        }
        return out.values.toList()
    }

    private fun parseFlatJsonObject(raw: String): Map<String, Any?> {
        val trimmed = raw.trim().removePrefix("{").removeSuffix("}").trim()
        if (trimmed.isEmpty()) return emptyMap()
        val result = linkedMapOf<String, Any?>()
        val pairRegex = Regex(""""([^"]+)"\s*:\s*(?:"((?:\\.|[^"\\])*)"|(true|false|null|-?\d+(?:\.\d+)?))""")
        for (m in pairRegex.findAll(trimmed)) {
            val k = unescapeJson(m.groupValues[1])
            val strVal = m.groups[2]?.value
            val primVal = m.groups[3]?.value
            result[k] = when {
                strVal != null -> unescapeJson(strVal)
                primVal == "true" -> true
                primVal == "false" -> false
                primVal == "null" -> null
                primVal != null && '.' in primVal -> primVal.toDoubleOrNull()
                primVal != null -> primVal.toLongOrNull()
                else -> ""
            }
        }
        return result
    }

    suspend fun testConnection(
        provider: AiProviderKind,
        apiKey: String?,
        modelName: String,
        customBaseUrl: String
    ): Result<String> {
        val cleanModel = sanitizeModelName(provider, modelName)
        val probeMsg = AiChatMessage(
            id = "probe_1",
            role = "user",
            text = "Responde únicamente: OK",
            timestampIso = ""
        )
        return sendConversation(
            provider = provider,
            apiKey = apiKey,
            modelName = cleanModel,
            customBaseUrl = customBaseUrl,
            history = listOf(probeMsg),
            snapshot = null,
            includeTelemetry = false,
            stream = false,
            onDelta = {}
        ).map { reply ->
            "Conexión comprobada con ${provider.displayName} ($cleanModel): «${reply.take(60)}»."
        }
    }

    /**
     * Structured Gemini turn supporting function calling (`functionDeclarations`),
     * web search grounding (`google_search`), and clean non-blind HTTP 400 fallback
     * (never retrying an identical rejected payload).
     */
    suspend fun sendStructuredGeminiTurn(
        apiKey: String?,
        modelName: String,
        history: List<AiChatMessage>,
        snapshot: DeviceSnapshot?,
        includeTelemetry: Boolean,
        enableFunctionTools: Boolean,
        enableGoogleSearch: Boolean
    ): Result<GeminiTurnOutcome> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey?.trim().orEmpty()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("No hay clave de acceso guardada para Gemini. Agrega una en Ajustes de Lilith.")
            )
        }
        val model = sanitizeModelName(AiProviderKind.GEMINI, modelName)
        val endpoint = buildEndpointUrl(AiProviderKind.GEMINI, model, "", streaming = false).getOrElse {
            return@withContext Result.failure(it)
        }
        val sys = buildSystemInstruction(snapshot, includeTelemetry, includeToolGuidance = enableFunctionTools || enableGoogleSearch)

        val attempt = executeRawGeminiPost(
            endpoint = endpoint,
            apiKey = cleanKey,
            body = buildRequestBody(
                provider = AiProviderKind.GEMINI,
                modelName = model,
                systemInstruction = sys,
                history = history,
                streaming = false,
                enableFunctionTools = enableFunctionTools,
                enableGoogleSearch = enableGoogleSearch
            )
        )

        // Non-blind single fallback ONLY if provider returns 400 specifically rejecting combined tools
        val finalRaw = if (attempt.isFailure && enableFunctionTools && enableGoogleSearch &&
            (attempt.exceptionOrNull()?.message?.contains("combinar herramientas") == true ||
                attempt.exceptionOrNull()?.message?.contains("HTTP 400") == true)
        ) {
            val prefersSearch = history.lastOrNull { it.role == "user" }?.let {
                LilithToolRegistry.evaluateLiveQuery(it.text, true, false).requiresLiveData
            } ?: false
            executeRawGeminiPost(
                endpoint = endpoint,
                apiKey = cleanKey,
                body = buildRequestBody(
                    provider = AiProviderKind.GEMINI,
                    modelName = model,
                    systemInstruction = sys,
                    history = history,
                    streaming = false,
                    enableFunctionTools = !prefersSearch,
                    enableGoogleSearch = prefersSearch
                )
            )
        } else {
            attempt
        }

        finalRaw.mapCatching { rawJson ->
            val calls = extractGeminiFunctionCalls(rawJson)
            val citations = extractGeminiCitations(rawJson)
            val text = extractGeminiText(rawJson).trim()
            if (calls.isEmpty() && text.isEmpty()) {
                throw IllegalStateException("Gemini respondió sin texto ni propuestas de herramienta.")
            }
            val srcKind = when {
                calls.isNotEmpty() -> LilithSourceKind.INTERNAL_TOOL
                citations.isNotEmpty() -> LilithSourceKind.WEB_SEARCH
                else -> LilithSourceKind.MODEL_KNOWLEDGE
            }
            GeminiTurnOutcome(
                text = text,
                functionCalls = calls,
                citations = citations,
                sourceKind = srcKind,
                dataTimestampLabel = if (citations.isNotEmpty()) LilithToolRegistry.formatCurrentTimestampWithZone() else null,
                modelUsed = model,
                rawModelContentJson = rawJson
            )
        }
    }

    suspend fun sendGeminiFunctionResponseTurn(
        apiKey: String?,
        modelName: String,
        historyBeforeCall: List<AiChatMessage>,
        snapshot: DeviceSnapshot?,
        includeTelemetry: Boolean,
        functionName: String,
        functionArgsJson: String,
        functionResultJsonObject: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey?.trim().orEmpty()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Falta la clave de Gemini."))
        }
        val model = sanitizeModelName(AiProviderKind.GEMINI, modelName)
        val endpoint = buildEndpointUrl(AiProviderKind.GEMINI, model, "", streaming = false).getOrElse {
            return@withContext Result.failure(it)
        }
        val sys = buildSystemInstruction(snapshot, includeTelemetry, includeToolGuidance = true)
        val body = buildGeminiFunctionResponseBody(
            systemInstruction = sys,
            historyBeforeCall = historyBeforeCall,
            functionName = functionName,
            functionArgsJson = functionArgsJson,
            functionResultJsonObject = functionResultJsonObject
        )
        executeRawGeminiPost(endpoint, cleanKey, body).mapCatching { rawJson ->
            val reply = extractGeminiText(rawJson).trim()
            if (reply.isEmpty()) throw IllegalStateException("Gemini no devolvió resumen tras la herramienta.")
            reply
        }
    }

    private fun executeRawGeminiPost(endpoint: String, apiKey: String, body: String): Result<String> = runCatching {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("x-goog-api-key", apiKey)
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
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            activeConnection.compareAndSet(conn, null)
            runCatching { conn.disconnect() }
        }
    }.recoverCatching { err ->
        when (err) {
            is UnknownHostException -> throw IllegalStateException("Sin conexión a internet para contactar con Gemini.")
            is SocketTimeoutException -> throw IllegalStateException("Tiempo de espera agotado al esperar respuesta de Gemini.")
            else -> throw err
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
        val cleanModel = sanitizeModelName(provider, modelName)
        val endpoint = buildEndpointUrl(provider, cleanModel, customBaseUrl, streaming = stream).getOrElse {
            return@withContext Result.failure(it)
        }

        runCatching {
            val sys = buildSystemInstruction(snapshot, includeTelemetry)
            val body = buildRequestBody(provider, cleanModel, sys, history, streaming = stream)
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

    private fun stripControlChars(s: String): String =
        s.filter { it == '\n' || it == '\t' || it.code >= 0x20 }

    private fun escapeJson(s: String): String = stripControlChars(s)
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
