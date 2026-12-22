package com.atlascore.android.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class RiskLevel { SEGURO, AVANZADO, EXPERTO, RIESGO }

@Serializable
enum class ThermalZone { NORMAL, CAUTION, CRITICAL }

@Serializable
enum class PrivilegeMode { SHIZUKU_UID2000, AXMANAGER_UID2000, WRITE_SECURE_SETTINGS, READ_ONLY_NO_SHIZUKU }

@Serializable
enum class ThemePreset(val displayName: String, val isDark: Boolean) {
    SINFONIA("Sinfonía Orgánica", false),
    CLARO("Auto claro expresivo", false),
    CARBON("Carbon", true),
    LAB("Lab", false),
    CANDY("Candy", false),
    MATERIAL_YOU("Material You", false),
    AMOLED("AMOLED", true)
}

@Serializable
enum class AnimationScale(val value: String, val floatValue: Float) {
    X01("0.1", 0.1f),
    X02("0.2", 0.2f),
    X05("0.5", 0.5f),
    X10("1.0", 1.0f)
}

@Serializable
enum class JournalStatus {
    OK,
    ROLLED_BACK,
    FAILED_VERIFICATION,
    BLOCKED_THERMAL,
    BLOCKED_PRIVILEGE,
    BLOCKED_ALLOWLIST,
    RISK_OVERRIDE
}

@Serializable
data class AllowlistRule(
    val id: String,
    val prefix: String,
    val subcommand: String,
    val allowedValues: String,
    val risk: RiskLevel,
    val enabled: Boolean = true,
    val description: String,
    val isFactory: Boolean = true
)

@Serializable
data class BlacklistEntry(
    val id: String,
    val target: String,
    val isPackage: Boolean = true,
    val reason: String,
    val protected: Boolean = true,
    val unlockedAtIso: String? = null
)

@Serializable
data class JournalStepTrace(
    val phase: String,
    val status: String,
    val detail: String,
    val timestampIso: String
)

@Serializable
data class EncryptedEnvelope(
    val ivBase64: String,
    val ciphertextBase64: String,
    val aad: String
)

@Serializable
data class JournalEntry(
    val id: String,
    val seq: Long,
    val timestampIso: String,
    val action: String,
    val moduleId: String,
    val command: String,
    val risk: RiskLevel,
    val status: JournalStatus,
    val reversible: Boolean,
    val rolledBack: Boolean = false,
    val keyPath: String? = null,
    val beforeValue: String? = null,
    val afterValue: String? = null,
    val steps: List<JournalStepTrace>,
    val prevHash: String,
    val hash: String,
    val encrypted: EncryptedEnvelope? = null
)

@Serializable
data class AtlasProfile(
    val id: String,
    val name: String,
    val description: String,
    val animationScale: AnimationScale,
    val wifiScanThrottle: Boolean,
    val isBuiltIn: Boolean = true
)

@Serializable
data class AtlasModuleSpec(
    val id: String,
    val version: String,
    val title: String,
    val requiresUid2000: Boolean,
    val readOnlyFallback: Boolean,
    val reversible: Boolean,
    val thermalLevel: ThermalZone,
    val experimental: Boolean,
    val note: String = ""
)

@Serializable
data class AuditedAppInfo(
    val label: String,
    val packageName: String,
    val isSystem: Boolean,
    val hasBootCompleted: Boolean,
    val requestedDangerousCount: Int,
    val criticalExcluded: Boolean
)

@Serializable
data class DeviceSnapshot(
    val batteryPct: Int = 0,
    val charging: Boolean = false,
    val tempCelsius: Float = 0f,
    val thermalStatusLabel: String = "Desconocido",
    val ramUsedMb: Long = 0,
    val ramTotalMb: Long = 0,
    val storageUsedGb: Long = 0,
    val storageTotalGb: Long = 0,
    val privateDnsHost: String = "No expuesto / solo lectura",
    val windowAnimationScale: Float = 1.0f,
    val transitionAnimationScale: Float = 1.0f,
    val animatorDurationScale: Float = 1.0f,
    val privilegeMode: PrivilegeMode = PrivilegeMode.READ_ONLY_NO_SHIZUKU,
    val shizukuInstalled: Boolean = false,
    val axManagerInstalled: Boolean = false
)

