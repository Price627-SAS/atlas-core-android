package com.atlascore.android

import com.atlascore.android.core.ai.LILITH_AI_PROFILE_ID
import com.atlascore.android.core.data.DefaultModuleCatalog
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.system.AtlasStorageCleaner
import com.atlascore.android.core.system.BankModeAndDisplayManager
import com.atlascore.android.core.system.CleanerFileItem
import com.atlascore.android.core.system.DevOptionCategory
import com.atlascore.android.core.system.DeveloperOptionsRegistry
import com.atlascore.android.core.system.GpuHardwareInfo
import com.atlascore.android.core.system.GpuInspector
import com.atlascore.android.core.system.HwuiRendererMode
import com.atlascore.android.core.system.IndependentDisplayState
import com.atlascore.android.core.system.StorageSafetyClass
import com.atlascore.android.core.system.StorageScanStatus
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class V428ComprehensiveFixesTest {

    @Test
    fun versionAndSchemaMatchV428Invariant() {
        val base = BuildConfig.VERSION_NAME.removeSuffix("-debug")
        assertEquals("4.2.8", base)
        assertEquals(4208, BuildConfig.VERSION_CODE)

        val state = AtlasPersistedState()
        assertEquals(29, state.schemaVersion)
        assertEquals("4.2.8", state.lastCatalogVersion)
    }

    @Test
    fun adaptiveProfileUsesHonestNameAndPersistsWithoutSpontaneousResets() {
        val profile = AtlasDefaults.builtInProfiles.first { it.id == LILITH_AI_PROFILE_ID }
        assertEquals("Ajuste automático", profile.name)
        assertFalse(profile.name.contains("Lilith", ignoreCase = true))
        assertFalse(profile.name.contains("IA", ignoreCase = true))

        // Must never reset active profile on battery unplug by default
        val unplugRule = AtlasDefaults.defaultContextualRules.first { it.id == "ctx.power_disconnected_save" }
        assertFalse(unplugRule.enabled)

        // Must never override user's selected profile during real scale sync
        assertFalse(AtlasDefaults.shouldSyncActiveProfileWithRealScale(LILITH_AI_PROFILE_ID))

        val saved = AtlasPersistedState(
            activeProfileId = LILITH_AI_PROFILE_ID,
            highContrastEnabled = true,
            uiDensity = "compact",
            smallestWidthOverrideDp = 392,
            hwuiRendererOverride = "skiavk"
        )
        val restored = Json.decodeFromString<AtlasPersistedState>(Json.encodeToString(saved))
        assertEquals(LILITH_AI_PROFILE_ID, restored.activeProfileId)
        assertTrue(restored.highContrastEnabled)
        assertEquals("compact", restored.uiDensity)
        assertEquals(392, restored.smallestWidthOverrideDp)
        assertEquals("skiavk", restored.hwuiRendererOverride)
    }

    @Test
    fun minimalPermissionsDeclaredAndNoAxManagerAnywhere() {
        val manifestFile = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        ).firstOrNull { it.exists() }

        if (manifestFile != null) {
            val xml = manifestFile.readText()
            assertFalse(xml.contains("android.permission.RECORD_AUDIO"))
            assertFalse(xml.contains("android.permission.CAMERA"))
            assertFalse(xml.contains("android.permission.ACCESS_FINE_LOCATION"))
            assertFalse(xml.contains("android.permission.READ_CONTACTS"))
            assertFalse(xml.contains("android.permission.READ_SMS"))
            assertFalse(xml.contains("android.permission.BLUETOOTH_CONNECT"))
            assertFalse(xml.contains("frb.axeron.manager"))
            assertTrue(xml.contains("android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"))
        }

        val guidesFile = listOf(
            File("src/main/java/com/atlascore/android/core/system/OemPermissionGuides.kt"),
            File("app/src/main/java/com/atlascore/android/core/system/OemPermissionGuides.kt")
        ).firstOrNull { it.exists() }
        if (guidesFile != null) {
            val kt = guidesFile.readText()
            assertTrue(kt.contains("RikkaApps/Shizuku"))
            assertTrue(kt.contains("iamr0s/Dhizuku"))
            assertFalse(kt.contains("AxManager", ignoreCase = true))
        }

        val modulosFile = listOf(
            File("src/main/java/com/atlascore/android/ui/ModulosScreen.kt"),
            File("app/src/main/java/com/atlascore/android/ui/ModulosScreen.kt")
        ).firstOrNull { it.exists() }
        if (modulosFile != null) {
            val kt = modulosFile.readText()
            assertFalse(kt.contains("AxManager", ignoreCase = true))
        }
    }

    @Test
    fun storageCleanerAlwaysReachesTerminalStateAndExposesExtensionLabel() {
        assertEquals(StorageScanStatus.SUCCEEDED, StorageScanStatus.terminal(canceled = false, errorCause = null))
        assertEquals(StorageScanStatus.FAILED, StorageScanStatus.terminal(canceled = false, errorCause = "timeout"))
        assertEquals(StorageScanStatus.CANCELLED, StorageScanStatus.terminal(canceled = true, errorCause = "ignored"))

        val apkItem = CleanerFileItem(
            id = "apk1",
            name = "installer-release.apk",
            path = "/storage/emulated/0/Download/installer-release.apk",
            sizeBytes = 12_000_000L,
            category = "apk",
            safetyClass = StorageSafetyClass.MANUAL_REVIEW
        )
        assertEquals("APK", apkItem.extensionLabel)
        assertFalse(apkItem.safetyClass.autoSelectable)
        assertEquals("Revisar antes", apkItem.safetyClass.beginnerLabel)
    }

    @Test
    fun developerOptionsCoverAllNineCategoriesAndEnforceAllowlist() {
        val seenCategories = DeveloperOptionsRegistry.allOptions.map { it.category }.toSet()
        assertEquals(DevOptionCategory.entries.toSet(), seenCategories)

        val executor = AllowlistExecutor()
        val allowlist = AtlasDefaults.factoryAllowlist
        val blacklist = AtlasDefaults.factoryBlacklist

        assertTrue(executor.validate("setprop debug.hwui.renderer skiavk", allowlist, blacklist).allowed)
        assertTrue(executor.validate("settings put system pointer_location 1", allowlist, blacklist).allowed)
        assertFalse(executor.validate("setprop debug.hwui.renderer invalid_driver", allowlist, blacklist).allowed)

        val risky = DeveloperOptionsRegistry.allOptions.filter { it.risk != RiskLevel.SEGURO }
        assertTrue(risky.isNotEmpty())
        assertTrue(DeveloperOptionsRegistry.allOptions.any { it.doubleConfirmRecommended })
    }

    @Test
    fun smallestWidthValidationAndGpuInspectorAreHonest() {
        val valid = BankModeAndDisplayManager.validateSmallestWidth("392")
        assertTrue(valid.valid)
        assertEquals(392, valid.normalized)

        val tooSmall = BankModeAndDisplayManager.validateSmallestWidth("200")
        assertFalse(tooSmall.valid)

        val tooBig = BankModeAndDisplayManager.validateSmallestWidth("900")
        assertFalse(tooBig.valid)

        val dpiFor411 = BankModeAndDisplayManager.calculateDpiForSmallestWidth(1080, 2400, 411)
        assertEquals(420, dpiFor411)
        assertEquals(411, BankModeAndDisplayManager.calculateCurrentSmallestWidthDp(1080, 2400, 420))

        val initial = IndependentDisplayState(resolutionOverride = "720x1600")
        val updated = BankModeAndDisplayManager.applySmallestWidthOnly(initial, 392, 441)
        assertEquals("720x1600", updated.resolutionOverride)
        assertEquals(392, updated.smallestWidthDp)
        assertEquals(441, updated.dpiOverride)

        val adrenoFamily = GpuInspector.classifyGpuFamily("Qualcomm", "SM8550", "kalama", "adreno", "")
        assertEquals("Qualcomm Adreno", adrenoFamily)
        val notice = GpuInspector.buildHonestDriverNotice(adrenoFamily)
        assertTrue(notice.contains("propietarios"))
        assertTrue(notice.contains("/vendor"))

        val fakeNoVulkan = GpuHardwareInfo(
            socManufacturer = "MediaTek",
            socModel = "MT6895",
            boardPlatform = "mt6895",
            gpuFamily = "ARM Mali (MediaTek / SoC)",
            eglDriver = "mali",
            vulkanSupported = false,
            vulkanVersionLabel = "No expuesto",
            currentHwuiRenderer = "Predeterminado",
            activeMode = HwuiRendererMode.DEFAULT,
            proprietaryDriverNotice = notice,
            canSwitchHwuiWithoutRoot = false,
            anglePackagePresent = false
        )
        val supported = GpuInspector.supportedHwuiModes(fakeNoVulkan, sdkInt = 34)
        assertTrue(HwuiRendererMode.SKIA_GL in supported)
        assertFalse(HwuiRendererMode.SKIA_VULKAN in supported)

        assertEquals(10, AtlasDefaults.declarativeModules.size)
        assertEquals(48, DefaultModuleCatalog.curatedModules.size)
    }
}
