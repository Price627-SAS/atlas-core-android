package com.atlascore.android.core.ai

import com.atlascore.android.core.model.AiAutonomyLevel
import com.atlascore.android.core.model.AiChatMessage
import com.atlascore.android.core.model.AiNeuralWeights
import com.atlascore.android.core.model.DeviceSnapshot
import com.atlascore.android.core.model.PrivilegeMode
import java.time.Instant
import java.util.Locale
import java.util.UUID
import kotlin.math.exp

data class AiInsight(
    val score: Int,
    val recommendedProfileId: String,
    val anomalyDetected: Boolean,
    val reason: String,
    val suggestedAction: String?
)

data class AiChatReply(
    val assistantMessage: AiChatMessage,
    val delegatedCommand: String? = null,
    val delegatedProfileId: String? = null
)

/**
 * Pure Kotlin lightweight on-device neural engine.
 * Zero API keys, zero network calls, zero personal data.
 * Learns dynamically from P-S-E-V-J feedback outcomes and device snapshots.
 */
object LocalAiEngine {

    private fun sigmoid(x: Double): Double = 1.0 / (1.0 + exp(-x))

    fun evaluate(snap: DeviceSnapshot, weights: AiNeuralWeights): AiInsight {
        val thermalNorm = ((snap.tempCelsius - 30f) / 15f).coerceIn(0f, 1.5f)
        val batteryNorm = (snap.batteryPct / 100f).coerceIn(0f, 1f)
        val ramNorm = if (snap.ramTotalMb > 0) (snap.ramUsedMb.toFloat() / snap.ramTotalMb.toFloat()).coerceIn(0f, 1f) else 0.5f
        val diskNorm = if (snap.storageTotalGb > 0) (snap.storageUsedGb.toFloat() / snap.storageTotalGb.toFloat()).coerceIn(0f, 1f) else 0.5f

        val logit = weights.bias +
            weights.wThermal * thermalNorm +
            weights.wBattery * batteryNorm +
            weights.wRamPressure * ramNorm +
            weights.wStoragePressure * diskNorm +
            (if (weights.samplesSeen > 0) 0.1f * weights.wSuccessFeedback else 0f)

        val score = (sigmoid(logit.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        val anomaly = snap.tempCelsius >= 41.5f || ramNorm > 0.90f || diskNorm > 0.92f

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
            append(" (aprendizaje local: ${weights.samplesSeen} eventos)")
        }

        val suggested = when {
            snap.tempCelsius >= 42f -> "Guarda térmica activa: conviene esperar antes de escribir ajustes."
            snap.privilegeMode == PrivilegeMode.READ_ONLY_NO_SHIZUKU -> "Autoriza Shizuku UID 2000 para habilitar cambios reales verificables."
            kotlin.math.abs(snap.windowAnimationScale - 0.5f) > 0.05f -> "Ejecutar Todo listo (0.5x reversible)"
            else -> null
        }

        return AiInsight(
            score = score,
            recommendedProfileId = recommendedProfile,
            anomalyDetected = anomaly,
            reason = reason,
            suggestedAction = suggested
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

    fun respondToChat(
        userText: String,
        snap: DeviceSnapshot,
        weights: AiNeuralWeights,
        autonomy: AiAutonomyLevel
    ): AiChatReply {
        val q = userText.trim().lowercase(Locale.ROOT)
        val insight = evaluate(snap, weights)
        val now = Instant.now().toString()
        val msgId = "ai_${UUID.randomUUID().toString().take(8)}"

        return when {
            "todo listo" in q || "optimiz" in q -> {
                val canAct = autonomy != AiAutonomyLevel.SOLO_AVISAR && snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU
                AiChatReply(
                    assistantMessage = AiChatMessage(
                        id = msgId,
                        role = "assistant",
                        text = if (canAct) {
                            "Delegando Todo listo (0.5x seguro, reversible y verificado). Diagnóstico: ${insight.reason}."
                        } else {
                            "Diagnóstico: ${insight.reason}. Autonomía actual: ${autonomy.label}. " +
                                "Pulsa Todo listo para aplicar 0.5x con snapshot y verificación."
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
                        text = "Perfil recomendado para jugar: «Jugar» (animaciones 0.2x). " +
                            "Temperatura actual ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C. " +
                            if (snap.tempCelsius >= 40f) "Precaución térmica: prioriza estabilidad." else "Rango térmico apto.",
                        timestampIso = now,
                        delegatedAction = if (canAct) "APPLY_PROFILE:jugar" else null
                    ),
                    delegatedProfileId = if (canAct) "jugar" else null
                )
            }
            "ahorr" in q || "bater" in q -> {
                val canAct = autonomy != AiAutonomyLevel.SOLO_AVISAR
                AiChatReply(
                    assistantMessage = AiChatMessage(
                        id = msgId,
                        role = "assistant",
                        text = "Batería real: ${snap.batteryPct}% (${if (snap.charging) "cargando" else "en descarga"}). " +
                            "Recomiendo perfil «Ahorro» (0.1x y límite de escaneo Wi-Fi).",
                        timestampIso = now,
                        delegatedAction = if (canAct) "APPLY_PROFILE:ahorro" else null
                    ),
                    delegatedProfileId = if (canAct) "ahorro" else null
                )
            }
            "temp" in q || "calor" in q || "calient" in q -> {
                AiChatReply(
                    assistantMessage = AiChatMessage(
                        id = msgId,
                        role = "assistant",
                        text = "Temperatura real: ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C (${snap.thermalStatusLabel}). " +
                            if (snap.tempCelsius >= 42f) "Zona crítica: escrituras bloqueadas por seguridad."
                            else if (snap.tempCelsius > 38f) "Zona precaución: fstrim bloqueado hasta ≤38 °C."
                            else "Zona normal: seguro para ajustes verificables.",
                        timestampIso = now
                    )
                )
            }
            "shizuku" in q || "permiso" in q -> {
                AiChatReply(
                    assistantMessage = AiChatMessage(
                        id = msgId,
                        role = "assistant",
                        text = "Modo actual: ${snap.privilegeMode}. " +
                            if (snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) "Shizuku UID 2000 activo y listo para comandos de Lista Blanca."
                            else "Sin Shizuku autorizado: funciones de escritura global quedan en solo lectura honesta.",
                        timestampIso = now
                    )
                )
            }
            else -> {
                AiChatReply(
                    assistantMessage = AiChatMessage(
                        id = msgId,
                        role = "assistant",
                        text = "Estado neuronal local (${insight.score}/100): ${insight.reason}. " +
                            "Perfil sugerido: «${insight.recommendedProfileId}». " +
                            "Puedes pedirme: «optimiza», «perfil jugar», «ahorro batería», «temperatura» o «shizuku».",
                        timestampIso = now
                    )
                )
            }
        }
    }
}
