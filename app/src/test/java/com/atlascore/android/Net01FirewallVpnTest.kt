package com.atlascore.android

import com.atlascore.android.core.network.FirewallCommandAction
import com.atlascore.android.core.network.FirewallProtectionState
import com.atlascore.android.core.network.GameFirewallVpnService
import com.atlascore.android.core.network.PersistedFirewallConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * NET-01 unit tests for GameFirewallVpnService pure logic:
 * - dual-stack IPv4 + IPv6 route and DNS plan construction
 * - package sanitization excluding active game and protected packages
 * - null intent (START_STICKY restart) recovery and honest stop when unconfigured/revoked
 * - idempotent start/stop transitions
 * - honest status copy (never claiming full protection on IPv4-only leak risk)
 */
class Net01FirewallVpnTest {

    @Test
    fun buildRoutePlan_dualStackIncludesIpv4Ipv6AndCoherentDns() {
        val dual = GameFirewallVpnService.buildRoutePlan(includeIpv6 = true)
        assertTrue(dual.dualStack)
        assertEquals("10.0.0.2", dual.ipv4Address)
        assertEquals(32, dual.ipv4Prefix)
        assertEquals("0.0.0.0", dual.ipv4Route)
        assertEquals(0, dual.ipv4RoutePrefix)
        assertEquals("10.0.0.1", dual.ipv4Dns)
        assertEquals("fd00:0:0:1::2", dual.ipv6Address)
        assertEquals(128, dual.ipv6Prefix)
        assertEquals("::", dual.ipv6Route)
        assertEquals(0, dual.ipv6RoutePrefix)
        assertEquals("fd00:0:0:1::1", dual.ipv6Dns)

        val v4Only = GameFirewallVpnService.buildRoutePlan(includeIpv6 = false)
        assertFalse(v4Only.dualStack)
        assertEquals("0.0.0.0", v4Only.ipv4Route)
        assertNull(v4Only.ipv6Address)
        assertNull(v4Only.ipv6Route)
        assertNull(v4Only.ipv6Dns)
    }

    @Test
    fun sanitizeBlockedPackages_excludesGameProtectedAndInvalidEntries() {
        val result = GameFirewallVpnService.sanitizeBlockedPackages(
            rawPackages = listOf(
                "com.example.social",
                "com.example.social",
                " com.example.news ",
                "com.atlascore.android",
                "com.atlascore.android.debug",
                "moe.shizuku.privileged.api",
                "com.android.systemui",
                "com.active.game",
                "invalid",
                ""
            ),
            activeGamePackage = "com.active.game"
        )
        assertEquals(listOf("com.example.news", "com.example.social"), result)
    }

    @Test
    fun resolveStartCommand_nullIntentRestoresSavedConfigOrStopsHonestly() {
        val saved = PersistedFirewallConfig(
            enabled = true,
            blockedPackages = listOf("com.example.b", "com.example.a"),
            activeGamePackage = "com.active.game"
        )

        val restore = GameFirewallVpnService.resolveStartCommand(
            intentAction = null,
            intentHasData = false,
            rawPackages = emptyList(),
            activeGamePackage = null,
            currentlyRunning = false,
            currentPackages = emptyList(),
            currentActiveGame = null,
            persistedConfig = saved,
            vpnPermissionGranted = true
        )
        assertEquals(FirewallCommandAction.START_OR_UPDATE, restore.action)
        assertTrue(restore.sticky)
        assertEquals(listOf("com.example.a", "com.example.b"), restore.effectivePackages)
        assertEquals("com.active.game", restore.effectiveActiveGame)

        val revoked = GameFirewallVpnService.resolveStartCommand(
            intentAction = null,
            intentHasData = false,
            rawPackages = emptyList(),
            activeGamePackage = null,
            currentlyRunning = false,
            currentPackages = emptyList(),
            currentActiveGame = null,
            persistedConfig = saved,
            vpnPermissionGranted = false
        )
        assertEquals(FirewallCommandAction.STOP_NO_VALID_CONFIG, revoked.action)
        assertFalse(revoked.sticky)

        val noSaved = GameFirewallVpnService.resolveStartCommand(
            intentAction = null,
            intentHasData = false,
            rawPackages = emptyList(),
            activeGamePackage = null,
            currentlyRunning = false,
            currentPackages = emptyList(),
            currentActiveGame = null,
            persistedConfig = null,
            vpnPermissionGranted = true
        )
        assertEquals(FirewallCommandAction.STOP_NO_VALID_CONFIG, noSaved.action)
        assertFalse(noSaved.sticky)
    }

