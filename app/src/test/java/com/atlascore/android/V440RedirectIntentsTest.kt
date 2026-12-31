package com.atlascore.android

import com.atlascore.android.core.system.RedirectDestination
import com.atlascore.android.core.system.TruthEngine
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V440RedirectIntentsTest {

    @Test
    fun runningServicesOnHonor_avoidsSubSettingsTrapFirstAndMarksFallbackHonestly() {
        val specs = TruthEngine.buildRedirectIntentSpecs(
            destination = RedirectDestination.RUNNING_SERVICES,
            vendor = "Honor",
            appPackageName = "com.atlascore.android"
        )
        assertTrue(specs.isNotEmpty())
        val first = specs.first()
        assertFalse(
            "Honor/MagicOS must not start with SubSettings fragment trap",
            first.className == "com.android.settings.SubSettings"
        )
        assertTrue(first.isExactDestination)

        val fallback = specs.last()
        assertFalse(
            "Developer Options fallback must be honestly marked non-exact",
            fallback.isExactDestination
        )
        assertTrue(fallback.honestExplanation.contains("MagicOS"))
    }

    @Test
    fun runningServicesOnAosp_supportsDirectSubSettingsAndFallbacks() {
        val specs = TruthEngine.buildRedirectIntentSpecs(
            destination = RedirectDestination.RUNNING_SERVICES,
            vendor = "Google Pixel",
            appPackageName = "com.atlascore.android"
        )
        assertTrue(specs.isNotEmpty())
        assertTrue(specs.first().isExactDestination)
        assertTrue(specs.any { !it.isExactDestination })
    }

    @Test
    fun allRedirectDestinations_haveNonEmptyHonestContracts() {
        val vendors = listOf("Honor", "Samsung", "Xiaomi", "Google Pixel", "Motorola")
        for (vendor in vendors) {
            for (dest in RedirectDestination.values()) {
                val specs = TruthEngine.buildRedirectIntentSpecs(dest, vendor, "com.atlascore.android")
                assertTrue("Specs empty for $dest on $vendor", specs.isNotEmpty())
                for (spec in specs) {
                    assertTrue(spec.routeLabel.isNotBlank())
                    assertTrue(spec.honestExplanation.isNotBlank())
                    assertNotNull(spec.action ?: spec.className)
                }
            }
        }
    }
}
