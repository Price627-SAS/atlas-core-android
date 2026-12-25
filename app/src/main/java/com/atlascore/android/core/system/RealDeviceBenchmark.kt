package com.atlascore.android.core.system

import com.atlascore.android.core.model.RealBenchmarkHistoryEntry
import java.io.File
import java.time.Instant
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure Kotlin Module F + v4.2.3 helpers:
 * - Honest check statuses (never simulated OK; summary never lies on failures)
 * - Actionable thermal guard thresholds (<=38 Normal, 39-41 Caution, >=42 Critical)
 * - Real repeatable CPU/memory/IO benchmark with historical comparison & honest recommendations
 */
enum class PanelCheckStatus(val beginnerLabel: String, val advancedLabel: String) {
    VERIFIED_WITH_PROBE("Bien", "Verificado con sonda"),
    APPLIED("Activo", "Aplicado"),
    APPLIED_NO_PROBE("Revisar", "Sin sonda"),
    UNAVAILABLE("No disponible", "No disponible"),
    FAILED("Requiere atención", "Falló / Bloqueado")
}

data class PanelCheckItem(
    val id: String,
    val label: String,
    val status: PanelCheckStatus,
    val valueText: String,
    val plainSummary: String,
    val techDetail: String,
    val checkedWhat: String = "",
    val fixActionLabel: String? = null,
    val fixRouteKey: String? = null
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
    val storageWriteMbPerSec: Double? = null,
    val refreshHz: Float = 60f,
    val sourceNote: String = "Medición real del dispositivo (sin puntuaciones inventadas)."
)

data class BenchmarkMetricComparison(
    val label: String,
    val currentText: String,
    val previousText: String,
    val optimalRangeText: String,
    val deltaLabel: String,
    val improved: Boolean?,
    val note: String
)

data class BenchmarkRecommendation(
    val id: String,
    val title: String,
    val detail: String,
    val actionLabel: String,
    val routeKey: String
)

