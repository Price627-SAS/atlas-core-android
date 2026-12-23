package com.atlascore.android.core.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.atlascore.android.core.data.AtlasRepository
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.ContextualTriggerKind
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.system.ShizukuBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Handles ACTION_POWER_CONNECTED, ACTION_POWER_DISCONNECTED, and ACTION_PACKAGE_REPLACED
 * strictly gated by ContextualAutomationEngine + AllowlistExecutor.
 */
class ContextualAutomationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val trigger = when (action) {
            Intent.ACTION_POWER_CONNECTED -> ContextualTriggerKind.POWER_CONNECTED
            Intent.ACTION_POWER_DISCONNECTED -> ContextualTriggerKind.POWER_DISCONNECTED
            Intent.ACTION_PACKAGE_REPLACED -> ContextualTriggerKind.PACKAGE_REPLACED
            else -> return
        }
        val pkgName = intent.data?.schemeSpecificPart
        val pending = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val repo = AtlasRepository(context.applicationContext)
                val state = repo.stateFlow.first()
                if (state.automationsPaused) return@launch

                val trackedGames = state.games.map { it.packageName }.toSet()
                val plans = ContextualAutomationEngine.evaluate(
                    trigger = trigger,
                    rules = state.contextualRules,
                    updatedPackageName = pkgName,
                    trackedGamePackages = trackedGames
                )
                if (plans.isEmpty()) return@launch

                val executor = AllowlistExecutor()
                val bridge = ShizukuBridge()

                for (plan in plans) {
                    val aotCmd = plan.aotCompileCommand
                    if (aotCmd != null) {
                        val check = executor.validate(
                            command = aotCmd,
                            allowlist = state.allowlist,
                            blacklist = state.blacklist
                        )
                        if (check.allowed) {
                            val argv = check.normalizedCommand.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
                            if (argv.isNotEmpty()) {
                                bridge.executeViaUserServiceOrShell(argv, timeoutSeconds = 60L)
                            }
                        }
                    } else if (plan.profileId != null) {
                        val profile = (AtlasDefaults.builtInProfiles + state.customProfiles)
                            .firstOrNull { it.id == plan.profileId }
                        if (profile != null) {
                            repo.update { it.copy(activeProfileId = profile.id) }
                        }
                    }
                }
            } catch (_: Exception) {
                // Safe non-crashing background automation receiver
            } finally {
                pending.finish()
            }
        }
    }
}
