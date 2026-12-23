package com.atlascore.android.core.ai

import com.atlascore.android.core.model.DeviceSnapshot
import java.io.File
import java.util.Locale

data class AgentPlan(
    val sourceEngine: String,
    val explanation: String,
    val calls: List<AgentToolCall>,
    val requiresUserConfirm: Boolean
)

/**
 * Deterministic Spanish semantic parser capable of translating natural requests into
 * validated AgentToolCall plans 100% offline. Also exposes a lazy hook for external
 * MediaPipe/LiteRT .task/.bin models keeping idle RAM minimal.
 */
object OfflineRuleAndLlmEngine {

    fun isExternalModelReady(modelPath: String?): Boolean {
        if (modelPath.isNullOrBlank()) return false
        val f = File(modelPath)
        return f.exists() && f.isFile && (f.name.endsWith(".task") || f.name.endsWith(".bin"))
    }

    fun parseIntent(prompt: String, snapshot: DeviceSnapshot): AgentPlan {
        val q = prompt.trim().lowercase(Locale.ROOT)
        val calls = mutableListOf<AgentToolCall>()
        val notes = mutableListOf<String>()

        // Theme commands
        when {
            "emerald" in q || "verde" in q -> {
                calls += AgentToolCall("set_theme_palette", mapOf("palette" to "EMERALD_PULSE"), "Aplicar paleta Emerald Pulse")
                notes += "Paleta Emerald Pulse"
            }
            "solar" in q || "naranja" in q || "ambar" in q || "ámbar" in q -> {
                calls += AgentToolCall("set_theme_palette", mapOf("palette" to "SOLAR_FLARE"), "Aplicar paleta Solar Flare")
                notes += "Paleta Solar Flare"
            }
            "mono" in q || "minimal" in q || "gris" in q -> {
                calls += AgentToolCall("set_theme_palette", mapOf("palette" to "MONOCHROME_PRO"), "Aplicar paleta Monochrome Pro")
                notes += "Paleta Monochrome Pro"
            }
            "cyber" in q || "cian" in q || "tema" in q && "defecto" in q -> {
                calls += AgentToolCall("set_theme_palette", mapOf("palette" to "APEX_CYBER"), "Aplicar paleta Apex Cyber")
                notes += "Paleta Apex Cyber"
            }
        }

        if ("oled" in q || "negro puro" in q || "amoled" in q) {
            val enable = !("desactiv" in q || "apag" in q || "quit" in q)
            calls += AgentToolCall("toggle_oled_black", mapOf("enabled" to enable.toString()), if (enable) "Activar negro OLED #000000" else "Desactivar negro OLED")
            notes += if (enable) "OLED puro activado" else "OLED puro desactivado"
        }

        // HUD & crosshair
        if ("hud" in q || "overlay" in q) {
            val enable = !("apag" in q || "ocult" in q || "desactiv" in q)
            calls += AgentToolCall("toggle_hud_overlay", mapOf("enabled" to enable.toString()), if (enable) "Mostrar HUD flotante" else "Ocultar HUD flotante")
            notes += if (enable) "HUD flotante" else "Ocultar HUD"
        }
        if ("mira" in q || "crosshair" in q) {
            val enable = !("apag" in q || "ocult" in q || "desactiv" in q)
            calls += AgentToolCall("toggle_crosshair", mapOf("enabled" to enable.toString()), if (enable) "Activar Mira Táctica" else "Desactivar Mira Táctica")
            notes += if (enable) "Mira táctica" else "Ocultar mira"
        }

        // Refresh rate / animations / profiles
        when {
            "120" in q && ("hz" in q || "fps" in q || "pantalla" in q) -> {
                calls += AgentToolCall("set_refresh_rate", mapOf("hz" to "120"), "Fijar peak_refresh_rate a 120 Hz")
                notes += "120 Hz"
            }
            "90" in q && ("hz" in q || "fps" in q || "pantalla" in q) -> {
                calls += AgentToolCall("set_refresh_rate", mapOf("hz" to "90"), "Fijar peak_refresh_rate a 90 Hz")
                notes += "90 Hz"
            }
            "60" in q && ("hz" in q || "fps" in q || "ahorr" in q || "enfri" in q) -> {
                calls += AgentToolCall("set_refresh_rate", mapOf("hz" to "60"), "Bajar peak_refresh_rate a 60 Hz")
                notes += "60 Hz"
            }
        }

        when {
            "enfri" in q || "calient" in q || "calor" in q || "termic" in q || "térmic" in q -> {
                calls += AgentToolCall("apply_profile", mapOf("profileId" to "ahorro"), "Activar perfil Ahorro para enfriar")
                calls += AgentToolCall("set_refresh_rate", mapOf("hz" to "60"), "Reducir carga gráfica a 60 Hz")
                notes += "Plan de enfriamiento (temp actual ${String.format(Locale.US, "%.1f", snapshot.tempCelsius)} °C)"
            }
            "bater" in q || "ahorr" in q -> {
                calls += AgentToolCall("apply_profile", mapOf("profileId" to "ahorro"), "Activar perfil Ahorro (0.1x)")
                notes += "Perfil Ahorro"
            }
            "jugar" in q || "juego" in q || "cod" in q || "gaming" in q || "competitiv" in q -> {
                calls += AgentToolCall("apply_profile", mapOf("profileId" to "jugar"), "Activar perfil Jugar (0.0x)")
                calls += AgentToolCall("set_animation_scale", mapOf("scale" to "0.0"), "Escala de animación 0.0x")
                notes += "Preparación para juego"
            }
            "noche" in q || "descans" in q -> {
                calls += AgentToolCall("apply_profile", mapOf("profileId" to "noche"), "Activar perfil Noche con luz cálida")
                notes += "Perfil Noche"
            }
            "privacid" in q -> {
                calls += AgentToolCall("apply_profile", mapOf("profileId" to "privacidad"), "Activar perfil Privacidad")
                notes += "Perfil Privacidad"
            }
            "equilibr" in q || "restaur" in q || "normal" in q -> {
                calls += AgentToolCall("apply_profile", mapOf("profileId" to "equilibrado"), "Restaurar perfil Equilibrado (1.0x)")
                notes += "Perfil Equilibrado"
            }
        }

        if ("escanea" in q || "oem" in q || "oculta" in q || "oculto" in q) {
            calls += AgentToolCall("scan_oem_settings", mapOf("namespace" to "global"), "Escanear ajustes OEM en tabla global")
            notes += "Escáner OEM"
        }

        if ("diagn" in q || "prueba" in q || "salud" in q || "estado" in q) {
            calls += AgentToolCall("get_device_telemetry", emptyMap(), "Leer telemetría real del dispositivo")
            calls += AgentToolCall("run_diagnostic_suite", emptyMap(), "Ejecutar diagnóstico seguro")
            notes += "Diagnóstico integral"
        }

        if ("diario" in q || "historial" in q || "sha" in q) {
            calls += AgentToolCall("get_journal_summary", emptyMap(), "Verificar cadena SHA-256 del diario")
            notes += "Resumen del diario"
        }

        if (calls.isEmpty()) {
            calls += AgentToolCall("get_device_telemetry", emptyMap(), "Leer métricas actuales")
            return AgentPlan(
                sourceEngine = "OfflineRuleEngine",
                explanation = "No detecté una orden de modificación específica. Puedo ejecutar acciones como «prepara para jugar a 120 Hz», «enfría el teléfono», «activa tema Emerald Pulse con OLED», «escanea ajustes OEM» o «ejecuta diagnóstico».",
                calls = calls,
                requiresUserConfirm = false
            )
        }

        val needsConfirm = calls.any { call ->
            AgentToolRegistry.findTool(call.toolName)?.requiresConfirmationInPilot == true
        }
        return AgentPlan(
            sourceEngine = "OfflineRuleEngine",
            explanation = "Plan local preparado (${calls.size} herramienta${if (calls.size == 1) "" else "s"}): ${notes.joinToString(" · ")}.",
            calls = calls,
            requiresUserConfirm = needsConfirm
        )
    }
}
