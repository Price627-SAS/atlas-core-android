package com.atlascore.android

import com.atlascore.android.core.model.ThermalZone
import com.atlascore.android.core.model.ThermalGuardConfig
import com.atlascore.android.core.security.ApexThermalAction
import com.atlascore.android.core.security.ThermalGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThermalGuardTest {
    @Test
    fun classifiesThermalZonesCorrectly() {
        assertEquals(ThermalZone.NORMAL, ThermalGuard.classify(36.0f))
        assertEquals(ThermalZone.NORMAL, ThermalGuard.classify(38.0f))
        assertEquals(ThermalZone.CAUTION, ThermalGuard.classify(39.0f))
        assertEquals(ThermalZone.CAUTION, ThermalGuard.classify(41.5f))
        assertEquals(ThermalZone.CRITICAL, ThermalGuard.classify(42.0f))
    }

    @Test
    fun blocksWritesOnCriticalTemperature() {
        assertFalse(ThermalGuard.checkWriteAllowed(42.0f).allowed)
        assertTrue(ThermalGuard.checkWriteAllowed(38.0f).allowed)
    }

    @Test
    fun enforcesFstrimBatteryAndThermalGuards() {
        assertTrue(ThermalGuard.checkFstrimAllowed(tempCelsius = 35f, batteryPct = 45, charging = false).allowed)
        assertTrue(ThermalGuard.checkFstrimAllowed(tempCelsius = 35f, batteryPct = 20, charging = true).allowed)
        assertFalse(ThermalGuard.checkFstrimAllowed(tempCelsius = 35f, batteryPct = 20, charging = false).allowed)
        assertFalse(ThermalGuard.checkFstrimAllowed(tempCelsius = 39.5f, batteryPct = 80, charging = true).allowed)
    }

    @Test
    fun configuredSystemAndBatteryGuardsBlockAndRequestCooling() {
        val config = ThermalGuardConfig(
            systemThermalGuardEnabled = true,
            systemWarnStatus = 2,
            systemRollbackStatus = 4,
            batteryGuardEnabled = true,
            batteryCriticalCelsius = 40f,
            coolingResumeCelsius = 36f
        )

        assertEquals(
            ApexThermalAction.DEGRADE_TO_BALANCED,
            ThermalGuard.evaluateApexSessionThermal(35f, systemThermalStatus = 2, config = config).action
        )
        assertFalse(
            ThermalGuard.checkWriteAllowed(35f, systemThermalStatus = 4, config = config).allowed
        )
        assertFalse(
            ThermalGuard.checkWriteAllowed(40f, systemThermalStatus = 0, config = config).allowed
        )
        assertFalse(
            ThermalGuard.checkFstrimAllowed(37f, batteryPct = 80, charging = true, config = config).allowed
        )
    }
}
