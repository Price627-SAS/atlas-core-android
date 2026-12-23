package com.atlascore.android.core.ai

import com.atlascore.android.core.model.AllowlistRule
import com.atlascore.android.core.model.BlacklistEntry
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.security.AllowlistExecutor

data class AgentToolSpec(
    val name: String,
    val title: String,
    val category: String,
    val description: String,
    val risk: RiskLevel,
    val requiresConfirmationInPilot: Boolean,
    val requiredArgs: List<String> = emptyList()
)

data class AgentToolCall(
    val toolName: String,
    val args: Map<String, String> = emptyMap(),
    val summary: String = ""
)

data class AgentToolResult(
    val toolName: String,
    val ok: Boolean,
    val commandPreview: String?,
    val message: String,
    val rollbackHint: String? = null
)

/**
 * Full 16-tool registry for ApexAiAgent. Every system-level command is strictly validated
 * through AllowlistExecutor before execution — never arbitrary free shell.
 */
object AgentToolRegistry {

    val allTools: List<AgentToolSpec> = listOf(
        // Diagnostic / Read-Only
        AgentToolSpec("get_device_telemetry", "Leer telemetría real", "Diagnóstico", "Lee batería, temperatura, RAM, almacenamiento y Hz actuales.", RiskLevel.SEGURO, false),
        AgentToolSpec("scan_oem_settings", "Escanear ajustes OEM", "Diagnóstico", "Lista claves system/secure/global filtradas por palabras clave.", RiskLevel.SEGURO, false),
        AgentToolSpec("run_diagnostic_suite", "Ejecutar diagnóstico seguro", "Diagnóstico", "Ejecuta batería de pruebas reversibles sin alterar DNS ni perfil.", RiskLevel.SEGURO, false),
        AgentToolSpec("get_journal_summary", "Resumen del diario", "Diagnóstico", "Consulta últimos registros P-S-E-V-J e integridad SHA-256.", RiskLevel.SEGURO, false),
        // App & UX Control
        AgentToolSpec("set_theme_palette", "Cambiar paleta de tema", "Interfaz", "Aplica APEX_CYBER, EMERALD_PULSE, SOLAR_FLARE o MONOCHROME_PRO.", RiskLevel.SEGURO, false, listOf("palette")),
        AgentToolSpec("toggle_oled_black", "Alternar negro OLED", "Interfaz", "Activa o desactiva fondo negro puro #000000.", RiskLevel.SEGURO, false, listOf("enabled")),
        AgentToolSpec("toggle_hud_overlay", "Alternar HUD flotante", "Interfaz", "Activa o desactiva la píldora/panel HUD de rendimiento.", RiskLevel.SEGURO, false, listOf("enabled")),
        AgentToolSpec("toggle_crosshair", "Alternar Mira Táctica", "Interfaz", "Activa o desactiva la mira táctica no táctil.", RiskLevel.SEGURO, false, listOf("enabled")),
        AgentToolSpec("apply_profile", "Aplicar perfil situacional", "Perfiles", "Aplica cualquiera de los 11 perfiles con snapshot previo.", RiskLevel.SEGURO, false, listOf("profileId")),
        AgentToolSpec("toggle_store_module", "Activar módulo de tienda", "Módulos", "Instala/activa un módulo verificado por SHA-256.", RiskLevel.NORMAL, true, listOf("moduleId")),
        // UID 2000 System Control (Allowlist-gated)
        AgentToolSpec("set_animation_scale", "Ajustar animaciones", "Sistema", "Cambia window/transition/animator_scale (0.0–1.0).", RiskLevel.SEGURO, false, listOf("scale")),
        AgentToolSpec("set_refresh_rate", "Ajustar frecuencia Hz", "Sistema", "Establece peak_refresh_rate (60/90/120 Hz).", RiskLevel.NORMAL, false, listOf("hz")),
        AgentToolSpec("configure_game_overlay", "Game Overlay 3D", "Juegos", "Aplica device_config put game_overlay para downscale y FPS.", RiskLevel.NORMAL, true, listOf("packageName", "downscale", "fps")),
        AgentToolSpec("compile_game_aot", "Compilar ART AOT", "Juegos", "Ejecuta cmd package compile -m speed-profile|everything -f.", RiskLevel.AVANZADO, true, listOf("packageName", "mode")),
        AgentToolSpec("hibernate_background_app", "Hibernar app", "Batería", "Mueve app no crítica a standby bucket restricted y AppOps ignore.", RiskLevel.NORMAL, true, listOf("packageName")),
        AgentToolSpec("execute_allowlisted_command", "Comando en Lista Blanca", "Sistema", "Ejecuta un comando validado estrictamente por AllowlistExecutor.", RiskLevel.AVANZADO, true, listOf("command"))
    )

