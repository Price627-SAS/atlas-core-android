package com.atlascore.android.core.ai

import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.security.DiagnosticSanitizer
import com.atlascore.android.core.system.CriticalPermissionId
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Risk classification for Lilith internal tools based on:
 * - Reversibility (read-only / reversible / hard-to-reverse / irreversible)
 * - Scope (navigation/UI / app state / system permission / device package)
 * - Sensitivity (non-personal / preferences / protected system or user data)
 */
@Serializable
enum class LilithToolRisk(
    val levelLabel: String,
    val criterionSummary: String,
    val confirmationMode: String
) {
    LOW(
        levelLabel = "Bajo",
        criterionSummary = "Solo lectura o cambio visual/navegación fácilmente reversible dentro de Atlas Core.",
        confirmationMode = "Confirmación explícita simple (opcional por herramienta individual, desactivada por defecto)."
    ),
    MEDIUM(
        levelLabel = "Medio",
        criterionSummary = "Cambia el perfil activo o reactiva una app previamente congelada; reversible con restauración.",
        confirmationMode = "Diálogo con detalle exacto de qué cambiará y cómo revertirlo."
    ),
    HIGH(
        levelLabel = "Alto",
        criterionSummary = "Congela una app del usuario (bloqueando apps críticas/bancos/mensajería/sistema).",
        confirmationMode = "Confirmación reforzada con consecuencias claras antes de ejecutar."
    ),
    CRITICAL(
        levelLabel = "Crítico",
        criterionSummary = "Acciones sensibles de reinicio de preferencias o cualquier intento no seguro fuera de allowlist.",
        confirmationMode = "Doble confirmación obligatoria (o bloqueo total si no es seguro)."
    )
}

@Serializable
enum class LilithSourceKind(val label: String) {
    INTERNAL_TOOL("Herramienta interna"),
    WEB_SEARCH("Búsqueda web"),
    MODEL_KNOWLEDGE("Conocimiento del modelo"),
    LOCAL_HONEST("Modo local honesto")
}

@Serializable
enum class LilithUserDecision(val label: String) {
    APPROVED("Aprobada"),
    REJECTED("Rechazada"),
    TIMED_OUT("Expirada (denegada)"),
    AUTO_LOW_OPT_IN("Auto (riesgo bajo activado)"),
    READ_ONLY("Solo lectura"),
    BLOCKED("Bloqueada por seguridad")
}

@Serializable
enum class LilithExecutionOutcome(val label: String) {
    OK("Completada"),
    ERROR("Error"),
    CANCELLED("Cancelada"),
    REVERTED("Revertida")
}

@Serializable
data class LilithCitation(
    val title: String,
    val url: String
)

@Serializable
data class LilithToolAuditEntry(
    val id: String,
    val timestampIso: String,
    val toolId: String,
    val toolLabel: String,
    val risk: LilithToolRisk,
    val argumentsRedactedJson: String,
    val userDecision: LilithUserDecision,
    val outcome: LilithExecutionOutcome,
    val resultSummary: String,
    val errorMessage: String? = null,
    val reversible: Boolean = false,
    val reverted: Boolean = false,
    val revertExplanation: String = "No aplica",
    val beforeStateJson: String? = null,
    val afterStateJson: String? = null,
    val revertedFromEntryId: String? = null
)

