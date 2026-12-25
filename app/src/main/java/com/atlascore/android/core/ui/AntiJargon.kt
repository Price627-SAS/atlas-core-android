package com.atlascore.android.core.ui

import com.atlascore.android.core.model.JournalStatus
import com.atlascore.android.core.model.StorageProbeStatus

/**
 * Filtro anti-jerga para el modo Principiante (espejo 1:1 de src/core/antiJargon.ts).
 * En modo Avanzado conserva los términos técnicos íntegros.
 */
object AntiJargon {
    private val replacements: List<Pair<Regex, String>> = listOf(
        Regex("P-S-E-V-J|PSEVJ", RegexOption.IGNORE_CASE) to "comprobación segura",
        Regex("\\bUID\\s*2000\\b", RegexOption.IGNORE_CASE) to "permiso del sistema",
        Regex("\\bUID\\b") to "permiso",
        Regex("WRITE_SECURE_SETTINGS", RegexOption.IGNORE_CASE) to "permiso de ajustes protegidos",
        Regex("\\bShizuku\\b", RegexOption.IGNORE_CASE) to "asistente de permisos",
        Regex("\\bDhizuku\\b", RegexOption.IGNORE_CASE) to "asistente secundario",
        Regex("\\bEffectVerifier\\b", RegexOption.IGNORE_CASE) to "comprobación de efecto real",
        Regex("FAILED_VERIFICATION", RegexOption.IGNORE_CASE) to "no se pudo comprobar el cambio",
        Regex("\\bGameManager\\b", RegexOption.IGNORE_CASE) to "modo de juegos",
        Regex("\\bPackageManager\\b", RegexOption.IGNORE_CASE) to "lista de aplicaciones",
        Regex("\\bsettings\\s+put\\s+(?:global|secure|system)\\b", RegexOption.IGNORE_CASE) to "ajuste del sistema",
        Regex("\\bsettings\\s+put\\b", RegexOption.IGNORE_CASE) to "ajuste del sistema",
        Regex("\\bcmd\\s+game(?:\\s+mode)?\\b", RegexOption.IGNORE_CASE) to "modo de juegos",
        Regex("\\bcmd\\s+package\\b", RegexOption.IGNORE_CASE) to "gestión de aplicaciones",
        Regex("\\bcmd\\s+\\w+", RegexOption.IGNORE_CASE) to "orden del sistema",
        Regex("\\bcmd\\b", RegexOption.IGNORE_CASE) to "orden",
        Regex("\\bdumpsys(?:\\s+\\w+)+", RegexOption.IGNORE_CASE) to "lectura del sistema",
        Regex("\\bdumpsys\\b", RegexOption.IGNORE_CASE) to "lectura del sistema",
        Regex("\\bam\\s+force-stop\\b", RegexOption.IGNORE_CASE) to "cerrar aplicación",
        Regex("\\bkill-all\\b", RegexOption.IGNORE_CASE) to "cerrar apps en espera",
        Regex("\\bFLAG_NOT_TOUCHABLE\\b", RegexOption.IGNORE_CASE) to "modo sin estorbar toques",
        Regex("\\bFLAG_\\w+") to "opción visual",
        Regex("\\bTYPE_WINDOW(?:_\\w+)?\\b") to "ventana flotante",
        Regex("\\bVPN\\s+IP\\s+spoofing\\b", RegexOption.IGNORE_CASE) to "ocultar dirección (no disponible)",
        Regex("\\bWifiLock\\b", RegexOption.IGNORE_CASE) to "mantener conexión estable",
        Regex("\\bLMKd\\b", RegexOption.IGNORE_CASE) to "gestor de memoria",
        Regex("\\bzRAM\\b", RegexOption.IGNORE_CASE) to "memoria comprimida",
        Regex("\\bART\\b") to "optimización de aplicaciones",
        Regex("\\bsm\\s+fstrim\\b", RegexOption.IGNORE_CASE) to "mantenimiento de almacenamiento",
        Regex("\\bfstrim(?:\\s+/data)?\\b", RegexOption.IGNORE_CASE) to "mantenimiento de almacenamiento",
        Regex("\\bAPI\\s+key\\b", RegexOption.IGNORE_CASE) to "clave personal",
        Regex("\\bruntime\\b", RegexOption.IGNORE_CASE) to "motor local",
        Regex("\\bHMAC(?:-SHA256)?\\b", RegexOption.IGNORE_CASE) to "firma de seguridad",
        Regex("\\bECDSA(?:\\s+P-256)?\\b", RegexOption.IGNORE_CASE) to "comprobante de seguridad",
        Regex("\\bAES-256-GCM\\b", RegexOption.IGNORE_CASE) to "cifrado seguro",
        Regex("\\bAES-256\\b", RegexOption.IGNORE_CASE) to "cifrado seguro",
        Regex("\\bAES\\b") to "cifrado",
        Regex("\\bSHA-256\\b", RegexOption.IGNORE_CASE) to "huella de seguridad",
        Regex("\\bSHA\\b") to "huella",
        Regex("\\bhash\\b", RegexOption.IGNORE_CASE) to "huella",
        Regex("\\bJSON\\b", RegexOption.IGNORE_CASE) to "archivo de copia",
        Regex("\\bOLED/AMOLED\\b", RegexOption.IGNORE_CASE) to "pantalla de alto contraste",
        Regex("\\bOLED\\b", RegexOption.IGNORE_CASE) to "pantalla de alto contraste",
        Regex("\\bexit\\s*=\\s*\\d+\\b", RegexOption.IGNORE_CASE) to "terminó",
        Regex("\\bprivate_dns_specifier\\b", RegexOption.IGNORE_CASE) to "dirección del filtro de internet",
        Regex("\\bDNS privado\\b", RegexOption.IGNORE_CASE) to "filtro seguro de internet",
        Regex("\\bDNS\\b", RegexOption.IGNORE_CASE) to "filtro de internet",
        Regex("\\bblur\\s+ON\\b", RegexOption.IGNORE_CASE) to "efectos visuales activos",
        Regex("\\bblur\\s+OFF\\b", RegexOption.IGNORE_CASE) to "efectos visuales desactivados",
        Regex("\\bblur/Hz\\b", RegexOption.IGNORE_CASE) to "efectos visuales y fluidez",
        Regex("\\bBlur\\b", RegexOption.IGNORE_CASE) to "efectos visuales",
        Regex("\\b\\d+\\s*Hz\\b", RegexOption.IGNORE_CASE) to "fluidez",
        Regex("\\bHz\\b") to "fluidez",
        Regex("\\brollback\\b", RegexOption.IGNORE_CASE) to "restauración automática",
        Regex("\\bsnapshot\\b", RegexOption.IGNORE_CASE) to "copia previa",
        Regex("\\bwakelocks?\\b", RegexOption.IGNORE_CASE) to "procesos en segundo plano",
        Regex("\\bgovernor\\b", RegexOption.IGNORE_CASE) to "modo del procesador",
        Regex("\\bschemaVersion\\b", RegexOption.IGNORE_CASE) to "versión de datos",
        Regex("\\bschema\\s*\\d*\\b", RegexOption.IGNORE_CASE) to "formato guardado",
        Regex("\\bAllowlistExecutor\\b", RegexOption.IGNORE_CASE) to "lista de acciones permitidas",
        Regex("\\bAAD\\b") to "sello interno",
        Regex("\\bquantization|cuantizado\\b", RegexOption.IGNORE_CASE) to "optimizado",
        Regex("\\binferencia local\\b", RegexOption.IGNORE_CASE) to "inteligencia en tu teléfono",
        Regex("\\bMANAGE_EXTERNAL_STORAGE\\b", RegexOption.IGNORE_CASE) to "permiso de archivos",
        Regex("\\bMediaStore\\b", RegexOption.IGNORE_CASE) to "archivos del sistema",
        Regex("\\bStorageStatsManager\\b", RegexOption.IGNORE_CASE) to "medidor de espacio",
        Regex("\\bStorageManager\\b", RegexOption.IGNORE_CASE) to "gestor de espacio",
        Regex("\\bSAF\\b") to "carpeta elegida",
        Regex("\\bADB\\b") to "conexión por cable o inalámbrica",
        Regex("\\bpm\\s+(?:enable|disable-user|unsuspend|suspend)\\b", RegexOption.IGNORE_CASE) to "control de aplicación",
        Regex("/storage/emulated/\\d+/") to "Memoria interna/",
        Regex("/data/data/[a-zA-Z0-9._]+/") to "Espacio de la app/"
    )

