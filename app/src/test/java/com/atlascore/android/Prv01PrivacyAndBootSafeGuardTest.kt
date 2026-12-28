package com.atlascore.android

import com.atlascore.android.core.automation.BootDisplaySafetyDecision
import com.atlascore.android.core.automation.BootPersistenceReapplicator
import com.atlascore.android.core.model.OnlineAiConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * PRV-01 unit tests:
 * - Boot Safe-Guard never modifies display when no override is saved
 * - Boot Safe-Guard waits honestly when Shizuku is unavailable
 * - Boot Safe-Guard rolls back when a previous boot attempt was left unconfirmed
 * - Boot Safe-Guard arms confirmation window when applying saved overrides
 * - Offline-only configuration carries zero external AI URLs or stored API keys
 */
class Prv01PrivacyAndBootSafeGuardTest {

    @Test
    fun bootDisplaySafety_doesNotTouchWhenNoOverrideSaved() {
        val decision = BootPersistenceReapplicator.evaluateBootDisplaySafety(
            hasResolutionOverride = false,
            hasDpiOverride = false,
            canUseShizuku = true,
            previousAttemptUnconfirmed = false
        )
        assertEquals(BootDisplaySafetyDecision.NO_OVERRIDE_SAVED, decision)
    }

    @Test
    fun bootDisplaySafety_waitsHonestlyWhenShizukuUnavailable() {
        val decision = BootPersistenceReapplicator.evaluateBootDisplaySafety(
            hasResolutionOverride = true,
            hasDpiOverride = true,
            canUseShizuku = false,
            previousAttemptUnconfirmed = false
        )
        assertEquals(BootDisplaySafetyDecision.PENDING_PRIVILEGE, decision)
    }

    @Test
    fun bootDisplaySafety_rollsBackWhenPreviousAttemptWasUnconfirmed() {
        val decision = BootPersistenceReapplicator.evaluateBootDisplaySafety(
            hasResolutionOverride = true,
            hasDpiOverride = false,
            canUseShizuku = true,
            previousAttemptUnconfirmed = true
        )
        assertEquals(BootDisplaySafetyDecision.ROLLBACK_PREVIOUS_UNCONFIRMED, decision)
    }

    @Test
    fun bootDisplaySafety_appliesWithSafeGuardWhenCleanAndPrivileged() {
        val decision = BootPersistenceReapplicator.evaluateBootDisplaySafety(
            hasResolutionOverride = true,
            hasDpiOverride = true,
            canUseShizuku = true,
            previousAttemptUnconfirmed = false
        )
        assertEquals(BootDisplaySafetyDecision.APPLY_WITH_SAFEGUARD, decision)
    }

    @Test
    fun onlineAiConfigDefaults_areStrictlyOfflineWithNoEndpointsOrKeys() {
        val cfg = OnlineAiConfig()
        assertEquals("", cfg.endpointHint)
        assertEquals("", cfg.customBaseUrl)
        assertFalse(cfg.enableWebSearchGrounding)
        assertFalse(cfg.keyConfiguredInKeystore)
        assertFalse(cfg.sendDeviceSummary)
    }
}
