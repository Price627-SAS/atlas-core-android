package com.atlascore.android.core.system

import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure Kotlin Module F helpers:
 * - Honest check statuses (never simulated OK)
 * - Actionable thermal guard thresholds (<=38 Normal, 39-41 Caution, >=42 Critical)
 * - Real repeatable CPU/memory benchmark (no fabricated scores or fake FPS)
 */
enum class PanelCheckStatus(val beginnerLabel: String, val advancedLabel: String) {
    VERIFIED_WITH_PROBE("Verificado", "Verificado con sonda"),
    APPLIED("Aplicado", "Aplicado"),
    APPLIED_NO_PROBE("Sin comprobar", "Sin sonda"),
    UNAVAILABLE("No disponible", "No disponible"),
    FAILED("Falló", "Falló")
}

data class PanelCheckItem(
    val id: String,
    val label: String,
    val status: PanelCheckStatus,
    val valueText: String,
    val plainSummary: String,
    val techDetail: String
)

enum class ThermalGuardTier {
    NORMAL,
    CAUTION,
    CRITICAL,
    UNAVAILABLE
}

data class ThermalGuardState(
    val tier: ThermalGuardTier,
    val label: String,
    val shouldPauseHeavyTasks: Boolean,
    val plainAdvice: String
)

data class RealBenchmarkResult(
    val measuredAtMs: Long,
    val cpuMs: Double,
    val memoryMbPerSec: Double?,
    val freeStorageGb: Double?,
    val cpuCores: Int,
    val sourceNote: String = "Medición real del dispositivo (sin puntuaciones inventadas)."
)

object RealDeviceBenchmark {

    fun evaluateThermalGuard(tempCelsius: Float?): ThermalGuardState {
        if (tempCelsius == null || tempCelsius.isNaN() || tempCelsius <= 0f) {
            return ThermalGuardState(
                tier = ThermalGuardTier.UNAVAILABLE,
                label = "No disponible",
                shouldPauseHeavyTasks = false,
                plainAdvice = "No se pudo leer la temperatura real del sensor en este momento."
            )
        }
        return when {
            tempCelsius >= 42f -> ThermalGuardState(
                tier = ThermalGuardTier.CRITICAL,
                label = "Crítico (≥42 °C)",
                shouldPauseHeavyTasks = true,
                plainAdvice = "El equipo está muy caliente. Pausamos tareas pesadas para proteger batería y pantalla."
            )
            tempCelsius >= 39f -> ThermalGuardState(
                tier = ThermalGuardTier.CAUTION,
                label = "Precaución (39–41 °C)",
                shouldPauseHeavyTasks = true,
                plainAdvice = "La temperatura está subiendo. Conviene pausar pruebas y tareas exigentes unos minutos."
            )
            else -> ThermalGuardState(
                tier = ThermalGuardTier.NORMAL,
                label = "Normal (≤38 °C)",
                shouldPauseHeavyTasks = false,
                plainAdvice = "Temperatura fresca y segura para usar tu equipo con normalidad."
            )
        }
    }

    /**
     * Runs a deterministic, repeatable local CPU + memory benchmark.
     * Never fabricates FPS or synthetic scores.
     */
    fun runRepeatable(freeStorageGb: Double? = null): RealBenchmarkResult {
        val cpuStartNs = System.nanoTime()
        var acc = 0.0
        for (i in 1..250_000) {
            acc += sqrt(i.toDouble()) * 0.137
        }
        val cpuElapsedMs = ((System.nanoTime() - cpuStartNs) / 1_000_000.0)
        val cpuMs = ((cpuElapsedMs * 100.0).roundToInt() / 100.0).coerceAtLeast(0.05)

        val memMbPerSec = runCatching {
            val count = 262_144 // 2 MB of Double
            val memStartNs = System.nanoTime()
            val arr = DoubleArray(count)
            var idx = 0
            while (idx < count) {
                arr[idx] = idx * 1.5
                idx += 8
            }
            var sum = acc * 0.0
            idx = 0
            while (idx < count) {
                sum += arr[idx]
                idx += 64
            }
            val elapsedSec = ((System.nanoTime() - memStartNs) / 1_000_000_000.0).coerceAtLeast(0.0002)
            if (sum.isFinite()) {
                ((2.0 / elapsedSec) * 10.0).roundToInt() / 10.0
            } else {
                null
            }
        }.getOrNull()

        return RealBenchmarkResult(
            measuredAtMs = System.currentTimeMillis(),
            cpuMs = cpuMs,
            memoryMbPerSec = memMbPerSec,
            freeStorageGb = freeStorageGb,
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        )
    }
}
