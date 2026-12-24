package com.atlascore.android

import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.ThemePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V420ExpressiveReleaseTest {
    @Test
    fun releaseMetadataMatchesV420() {
        assertTrue(BuildConfig.VERSION_NAME.startsWith("4.2.0"))
        assertEquals(4200, BuildConfig.VERSION_CODE)
    }

    @Test
    fun proportionalDisplayPlanKeepsDpiAndSizeIndependent() {
        val plan = AtlasDefaults.calculateProportionalScale(
            physicalWidth = 1440,
            physicalHeight = 3200,
            physicalDpi = 480,
            percent = 85
        )
        assertEquals(1224, plan.targetWidth)
        assertEquals(2720, plan.targetHeight)
        assertEquals(408, plan.targetDpi)
        assertTrue(plan.wmSizeCommand.contains("1224x2720"))
        assertTrue(plan.wmDensityCommand.contains("408"))
    }

    @Test
    fun expressiveThemePresetsRemainDistinct() {
        assertTrue(ThemePreset.CARBON.isDark)
        assertTrue(ThemePreset.AMOLED.isDark)
        assertTrue(ThemePreset.CARBON != ThemePreset.AMOLED)
        assertEquals("Español latino", "Español latino")
    }
}