@Serializable
enum class LilithToolId(
    val wireName: String,
    val displayTitle: String,
    val risk: LilithToolRisk,
    val reversible: Boolean,
    val readOnly: Boolean,
    val plainDescription: String,
    val revertDescription: String,
    val allowedArgs: Set<String>
) {
    NAVIGATE_SECTION(
        wireName = "navigate_section",
        displayTitle = "Abrir pantalla interna",
        risk = LilithToolRisk.LOW,
        reversible = true,
        readOnly = false,
        plainDescription = "Navega a una sección real dentro de Atlas Core sin modificar tus datos.",
        revertDescription = "Puedes volver a la pestaña anterior con un toque.",
        allowedArgs = setOf("section")
    ),
    GET_DEVICE_STATUS(
        wireName = "get_device_status",
        displayTitle = "Consultar estado del equipo",
        risk = LilithToolRisk.LOW,
        reversible = true,
        readOnly = true,
        plainDescription = "Lee batería, temperatura, memoria, almacenamiento y red actuales (solo lectura).",
        revertDescription = "No modifica nada; es una consulta de solo lectura.",
        allowedArgs = emptySet()
    ),
    GET_PERMISSIONS_STATUS(
        wireName = "get_permissions_status",
        displayTitle = "Consultar estado de permisos",
        risk = LilithToolRisk.LOW,
        reversible = true,
        readOnly = true,
        plainDescription = "Lee el estado real de los permisos verificables y marca inicio automático como no verificable si Android no lo expone.",
        revertDescription = "No modifica nada; es una consulta de solo lectura.",
        allowedArgs = emptySet()
    ),
    OPEN_PERMISSION_SETTINGS(
        wireName = "open_permission_settings",
        displayTitle = "Abrir ajuste de permiso",
        risk = LilithToolRisk.LOW,
        reversible = true,
        readOnly = false,
        plainDescription = "Abre la pantalla oficial de ajustes del teléfono o fabricante para el permiso indicado.",
        revertDescription = "Simplemente vuelve atrás para regresar a Atlas Core sin cambiar nada.",
        allowedArgs = setOf("permission")
    ),
    RUN_FULL_CHECK(
        wireName = "run_full_check",
        displayTitle = "Ejecutar comprobación de 12 puntos",
        risk = LilithToolRisk.LOW,
        reversible = true,
        readOnly = true,
        plainDescription = "Ejecuta la revisión completa de 12 puntos de solo lectura.",
        revertDescription = "No aplica cambios en el teléfono; es solo diagnóstico.",
        allowedArgs = emptySet()
    ),
    SET_THEME_PRESET(
        wireName = "set_theme_preset",
        displayTitle = "Cambiar tema visual",
        risk = LilithToolRisk.LOW,
        reversible = true,
        readOnly = false,
        plainDescription = "Cambia la paleta de color o modo claro/oscuro de Atlas Core.",
        revertDescription = "Puedes revertir al tema exacto anterior desde el Diario de Lilith.",
        allowedArgs = setOf("palette", "darkMode")
    ),
    SET_UX_MODE(
        wireName = "set_ux_mode",
        displayTitle = "Cambiar modo de experiencia",
        risk = LilithToolRisk.LOW,
        reversible = true,
        readOnly = false,
        plainDescription = "Alterna entre modo Principiante (sin jerga) y Avanzado (con detalle técnico).",
        revertDescription = "Puedes revertir al modo anterior desde el Diario de Lilith.",
        allowedArgs = setOf("uxMode")
    ),
    APPLY_PROFILE(
        wireName = "apply_profile",
        displayTitle = "Aplicar perfil del equipo",
        risk = LilithToolRisk.MEDIUM,
        reversible = true,
        readOnly = false,
        plainDescription = "Activa uno de los perfiles reales integrados (ahorro, equilibrado, rendimiento, gamer o noche).",
        revertDescription = "Se guarda tu perfil anterior y puedes restaurarlo desde el Diario de Lilith.",
        allowedArgs = setOf("profileId")
    ),
    UNFREEZE_APP(
        wireName = "unfreeze_app",
        displayTitle = "Descongelar aplicación",
        risk = LilithToolRisk.MEDIUM,
        reversible = true,
        readOnly = false,
        plainDescription = "Reactiva una app congelada por Atlas Core usando la misma vía segura disponible.",
        revertDescription = "Solo reversible si la app no es crítica y deseas volver a congelarla manualmente.",
        allowedArgs = setOf("packageName")
    ),
    FREEZE_APP(
        wireName = "freeze_app",
        displayTitle = "Congelar aplicación",
        risk = LilithToolRisk.HIGH,
        reversible = true,
        readOnly = false,
        plainDescription = "Pausa/deshabilita temporalmente una app no crítica para ahorrar recursos.",
        revertDescription = "Se puede descongelar en cualquier momento desde el Diario de Lilith o «Congeladas ahora».",
        allowedArgs = setOf("packageName")
    ),
    RESET_LILITH_PREFERENCES(
        wireName = "reset_lilith_preferences",
        displayTitle = "Restablecer preferencias de Lilith",
        risk = LilithToolRisk.CRITICAL,
        reversible = false,
        readOnly = false,
        plainDescription = "Limpia aprobaciones individuales de riesgo bajo y devuelve los ajustes de Lilith (no borra claves, diario ni respaldos).",
        revertDescription = "Irreversible: las preferencias borradas deben volver a configurarse manualmente.",
        allowedArgs = setOf("scope")
    );

    companion object {
        fun fromWireName(name: String): LilithToolId? =
            entries.firstOrNull { it.wireName == name.trim() }
    }
}

