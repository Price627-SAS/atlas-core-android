package com.atlascore.android.core.ai

import com.atlascore.android.core.model.AnimationScale
import kotlinx.serialization.Serializable
import java.time.Instant
import java.util.UUID

const val LILITH_AI_PROFILE_ID = "modo_ia_lilith"

@Serializable
data class LilithProfileBounds(
    val allowedAnimationScales: List<String> = listOf("0.1", "0.2", "0.5", "1.0"),
    val allowedRefreshRatesHz: List<Int> = listOf(60, 90, 120),
    val coolingTempThresholdC: Float = 39.0f,
    val criticalTempThresholdC: Float = 42.0f,
    val highRamPressurePct: Int = 80,
    val lowBatteryPct: Int = 20,
    val highDrainPctPerHour: Float = 14.0f,
    val cooldownMs: Long = 120_000L,
    val hysteresisTempC: Float = 1.0f,
    val hysteresisRamPct: Int = 5,
    val hysteresisBatteryPct: Int = 3
)

@Serializable
data class LilithProfileSignals(
    val tempC: Float? = null,
    val ramUsedPct: Int? = null,
    val cpuLoadPct: Int? = null,
    val batteryPct: Int? = null,
    val charging: Boolean? = null,
    val batteryDrainPerHourPct: Float? = null,
    val networkLabel: String? = null,
    val usagePattern: String? = null
)

@Serializable
data class LilithAdaptiveChangeRecord(
    val id: String,
    val timestampIso: String,
    val ruleKey: String,
    val previousScale: String,
    val appliedScale: String,
    val previousHz: String,
    val appliedHz: String,
    val reason: String,
    val baseline: LilithProfileSignals,
    val afterMetrics: LilithProfileSignals? = null,
    val outcome: String = "pending", // "pending" | "improved" | "reverted_worse" | "reverted_manual"
    val outcomeDetail: String = "Esperando lectura posterior para comprobar si mejoró."
)

@Serializable
data class LilithAdaptiveProfileState(
    val enabled: Boolean = false,
    val authorizedByUser: Boolean = false,
    val previousProfileId: String = "equilibrado",
    val currentScale: String = "0.2",
    val currentHz: String = "90 Hz",
    val currentWarmLight: Boolean = false,
    val lastAdjustmentMs: Long = 0L,
    val bounds: LilithProfileBounds = LilithProfileBounds(),
    val localRuleWeights: Map<String, Float> = emptyMap(),
    val history: List<LilithAdaptiveChangeRecord> = emptyList(),
    val lastReason: String = "Inactivo: autoriza el perfil «Modo IA · Lilith» para empezar.",
    val unavailableSensors: List<String> = emptyList()
)

data class LilithProfileDecision(
    val shouldAdjust: Boolean,
    val ruleKey: String,
    val targetScale: AnimationScale,
    val targetHzLabel: String,
    val targetWarmLight: Boolean,
    val reason: String,
    val withinSafeBounds: Boolean,
    val availableSignals: List<String>,
    val unavailableSignals: List<String>
)

data class LilithLearningOutcome(
    val improved: Boolean,
    val shouldRollback: Boolean,
    val deltaSummary: String,
    val updatedState: LilithAdaptiveProfileState
)

/**
 * Local, privacy-preserving adaptive profile engine for "Modo IA · Lilith".
 * - Explicit user authorization required before adjusting anything.
 * - Strict safe bounds: never sets extreme scales, never touches critical apps/system.
 * - Uses only real available signals; explicitly reports unavailable sensors (zero invention).
 * - Hysteresis + cooldown prevent oscillation.
 * - Records baseline before each adjustment; automatically rolls back if metrics worsen or do not improve.
 * - All learned weights stay 100% on-device and can be erased anytime.
 */
object LilithAdaptiveProfileEngine {

