package com.atlascore.android.core.engine

import com.atlascore.android.core.model.AutomationRule
import com.atlascore.android.core.model.DeviceSnapshot
import com.atlascore.android.core.model.TriggerType

/**
 * Pure Kotlin automation evaluator with 120-second hysteresis and loop protection.
 */
object AutomationEngine {
    const val HYSTERESIS_MS = 120_000L

    fun evaluateRules(
        rules: List<AutomationRule>,
        snap: DeviceSnapshot,
        paused: Boolean,
        nowEpochMs: Long,
        currentHour24: Int = 12
    ): List<AutomationRule> {
        if (paused) return emptyList()
        return rules.filter { rule ->
            if (!rule.enabled) return@filter false
            // Hysteresis prevents rapid flapping / loops
            if (rule.lastTriggeredEpochMs > 0L && (nowEpochMs - rule.lastTriggeredEpochMs) < HYSTERESIS_MS) {
                return@filter false
            }
            when (rule.trigger) {
                TriggerType.BATERIA_BAJA -> {
                    val threshold = rule.threshold.filter { it.isDigit() }.toIntOrNull() ?: 20
                    snap.batteryPct in 1..threshold && !snap.charging
                }
                TriggerType.TEMPERATURA_ALTA -> {
                    val threshold = rule.threshold.replace(',', '.').filter { it.isDigit() || it == '.' }.toFloatOrNull() ?: 40f
                    snap.tempCelsius >= threshold
                }
                TriggerType.CARGANDO -> snap.charging
                TriggerType.HORA_NOCTURNA -> currentHour24 >= 23 || currentHour24 < 7
                TriggerType.JUEGO_ACTIVO, TriggerType.REINICIO -> false
            }
        }
    }
}