data class PendingLilithToolCall(
    val callId: String,
    val tool: LilithToolId,
    val validatedArgs: Map<String, String>,
    val redactedArgsJson: String,
    val humanPlanSummary: String,
    val consequences: String,
    val requiresDoubleConfirm: Boolean,
    val createdAtMs: Long,
    val timeoutMs: Long = 60_000L,
    val originalUserPrompt: String = "",
    val modelFunctionCallName: String = tool.wireName
)

sealed class ToolValidationResult {
    data class Valid(
        val tool: LilithToolId,
        val args: Map<String, String>,
        val redactedArgsJson: String
    ) : ToolValidationResult()

    data class Invalid(
        val reason: String,
        val blockedForSafety: Boolean = false
    ) : ToolValidationResult()
}

data class WeatherRoutingDecision(
    val requiresLiveData: Boolean,
    val isWeatherQuery: Boolean,
    val extractedCity: String?,
    val canUseWebSearch: Boolean,
    val hasLocationPermission: Boolean,
    val honestFallbackMessage: String? = null
)

/**
 * Closed typed allowlist registry, strict schema validator, Gemini functionDeclarations emitter,
 * confirmation/risk policy evaluator, and live-search/weather routing helper for Lilith IA.
 *
 * Security invariants:
 * - Zero shell commands, zero reflection, zero arbitrary URLs or unvalidated Intents.
 * - AI only PROPOSES calls; mutating actions NEVER run without explicit user confirmation
 *   (except an explicitly opted-in single LOW-risk tool, OFF by default).
 * - Cancel, close, or timeout = DENY by default.
 */
object LilithToolRegistry {

    const val MAX_TOOL_LOOP_STEPS = 4
    const val CONFIRMATION_TIMEOUT_MS = 60_000L

    val VALID_SECTIONS = setOf(
        "inicio", "panel", "limpiar", "herramientas", "red", "juegos",
        "tienda", "lilith", "auditoria", "diario", "sistema"
    )
    val VALID_PERMISSIONS = CriticalPermissionId.entries.map { it.name.lowercase() }.toSet()
    val VALID_PALETTES = setOf("apex_cyber", "emerald_pulse", "solar_flare", "monochrome_pro")
    val VALID_DARK_MODES = setOf("dark", "light", "system")
    val VALID_UX_MODES = setOf("principiante", "avanzado")
    val VALID_PROFILES = setOf("ahorro", "equilibrado", "rendimiento", "gamer", "noche")
    val VALID_RESET_SCOPES = setOf("low_risk_approvals")

    private val PACKAGE_REGEX = Regex("""^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+$""")

