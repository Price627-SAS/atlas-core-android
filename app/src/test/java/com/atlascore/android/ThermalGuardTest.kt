package com.atlascore.android

import com.atlascore.android.core.model.ThermalZone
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
}
