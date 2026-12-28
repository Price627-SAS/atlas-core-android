package com.atlascore.android

import com.atlascore.android.core.automation.BootDisplaySafetyDecision
import com.atlascore.android.core.automation.BootPersistenceReapplicator
import com.atlascore.android.core.network.GameFirewallVpnService
import com.atlascore.android.core.security.CommandExecutionResult
import com.atlascore.android.core.system.AtlasRamBooster
import com.atlascore.android.core.system.RamCleanLevel
import com.atlascore.android.core.system.ShizukuBridge
import com.atlascore.android.core.system.ShizukuPermissionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P1 pure JVM unit tests:
 * 1) ShizukuBridge DENIED handling: no silent fallback, no retry loops, manual re-request allowed.
 * 2) AtlasRamBooster confirmation gate: NO level closes processes without explicit user confirmation.
 * 3) BootPersistenceReapplicator Safe-Guard decision consistency.
 * 4) GameFirewallVpnService dual-stack fd00:4154::2/128 alignment.
 */
class P1StabilityAndGuardsTest {

    @Test
    fun shizukuPermissionState_resolvesDeniedAndPreV11Honestly() {
        assertEquals(
            ShizukuPermissionState.BINDER_OFFLINE,
            ShizukuBridge.resolvePermissionState(false, false, false, false, null)
        )
        assertEquals(
            ShizukuPermissionState.ERROR,
            ShizukuBridge.resolvePermissionState(false, false, false, false, "SecurityException")
        )
        assertEquals(
            ShizukuPermissionState.PRE_V11_UNSUPPORTED,
            ShizukuBridge.resolvePermissionState(true, true, false, false, null)
        )
        assertEquals(
            ShizukuPermissionState.DENIED,
            ShizukuBridge.resolvePermissionState(true, false, false, true, null)
        )
        assertEquals(
            ShizukuPermissionState.NEEDS_AUTHORIZATION,
            ShizukuBridge.resolvePermissionState(true, false, false, false, null)
        )
        assertEquals(
            ShizukuPermissionState.READY,
            ShizukuBridge.resolvePermissionState(true, false, true, true, null)
        )
    }

    @Test
    fun shizuku_neverFallsBackOrLoopsAfterDenied() {
        assertFalse(ShizukuBridge.canAttemptPermissionRequest(ShizukuPermissionState.DENIED, manualUserAction = false))
        assertTrue(ShizukuBridge.canAttemptPermissionRequest(ShizukuPermissionState.DENIED, manualUserAction = true))
        assertFalse(ShizukuBridge.canAttemptPermissionRequest(ShizukuPermissionState.BINDER_OFFLINE, manualUserAction = true))
        assertFalse(ShizukuBridge.canAttemptPermissionRequest(ShizukuPermissionState.PRE_V11_UNSUPPORTED, manualUserAction = true))

        val deniedResult = CommandExecutionResult(exitCode = -1, stdout = "", stderr = "Permission denied by user")
        assertFalse(ShizukuBridge.shouldFallbackFromUserService(deniedResult, permissionDenied = false))
        assertFalse(ShizukuBridge.shouldFallbackFromUserService(userServiceResult = null, permissionDenied = true))

        val okResult = CommandExecutionResult(exitCode = 0, stdout = "ok", stderr = "")
        assertFalse(ShizukuBridge.shouldFallbackFromUserService(okResult, permissionDenied = false))

        val nonPermissionCrash = CommandExecutionResult(exitCode = 1, stdout = "", stderr = "DeadObjectException")
        assertTrue(ShizukuBridge.shouldFallbackFromUserService(nonPermissionCrash, permissionDenied = false))
        assertTrue(ShizukuBridge.isPermissionDeniedMessage("java.lang.SecurityException: not granted"))
    }

    @Test
    fun boostConfirmationGate_blocksAllLevelsWithoutExplicitConfirmation() {
        assertNotNull(
            AtlasRamBooster.evaluateBoostConfirmationGate(
                level = RamCleanLevel.SUAVE,
                userConfirmed = false,
                doubleConfirmed = false
            )
        )
        assertNotNull(
            AtlasRamBooster.evaluateBoostConfirmationGate(
                level = RamCleanLevel.FUERTE,
                userConfirmed = false,
                doubleConfirmed = false
            )
        )
        assertNotNull(
            AtlasRamBooster.evaluateBoostConfirmationGate(
                level = RamCleanLevel.MAXIMA,
                userConfirmed = false,
                doubleConfirmed = false
            )
        )
        assertNotNull(
            AtlasRamBooster.evaluateBoostConfirmationGate(
                level = RamCleanLevel.MAXIMA,
                userConfirmed = true,
                doubleConfirmed = false
            )
        )

        assertNull(
            AtlasRamBooster.evaluateBoostConfirmationGate(
                level = RamCleanLevel.SUAVE,
                userConfirmed = true,
                doubleConfirmed = false
            )
        )
        assertNull(
            AtlasRamBooster.evaluateBoostConfirmationGate(
                level = RamCleanLevel.FUERTE,
                userConfirmed = true,
                doubleConfirmed = false
            )
        )
        assertNull(
            AtlasRamBooster.evaluateBoostConfirmationGate(
                level = RamCleanLevel.MAXIMA,
                userConfirmed = true,
                doubleConfirmed = true
            )
        )
    }

    @Test
    fun bootDisplaySafeGuard_armsOrRollsBackConsistently() {
        assertEquals(
            BootDisplaySafetyDecision.NO_OVERRIDE_SAVED,
            BootPersistenceReapplicator.evaluateBootDisplaySafety(
                hasResolutionOverride = false,
                hasDpiOverride = false,
                canUseShizuku = true,
                previousAttemptUnconfirmed = false
            )
        )
        assertEquals(
            BootDisplaySafetyDecision.ROLLBACK_PREVIOUS_UNCONFIRMED,
            BootPersistenceReapplicator.evaluateBootDisplaySafety(
                hasResolutionOverride = true,
                hasDpiOverride = true,
                canUseShizuku = true,
                previousAttemptUnconfirmed = true
            )
        )
        assertEquals(
            BootDisplaySafetyDecision.APPLY_WITH_SAFEGUARD,
            BootPersistenceReapplicator.evaluateBootDisplaySafety(
                hasResolutionOverride = false,
                hasDpiOverride = true,
                canUseShizuku = true,
                previousAttemptUnconfirmed = false
            )
        )
    }

    @Test
    fun firewallDualStack_matchesFd00_4154AddressAndRoutes() {
        val plan = GameFirewallVpnService.buildRoutePlan(includeIpv6 = true)
        assertTrue(plan.dualStack)
        assertEquals("10.0.0.2", plan.ipv4Address)
        assertEquals(32, plan.ipv4Prefix)
        assertEquals("0.0.0.0", plan.ipv4Route)
        assertEquals("fd00:4154::2", plan.ipv6Address)
        assertEquals(128, plan.ipv6Prefix)
        assertEquals("::", plan.ipv6Route)
        assertEquals(0, plan.ipv6RoutePrefix)
        assertEquals("fd00:4154::1", plan.ipv6Dns)
    }
}