data class BenchmarkComparisonReport(
    val current: RealBenchmarkHistoryEntry,
    val previous: RealBenchmarkHistoryEntry?,
    val metrics: List<BenchmarkMetricComparison>,
    val recommendations: List<BenchmarkRecommendation>,
    val summaryText: String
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
     * Runs a deterministic, repeatable local CPU + memory + optional sandbox I/O benchmark.
     * Never fabricates FPS or synthetic scores.
     */
    fun runRepeatable(
        freeStorageGb: Double? = null,
        ioWorkDir: File? = null,
        refreshHz: Float = 60f
    ): RealBenchmarkResult {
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

        val storageWriteMbPerSec = ioWorkDir?.let { dir ->
            runCatching {
                if (!dir.exists()) dir.mkdirs()
                val probeFile = File(dir, "atlas_bench_io_${System.nanoTime()}.tmp")
                val payload = ByteArray(1024 * 1024) { (it and 0x7F).toByte() } // 1 MB real write+read
                val startNs = System.nanoTime()
                probeFile.outputStream().use { out ->
                    out.write(payload)
                    out.fd.sync()
                }
                val readBytes = probeFile.inputStream().use { it.readBytes() }.size
                val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.0005)
                probeFile.delete()
                if (readBytes == payload.size) ((1.0 / elapsedSec) * 10.0).roundToInt() / 10.0 else null
            }.getOrNull()
        }

        return RealBenchmarkResult(
            measuredAtMs = System.currentTimeMillis(),
            cpuMs = cpuMs,
            memoryMbPerSec = memMbPerSec,
            freeStorageGb = freeStorageGb,
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            storageWriteMbPerSec = storageWriteMbPerSec,
            refreshHz = refreshHz
        )
    }

    fun toHistoryEntry(
        result: RealBenchmarkResult,
        tempCelsius: Float = 0f,
        batteryPct: Int = 0
    ): RealBenchmarkHistoryEntry = RealBenchmarkHistoryEntry(
        id = "rb_${result.measuredAtMs}",
        measuredAtMs = result.measuredAtMs,
        measuredAtIso = Instant.ofEpochMilli(result.measuredAtMs).toString(),
        cpuMs = result.cpuMs,
        memoryMbPerSec = result.memoryMbPerSec,
        storageWriteMbPerSec = result.storageWriteMbPerSec,
        freeStorageGb = result.freeStorageGb,
        refreshHz = result.refreshHz,
        tempCelsius = tempCelsius,
        batteryPct = batteryPct
    )

    fun summarizePanelChecks(items: List<PanelCheckItem>): String {
        if (items.isEmpty()) return "Aún no se ha ejecutado la comprobación."
        val verifiedCount = items.count { it.status == PanelCheckStatus.VERIFIED_WITH_PROBE || it.status == PanelCheckStatus.APPLIED }
        val attentionCount = items.count { it.status == PanelCheckStatus.FAILED || it.status == PanelCheckStatus.APPLIED_NO_PROBE }
        val unavailableCount = items.count { it.status == PanelCheckStatus.UNAVAILABLE }
        return when {
            attentionCount > 0 ->
                "Atención necesaria en $attentionCount punto(s): $verifiedCount bien, $unavailableCount sin acceso de lectura."
            unavailableCount > 0 ->
                "Comprobación parcial: $verifiedCount bien, $unavailableCount sin permiso o no disponible en este equipo."
            else ->
                "Todo listo y comprobado: $verifiedCount de ${items.size} elementos en buen estado."
        }
    }

    fun buildComparisonReport(
        history: List<RealBenchmarkHistoryEntry>,
        cpuCores: Int,
        ramUsedRatio: Float,
        storageFreeGb: Double?,
        tempCelsius: Float,
        batteryPct: Int,
        charging: Boolean,
        supportedMaxHz: Int?
    ): BenchmarkComparisonReport? {
        val current = history.firstOrNull() ?: return null
        val previous = history.getOrNull(1)

        val expectedCpuMs = if (cpuCores >= 8) "≤ 10 ms (orientativo ${cpuCores} núcleos)" else "≤ 16 ms (orientativo)"
        val cpuDelta = previous?.let { prev ->
            val diff = ((current.cpuMs - prev.cpuMs) * 100.0).roundToInt() / 100.0
            if (diff <= -0.1) "Mejoró (${diff} ms menos)"
            else if (diff >= 0.1) "Más lento (+${diff} ms)"
            else "Similar al anterior"
        } ?: "Primera medición (sin referencia previa)"
        val cpuImproved = previous?.let { current.cpuMs < it.cpuMs }

        val memMetric = BenchmarkMetricComparison(
            label = "Velocidad de memoria",
            currentText = current.memoryMbPerSec?.let { "$it MB/s" } ?: "No disponible",
            previousText = previous?.memoryMbPerSec?.let { "$it MB/s" } ?: "Sin registro previo",
            optimalRangeText = previous?.memoryMbPerSec?.let { "≥ ${(it * 0.95).roundToInt()} MB/s (tu base)" }
                ?: "Sin cifra fija OEM; se compara contra tu propio historial",
            deltaLabel = if (current.memoryMbPerSec != null && previous?.memoryMbPerSec != null) {
                val pct = (((current.memoryMbPerSec - previous.memoryMbPerSec) / previous.memoryMbPerSec) * 100.0).roundToInt()
                if (pct >= 3) "+$pct% más rápido" else if (pct <= -3) "$pct% más lento" else "Estable"
            } else "Base inicial guardada",
            improved = if (current.memoryMbPerSec != null && previous?.memoryMbPerSec != null) current.memoryMbPerSec >= previous.memoryMbPerSec else null,
            note = "Copia real en RAM de la app (menor variación indica buena estabilidad)."
        )

        val ioMetric = BenchmarkMetricComparison(
            label = "Escritura/lectura interna",
            currentText = current.storageWriteMbPerSec?.let { "$it MB/s" } ?: "No disponible",
            previousText = previous?.storageWriteMbPerSec?.let { "$it MB/s" } ?: "Sin registro previo",
            optimalRangeText = "≥ 60 MB/s orientativo (flash sano)",
            deltaLabel = if (current.storageWriteMbPerSec != null && previous?.storageWriteMbPerSec != null) {
                val diff = ((current.storageWriteMbPerSec - previous.storageWriteMbPerSec) * 10.0).roundToInt() / 10.0
                if (diff > 5.0) "+$diff MB/s más rápido" else if (diff < -5.0) "$diff MB/s más lento" else "Estable"
            } else if (current.storageWriteMbPerSec != null) "Medido en almacenamiento local" else "Sin permiso/referencia",
            improved = if (current.storageWriteMbPerSec != null && previous?.storageWriteMbPerSec != null) current.storageWriteMbPerSec >= previous.storageWriteMbPerSec else null,
            note = "Escritura y lectura temporal de 1 MB borrada al instante."
        )

        val displayMetric = BenchmarkMetricComparison(
            label = "Fluidez de pantalla",
            currentText = "${current.refreshHz.roundToInt()} Hz",
            previousText = previous?.let { "${it.refreshHz.roundToInt()} Hz" } ?: "Sin registro previo",
            optimalRangeText = supportedMaxHz?.let { "Hasta $it Hz reales del panel" } ?: "Sin referencia de panel",
            deltaLabel = if (supportedMaxHz != null && current.refreshHz.roundToInt() < supportedMaxHz) {
                "Por debajo del máximo ($supportedMaxHz Hz)"
            } else "Al máximo visible",
            improved = supportedMaxHz?.let { current.refreshHz.roundToInt() >= it },
            note = "Medido directamente desde la pantalla activa del sistema."
        )

        val metrics = listOf(
            BenchmarkMetricComparison(
                label = "Respuesta de cálculo (CPU)",
                currentText = "${current.cpuMs} ms",
                previousText = previous?.let { "${it.cpuMs} ms" } ?: "Sin registro previo",
                optimalRangeText = expectedCpuMs,
                deltaLabel = cpuDelta,
                improved = cpuImproved,
                note = "Menor tiempo significa respuesta más rápida (depende de temperatura y ahorro de energía)."
            ),
            memMetric,
            ioMetric,
            displayMetric
        )

        val recs = mutableListOf<BenchmarkRecommendation>()
        if (tempCelsius >= 39f) {
            recs += BenchmarkRecommendation(
                id = "rec.cool",
                title = "Enfriar el teléfono antes de exigir rendimiento",
                detail = "La temperatura actual (${tempCelsius.roundToInt()} °C) reduce la velocidad del procesador.",
                actionLabel = "Activar Ahorro",
                routeKey = "PROFILE_AHORRO"
            )
        }
        if ((storageFreeGb != null && storageFreeGb < 8.0) || (current.storageWriteMbPerSec != null && current.storageWriteMbPerSec < 45.0)) {
            recs += BenchmarkRecommendation(
                id = "rec.storage",
                title = "Liberar espacio y limpiar cachés seguros",
                detail = "Poco espacio libre o escritura lenta: limpiar cachés y temporales mejora la agilidad.",
                actionLabel = "Ir a Limpiar",
                routeKey = "TAB_LIMPIAR_STORAGE"
            )
        }
        if (ramUsedRatio > 0.78f) {
            recs += BenchmarkRecommendation(
                id = "rec.ram",
                title = "Aligerar memoria RAM ocupada",
                detail = "La memoria está al ${(ramUsedRatio * 100).roundToInt()}%; liberar fondo o congelar apps pesadas ayuda.",
                actionLabel = "Liberar RAM",
                routeKey = "TAB_LIMPIAR_RAM"
            )
        }
        if (batteryPct in 1..20 && !charging) {
            recs += BenchmarkRecommendation(
                id = "rec.bat",
                title = "Conectar cargador o activar perfil Ahorro",
                detail = "Con batería baja (${batteryPct}%), Android limita la potencia para ahorrar energía.",
                actionLabel = "Perfil Ahorro",
                routeKey = "PROFILE_AHORRO"
            )
        }
        if (supportedMaxHz != null && current.refreshHz.roundToInt() < supportedMaxHz && tempCelsius < 39f) {
            recs += BenchmarkRecommendation(
                id = "rec.hz",
                title = "Subir fluidez visual o elegir perfil Diario/Jugar",
                detail = "Tu pantalla soporta hasta $supportedMaxHz Hz y ahora va a ${current.refreshHz.roundToInt()} Hz.",
                actionLabel = "Ajustar pantalla",
                routeKey = "ROUTE_PANTALLA"
            )
        }
        if (recs.isEmpty()) {
            recs += BenchmarkRecommendation(
                id = "rec.ok",
                title = "Equipo en buen punto — repite tras aplicar mejoras",
                detail = "Sin cuellos evidentes ahora. Puedes ajustar perfiles o volver a medir tras limpiar.",
                actionLabel = "Ver perfiles",
                routeKey = "PANEL_PROFILES"
            )
        }

        val summaryText = if (previous == null) {
            "Primera medición guardada (${current.cpuMs} ms). Repite la prueba después de aplicar mejoras para comparar."
        } else {
            val improvedCount = metrics.count { it.improved == true }
            "Comparación lista contra medición anterior: $improvedCount métrica(s) mejorada(s), ${recs.size} recomendación(es)."
        }

        return BenchmarkComparisonReport(
            current = current,
            previous = previous,
            metrics = metrics,
            recommendations = recs,
            summaryText = summaryText
        )
    }
}
