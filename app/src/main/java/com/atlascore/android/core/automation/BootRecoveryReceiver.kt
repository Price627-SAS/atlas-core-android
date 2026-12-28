package com.atlascore.android.core.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Reapplies persistent Atlas Core user settings (resolution, DPI, smallestWidth,
 * theme, launcher icon, UI scale, active profile and active modules) after device
 * reboot or app update without resetting user preferences.
 */
class BootRecoveryReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8_500L) {
                    BootPersistenceReapplicator.reapplyAll(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