@Serializable
data class AtlasPersistedState(
    val themePreset: ThemePreset = ThemePreset.SINFONIA,
    val activeProfileId: String = "diario",
    val savedExitAnimationScale: String? = null,
    val customProfiles: List<AtlasProfile> = emptyList(),
    val allowlist: List<AllowlistRule> = AtlasDefaults.factoryAllowlist,
    val blacklist: List<BlacklistEntry> = AtlasDefaults.factoryBlacklist,
    val keyInvalidationDetected: Boolean = false,
    val lastTodoListoMessage: String? = null
)

data class ParityRow(
    val phase: String,
    val feature: String,
    val location: String,
    val webStatus: String,
    val apkStatus: String,
    val realPhoneStatus: String
)

object AtlasDefaults {
    const val GENESIS_HASH = "GENESIS_ATLAS_CORE_V2_2"

    val factoryAllowlist = listOf(
        AllowlistRule(
            id = "wl.anim_window",
            prefix = "settings put global",
            subcommand = "window_animation_scale",
            allowedValues = "0.1 | 0.2 | 0.5 | 1.0",
            risk = RiskLevel.SEGURO,
            description = "Escala de animación de ventanas con snapshot previo."
        ),
        AllowlistRule(
            id = "wl.anim_transition",
            prefix = "settings put global",
            subcommand = "transition_animation_scale",
            allowedValues = "0.1 | 0.2 | 0.5 | 1.0",
            risk = RiskLevel.SEGURO,
            description = "Escala de transición de pantallas."
        ),
        AllowlistRule(
            id = "wl.anim_animator",
            prefix = "settings put global",
            subcommand = "animator_duration_scale",
            allowedValues = "0.1 | 0.2 | 0.5 | 1.0",
            risk = RiskLevel.SEGURO,
            description = "Escala de duración de animadores."
        ),
        AllowlistRule(
            id = "wl.wifi_throttle",
            prefix = "settings put global",
            subcommand = "wifi_scan_throttle_enabled",
            allowedValues = "0 | 1",
            risk = RiskLevel.SEGURO,
            description = "Limitación de escaneo Wi-Fi en segundo plano."
        ),
        AllowlistRule(
            id = "wl.standby_bucket",
            prefix = "am",
            subcommand = "set-standby-bucket",
            allowedValues = "active | working_set | frequent | rare | restricted",
            risk = RiskLevel.SEGURO,
            description = "Standby bucket reversible para Doze."
        ),
        AllowlistRule(
            id = "wl.appops_bg",
            prefix = "cmd appops",
            subcommand = "set",
            allowedValues = "RUN_IN_BACKGROUND (allow|ignore)",
            risk = RiskLevel.AVANZADO,
            description = "Contención reversible por App Ops."
        ),
        AllowlistRule(
            id = "wl.fstrim",
            prefix = "sm",
            subcommand = "fstrim",
            allowedValues = "(sin parámetros; temp ≤38 °C y batería ≥30% o carga)",
            risk = RiskLevel.AVANZADO,
            description = "Mantenimiento TRIM de almacenamiento flash."
        ),
        AllowlistRule(
            id = "wl.device_config_lmkd",
            prefix = "device_config",
            subcommand = "put",
            allowedValues = "lmkd_native",
            risk = RiskLevel.EXPERTO,
            enabled = false,
            description = "Experimental / solo lectura si OEM o SELinux bloquean."
        )
    )

    val factoryBlacklist = listOf(
        BlacklistEntry(
            id = "bl.systemui",
            target = "com.android.systemui",
            reason = "Interfaz crítica del sistema."
        ),
        BlacklistEntry(
            id = "bl.telecom",
            target = "com.android.server.telecom",
            reason = "Llamadas de emergencia y servicio telefónico."
        ),
        BlacklistEntry(
            id = "bl.settings",
            target = "com.android.settings",
            reason = "Ajustes del sistema necesarios para recuperación."
        ),
        BlacklistEntry(
            id = "bl.talkback",
            target = "com.google.android.marvin.talkback",
            reason = "Servicio de accesibilidad excluido por defecto."
        ),
        BlacklistEntry(
            id = "bl.rm_rf",
            target = "rm -rf",
            isPackage = false,
            reason = "Eliminación recursiva sin snapshot prohibida por diseño."
        )
    )

