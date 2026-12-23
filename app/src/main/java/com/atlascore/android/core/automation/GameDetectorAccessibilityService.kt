package com.atlascore.android.core.automation

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Privacy-first Zero-Touch game detector (`canRetrieveWindowContent = false`).
 * Reacts exclusively to TYPE_WINDOW_STATE_CHANGED package names and filters SystemUI,
 * keyboards, and transient dialogs to avoid false rollbacks during gameplay.
 */
class GameDetectorAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var coordinator: ApexSessionCoordinator

    @Volatile
    private var lastDetectedPackage: String? = null

    @Volatile
    private var activeTransitionJob: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        coordinator = ApexSessionCoordinator(applicationContext)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString()?.trim().orEmpty()
        if (ApexSessionCoordinator.shouldIgnoreForegroundPackage(pkg)) return
        if (pkg == lastDetectedPackage) return
        lastDetectedPackage = pkg

        activeTransitionJob?.cancel()
        activeTransitionJob = serviceScope.launch {
            if (!::coordinator.isInitialized) {
                coordinator = ApexSessionCoordinator(applicationContext)
            }
            coordinator.onForegroundPackageChanged(pkg)
        }
    }

    override fun onInterrupt() {
        // No-op: never inspects window content or accessibility hierarchy.
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
