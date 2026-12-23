package com.atlascore.android.core.ai

import com.atlascore.android.core.model.AgentAutonomyMode
import com.atlascore.android.core.model.AllowlistRule
import com.atlascore.android.core.model.BlacklistEntry
import com.atlascore.android.core.model.DeviceSnapshot
import com.atlascore.android.core.security.AllowlistExecutor

/**
 * Orchestrates the 3-tier autonomous AI agent (Copiloto Seguro, Piloto Inteligente, Guardian AI)
 * combining offline semantic tool calling with optional cloud LLM guidance.
 */
object ApexAiAgent {

    const val GUARDIAN_LOOP_INTERVAL_MS = 15_000L

    data class AgentDecision(
        val plan: AgentPlan,
        val validationResults: List<AgentToolResult>,
        val shouldAutoExecute: Boolean
    )

    fun evaluateRequest(
        prompt: String,
        snapshot: DeviceSnapshot,
        autonomyMode: AgentAutonomyMode,
        allowlist: List<AllowlistRule>,
        blacklist: List<BlacklistEntry>,
        executor: AllowlistExecutor = AllowlistExecutor()
    ): AgentDecision {
        val plan = OfflineRuleAndLlmEngine.parseIntent(prompt, snapshot)
        val validations = plan.calls.map { call ->
            AgentToolRegistry.validateCall(call, allowlist = allowlist, blacklist = blacklist, executor = executor)
        }
        val allValid = validations.all { it.ok }
        val shouldAuto = when (autonomyMode) {
            AgentAutonomyMode.COPILOTO_SEGURO -> false
            AgentAutonomyMode.PILOTO_INTELIGENTE -> allValid && !plan.requiresUserConfirm && plan.calls.isNotEmpty()
            AgentAutonomyMode.GUARDIAN_AI -> allValid && plan.calls.isNotEmpty()
        }
        return AgentDecision(plan = plan, validationResults = validations, shouldAutoExecute = shouldAuto)
    }

    /**
     * Reactive Guardian AI check invoked every 15s during active game sessions.
     */
    fun evaluateGuardianTick(
        tempCelsius: Float,
        currentFps: Float,
        targetFps: Int
    ): AgentToolCall? {
        return when {
            tempCelsius >= 43.5f -> AgentToolCall(
                toolName = "apply_profile",
                args = mapOf("profileId" to "ahorro"),
                summary = "Guardian AI: temperatura crítica (${tempCelsius} °C), degradando a Ahorro."
            )
            tempCelsius >= 41.0f -> AgentToolCall(
                toolName = "set_refresh_rate",
                args = mapOf("hz" to "60"),
                summary = "Guardian AI: alerta térmica (${tempCelsius} °C), bajando tasa a 60 Hz."
            )
            targetFps >= 90 && currentFps in 1f..42f -> AgentToolCall(
                toolName = "get_device_telemetry",
                args = emptyMap(),
                summary = "Guardian AI: caída sostenida de FPS (${currentFps.toInt()}/$targetFps); evaluando alivio térmico."
            )
            else -> null
        }
    }
}