    fun humanizeForBeginners(text: String, isBeginner: Boolean): String {
        if (!isBeginner || text.isBlank()) return text
        var out = text
        for ((regex, rep) in replacements) {
            out = regex.replace(out, rep)
        }
        return out
    }

    data class TrimStatusSummary(
        val label: String,
        val summary: String,
        val verified: Boolean
    )

    fun formatStorageTrimStatus(
        probeStatus: StorageProbeStatus,
        isBeginner: Boolean
    ): TrimStatusSummary = when (probeStatus) {
        StorageProbeStatus.VERIFIED_WITH_PROBE -> TrimStatusSummary(
            label = if (isBeginner) "Verificado" else "Verificado con sonda",
            summary = if (isBeginner) {
                "Se optimizó el almacenamiento y se comprobó el resultado."
            } else {
                "Mantenimiento aplicado y confirmado mediante sonda posterior."
            },
            verified = true
        )
        StorageProbeStatus.PROBE_FAILED -> TrimStatusSummary(
            label = if (isBeginner) "Falló la comprobación" else "Falló la sonda",
            summary = if (isBeginner) {
                "Se intentó optimizar el almacenamiento, pero la comprobación posterior falló."
            } else {
                "El comando terminó, pero la sonda posterior no confirmó efecto válido."
            },
            verified = false
        )
        StorageProbeStatus.APPLIED_NO_PROBE,
        StorageProbeStatus.NOT_APPLICABLE -> TrimStatusSummary(
            label = if (isBeginner) "Aplicado sin comprobar" else "Aplicado sin sonda",
            summary = if (isBeginner) {
                "Se optimizó el almacenamiento. No se hizo una comprobación posterior, así que no está verificado."
            } else {
                "Aplicado, sin comprobación posterior; no verificado (requiere sonda real de almacenamiento)."
            },
            verified = false
        )
    }