    fun validateToolCall(wireName: String, rawArgs: Map<String, Any?>): ToolValidationResult {
        val tool = LilithToolId.fromWireName(wireName)
            ?: return ToolValidationResult.Invalid(
                reason = "Herramienta no permitida o fuera de la lista segura: '$wireName'.",
                blockedForSafety = true
            )

        val unknownKeys = rawArgs.keys.filter { it !in tool.allowedArgs }
        if (unknownKeys.isNotEmpty()) {
            return ToolValidationResult.Invalid(
                reason = "Argumento(s) no permitido(s) para ${tool.wireName}: ${unknownKeys.joinToString(", ")}.",
                blockedForSafety = true
            )
        }

        val cleanArgs = linkedMapOf<String, String>()
        when (tool) {
            LilithToolId.NAVIGATE_SECTION -> {
                val section = (rawArgs["section"] as? String)?.trim()?.lowercase().orEmpty()
                if (section !in VALID_SECTIONS) {
                    return ToolValidationResult.Invalid("Sección desconocida '$section'. Permitidas: ${VALID_SECTIONS.joinToString()}.")
                }
                cleanArgs["section"] = section
            }
            LilithToolId.GET_DEVICE_STATUS,
            LilithToolId.GET_PERMISSIONS_STATUS,
            LilithToolId.RUN_FULL_CHECK -> {
                // No arguments allowed
            }
            LilithToolId.OPEN_PERMISSION_SETTINGS -> {
                val perm = (rawArgs["permission"] as? String)?.trim()?.lowercase().orEmpty()
                if (perm !in VALID_PERMISSIONS) {
                    return ToolValidationResult.Invalid("Permiso inválido '$perm'. Permitidos: ${VALID_PERMISSIONS.joinToString()}.")
                }
                cleanArgs["permission"] = perm
            }
            LilithToolId.SET_THEME_PRESET -> {
                val palette = (rawArgs["palette"] as? String)?.trim()?.lowercase()
                val darkMode = (rawArgs["darkMode"] as? String)?.trim()?.lowercase()
                if (palette == null && darkMode == null) {
                    return ToolValidationResult.Invalid("Debes indicar al menos 'palette' o 'darkMode'.")
                }
                if (palette != null) {
                    if (palette !in VALID_PALETTES) {
                        return ToolValidationResult.Invalid("Paleta inválida '$palette'.")
                    }
                    cleanArgs["palette"] = palette
                }
                if (darkMode != null) {
                    if (darkMode !in VALID_DARK_MODES) {
                        return ToolValidationResult.Invalid("Modo oscuro inválido '$darkMode'.")
                    }
                    cleanArgs["darkMode"] = darkMode
                }
            }
            LilithToolId.SET_UX_MODE -> {
                val mode = (rawArgs["uxMode"] as? String)?.trim()?.lowercase().orEmpty()
                if (mode !in VALID_UX_MODES) {
                    return ToolValidationResult.Invalid("Modo inválido '$mode'. Usa principiante o avanzado.")
                }
                cleanArgs["uxMode"] = mode
            }
            LilithToolId.APPLY_PROFILE -> {
                val profileId = (rawArgs["profileId"] as? String)?.trim()?.lowercase().orEmpty()
                if (profileId !in VALID_PROFILES) {
                    return ToolValidationResult.Invalid("Perfil inválido '$profileId'. Permitidos: ${VALID_PROFILES.joinToString()}.")
                }
                cleanArgs["profileId"] = profileId
            }
            LilithToolId.UNFREEZE_APP -> {
                val pkg = (rawArgs["packageName"] as? String)?.trim().orEmpty()
                if (!PACKAGE_REGEX.matches(pkg)) {
                    return ToolValidationResult.Invalid("Nombre de paquete inválido.")
                }
                cleanArgs["packageName"] = pkg
            }
            LilithToolId.FREEZE_APP -> {
                val pkg = (rawArgs["packageName"] as? String)?.trim().orEmpty()
                if (!PACKAGE_REGEX.matches(pkg)) {
                    return ToolValidationResult.Invalid("Nombre de paquete inválido.")
                }
                if (AllowlistExecutor.isCriticalProtectedPackage(pkg)) {
                    return ToolValidationResult.Invalid(
                        reason = "Bloqueado por seguridad: '$pkg' es una app crítica protegida (sistema, banco, mensajería, Shizuku, Dhizuku o Atlas Core).",
                        blockedForSafety = true
                    )
                }
                cleanArgs["packageName"] = pkg
            }
            LilithToolId.RESET_LILITH_PREFERENCES -> {
                val scope = (rawArgs["scope"] as? String)?.trim()?.lowercase().orEmpty()
                if (scope !in VALID_RESET_SCOPES) {
                    return ToolValidationResult.Invalid("Alcance inválido '$scope'. Solo se permite 'low_risk_approvals'.")
                }
                cleanArgs["scope"] = scope
            }
        }

        val redactedJson = redactArgsToJson(cleanArgs)
        return ToolValidationResult.Valid(tool = tool, args = cleanArgs, redactedArgsJson = redactedJson)
    }

