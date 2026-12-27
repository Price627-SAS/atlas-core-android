package com.atlascore.android

import com.atlascore.android.core.system.AtlasRamBooster
import com.atlascore.android.core.system.AtlasRamCleanerGuard
import com.atlascore.android.core.system.AtlasStorageCleaner
import com.atlascore.android.core.system.CleanerFileItem
import com.atlascore.android.core.system.CleanerModule
import com.atlascore.android.core.system.RamCleanLevel
import com.atlascore.android.core.system.StorageSafetyClass
import com.atlascore.android.core.system.StorageScanStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V429BlockBCleanerAndBoostTest {

    @Test
    fun androidDataAndObbSafUrisAndCorpseParserWorkAccurately() {
        assertEquals(
            "content://com.android.externalstorage.documents/document/primary%3AAndroid%2Fdata",
            AtlasStorageCleaner.buildAndroidDataSafInitialUri("Android/data")
        )
        assertEquals(
            "content://com.android.externalstorage.documents/document/primary%3AAndroid%2Fobb",
            AtlasStorageCleaner.buildAndroidDataSafInitialUri("Android/obb")
        )

        val rawListing = """
            com.atlascore.android
            com.installed.app
            com.old.uninstalled.game/
            not-a-package
            .nomedia
            org.removed.tool
        """.trimIndent()

        val installed = setOf("com.atlascore.android", "com.installed.app")
        val parsed = AtlasStorageCleaner.parseAndroidDataDirListing(
            listingOutput = rawListing,
            androidSub = "Android/data",
            installedPackages = installed
        )

        assertEquals(2, parsed.size)
        assertEquals(setOf("com.old.uninstalled.game", "org.removed.tool"), parsed.mapNotNull { it.packageOwner }.toSet())
        assertTrue(parsed.all { it.category == "leftover" && it.safetyClass == StorageSafetyClass.MANUAL_REVIEW })
        assertTrue(parsed.all { AtlasStorageCleaner.moduleForItem(it) == CleanerModule.CORPSE_FINDER })
        assertTrue(parsed.all { AtlasStorageCleaner.itemDescription(it).contains("desinstalado") })
    }

    @Test
    fun cleanerModulesAndPersonalProtectionAreConsistent() {
        fun sample(cat: String, safety: StorageSafetyClass = StorageSafetyClass.MANUAL_REVIEW) = CleanerFileItem(
            id = "id_$cat",
            name = "file.$cat",
            path = "/storage/emulated/0/$cat/file.$cat",
            sizeBytes = 1024L,
            category = cat,
            safetyClass = safety
        )

        assertEquals(CleanerModule.CORPSE_FINDER, AtlasStorageCleaner.moduleForItem(sample("leftover")))
        assertEquals(CleanerModule.SYSTEM_CLEANER, AtlasStorageCleaner.moduleForItem(sample("thumbnail")))
        assertEquals(CleanerModule.SYSTEM_CLEANER, AtlasStorageCleaner.moduleForItem(sample("temp")))
        assertEquals(CleanerModule.APP_CLEANER, AtlasStorageCleaner.moduleForItem(sample("cache")))
        assertEquals(CleanerModule.DUPLICATES, AtlasStorageCleaner.moduleForItem(sample("duplicate")))
        assertEquals(CleanerModule.LARGE_FILES, AtlasStorageCleaner.moduleForItem(sample("large")))
        assertEquals(CleanerModule.LEFTOVERS, AtlasStorageCleaner.moduleForItem(sample("apk")))

        val personal = AtlasStorageCleaner.classifyStoragePath(
            fullPath = "/storage/emulated/0/DCIM/Camera/IMG_001.jpg",
            fileName = "IMG_001.jpg",
            sizeBytes = 4_000_000L
        )
        assertEquals(StorageSafetyClass.PERSONAL_PROTECTED, personal.safetyClass)
        assertFalse(personal.safetyClass.autoSelectable)

        assertEquals(StorageScanStatus.CANCELLED, StorageScanStatus.terminal(canceled = true, errorCause = null))
        assertEquals(StorageScanStatus.FAILED, StorageScanStatus.terminal(canceled = false, errorCause = "error"))
        assertEquals(StorageScanStatus.SUCCEEDED, StorageScanStatus.terminal(canceled = false, errorCause = null))
    }

    @Test
    fun ramBoosterRespectsSelfGamesSystemAndDoubleConfirmation() {
        // Never stops Atlas Core itself or kernel android process even in MAXIMA
        val selfDec = AtlasRamBooster.classifyBoostTarget(
            packageName = "com.atlascore.android",
            isSystem = false,
            isPersistent = false,
            isGame = false,
            selfPackageName = "com.atlascore.android",
            level = RamCleanLevel.MAXIMA
        )
        assertFalse(selfDec.shouldAttemptStop)
        assertTrue(selfDec.skipReason!!.contains("Atlas Core"))

        val kernelDec = AtlasRamBooster.classifyBoostTarget(
            packageName = "android",
            isSystem = true,
            isPersistent = true,
            isGame = false,
            selfPackageName = "com.atlascore.android",
            level = RamCleanLevel.MAXIMA
        )
        assertFalse(kernelDec.shouldAttemptStop)

        // System apps skipped in SUAVE/FUERTE, attempted in MAXIMA
        assertFalse(
            AtlasRamBooster.classifyBoostTarget(
                packageName = "com.vendor.telemetry",
                isSystem = true,
                isPersistent = false,
                isGame = false,
                selfPackageName = "com.atlascore.android",
                level = RamCleanLevel.FUERTE
            ).shouldAttemptStop
        )
        assertTrue(
            AtlasRamBooster.classifyBoostTarget(
                packageName = "com.vendor.telemetry",
                isSystem = true,
                isPersistent = false,
                isGame = false,
                selfPackageName = "com.atlascore.android",
                level = RamCleanLevel.MAXIMA
            ).shouldAttemptStop
        )

        // Games skipped by default even in MAXIMA; only allowed as normal stop when user enables toggle
        assertFalse(
            AtlasRamBooster.classifyBoostTarget(
                packageName = "com.example.game",
                isSystem = false,
                isPersistent = false,
                isGame = true,
                selfPackageName = "com.atlascore.android",
                level = RamCleanLevel.MAXIMA,
                includeGamesInMaxima = false
            ).shouldAttemptStop
        )
        assertTrue(
            AtlasRamBooster.classifyBoostTarget(
                packageName = "com.example.game",
                isSystem = false,
                isPersistent = false,
                isGame = true,
                selfPackageName = "com.atlascore.android",
                level = RamCleanLevel.MAXIMA,
                includeGamesInMaxima = true
            ).shouldAttemptStop
        )

        // Double confirmation required in MAXIMA guard
        val blocked = AtlasRamCleanerGuard.evaluatePlan(
            level = RamCleanLevel.MAXIMA,
            tempCelsius = 30f,
            batteryPct = 80,
            charging = false,
            doubleConfirmed = false
        )
        assertFalse(blocked.allowed)
    }

    @Test
    fun ramDeltaIsHonestAndNeverFabricatesFreedMemory() {
        val positive = AtlasRamBooster.computeRamDeltaBytes(1_000_000L, 2_048_576L)
        assertEquals(1_048_576L, positive)
        assertTrue(AtlasRamBooster.formatRamDelta(positive).startsWith("+"))

        val zero = AtlasRamBooster.computeRamDeltaBytes(1_000_000L, 1_000_000L)
        assertEquals(0L, zero)
        assertTrue(AtlasRamBooster.formatRamDelta(zero).contains("0 B"))

        val negative = AtlasRamBooster.computeRamDeltaBytes(2_048_576L, 1_000_000L)
        assertEquals(-1_048_576L, negative)
        assertTrue(AtlasRamBooster.formatRamDelta(negative).startsWith("-"))
        assertTrue(AtlasRamBooster.formatRamDelta(negative).contains("recargó"))
    }

    @Test
    fun killBackgroundPermissionDeclaredAndSafe() {
        val manifestFile = listOf(
            java.io.File("src/main/AndroidManifest.xml"),
            java.io.File("app/src/main/AndroidManifest.xml")
        ).firstOrNull { it.exists() }
        if (manifestFile != null) {
            val xml = manifestFile.readText()
            assertTrue(xml.contains("android.permission.KILL_BACKGROUND_PROCESSES"))
        }
        assertTrue(AtlasRamBooster.isSafePackageName("com.example.app"))
        assertFalse(AtlasRamBooster.isSafePackageName("invalid;rm -rf"))
    }
}