    fun beginnerJournalStatusLabel(status: JournalStatus, probeStatus: StorageProbeStatus): String {
        return when (probeStatus) {
            StorageProbeStatus.APPLIED_NO_PROBE -> "Aplicado sin comprobar"
            StorageProbeStatus.PROBE_FAILED -> "Falló la comprobación"
            StorageProbeStatus.VERIFIED_WITH_PROBE -> "Verificado"
            StorageProbeStatus.NOT_APPLICABLE -> when (status) {
                JournalStatus.OK -> "Completado"
                JournalStatus.ROLLED_BACK -> "Deshecho"
                JournalStatus.FAILED_VERIFICATION -> "No se pudo comprobar"
                JournalStatus.BLOCKED_THERMAL -> "Pausado por calor"
                JournalStatus.BLOCKED_PRIVILEGE -> "Requiere permiso"
                JournalStatus.BLOCKED_ALLOWLIST -> "Acción no permitida"
                JournalStatus.RISK_OVERRIDE -> "Aplicado con tu permiso"
            }
        }
    }

    fun humanizeProfileBadge(
        profileId: String,
        rawScale: String,
        rawHz: String,
        isBeginner: Boolean
    ): String {
        if (!isBeginner) return "${rawHz.trim()} · ${rawScale}x"
        return when (profileId) {
            "diario" -> "Fluidez alta"
            "jugar" -> "Máxima fluidez"
            "ahorro" -> "Ahorro de batería"
            "equilibrado" -> "Equilibrado"
            "trabajo" -> "Concentración"
            "estudio" -> "Lectura cómoda"
            "viaje" -> "Larga duración"
            "noche" -> "Descanso nocturno"
            "privacidad" -> "Más privacidad"
            "rendimiento" -> "Alta respuesta"
            "personalizado" -> "A tu gusto"
            else -> if (rawHz.contains("60")) "Ahorro de batería" else "Fluidez alta"
        }
    }

    fun humanizeProfileDescription(
        profileId: String,
        rawDescription: String,
        isBeginner: Boolean
    ): String {
        if (!isBeginner) return rawDescription
        return when (profileId) {
            "diario" -> "Equilibrio ágil para tu día a día."
            "jugar" -> "Respuesta rápida y pantalla muy fluida para jugar."
            "ahorro" -> "Prioriza la duración de la batería con menor consumo."
            "equilibrado" -> "Ajuste estándar recomendado de fábrica."
            "trabajo" -> "Uso fluido con menos distracciones en segundo plano."
            "estudio" -> "Luz cálida suave para estudiar y leer."
            "viaje" -> "Pensado para que la batería te dure todo el trayecto."
            "noche" -> "Pantalla cálida y bajo consumo para la noche."
            "privacidad" -> "Filtro seguro de internet y menos rastreo de red."
            "rendimiento" -> "Prioriza la velocidad cuidando la temperatura."
            "personalizado" -> "Conserva los ajustes que elegiste personalmente."
            else -> humanizeForBeginners(
                rawDescription
                    .replace(Regex("\\b\\d+(?:\\.\\d+)?x\\b", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("\\b\\d+\\s*Hz\\b", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("\\s{2,}"), " ")
                    .trim(),
                true
            ).ifBlank { "Perfil personalizado con tus preferencias." }
        }
    }
}

