package com.atlascore.android

import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.DeviceSnapshot
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.ThemePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V25VisualParityTest {

    @Test
    fun defaultThemeIsCarbonDarkMatchingWebReference() {
        val state = AtlasPersistedState()
        assertEquals(ThemePreset.CARBON, state.themePreset)
        assertTrue(state.themePreset.isDark)
        assertEquals("GENESIS_ATLAS_CORE_V2_9", AtlasDefaults.GENESIS_HASH)
    }

    @Test
    fun healthReportProducesTransparentDeductionsAndBoundedScore() {
        val optimal = DeviceSnapshot(
            batteryPct = 82,
            charging = false,
            tempCelsius = 33.0f,
            ramUsedMb = 4000,
            ramTotalMb = 8000,
            storageUsedGb = 64,
            storageTotalGb = 128,
            privilegeMode = PrivilegeMode.SHIZUKU_UID2000
        )
        val optimalReport = AtlasDefaults.calculateHealthReport(optimal)
        assertEquals(100, optimalReport.score)
        assertTrue(optimalReport.deductions.isEmpty())

        val stressed = DeviceSnapshot(
            batteryPct = 14,
            charging = false,
            tempCelsius = 43.0f,
            ramUsedMb = 7600,
            ramTotalMb = 8000,
            storageUsedGb = 120,
            storageTotalGb = 128,
            privilegeMode = PrivilegeMode.READ_ONLY_NO_SHIZUKU
        )
        val stressedReport = AtlasDefaults.calculateHealthReport(stressed)
        assertTrue(stressedReport.score in 0..60)
        assertTrue(stressedReport.deductions.size >= 4)
        assertTrue(stressedReport.deductions.all { it.points < 0 && it.fixHint.isNotBlank() })
    }

    @Test
    fun declarativeModulesAreExactlyTenUniqueContracts() {
        val modules = AtlasDefaults.declarativeModules
        assertEquals(10, modules.size)
        assertEquals(10, modules.map { it.id }.toSet().size)
    }

    @Test
    fun builtInProfilesIncludeElevenModesAndParityMatrixV25IsPresent() {
        assertEquals(12, AtlasDefaults.builtInProfiles.size)
        assertTrue(AtlasDefaults.parityMatrixV28.isNotEmpty())
        assertTrue(AtlasDefaults.parityMatrixV28.any { it.phase == "v2.8 Honor/MagicOS" })
    }
}
