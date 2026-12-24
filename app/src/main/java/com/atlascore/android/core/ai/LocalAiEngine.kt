package com.atlascore.android.core.ai

import com.atlascore.android.core.model.AiAutonomyLevel
import com.atlascore.android.core.model.AiChatMessage
import com.atlascore.android.core.model.AiNeuralWeights
import com.atlascore.android.core.model.DeviceSnapshot
import com.atlascore.android.core.model.DeviceBenchmarkRecord
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.SnapshotSample
import com.atlascore.android.core.security.ThermalGuard
import java.time.Instant
import java.util.Locale
import java.util.UUID
import kotlin.math.exp

data class AiInsight(
    val score: Int,
    val recommendedProfileId: String,
    val anomalyDetected: Boolean,
    val reason: String,
    val suggestedAction: String?,
    val heavyInferenceAllowed: Boolean = true,
    val trendSummary: String = "Recopilando historial local para estimar drenaje y almacenamiento."
)

data class TrendReport(
    val batteryDrainPctPerHour: Float? = null,
    val storageFillGbPerDay: Float? = null,
    val tempDeltaC: Float? = null,
    val summary: String
)

data class AiChatReply(
    val assistantMessage: AiChatMessage,
    val delegatedCommand: String? = null,
    val delegatedProfileId: String? = null
)

/**
 * Pure Kotlin lightweight on-device neural engine.
 * Zero API keys, zero network calls, zero personal data.
 * Learns dynamically from P-S-E-V-J feedback, explicit user votes ("Esto ayudó" / "No ayudó"),
 * and anticipates battery/storage trends from local snapshot history.
 */
object LocalAiEngine {

    private fun sigmoid(x: Double): Double = 1.0 / (1.0 + exp(-x))

    fun analyzeTrends(history: List<SnapshotSample>): TrendReport {
        if (history.size < 2) {
            return TrendReport(summary = "Recopilando historial local (${history.size}/2 muestras mínimas).")
        }
        val sorted = history.sortedBy { it.epochMs }
        val first = sorted.first()
        val last = sorted.last()
        val elapsedHours = ((last.epochMs - first.epochMs).toDouble() / 3_600_000.0).coerceAtLeast(0.05)

        val drainPctPerHr = if (!last.charging && first.batteryPct >= last.batteryPct) {
            ((first.batteryPct - last.batteryPct) / elapsedHours).toFloat()
        } else null

        val elapsedDays = (elapsedHours / 24.0).coerceAtLeast(0.01)
        val diskDelta = last.storageUsedGb - first.storageUsedGb
        val fillGbPerDay = if (diskDelta >= 0) (diskDelta / elapsedDays).toFloat() else 0f
        val tempDelta = last.tempCelsius - first.tempCelsius

        val parts = mutableListOf<String>()
        drainPctPerHr?.let { parts += "Drenaje est.: ${String.format(Locale.US, "%.1f", it)} %/h" }
        parts += "Llenado disco: ${String.format(Locale.US, "%.2f", fillGbPerDay)} GB/día"
        parts += "ΔTemp: ${String.format(Locale.US, "%+.1f", tempDelta)} °C"
        return TrendReport(
            batteryDrainPctPerHour = drainPctPerHr,
            storageFillGbPerDay = fillGbPerDay,
            tempDeltaC = tempDelta,
            summary = parts.joinToString(" · ")
        )
    }