    val builtInProfiles = listOf(
        AtlasProfile("diario", "Diario", "Animaciones 0.5x y equilibrio diario.", AnimationScale.X05, true),
        AtlasProfile("jugar", "Jugar", "Animaciones 0.2x para respuesta rápida.", AnimationScale.X02, true),
        AtlasProfile("ahorro", "Ahorro", "Animaciones 0.1x y ahorro de escaneo Wi-Fi.", AnimationScale.X01, true),
        AtlasProfile("equilibrado", "Equilibrado", "Escala estándar 1.0x de fábrica.", AnimationScale.X10, true)
    )

    val declarativeModules = listOf(
        AtlasModuleSpec("atlas.animation_scale_override", "1.2.0", "Escalas de animación", true, true, true, ThermalZone.NORMAL, false),
        AtlasModuleSpec("atlas.doze_wakelock_control", "1.1.4", "Doze y wakelocks", true, true, true, ThermalZone.NORMAL, false, "Lectura dumpsys requiere UID 2000; sin él opera en solo lectura."),
        AtlasModuleSpec("atlas.permission_sensor_audit", "1.3.0", "Auditoría de permisos y arranque", false, true, true, ThermalZone.NORMAL, false),
        AtlasModuleSpec("atlas.autostart_boot_audit", "1.0.5", "Receptores BOOT_COMPLETED", true, true, true, ThermalZone.NORMAL, false),
        AtlasModuleSpec("atlas.telemetry_touch_storage_suite", "1.1.0", "Escaneo Wi-Fi y fstrim", true, true, true, ThermalZone.NORMAL, false),
        AtlasModuleSpec("atlas.lmkd_zram_control", "1.0.2", "LMKd y zRAM", true, true, true, ThermalZone.NORMAL, true, "Experimental / solo lectura hasta verificar OEM.")
    )

    val parityMatrixV22 = listOf(
        ParityRow("Fase 1", "Persistencia única (DataStore / localStorage)", "Global", "Real", "Real (DataStore)", "Pendiente"),
        ParityRow("Fase 1", "Lista blanca/negra editables + anti-inyección", "Módulos / Listas", "Real", "Real (AllowlistExecutor)", "Pendiente"),
        ParityRow("Fase 1", "Motor P-S-E-V-J con rollback automático", "Global / Diario", "Real", "Real (PsevjEngine)", "Pendiente"),
        ParityRow("Fase 1", "Diario cifrado AES-256-GCM + SHA-256 chain", "Diario", "Web Crypto real", "Android Keystore + atomic", "Pendiente"),
        ParityRow("Fase 1", "Todo listo (2ª pasada: Ya está óptimo)", "Inicio", "Real", "Real (idempotente)", "Pendiente"),
        ParityRow("Fase 1", "Perfiles con restauración exacta al salir", "Inicio", "Real", "Real", "Pendiente"),
        ParityRow("Fase 1", "7 temas Material 3 Expressive + Material You", "Sistema", "Real", "Real (Compose M3)", "Pendiente"),
        ParityRow("Fase 1", "Escalas de animación (0.1x–1.0x)", "Herramientas", "Vista previa", "Real c/ WRITE_SECURE_SETTINGS", "Pendiente"),
        ParityRow("Fase 1", "Auditoría real de apps/BOOT_COMPLETED", "Auditoría", "Muestra", "Real (PackageManager)", "Pendiente"),
        ParityRow("Fase 1", "Doze / wakelocks / DNS privado", "Auditoría / Inicio", "Vista previa", "Solo lectura sin UID 2000", "Pendiente"),
        ParityRow("Fase 1", "Modo sin Shizuku + guía ADB inalámbrico", "Inicio", "Real", "Real", "Pendiente"),
        ParityRow("Fase 1", "Créditos John · Price627-SAS y Lilith", "Sistema", "Real", "Real", "Pendiente")
    )
}