    @Test
    fun resolveStartCommand_startAndStopAreIdempotent() {
        val sameStart = GameFirewallVpnService.resolveStartCommand(
            intentAction = GameFirewallVpnService.ACTION_START,
            intentHasData = true,
            rawPackages = listOf("com.example.b", "com.example.a"),
            activeGamePackage = "com.active.game",
            currentlyRunning = true,
            currentPackages = listOf("com.example.a", "com.example.b"),
            currentActiveGame = "com.active.game",
            persistedConfig = null,
            vpnPermissionGranted = true
        )
        assertEquals(FirewallCommandAction.KEEP_CURRENT_IDEMPOTENT, sameStart.action)
        assertTrue(sameStart.sticky)

        val updatedStart = GameFirewallVpnService.resolveStartCommand(
            intentAction = GameFirewallVpnService.ACTION_START,
            intentHasData = true,
            rawPackages = listOf("com.example.a", "com.example.c"),
            activeGamePackage = "com.active.game",
            currentlyRunning = true,
            currentPackages = listOf("com.example.a", "com.example.b"),
            currentActiveGame = "com.active.game",
            persistedConfig = null,
            vpnPermissionGranted = true
        )
        assertEquals(FirewallCommandAction.START_OR_UPDATE, updatedStart.action)
        assertTrue(updatedStart.sticky)

        val stopWhileStopped = GameFirewallVpnService.resolveStartCommand(
            intentAction = GameFirewallVpnService.ACTION_STOP,
            intentHasData = false,
            rawPackages = emptyList(),
            activeGamePackage = null,
            currentlyRunning = false,
            currentPackages = emptyList(),
            currentActiveGame = null,
            persistedConfig = null,
            vpnPermissionGranted = true
        )
        assertEquals(FirewallCommandAction.STOP_IDEMPOTENT, stopWhileStopped.action)
        assertFalse(stopWhileStopped.sticky)

        val stopWhileRunning = GameFirewallVpnService.resolveStartCommand(
            intentAction = GameFirewallVpnService.ACTION_STOP,
            intentHasData = false,
            rawPackages = emptyList(),
            activeGamePackage = null,
            currentlyRunning = true,
            currentPackages = listOf("com.example.a"),
            currentActiveGame = null,
            persistedConfig = null,
            vpnPermissionGranted = true
        )
        assertEquals(FirewallCommandAction.STOP_IDEMPOTENT, stopWhileRunning.action)
        assertFalse(stopWhileRunning.sticky)
    }

    @Test
    fun honestStatusMessage_neverClaimsProtectedOnIpv4OnlyLeakRisk() {
        val dualMsg = GameFirewallVpnService.honestStatusMessage(
            FirewallProtectionState.ACTIVE_DUAL_STACK,
            blockedCount = 2,
            isBeginner = true
        )
        assertTrue(dualMsg.contains("IPv4 e IPv6", ignoreCase = true))

        val leakMsg = GameFirewallVpnService.honestStatusMessage(
            FirewallProtectionState.ACTIVE_IPV4_ONLY_LEAK_RISK,
            blockedCount = 2,
            isBeginner = true
        )
        assertTrue(leakMsg.contains("fuga", ignoreCase = true))
        assertTrue(leakMsg.contains("parcial", ignoreCase = true))
        assertFalse(leakMsg.contains("cubiertos", ignoreCase = true))

        val failedMsg = GameFirewallVpnService.honestStatusMessage(
            FirewallProtectionState.FAILED,
            blockedCount = 2,
            isBeginner = true
        )
        assertNotNull(failedMsg)
        assertTrue(failedMsg.contains("no hay bloqueo", ignoreCase = true))
    }
}
