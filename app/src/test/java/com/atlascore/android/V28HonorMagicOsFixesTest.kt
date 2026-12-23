package com.atlascore.android

import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.system.EffectVerifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V28HonorMagicOsFixesTest {

    private val executor = AllowlistExecutor()

    @Test
    fun verifyBlurEffectRejectsOemIgnoredOrUnexposedCompositorState() {
        // Setting wrote "1" but compositor still reports blur enabled -> honest failure
        val oemIgnored = EffectVerifier.verifyBlurEffect(
            disableRequested = true,
            settingValueRaw = "1",
            crossWindowBlurEnabledAfter = true
        )
        assertFalse(oemIgnored.ok)
        assertTrue(oemIgnored.detail.contains("Requiere root"))

        // Android <12 / OEM doesn't expose WindowManager.isCrossWindowBlurEnabled -> cannot claim visible OK
        val unexposed = EffectVerifier.verifyBlurEffect(
            disableRequested = true,
            settingValueRaw = "1",
            crossWindowBlurEnabledAfter = null
        )
        assertFalse(unexposed.ok)

        // Setting wrote "1" and compositor confirms blur is disabled -> real OK
        val realOk = EffectVerifier.verifyBlurEffect(
            disableRequested = true,
            settingValueRaw = "1",
            crossWindowBlurEnabledAfter = false
        )
        assertTrue(realOk.ok)

        // Mismatched setting key -> honest failure
        val mismatch = EffectVerifier.verifyBlurEffect(
            disableRequested = true,
            settingValueRaw = "0",
            crossWindowBlurEnabledAfter = false
        )
        assertFalse(mismatch.ok)
    }

    @Test
    fun verifyRefreshRateEffectChecksNumericSettingPanelModesAndLiveDisplayHz() {
        // Float equivalence "120.0" == 120 + matching live refresh rate -> real OK
        val ok = EffectVerifier.verifyRefreshRateEffect(
            targetHz = 120,
            settingValueRaw = "120.0",
            actualDisplayHz = 120.0f,
            supportedModesHz = listOf(60, 90, 120)
        )
        assertTrue(ok.ok)

        // Setting persisted "120" but MagicOS/LTPO keeps display at 60 Hz -> honest failure
        val ignored = EffectVerifier.verifyRefreshRateEffect(
            targetHz = 120,
            settingValueRaw = "120",
            actualDisplayHz = 60.0f,
            supportedModesHz = listOf(60, 120)
        )
        assertFalse(ignored.ok)
        assertTrue(ignored.detail.contains("Ajustes de pantalla"))

        // Requested 90 Hz when panel only supports 60/120 Hz -> honest failure
        val unsupported = EffectVerifier.verifyRefreshRateEffect(
            targetHz = 90,
            settingValueRaw = "90",
            actualDisplayHz = 90.0f,
            supportedModesHz = listOf(60, 120)
        )
        assertFalse(unsupported.ok)
    }

    @Test
    fun verifySystemUiRestartReportsRootRequirementOnExit1OrUnchangedPid() {
        val exit1 = EffectVerifier.verifySystemUiRestart(
            exitCode = 1,
            stderr = "pkill: Operation not permitted",
            pidBefore = "1234",
            pidAfter = "1234",
            oemHint = "Honor/MagicOS bloquea pkill."
        )
        assertFalse(exit1.ok)
        assertTrue(exit1.detail.contains("Requiere root"))
        assertTrue(exit1.detail.contains("Contraer cortina"))

        val samePid = EffectVerifier.verifySystemUiRestart(
            exitCode = 0,
            stderr = "",
            pidBefore = "1234",
            pidAfter = "1234",
            oemHint = "MagicOS"
        )
        assertFalse(samePid.ok)
        assertTrue(samePid.detail.contains("PID sin cambio"))

        val restarted = EffectVerifier.verifySystemUiRestart(
            exitCode = 0,
            stderr = "",
            pidBefore = "1234",
            pidAfter = "5678",
            oemHint = ""
        )
        assertTrue(restarted.ok)
        assertTrue(restarted.detail.contains("1234 → 5678"))
    }

    @Test
    fun allowlistV28EnforcesStrictSelfOnlyWriteSecureGrantAndNonRootCollapse() {
        val al = AtlasDefaults.factoryAllowlist
        val bl = AtlasDefaults.factoryBlacklist

        assertTrue(executor.validate("cmd statusbar collapse", al, bl).allowed)
        assertFalse(executor.validate("cmd statusbar collapse extra", al, bl).allowed)

        assertTrue(executor.validate("settings put system min_refresh_rate 120", al, bl).allowed)
        assertFalse(executor.validate("settings put system min_refresh_rate 240", al, bl).allowed)

        assertTrue(
            executor.validate(
                "pm grant com.atlascore.android android.permission.WRITE_SECURE_SETTINGS",
                al,
                bl
            ).allowed
        )
        assertTrue(
            executor.validate(
                "pm grant com.atlascore.android.debug android.permission.WRITE_SECURE_SETTINGS",
                al,
                bl
            ).allowed
        )
        // Must reject granting to arbitrary packages or unrelated permissions
        assertFalse(
            executor.validate(
                "pm grant com.other.app android.permission.WRITE_SECURE_SETTINGS",
                al,
                bl
            ).allowed
        )
        assertFalse(
            executor.validate(
                "pm grant com.atlascore.android android.permission.READ_SMS",
                al,
                bl
            ).allowed
        )
    }

    @Test
    fun requiresRootLabelsAndSchemaV28AreConsistent() {
        assertNotNull(EffectVerifier.requiresRootNote("cpu_governor"))
        assertNotNull(EffectVerifier.requiresRootNote("zram"))
        assertNotNull(EffectVerifier.requiresRootNote("systemui_pkill_oem"))
        assertNotNull(EffectVerifier.requiresRootNote("blur_oem"))
        assertNull(EffectVerifier.requiresRootNote("wifi_throttle"))

        val state = AtlasPersistedState()
        assertEquals(29, state.schemaVersion)
        assertEquals("GENESIS_ATLAS_CORE_V2_9", AtlasDefaults.GENESIS_HASH)
        assertEquals(7, AtlasDefaults.parityMatrixV28.size)
        assertTrue(AtlasDefaults.parityMatrixV28.all { it.phase == "v2.8 Honor/MagicOS" })
    }
}
