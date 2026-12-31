package com.atlascore.android.core.security

import com.atlascore.android.core.model.ThermalZone
import com.atlascore.android.core.model.ThermalGuardConfig
import java.util.Locale

data class GuardDecision(
    val allowed: Boolean,
    val zone: ThermalZone,
    val reason: String
)

enum class ApexThermalAction {
    OPTIMAL,
    DEGRADE_TO_BALANCED,
    FORCE_ROLLBACK
}

data class ApexThermalDecision(
    val action: ApexThermalAction,
    val zone: ThermalZone,
    val reason: String
)

object ThermalGuard {
    const val NORMAL_MAX_CELSIUS = 38.0f
    const val CAUTION_MAX_CELSIUS = 41.9f
    const val CRITICAL_MIN_CELSIUS = 42.0f
    const val FSTRIM_MIN_BATTERY_PCT = 30
    const val APEX_DEGRADE_MIN_CELSIUS = 41.0f
    const val APEX_ROLLBACK_MIN_CELSIUS = 44.0f

    fun classify(tempCelsius: Float): ThermalZone = when {
        tempCelsius >= CRITICAL_MIN_CELSIUS -> ThermalZone.CRITICAL
        tempCelsius > NORMAL_MAX_CELSIUS -> ThermalZone.CAUTION
        else -> ThermalZone.NORMAL
    }

    /**
     * Reactive thermal protection during active Apex Engine game sessions:
     * - > 44.0 °C: forces preventive rollback of resolution, GameManager, and fixed performance.
     * - > 41.0 °C: degrades extreme profile to Balanced (1.0x / standard) and alerts overlay HUD.
     */
    fun evaluateApexSessionThermal(
        tempCelsius: Float,
        systemThermalStatus: Int? = null,
        config: ThermalGuardConfig = ThermalGuardConfig()
    ): ApexThermalDecision {
        val zone = classify(tempCelsius)
        val formatted = String.format(Locale.US, "%.1f", tempCelsius)
        return when {
            config.systemThermalGuardEnabled && systemThermalStatus != null &&
                systemThermalStatus >= config.systemRollbackStatus -> ApexThermalDecision(
                action = ApexThermalAction.FORCE_ROLLBACK,
                zone = zone,
                reason = "Estado térmico Android crítico ($systemThermalStatus): rollback preventivo."
            )
            config.batteryGuardEnabled && tempCelsius > config.batteryCriticalCelsius ||
                tempCelsius > APEX_ROLLBACK_MIN_CELSIUS -> ApexThermalDecision(
                action = ApexThermalAction.FORCE_ROLLBACK,
                zone = zone,
                reason = "Temperatura crítica ($formatted °C): rollback preventivo automático para proteger la batería."
            )
            config.systemThermalGuardEnabled && systemThermalStatus != null &&
                systemThermalStatus >= config.systemWarnStatus ||
                tempCelsius > APEX_DEGRADE_MIN_CELSIUS -> ApexThermalDecision(
                action = ApexThermalAction.DEGRADE_TO_BALANCED,
                zone = zone,
                reason = "Estado térmico elevado (Android=$systemThermalStatus, batería=$formatted °C): perfil degradado a Equilibrado."
            )
            else -> ApexThermalDecision(
                action = ApexThermalAction.OPTIMAL,
                zone = zone,
                reason = "Térmica estable ($formatted °C ≤ 41.0 °C): perfil Apex activo."
            )
        }
    }

    fun checkWriteAllowed(
        tempCelsius: Float,
        riskOverrideConfirmed: Boolean = false,
        systemThermalStatus: Int? = null,
        config: ThermalGuardConfig = ThermalGuardConfig()
    ): GuardDecision {
        val zone = classify(tempCelsius)
        return when {
            (config.batteryGuardEnabled && tempCelsius >= config.batteryCriticalCelsius ||
                config.systemThermalGuardEnabled && systemThermalStatus != null &&
                systemThermalStatus >= config.systemRollbackStatus ||
                zone == ThermalZone.CRITICAL) && !riskOverrideConfirmed -> GuardDecision(
                allowed = false,
                zone = zone,
                reason = "Guarda térmica: batería ${String.format(Locale.US, "%.1f", tempCelsius)} °C · Android=${systemThermalStatus ?: "N/D"}; escrituras bloqueadas."
            )
            else -> GuardDecision(
                allowed = true,
                zone = zone,
                reason = "Escritura permitida en zona $zone."
            )
        }
    }

    /**
     * Single canonical thermal guard state shared across Home, Benchmark, Cleaner, and Sessions.
     */
    fun evaluateGuardState(tempCelsius: Float?): com.atlascore.android.core.system.UnifiedThermalTruth =
        com.atlascore.android.core.system.TruthEngine.deriveThermalTruth(tempCelsius)

    /**
     * Ensures a persisted pause flag never falsely blocks tasks at 29 °C when Normal is ≤38 °C.
     */
    fun resolveEffectiveThermalPause(
        tempCelsius: Float?,
        persistedPausedByThermal: Boolean,
        manualUserPause: Boolean = false
    ): Boolean = com.atlascore.android.core.system.TruthEngine.resolveEffectiveThermalPause(
        tempCelsius = tempCelsius,
        persistedPausedByThermal = persistedPausedByThermal,
        manualUserPause = manualUserPause
    )

    /**
     * Precaución (38.1–41.9 °C) and Crítico (≥42 °C) block heavy local processing.
     */
    fun checkHeavyAiAllowed(tempCelsius: Float): GuardDecision {
        val zone = classify(tempCelsius)
        return if (zone != ThermalZone.NORMAL) {
            GuardDecision(
                allowed = false,
                zone = zone,
                reason = "Tareas pesadas en pausa (${String.format(Locale.US, "%.1f", tempCelsius)} °C · zona $zone; exige ≤38 °C)."
            )
        } else {
            GuardDecision(
                allowed = true,
                zone = zone,
                reason = "Tareas pesadas permitidas en zona normal (≤38 °C)."
            )
        }
    }

    fun checkFstrimAllowed(
        tempCelsius: Float,
        batteryPct: Int,
        charging: Boolean,
        config: ThermalGuardConfig = ThermalGuardConfig(),
        systemThermalStatus: Int? = null
    ): GuardDecision {
        val zone = classify(tempCelsius)
        val resumeTemp = config.coolingResumeCelsius.coerceIn(30f, NORMAL_MAX_CELSIUS)
        if (config.batteryGuardEnabled && tempCelsius > resumeTemp ||
            config.systemThermalGuardEnabled && systemThermalStatus != null &&
            systemThermalStatus >= config.systemWarnStatus ||
            zone != ThermalZone.NORMAL
        ) {
            return GuardDecision(
                allowed = false,
                zone = zone,
                reason = "fstrim bloqueado: batería ${String.format(Locale.US, "%.1f", tempCelsius)} °C / estado Android ${systemThermalStatus ?: "N/D"} (enfriamiento ≤${resumeTemp.toInt()} °C)."
            )
        }
        if (batteryPct < FSTRIM_MIN_BATTERY_PCT && !charging) {
            return GuardDecision(
                allowed = false,
                zone = zone,
                reason = "fstrim bloqueado: batería $batteryPct% sin carga (exige ≥30% o estar cargando)."
            )
        }
        return GuardDecision(
            allowed = true,
            zone = zone,
            reason = "fstrim permitido (temperatura normal y energía suficiente)."
        )
    }
}
