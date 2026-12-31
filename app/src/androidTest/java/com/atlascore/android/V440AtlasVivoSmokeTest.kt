package com.atlascore.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.atlascore.android.core.system.OemPermissionGuides
import com.atlascore.android.core.system.RedirectDestination
import com.atlascore.android.core.system.TruthEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumentation smoke test for Atlas Core v4.4.0 (Fase 2 + Atlas Vivo).
 * Executed on emulator/device in GitHub Actions or physical Honor (MagicOS).
 */
@RunWith(AndroidJUnit4::class)
class V440AtlasVivoSmokeTest {

    @Test
    fun packageContextAndRedirectSpecs_areValidOnDevice() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.atlascore.android", ctx.packageName)

        val oem = OemPermissionGuides.detectManufacturerLabel()
        assertTrue(oem.isNotBlank())

        val runningSpecs = TruthEngine.buildRedirectIntentSpecs(
            destination = RedirectDestination.RUNNING_SERVICES,
            vendor = oem,
            appPackageName = ctx.packageName
        )
        assertTrue(runningSpecs.isNotEmpty())
        assertTrue(runningSpecs.first().routeLabel.isNotBlank())
    }

    @Test
    fun thermalAt29C_neverReportsPausedAndShizukuIsConsistent() {
        val thermal = TruthEngine.deriveThermalTruth(29.0f)
        assertFalse(thermal.shouldPauseHeavyTasks)

        val sz = TruthEngine.deriveShizukuTruth(
            installed = false,
            binderAlive = true,
            permissionGranted = true,
            uid = 2000
        )
        assertTrue(sz.ready)
    }
}