    fun evaluate(
        snap: DeviceSnapshot,
        weights: AiNeuralWeights,
        history: List<SnapshotSample> = emptyList(),
        benchmarkHistory: List<DeviceBenchmarkRecord> = emptyList()
    ): AiInsight {
        val heavyGuard = ThermalGuard.checkHeavyAiAllowed(snap.tempCelsius)
        val trend = analyzeTrends(history)

        val thermalNorm = ((snap.tempCelsius - 30f) / 15f).coerceIn(0f, 1.5f)
        val batteryNorm = (snap.batteryPct / 100f).coerceIn(0f, 1f)
        val ramNorm = if (snap.ramTotalMb > 0) (snap.ramUsedMb.toFloat() / snap.ramTotalMb.toFloat()).coerceIn(0f, 1f) else 0.5f
        val diskNorm = if (snap.storageTotalGb > 0) (snap.storageUsedGb.toFloat() / snap.storageTotalGb.toFloat()).coerceIn(0f, 1f) else 0.5f
        val latestBenchmark = benchmarkHistory.firstOrNull()
        val bestCpuScore = benchmarkHistory.maxOfOrNull { it.cpuScoreOpsPerSec }?.coerceAtLeast(1L) ?: 1L
        val cpuPerformance = latestBenchmark?.cpuScoreOpsPerSec?.toFloat()?.div(bestCpuScore)?.coerceIn(0f, 1f) ?: 0.5f
        val networkPressure = latestBenchmark?.networkTcpLatencyMs?.toFloat()?.div(500f)?.coerceIn(0f, 1f) ?: 0.5f

        val logit = weights.bias +
            weights.wThermal * thermalNorm +
            weights.wBattery * batteryNorm +
            weights.wRamPressure * ramNorm +
            weights.wStoragePressure * diskNorm +
            weights.wCpuPerformance * cpuPerformance +
            weights.wNetworkLatency * networkPressure +
            (if (weights.samplesSeen > 0) 0.1f * weights.wSuccessFeedback else 0f)

        val score = (sigmoid(logit.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        val anomaly = snap.tempCelsius >= 41.5f || ramNorm > 0.90f || diskNorm > 0.92f ||
            (trend.batteryDrainPctPerHour != null && trend.batteryDrainPctPerHour > 25f)

        val recommendedProfile = when {
            snap.tempCelsius >= 40f || (snap.batteryPct in 1..20 && !snap.charging) -> "ahorro"
            ramNorm > 0.85f -> "diario"
            snap.charging && snap.tempCelsius <= 37f -> "equilibrado"
            else -> "diario"
        }

        val reason = buildString {
            append("Temp ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C")
            append(" · Bat ${snap.batteryPct}%")
            if (snap.ramTotalMb > 0) append(" · RAM ${(ramNorm * 100).toInt()}%")
            if (snap.storageTotalGb > 0) append(" · Disco ${(diskNorm * 100).toInt()}%")
            latestBenchmark?.let { bench ->
                append(" · CPU bench ${bench.cpuScoreOpsPerSec} op/s")
                append(" · RTT ${bench.networkTcpLatencyMs?.let { "$it ms" } ?: "N/D"}")
            }
            append(" · GPU N/D")
            append(" (aprendizaje: ${weights.samplesSeen} ev. · 👍${weights.helpfulVotes} 👎${weights.unhelpfulVotes})")
        }

        val suggested = when {
            !heavyGuard.allowed -> heavyGuard.reason
            snap.privilegeMode == PrivilegeMode.READ_ONLY_NO_SHIZUKU -> "Autoriza Shizuku UID 2000 para habilitar cambios reales verificables."
            kotlin.math.abs(snap.windowAnimationScale - 0.5f) > 0.05f -> "Ejecutar Todo listo con tu selección (reversible y verificado)"
            else -> null
        }

        return AiInsight(
            score = score,
            recommendedProfileId = recommendedProfile,
            anomalyDetected = anomaly,
            reason = reason,
            suggestedAction = suggested,
            heavyInferenceAllowed = heavyGuard.allowed,
            trendSummary = trend.summary
        )
    }

    /**
     * Online perceptron-style local weight update from P-S-E-V-J outcome feedback.
     */
    fun updateWeightsFromFeedback(
        current: AiNeuralWeights,
        succeeded: Boolean,
        tempCelsius: Float,
        learningRate: Float = 0.03f
    ): AiNeuralWeights {
        val target = if (succeeded) 1f else -1f
        val thermalFactor = ((tempCelsius - 30f) / 15f).coerceIn(0f, 1.5f)
        return current.copy(
            wThermal = (current.wThermal - learningRate * thermalFactor * if (!succeeded) 1f else 0.1f).coerceIn(-1.2f, 0.2f),
            wSuccessFeedback = (current.wSuccessFeedback + learningRate * target * 0.5f).coerceIn(0.05f, 1.2f),
            wRollbackPenalty = (current.wRollbackPenalty + if (!succeeded) -learningRate else learningRate * 0.2f).coerceIn(-1.2f, -0.05f),
            bias = (current.bias + learningRate * target * 0.25f).coerceIn(-0.6f, 0.6f),
            samplesSeen = current.samplesSeen + 1
        )
    }

    /**
     * Explicit user reinforcement: "Esto ayudó" / "No ayudó".
     */
    fun recordUserVote(current: AiNeuralWeights, helpful: Boolean): AiNeuralWeights {
        val delta = if (helpful) 0.05f else -0.05f
        return current.copy(
            wSuccessFeedback = (current.wSuccessFeedback + delta).coerceIn(0.05f, 1.2f),
            bias = (current.bias + delta * 0.4f).coerceIn(-0.6f, 0.6f),
            helpfulVotes = current.helpfulVotes + if (helpful) 1 else 0,
            unhelpfulVotes = current.unhelpfulVotes + if (!helpful) 1 else 0,
            samplesSeen = current.samplesSeen + 1
        )
    }

    fun respondToChat(
        userText: String,
        snap: DeviceSnapshot,
        weights: AiNeuralWeights,
        autonomy: AiAutonomyLevel,
        history: List<SnapshotSample> = emptyList(),
        benchmarkHistory: List<DeviceBenchmarkRecord> = emptyList()
    ): AiChatReply {
        val q = userText.trim().lowercase(Locale.ROOT)
        val insight = evaluate(snap, weights, history, benchmarkHistory)
        val now = Instant.now().toString()
        val msgId = "ai_${UUID.randomUUID().toString().take(8)}"

        return when {
            "tendencia" in q || "drenaje" in q || "disco" in q -> AiChatReply(
                assistantMessage = AiChatMessage(msgId, "assistant", "Tendencias reales locales: ${insight.trendSummary}.", now)
            )
            "todo listo" in q || "optimiz" in q -> {
                val canAct = autonomy != AiAutonomyLevel.SOLO_AVISAR && snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU
                AiChatReply(
                    assistantMessage = AiChatMessage(
                        id = msgId,
                        role = "assistant",
                        text = if (canAct) {
                            "Delegando Todo listo; respetará la escala seleccionada, con reversión y verificación. ${insight.reason}."
                        } else {
                            "Diagnóstico: ${insight.reason}. Autonomía: ${autonomy.label}. Pulsa Todo listo para aplicar tu selección."
                        },
                        timestampIso = now,
                        delegatedAction = if (canAct) "RUN_TODO_LISTO" else null
                    ),
                    delegatedCommand = if (canAct) "RUN_TODO_LISTO" else null
                )
            }
            "jueg" in q || "jugar" in q || "fps" in q -> {
                val canAct = autonomy != AiAutonomyLevel.SOLO_AVISAR
                AiChatReply(
                    assistantMessage = AiChatMessage(
                        id = msgId,
                        role = "assistant",
                        text = "Perfil sugerido: «Jugar» (0.2x). Temp real ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C.",
                        timestampIso = now,
                        delegatedAction = if (canAct) "APPLY_PROFILE:jugar" else null
                    ),
                    delegatedProfileId = if (canAct) "jugar" else null
                )
            }
            "privacidad" in q -> {
                val canAct = autonomy != AiAutonomyLevel.SOLO_AVISAR
                AiChatReply(
                    assistantMessage = AiChatMessage(
                        msgId, "assistant",
                        "Perfil sugerido: «Privacidad» (DNS protegido, menor escaneo Wi-Fi y revisión de permisos).",
                        now, delegatedAction = if (canAct) "APPLY_PROFILE:privacidad" else null
                    ),
                    delegatedProfileId = if (canAct) "privacidad" else null
                )
            }
            "rendimiento" in q -> {
                val canAct = autonomy != AiAutonomyLevel.SOLO_AVISAR
                AiChatReply(
                    assistantMessage = AiChatMessage(
                        msgId, "assistant",
                        "Perfil sugerido: «Rendimiento» (0.2x y respuesta ágil bajo guarda térmica).",
                        now, delegatedAction = if (canAct) "APPLY_PROFILE:rendimiento" else null
                    ),
                    delegatedProfileId = if (canAct) "rendimiento" else null
                )
            }
            "ahorr" in q || "bater" in q -> {
                val canAct = autonomy != AiAutonomyLevel.SOLO_AVISAR
                AiChatReply(
                    assistantMessage = AiChatMessage(
                        msgId, "assistant",
                        "Batería real: ${snap.batteryPct}% (${if (snap.charging) "cargando" else "en descarga"}). ${insight.trendSummary}.",
                        now, delegatedAction = if (canAct) "APPLY_PROFILE:ahorro" else null
                    ),
                    delegatedProfileId = if (canAct) "ahorro" else null
                )
            }
            "temp" in q || "calor" in q || "calient" in q -> AiChatReply(
                assistantMessage = AiChatMessage(
                    msgId, "assistant",
                    "Temp real: ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C (${snap.thermalStatusLabel}). " +
                        if (!insight.heavyInferenceAllowed) "Inferencia pesada y fstrim en pausa (>38 °C)."
                        else "Zona normal (≤38 °C).",
                    now
                )
            )
            else -> AiChatReply(
                assistantMessage = AiChatMessage(
                    msgId, "assistant",
                    "Índice local (${insight.score}/100): ${insight.reason}. Tendencias: ${insight.trendSummary}. " +
                        "Puedes pedirme: «optimiza», «tendencia», «perfil privacidad», «perfil rendimiento» o «temperatura».",
                    now
                )
            )
        }
    }
}