    fun evaluate(
        state: LilithAdaptiveProfileState,
        signals: LilithProfileSignals,
        nowMs: Long = System.currentTimeMillis()
    ): LilithProfileDecision {
        val available = mutableListOf<String>()
        val unavailable = mutableListOf<String>()

        if (signals.tempC != null) available += "temperatura (${String.format(java.util.Locale.US, "%.1f", signals.tempC)} °C)" else unavailable += "temperatura"
        if (signals.ramUsedPct != null) available += "RAM (${signals.ramUsedPct}%)" else unavailable += "RAM"
        if (signals.cpuLoadPct != null) available += "CPU (${signals.cpuLoadPct}%)" else unavailable += "carga CPU"
        if (signals.batteryPct != null) available += "batería (${signals.batteryPct}%${if (signals.charging == true) ", cargando" else ""})" else unavailable += "batería"
        if (signals.batteryDrainPerHourPct != null) available += "drenaje (${String.format(java.util.Locale.US, "%.1f", signals.batteryDrainPerHourPct)}%/h)" else unavailable += "drenaje por hora"
        if (!signals.networkLabel.isNullOrBlank()) available += "red (${signals.networkLabel})" else unavailable += "red"
        if (!signals.usagePattern.isNullOrBlank()) available += "uso (${signals.usagePattern})" else unavailable += "patrón de uso"

        val currentScaleEnum = AnimationScale.entries.firstOrNull { it.value == state.currentScale } ?: AnimationScale.X02

        if (!state.enabled || !state.authorizedByUser) {
            return LilithProfileDecision(
                shouldAdjust = false,
                ruleKey = "inactive",
                targetScale = currentScaleEnum,
                targetHzLabel = state.currentHz,
                targetWarmLight = state.currentWarmLight,
                reason = "Modo IA · Lilith no está autorizado o está apagado.",
                withinSafeBounds = true,
                availableSignals = available,
                unavailableSignals = unavailable
            )
        }

        val elapsed = nowMs - state.lastAdjustmentMs
        if (state.lastAdjustmentMs > 0L && elapsed < state.bounds.cooldownMs) {
            val remainingSec = ((state.bounds.cooldownMs - elapsed) / 1000L).coerceAtLeast(1L)
            return LilithProfileDecision(
                shouldAdjust = false,
                ruleKey = "cooldown",
                targetScale = currentScaleEnum,
                targetHzLabel = state.currentHz,
                targetWarmLight = state.currentWarmLight,
                reason = "Enfriamiento activo (${remainingSec} s restantes) para evitar cambios bruscos.",
                withinSafeBounds = true,
                availableSignals = available,
                unavailableSignals = unavailable
            )
        }

        val b = state.bounds
        fun weightOf(key: String): Float = state.localRuleWeights[key] ?: 1.0f

        var ruleKey = "balanced"
        var targetScale = AnimationScale.X02
        var targetHz = "90 Hz"
        var warm = false
        var reason = "Equipo equilibrado según las señales disponibles."

        val temp = signals.tempC
        val ram = signals.ramUsedPct
        val bat = signals.batteryPct
        val charging = signals.charging == true
        val drain = signals.batteryDrainPerHourPct
        val cpu = signals.cpuLoadPct
        val usage = signals.usagePattern?.lowercase().orEmpty()

        when {
            temp != null && temp >= b.criticalTempThresholdC -> {
                ruleKey = "thermal_critical"
                targetScale = AnimationScale.X05
                targetHz = "60 Hz"
                reason = "Temperatura alta (${String.format(java.util.Locale.US, "%.1f", temp)} °C): bajando fluidez visual a 60 Hz y transiciones suaves para enfriar."
            }
            temp != null && temp >= (b.coolingTempThresholdC + if (state.currentHz == "60 Hz") -b.hysteresisTempC else 0f) && weightOf("thermal_warm") >= 0.4f -> {
                ruleKey = "thermal_warm"
                targetScale = AnimationScale.X02
                targetHz = "60 Hz"
                reason = "El teléfono está tibio (${String.format(java.util.Locale.US, "%.1f", temp)} °C): ajusto a 60 Hz para contener el calor."
            }
            bat != null && !charging && bat <= (b.lowBatteryPct + if (state.currentHz == "60 Hz") b.hysteresisBatteryPct else 0) && weightOf("low_battery") >= 0.4f -> {
                ruleKey = "low_battery"
                targetScale = AnimationScale.X01
                targetHz = "60 Hz"
                reason = "Batería baja ($bat% sin cargar): modo ahorro suave a 60 Hz para alargar duración."
            }
            drain != null && !charging && drain >= b.highDrainPctPerHour && weightOf("high_drain") >= 0.4f -> {
                ruleKey = "high_drain"
                targetScale = AnimationScale.X01
                targetHz = "60 Hz"
                reason = "Drenaje elevado (${String.format(java.util.Locale.US, "%.1f", drain)}%/h): reduciendo frecuencia a 60 Hz para frenar el consumo."
            }
            ram != null && ram >= (b.highRamPressurePct + if (state.currentScale == "0.5") -b.hysteresisRamPct else 0) && weightOf("ram_pressure") >= 0.4f -> {
                ruleKey = "ram_pressure"
                targetScale = AnimationScale.X05
                targetHz = "60 Hz"
                reason = "Memoria cargada ($ram% en uso): suavizando animaciones para reducir presión."
            }
            (usage.contains("noche") || usage.contains("lectura")) && weightOf("night_comfort") >= 0.4f -> {
                ruleKey = "night_comfort"
                targetScale = AnimationScale.X02
                targetHz = "60 Hz"
                warm = true
                reason = "Patrón nocturno/lectura detectado: luz cálida y 60 Hz."
            }
            (charging || (bat != null && bat >= 55)) && (temp == null || temp < 36.5f) && (cpu == null || cpu < 70) && weightOf("smooth_headroom") >= 0.4f -> {
                ruleKey = "smooth_headroom"
                targetScale = AnimationScale.X02
                targetHz = "120 Hz"
                reason = "Buena batería y temperatura fresca: activo 120 Hz fluidos dentro de límites seguros."
            }
            else -> {
                ruleKey = "balanced"
                targetScale = AnimationScale.X02
                targetHz = "90 Hz"
                reason = "Señales estables (${available.joinToString()}): mantengo ajuste equilibrado (90 Hz / 0.2x)."
            }
        }

        val hzNum = targetHz.filter { it.isDigit() }.toIntOrNull() ?: 90
        val withinBounds = targetScale.value in b.allowedAnimationScales && hzNum in b.allowedRefreshRatesHz
        val changed = targetScale.value != state.currentScale || targetHz != state.currentHz || warm != state.currentWarmLight

        return LilithProfileDecision(
            shouldAdjust = changed && withinBounds,
            ruleKey = ruleKey,
            targetScale = targetScale,
            targetHzLabel = targetHz,
            targetWarmLight = warm,
            reason = if (withinBounds) reason else "Ajuste bloqueado: fuera de los límites seguros autorizados.",
            withinSafeBounds = withinBounds,
            availableSignals = available,
            unavailableSignals = unavailable
        )
    }