    fun findTool(name: String): AgentToolSpec? = allTools.firstOrNull { it.name == name }

    fun toCommandForCall(call: AgentToolCall): String? = when (call.toolName) {
        "set_animation_scale" -> {
            val s = call.args["scale"]?.trim() ?: return null
            "settings put global window_animation_scale $s"
        }
        "set_refresh_rate" -> {
            val hz = call.args["hz"]?.trim() ?: return null
            "settings put system peak_refresh_rate $hz"
        }
        "configure_game_overlay" -> {
            val pkg = call.args["packageName"]?.trim() ?: return null
            val downscale = call.args["downscale"]?.trim() ?: "0.85"
            val fps = call.args["fps"]?.trim() ?: "90"
            "device_config put game_overlay $pkg mode=2,downscaleFactor=$downscale,fps=$fps"
        }
        "compile_game_aot" -> {
            val pkg = call.args["packageName"]?.trim() ?: return null
            val mode = call.args["mode"]?.trim()?.takeIf { it in setOf("speed-profile", "everything") } ?: "speed-profile"
            "cmd package compile -m $mode -f $pkg"
        }
        "hibernate_background_app" -> {
            val pkg = call.args["packageName"]?.trim() ?: return null
            "am set-standby-bucket $pkg restricted"
        }
        "execute_allowlisted_command" -> call.args["command"]?.trim()
        "scan_oem_settings" -> {
            val ns = call.args["namespace"]?.trim() ?: "global"
            "settings list $ns"
        }
        else -> null
    }

    /**
     * Pure validation gate so JUnit tests can verify every proposed tool call against AllowlistExecutor.
     */
    fun validateCall(
        call: AgentToolCall,
        allowlist: List<AllowlistRule>,
        blacklist: List<BlacklistEntry>,
        executor: AllowlistExecutor = AllowlistExecutor()
    ): AgentToolResult {
        val spec = findTool(call.toolName)
            ?: return AgentToolResult(call.toolName, false, null, "Herramienta desconocida: ${call.toolName}")

        for (arg in spec.requiredArgs) {
            if (call.args[arg].isNullOrBlank()) {
                return AgentToolResult(call.toolName, false, null, "Falta el argumento requerido: $arg")
            }
        }

        val cmd = toCommandForCall(call)
        if (cmd != null) {
            val outcome = executor.validate(cmd, allowlist = allowlist, blacklist = blacklist)
            if (!outcome.allowed) {
                return AgentToolResult(
                    toolName = call.toolName,
                    ok = false,
                    commandPreview = cmd,
                    message = "Bloqueado por AllowlistExecutor: ${outcome.reason}"
                )
            }
        }

        return AgentToolResult(
            toolName = call.toolName,
            ok = true,
            commandPreview = cmd,
            message = "Plan validado: ${spec.title}",
            rollbackHint = if (cmd != null) "Reversible vía snapshot P-S-E-V-J en Diario." else "Reversible en ajustes de Atlas Core."
        )
    }

    fun exportToolsJsonSchema(): String = allTools.joinToString(prefix = "[", postfix = "]") { t ->
        val req = t.requiredArgs.joinToString(",") { "\"$it\"" }
        "{\"name\":\"${t.name}\",\"risk\":\"${t.risk.name}\",\"description\":\"${t.description}\",\"required\":[$req]}"
    }
}