    fun redactArgsToJson(args: Map<String, String>): String {
        if (args.isEmpty()) return "{}"
        val pairs = args.entries.joinToString(",") { (k, v) ->
            val sanitizedVal = DiagnosticSanitizer.sanitize(v)
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
            "\"$k\":\"$sanitizedVal\""
        }
        return "{$pairs}"
    }

    /**
     * Policy check: returns true ONLY when no confirmation dialog is required.
     * - Read-only inspection tools run without mutating state.
     * - Mutating LOW-risk tools require confirmation unless the user explicitly opted into
     *   THAT SINGLE tool ID (never a global permanent approval; OFF by default).
     * - MEDIUM, HIGH, and CRITICAL ALWAYS require confirmation.
     */
    fun canSkipConfirmation(
        tool: LilithToolId,
        optedInLowRiskToolIds: Set<String>
    ): Boolean {
        if (tool.readOnly) return true
        return tool.risk == LilithToolRisk.LOW && tool.wireName in optedInLowRiskToolIds
    }

    fun requiresDoubleConfirmation(tool: LilithToolId): Boolean =
        tool.risk == LilithToolRisk.CRITICAL

    fun isConfirmationExpired(pending: PendingLilithToolCall, nowMs: Long): Boolean =
        (nowMs - pending.createdAtMs) >= pending.timeoutMs

    fun buildHumanProposal(
        tool: LilithToolId,
        args: Map<String, String>,
        originalPrompt: String,
        nowMs: Long = System.currentTimeMillis()
    ): PendingLilithToolCall {
        val summary = when (tool) {
            LilithToolId.NAVIGATE_SECTION -> "Abrir la sección «${args["section"]}» dentro de Atlas Core."
            LilithToolId.GET_DEVICE_STATUS -> "Consultar batería, temperatura, memoria y red (solo lectura)."
            LilithToolId.GET_PERMISSIONS_STATUS -> "Comprobar los permisos del sistema y distinguir cuáles no son verificables."
            LilithToolId.OPEN_PERMISSION_SETTINGS -> "Abrir el ajuste oficial para el permiso «${args["permission"]}»."
            LilithToolId.RUN_FULL_CHECK -> "Ejecutar la comprobación de 12 puntos (solo lectura)."
            LilithToolId.SET_THEME_PRESET -> "Cambiar el aspecto visual (${args.entries.joinToString { "${it.key}=${it.value}" }})."
            LilithToolId.SET_UX_MODE -> "Cambiar la interfaz al modo «${args["uxMode"]}»."
            LilithToolId.APPLY_PROFILE -> "Aplicar el perfil «${args["profileId"]}»."
            LilithToolId.UNFREEZE_APP -> "Descongelar la aplicación «${args["packageName"]}»."
            LilithToolId.FREEZE_APP -> "Congelar (pausar) la aplicación «${args["packageName"]}»."
            LilithToolId.RESET_LILITH_PREFERENCES -> "Restablecer aprobaciones automáticas de riesgo bajo de Lilith (no borra claves, diario ni respaldos)."
        }
        val consequences = when (tool.risk) {
            LilithToolRisk.LOW -> "Alcance bajo y seguro. ${tool.revertDescription}"
            LilithToolRisk.MEDIUM -> "Cambiará el comportamiento activo del perfil o reactivará una app. ${tool.revertDescription}"
            LilithToolRisk.HIGH -> "La app dejará de abrirse y recibir notificaciones hasta descongelarla. ${tool.revertDescription}"
            LilithToolRisk.CRITICAL -> "Acción irreversible de preferencias: se pedirá doble confirmación. ${tool.revertDescription}"
        }
        return PendingLilithToolCall(
            callId = "call_${UUID.randomUUID().toString().take(8)}",
            tool = tool,
            validatedArgs = args,
            redactedArgsJson = redactArgsToJson(args),
            humanPlanSummary = summary,
            consequences = consequences,
            requiresDoubleConfirm = requiresDoubleConfirmation(tool),
            createdAtMs = nowMs,
            timeoutMs = CONFIRMATION_TIMEOUT_MS,
            originalUserPrompt = originalPrompt
        )
    }

