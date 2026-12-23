package com.atlascore.android.core.automation

import com.atlascore.android.core.model.ContextualRule
import com.atlascore.android.core.model.ContextualTriggerKind

data class ContextualActionPlan(
    val ruleId: String,
    val description: String,
    val profileId: String? = null,
    val aotCompileCommand: String? = null
)

/**
 * Pure Kotlin evaluator for contextual automation rules (power connected/disconnected
 * and Auto-AOT speed-profile compilation on PACKAGE_REPLACED).
 */
object ContextualAutomationEngine {

    fun evaluate(
        trigger: ContextualTriggerKind,
        rules: List<ContextualRule>,
        updatedPackageName: String? = null,
        trackedGamePackages: Set<String> = emptySet()
    ): List<ContextualActionPlan> {
        val plans = mutableListOf<ContextualActionPlan>()
        for (rule in rules) {
            if (!rule.enabled || rule.trigger != trigger) continue
            when (trigger) {
                ContextualTriggerKind.POWER_CONNECTED,
                ContextualTriggerKind.POWER_DISCONNECTED -> {
                    val profile = rule.actionProfileId
                    if (!profile.isNullOrBlank()) {
                        plans += ContextualActionPlan(
                            ruleId = rule.id,
                            description = "${rule.name} → perfil «$profile»",
                            profileId = profile
                        )
                    }
                }
                ContextualTriggerKind.PACKAGE_REPLACED -> {
                    val pkg = updatedPackageName?.trim().orEmpty()
                    if (rule.autoAotSpeedProfile && pkg.isNotEmpty() && pkg in trackedGamePackages) {
                        plans += ContextualActionPlan(
                            ruleId = rule.id,
                            description = "Auto-AOT para juego actualizado: $pkg",
                            aotCompileCommand = "cmd package compile -m speed-profile -f $pkg"
                        )
                    }
                }
            }
        }
        return plans
    }
}
