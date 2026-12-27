package com.atlascore.android.core.content

import com.atlascore.android.core.model.StorageProbeStatus

enum class JournalGuidanceAction {
    NONE,
    OPEN_DISPLAY_SETTINGS,
    COLLAPSE_SHADE_SAFE
}

data class JournalEntryGuidance(
    val honestStatusLabel: String,
    val plainExplanation: String? = null,
    val recommendedAction: JournalGuidanceAction = JournalGuidanceAction.NONE,
    val actionLabel: String? = null,
    val isUnverified: Boolean = false
)

/**
 * Pure Fase 9 advisor translating raw journal records into honest, plain-Spanish guidance:
 * - Refresh rate 90/120 Hz vs real 60 Hz (OEM/LTPO) -> simple explanation + Display settings route.
 * - SystemUI pkill blocked by OEM -> honest block + safe alternative "Contraer cortina" only.
 * - APPLIED_NO_PROBE -> always labeled "No verificado" (never fake OK).
 * - Principiante mode -> never exposes raw CLI commands or SHA hashes.
 */
object JournalHonestyAdvisor {

    private val rawCommandNoise = Regex(
        """(settings\s+put\s+\w+\s+[\w.]+|wm\s+(size|density)\s+\S+|cmd\s+statusbar\s+collapse|pkill\s+-TERM\s+[\w.]+|device_config\s+\S+|pm\s+\w+\s+\S+|am\s+\w+\s+\S+|sha-?256:\s*[0-9a-f]{8,})""",
        RegexOption.IGNORE_CASE
    )

    fun evaluate(
        action: String,
        command: String,
        diagnosticDetail: String,
        probeStatus: StorageProbeStatus,
        isFailed: Boolean
    ): JournalEntryGuidance {
        val hay = "$action $command $diagnosticDetail".lowercase()

        // 1. SystemUI pkill blocked by OEM -> offer ONLY safe collapse alternative
        if (hay.contains("pkill") || (hay.contains("systemui") && (isFailed || hay.contains("bloqueado") || hay.contains("root")))) {
            return JournalEntryGuidance(
                honestStatusLabel = "Bloqueado por fabricante",
                plainExplanation = "El fabricante impide reiniciar la barra del sistema sin root. Usa la alternativa segura «Contraer cortina».",
                recommendedAction = JournalGuidanceAction.COLLAPSE_SHADE_SAFE,
                actionLabel = "Contraer cortina (seguro)"
            )
        }

        // 2. Refresh rate 90/120 Hz written while panel stays at 60 Hz (OEM / LTPO)
        val mentionsHighHz = hay.contains("90") || hay.contains("120")
        val mentions60 = hay.contains("60")
        val mentionsHzContext = hay.contains("refresh_rate") || hay.contains("hz") || hay.contains("refresco") || hay.contains("ltpo")
        if (mentionsHzContext && mentionsHighHz && (mentions60 || isFailed || hay.contains("ltpo") || hay.contains("ignora"))) {
            return JournalEntryGuidance(
                honestStatusLabel = if (isFailed) "Limitado por pantalla" else "Revisar pantalla",
                plainExplanation = "Se pidió 90/120 Hz, pero el sistema o el ahorro automático (LTPO) mantiene 60 Hz reales. Puedes fijar la tasa en Ajustes de pantalla.",
                recommendedAction = JournalGuidanceAction.OPEN_DISPLAY_SETTINGS,
                actionLabel = "Abrir pantalla del sistema",
                isUnverified = probeStatus == StorageProbeStatus.APPLIED_NO_PROBE
            )
        }

        // 3. APPLIED_NO_PROBE -> always honest "No verificado"
        if (probeStatus == StorageProbeStatus.APPLIED_NO_PROBE) {
            return JournalEntryGuidance(
                honestStatusLabel = "No verificado",
                plainExplanation = "El cambio se envió, pero Android no ofrece una lectura para comprobar el efecto real.",
                isUnverified = true
            )
        }

        // 4. Apex rollback note -> explicitly respectful of persistent settings
        if (hay.contains("rollback") && hay.contains("apex")) {
            return JournalEntryGuidance(
                honestStatusLabel = "Deshecho",
                plainExplanation = "Se restauró la sesión anterior respetando tus ajustes permanentes elegidos."
            )
        }

        return JournalEntryGuidance(honestStatusLabel = "")
    }

    /**
     * Strips raw shell commands and SHA hashes for Principiante mode display.
     */
    fun stripTechnicalNoise(text: String): String {
        if (text.isBlank()) return ""
        return text
            .replace(rawCommandNoise, "")
            .replace(Regex("""\s*\(\s*\)\s*"""), " ")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
    }
}