    fun buildAuditEntry(
        tool: LilithToolId,
        args: Map<String, String>,
        decision: LilithUserDecision,
        outcome: LilithExecutionOutcome,
        resultSummary: String,
        errorMessage: String? = null,
        beforeStateJson: String? = null,
        afterStateJson: String? = null,
        revertedFromEntryId: String? = null,
        timestampIso: String = Instant.now().toString()
    ): LilithToolAuditEntry = LilithToolAuditEntry(
        id = "lt_${UUID.randomUUID().toString().take(10)}",
        timestampIso = timestampIso,
        toolId = tool.wireName,
        toolLabel = tool.displayTitle,
        risk = tool.risk,
        argumentsRedactedJson = redactArgsToJson(args),
        userDecision = decision,
        outcome = outcome,
        resultSummary = DiagnosticSanitizer.sanitize(resultSummary),
        errorMessage = errorMessage?.let { DiagnosticSanitizer.sanitize(it) },
        reversible = tool.reversible && !tool.readOnly && outcome == LilithExecutionOutcome.OK && beforeStateJson != null,
        reverted = false,
        revertExplanation = tool.revertDescription,
        beforeStateJson = beforeStateJson?.let { DiagnosticSanitizer.sanitize(it) },
        afterStateJson = afterStateJson?.let { DiagnosticSanitizer.sanitize(it) },
        revertedFromEntryId = revertedFromEntryId
    )

    /**
     * Exact Gemini REST API v1beta `functionDeclarations` JSON schema block.
     */
    fun buildGeminiFunctionDeclarationsJson(): String {
        val decls = listOf(
            """{"name":"navigate_section","description":"Abre una sección real dentro de Atlas Core.","parameters":{"type":"OBJECT","properties":{"section":{"type":"STRING","enum":["inicio","panel","limpiar","herramientas","red","juegos","tienda","lilith","auditoria","diario","sistema"],"description":"Sección interna a abrir."}},"required":["section"]}}""",
            """{"name":"get_device_status","description":"Consulta estado actual del teléfono (batería, temperatura, RAM, almacenamiento y red). Solo lectura.","parameters":{"type":"OBJECT","properties":{}}}""",
            """{"name":"get_permissions_status","description":"Consulta el estado real de los permisos verificables. Autostart se reporta honestamente como UNKNOWN/no verificable si Android no lo expone.","parameters":{"type":"OBJECT","properties":{}}}""",
            """{"name":"open_permission_settings","description":"Abre la pantalla oficial de ajustes del teléfono o fabricante para un permiso.","parameters":{"type":"OBJECT","properties":{"permission":{"type":"STRING","enum":["battery","autostart","overlay","accessibility"],"description":"Permiso a abrir."}},"required":["permission"]}}""",
            """{"name":"run_full_check","description":"Ejecuta la comprobación completa de 12 puntos de solo lectura.","parameters":{"type":"OBJECT","properties":{}}}""",
            """{"name":"set_theme_preset","description":"Cambia la paleta de color o el modo claro/oscuro de Atlas Core (reversible).","parameters":{"type":"OBJECT","properties":{"palette":{"type":"STRING","enum":["apex_cyber","emerald_pulse","solar_flare","monochrome_pro"]},"darkMode":{"type":"STRING","enum":["dark","light","system"]}}}}""",
            """{"name":"set_ux_mode","description":"Alterna entre modo Principiante y Avanzado (reversible).","parameters":{"type":"OBJECT","properties":{"uxMode":{"type":"STRING","enum":["principiante","avanzado"]}},"required":["uxMode"]}}""",
            """{"name":"apply_profile","description":"Aplica un perfil integrado del equipo (riesgo medio, reversible).","parameters":{"type":"OBJECT","properties":{"profileId":{"type":"STRING","enum":["ahorro","equilibrado","rendimiento","gamer","noche"]}},"required":["profileId"]}}""",
            """{"name":"unfreeze_app","description":"Descongela una app pausada previamente (riesgo medio).","parameters":{"type":"OBJECT","properties":{"packageName":{"type":"STRING","description":"Nombre de paquete Android válido."}},"required":["packageName"]}}""",
            """{"name":"freeze_app","description":"Pausa/congela una app no crítica (riesgo alto, requiere confirmación reforzada; apps críticas bloqueadas).","parameters":{"type":"OBJECT","properties":{"packageName":{"type":"STRING","description":"Nombre de paquete Android no crítico."}},"required":["packageName"]}}""",
            """{"name":"reset_lilith_preferences","description":"Restablece aprobaciones individuales de riesgo bajo de Lilith (riesgo crítico, irreversible, doble confirmación).","parameters":{"type":"OBJECT","properties":{"scope":{"type":"STRING","enum":["low_risk_approvals"]}},"required":["scope"]}}"""
        )
        return "{\"functionDeclarations\":[${decls.joinToString(",")}]}"
    }