    fun recordAppliedAdjustment(
        state: LilithAdaptiveProfileState,
        decision: LilithProfileDecision,
        baseline: LilithProfileSignals,
        nowMs: Long = System.currentTimeMillis()
    ): LilithAdaptiveProfileState {
        val rec = LilithAdaptiveChangeRecord(
            id = "lai_${UUID.randomUUID().toString().take(8)}",
            timestampIso = Instant.ofEpochMilli(nowMs).toString(),
            ruleKey = decision.ruleKey,
            previousScale = state.currentScale,
            appliedScale = decision.targetScale.value,
            previousHz = state.currentHz,
            appliedHz = decision.targetHzLabel,
            reason = decision.reason,
            baseline = baseline,
            outcome = "pending",
            outcomeDetail = "Línea base guardada; se comprobará si mejora en la siguiente lectura."
        )
        return state.copy(
            currentScale = decision.targetScale.value,
            currentHz = decision.targetHzLabel,
            currentWarmLight = decision.targetWarmLight,
            lastAdjustmentMs = nowMs,
            lastReason = decision.reason,
            unavailableSensors = decision.unavailableSignals,
            history = (listOf(rec) + state.history).take(40)
        )
    }

    fun evaluateLastOutcome(
        state: LilithAdaptiveProfileState,
        afterMetrics: LilithProfileSignals,
        nowMs: Long = System.currentTimeMillis()
    ): LilithLearningOutcome {
        val pending = state.history.firstOrNull { it.outcome == "pending" }
            ?: return LilithLearningOutcome(
                improved = false,
                shouldRollback = false,
                deltaSummary = "No hay ningún ajuste pendiente de evaluar.",
                updatedState = state
            )

        val before = pending.baseline
        val notes = mutableListOf<String>()
        var score = 0

        if (before.tempC != null && afterMetrics.tempC != null) {
            val dTemp = afterMetrics.tempC - before.tempC
            if (dTemp <= -0.5f) {
                score += 2; notes += "temperatura bajó ${String.format(java.util.Locale.US, "%.1f", -dTemp)} °C"
            } else if (dTemp > 0.5f) {
                score -= 3; notes += "temperatura subió ${String.format(java.util.Locale.US, "%.1f", dTemp)} °C"
            }
        }
        if (before.ramUsedPct != null && afterMetrics.ramUsedPct != null) {
            val dRam = afterMetrics.ramUsedPct - before.ramUsedPct
            if (dRam <= -3) {
                score += 1; notes += "RAM bajó ${-dRam}%"
            } else if (dRam >= 5) {
                score -= 2; notes += "RAM subió $dRam%"
            }
        }
        if (before.batteryDrainPerHourPct != null && afterMetrics.batteryDrainPerHourPct != null) {
            val dDrain = afterMetrics.batteryDrainPerHourPct - before.batteryDrainPerHourPct
            if (dDrain <= -1.0f) {
                score += 2; notes += "drenaje bajó ${String.format(java.util.Locale.US, "%.1f", -dDrain)}%/h"
            } else if (dDrain > 1.5f) {
                score -= 3; notes += "drenaje subió ${String.format(java.util.Locale.US, "%.1f", dDrain)}%/h"
            }
        }

        val improved = score > 0
        val shouldRollback = score <= 0
        val currentWeight = state.localRuleWeights[pending.ruleKey] ?: 1.0f
        val nextWeight = if (improved) {
            (currentWeight + 0.15f).coerceAtMost(2.0f)
        } else {
            (currentWeight - 0.35f).coerceAtLeast(0.2f)
        }
        val summary = if (notes.isEmpty()) {
            if (improved) "Mejora confirmada localmente." else "Sin mejora comprobable respecto a la línea base: revirtiendo al ajuste anterior."
        } else {
            val joined = notes.joinToString(", ")
            if (improved) "Mejora confirmada ($joined)." else "No mejoró o empeoró ($joined): revertido automáticamente al estado anterior."
        }

        val updatedRec = pending.copy(
            afterMetrics = afterMetrics,
            outcome = if (improved) "improved" else "reverted_worse",
            outcomeDetail = summary
        )
        val nextHistory = state.history.map { if (it.id == pending.id) updatedRec else it }
        val nextWeights = state.localRuleWeights.toMutableMap().apply { put(pending.ruleKey, nextWeight) }

        val nextState = if (shouldRollback) {
            state.copy(
                currentScale = pending.previousScale,
                currentHz = pending.previousHz,
                lastAdjustmentMs = nowMs,
                lastReason = summary,
                localRuleWeights = nextWeights,
                history = nextHistory
            )
        } else {
            state.copy(
                lastReason = summary,
                localRuleWeights = nextWeights,
                history = nextHistory
            )
        }

        return LilithLearningOutcome(
            improved = improved,
            shouldRollback = shouldRollback,
            deltaSummary = summary,
            updatedState = nextState
        )
    }

    fun disableAndRestore(state: LilithAdaptiveProfileState): LilithAdaptiveProfileState = state.copy(
        enabled = false,
        authorizedByUser = false,
        lastReason = "Apagado inmediato por el usuario. Se restauró el perfil «${state.previousProfileId}»."
    )

    fun clearLearning(state: LilithAdaptiveProfileState): LilithAdaptiveProfileState = state.copy(
        localRuleWeights = emptyMap(),
        history = emptyList(),
        lastReason = "Aprendizaje local borrado. Tus claves, diario y respaldos siguen intactos."
    )
}
