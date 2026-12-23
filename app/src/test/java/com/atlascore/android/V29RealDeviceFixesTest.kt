package com.atlascore.android

import com.atlascore.android.core.model.AnimationScale
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.GameSessionSnapshot
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.system.EffectVerifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V29RealDeviceFixesTest {

    private val executor = AllowlistExecutor()

    @Test
    fun granularAnimationScaleTransitionsToPersonalizadoWithoutClobberingPresets() {
        // Granular scale tweak (targetProfileId = null) -> "personalizado"
        assertEquals("personalizado", AtlasDefaults.resolveProfileIdForGranularScale(null))
        // Explicit profile application keeps target profile
        assertEquals("trabajo", AtlasDefaults.resolveProfileIdForGranularScale("trabajo"))
        assertEquals("noche", AtlasDefaults.resolveProfileIdForGranularScale("noche"))

        val state = AtlasPersistedState(
            activeProfileId = "personalizado",
            preferredAnimationScale = AnimationScale.X01
        )
        assertEquals(AnimationScale.X01, AtlasDefaults.resolveTodoListoTarget(state))
    }

    @Test
    fun allowlistV29ValidatesNoRootOptimizationsAndRejectsUnsafeInputs() {
        val al = AtlasDefaults.factoryAllowlist
        val bl = AtlasDefaults.factoryBlacklist

        assertTrue(
            executor.validate(
                command = "cmd game set --mode 2 --fps 90 --downscale 0.85 com.activision.callofduty.shooter",
                allowlist = al,
                blacklist = bl
            ).allowed
        )
        assertFalse(
            executor.validate(
                command = "cmd game set --mode performance --fps 90 --downscale 0.85 com.activision.callofduty.shooter",
                allowlist = al,
                blacklist = bl
            ).allowed
        )
        assertFalse(
            executor.validate(
                command = "cmd game set --mode 2 --fps 240 --downscale 0.85 com.activision.callofduty.shooter",
                allowlist = al,
                blacklist = bl
            ).allowed
        )
        assertFalse(
            executor.validate(
                command = "cmd game set --mode 2 --fps 90 com.android.systemui",
                allowlist = al,
                blacklist = bl
            ).allowed
        )

        assertTrue(executor.validate("dumpsys game", al, bl).allowed)
        assertTrue(executor.validate("dumpsys gfxinfo com.activision.callofduty.shooter framestats", al, bl).allowed)
        assertTrue(executor.validate("cmd package bg-dexopt-job", al, bl).allowed)
        assertTrue(executor.validate("pm list packages", al, bl).allowed)
        assertTrue(executor.validate("pm list packages -3", al, bl).allowed)

        assertTrue(executor.validate("wm size 720x1600", al, bl).allowed)
        assertTrue(executor.validate("wm size reset", al, bl).allowed)
        assertFalse(executor.validate("wm size 100x200", al, bl).allowed)

        assertTrue(executor.validate("cmd power set-fixed-performance-mode-enabled true", al, bl).allowed)
        assertFalse(executor.validate("cmd power set-fixed-performance-mode-enabled maybe", al, bl).allowed)

        assertTrue(executor.validate("settings put global cached_apps_freezer enabled", al, bl).allowed)
        assertTrue(executor.validate("settings put global low_power 1", al, bl).allowed)
        assertTrue(executor.validate("pm trim-caches 256M internal", al, bl).allowed)
        assertTrue(executor.validate("cmd notification set_dnd priority", al, bl).allowed)
        assertTrue(executor.validate("dumpsys deviceidle whitelist +com.whatsapp", al, bl).allowed)
        assertTrue(executor.validate("cmd netpolicy add restrict-background-blacklist 10240", al, bl).allowed)
        assertFalse(executor.validate("cmd netpolicy add restrict-background-blacklist 1000", al, bl).allowed)
    }

    @Test
    fun effectVerifierV29ParsesGfxFramestatsGameOverlayWmSizeAndFreezer() {
        val gfxRaw = """
            Applications Graphics Acceleration Info:
            Total frames rendered: 1200
            Janky frames: 36 (3.00%)
            90th percentile: 11ms
            95th percentile: 15ms
        """.trimIndent()
        val gfx = EffectVerifier.parseGfxInfoFramestats("com.activision.callofduty.shooter", gfxRaw)
        assertEquals(1200, gfx.totalFrames)
        assertEquals(36, gfx.jankyFrames)
        assertEquals(11, gfx.percentile90Ms)
        assertEquals(15, gfx.percentile95Ms)

        val overlayOk = EffectVerifier.verifyGameOverlay(
            packageName = "com.activision.callofduty.shooter",
            targetFps = 90,
            downscale = "0.85",
            dumpsysGameOut = "GameManagerService: com.activision.callofduty.shooter mode=2 downscaleFactor=0.85 fps=90"
        )
        assertTrue(overlayOk.ok)

        val overlayMissing = EffectVerifier.verifyGameOverlay(
            packageName = "com.activision.callofduty.shooter",
            targetFps = 90,
            downscale = "0.85",
            dumpsysGameOut = "No interventions registered"
        )
        assertFalse(overlayMissing.ok)

        assertEquals(
            "Override: 720x1600 (Física: 1080x2400)",
            EffectVerifier.parseWmSizeSummary("Physical size: 1080x2400\nOverride size: 720x1600")
        )
        assertTrue(EffectVerifier.verifyCachedAppsFreezer("enabled", "enabled\n").ok)
        assertFalse(EffectVerifier.verifyCachedAppsFreezer("enabled", "disabled").ok)
    }

    @Test
    fun schemaV29AndGameSessionSnapshotDefaultsAreConsistent() {
        val state = AtlasPersistedState()
        assertEquals(29, state.schemaVersion)
        assertEquals("GENESIS_ATLAS_CORE_V2_9", AtlasDefaults.GENESIS_HASH)
        assertNull(state.activeGameSession)
        assertEquals(6, AtlasDefaults.parityMatrixV29.size)

        val session = GameSessionSnapshot(active = true, packageName = "com.example.game")
        assertTrue(session.active)
        assertEquals("1.0", session.prevAnimationScale)
    }
}
