package com.atlascore.android.core.security

import com.atlascore.android.core.model.ThermalZone
import java.util.Locale

data class GuardDecision(
    val allowed: Boolean,
    val zone: ThermalZone,
    val reason: String
)

object ThermalGuard {
    const val NORMAL_MAX_CELSIUS = 38.0f
    const val CAUTION_MAX_CELSIUS = 41.9f
    const val CRITICAL_MIN_CELSIUS = 42.0f
    const val FSTRIM_MIN_BATTERY_PCT = 30

    fun classify(tempCelsius: Float): ThermalZone = when {
        tempCelsius >= CRITICAL_MIN_CELSIUS -> ThermalZone.CRITICAL
        tempCelsius > NORMAL_MAX_CELSIUS -> ThermalZone.CAUTION
        else -> ThermalZone.NORMAL
    }

    fun checkWriteAllowed(tempCelsius: Float, riskOverrideConfirmed: Boolean = false): GuardDecision {
        val zone = classify(tempCelsius)
        return when {
            zone == ThermalZone.CRITICAL && !riskOverrideConfirmed -> GuardDecision(
                allowed = false,
                zone = zone,
                reason = "Guarda térmica crítica (${String.format(Locale.US, "%.1f", tempCelsius)} °C ≥ 42 °C): escrituras y automatizaciones bloqueadas."
            )
            else -> GuardDecision(
                allowed = true,
                zone = zone,
                reason = "Escritura permitida en zona $zone."
            )
        }
    }

    /**
     * Precaución (39–41 °C) and Crítico (≥42 °C) block heavy local AI inference.
     */
    fun checkHeavyAiAllowed(tempCelsius: Float): GuardDecision {
        val zone = classify(tempCelsius)
        return if (zone != ThermalZone.NORMAL) {
            GuardDecision(
                allowed = false,
                zone = zone,
                reason = "Inferencia local pesada en pausa (${String.format(Locale.US, "%.1f", tempCelsius)} °C · zona $zone; exige ≤38 °C)."
            )
        } else {
            GuardDecision(
                allowed = true,
                zone = zone,
                reason = "Inferencia local pesada permitida en zona normal (≤38 °C)."
            )
        }
    }

    fun checkFstrimAllowed(tempCelsius: Float, batteryPct: Int, charging: Boolean): GuardDecision {
        val zone = classify(tempCelsius)
        if (zone != ThermalZone.NORMAL) {
            return GuardDecision(
                allowed = false,
                zone = zone,
                reason = "fstrim bloqueado: temperatura ${String.format(Locale.US, "%.1f", tempCelsius)} °C (exige ≤38 °C)."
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