    /**
     * Evaluates whether a query needs live web search grounding or weather handling,
     * never inventing weather when search or city/location is unavailable.
     */
    fun evaluateLiveQuery(
        userPrompt: String,
        hasGeminiSearchGrounding: Boolean,
        hasLocationPermission: Boolean
    ): WeatherRoutingDecision {
        val lower = userPrompt.lowercase()
        val isWeather = listOf(
            "clima", "tiempo en", "temperatura exterior", "lluvia", "llover",
            "pronóstico", "pronostico", "weather", "forecast", "va a llover"
        ).any { it in lower }

        val requiresLive = isWeather || listOf(
            "noticia", "hoy", "ahora mismo", "actual", "última hora", "ultima hora",
            "precio", "dólar", "dolar", "marcador", "partido", "resultado en vivo",
            "en tiempo real", "latest", "news", "today"
        ).any { it in lower }

        val cityMatch = Regex(
            """(?:clima|tiempo|pron[oó]stico|weather|forecast|lluvia|llover)\s+(?:de|en|para|in|for)\s+([a-záéíóúñü\s,]{2,40})""",
            RegexOption.IGNORE_CASE
        ).find(userPrompt)
        val extractedCity = cityMatch?.groupValues?.getOrNull(1)
            ?.trim()
            ?.trimEnd('?', '.', '!', ',')
            ?.takeIf { it.length >= 2 && it.lowercase() !in setOf("hoy", "ahora", "mi ciudad", "aqui", "aquí") }

        val fallback = when {
            isWeather && !hasGeminiSearchGrounding ->
                "No tengo búsqueda web activa ahora mismo para consultar el clima en vivo, así que no voy a inventarlo. Conecta Gemini con búsqueda web o revisa tu app de clima."
            isWeather && extractedCity == null && !hasLocationPermission ->
                "No tengo permiso de ubicación y no indicaste una ciudad. Dime la ciudad exacta (por ejemplo: «clima en Madrid» o «clima en Ciudad de México») y la consulto con búsqueda web si está disponible."
            requiresLive && !hasGeminiSearchGrounding ->
                "Esta pregunta necesita datos actuales en vivo, pero ahora mismo no tengo búsqueda web habilitada. Conecta Gemini en Ajustes de Lilith o dime qué quieres revisar dentro de Atlas Core."
            else -> null
        }

        return WeatherRoutingDecision(
            requiresLiveData = requiresLive,
            isWeatherQuery = isWeather,
            extractedCity = extractedCity,
            canUseWebSearch = hasGeminiSearchGrounding,
            hasLocationPermission = hasLocationPermission,
            honestFallbackMessage = fallback
        )
    }

    fun formatCurrentTimestampWithZone(now: Instant = Instant.now(), zoneId: ZoneId = ZoneId.systemDefault()): String {
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(zoneId)
        return "${formatter.format(now)} (${zoneId.id})"
    }
}
