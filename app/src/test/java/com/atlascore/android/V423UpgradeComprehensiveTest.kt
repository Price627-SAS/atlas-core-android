package com.atlascore.android

import com.atlascore.android.core.data.DefaultModuleCatalog
import com.atlascore.android.core.data.SignedModuleStatus
import com.atlascore.android.core.data.SignedModuleVerifier
import com.atlascore.android.core.data.SignedRevocationPayload
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.RealBenchmarkHistoryEntry
import com.atlascore.android.core.security.DiagnosticSanitizer
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.system.AtlasStorageCleaner
import com.atlascore.android.core.system.DhizukuBridge
import com.atlascore.android.core.system.DhizukuStateKind
import com.atlascore.android.core.system.PanelCheckItem
import com.atlascore.android.core.system.PanelCheckStatus
import com.atlascore.android.core.system.RealDeviceBenchmark
import com.atlascore.android.core.system.StorageSafetyClass
import com.atlascore.android.core.ui.AntiJargon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V423UpgradeComprehensiveTest {

    // 1. Metadata & Schema Invariant (handles debug "-debug" suffix and avoids breaking on future bumps)
    @Test
    fun version423PreservesSchemaVersion29() {
        val baseVersion = BuildConfig.VERSION_NAME.removeSuffix("-debug")
        val match = Regex("""^(\d+)\.(\d+)\.(\d+)$""").matchEntire(baseVersion)
        assertNotNull(
            "VERSION_NAME debe ser semver (ej. 4.2.8 o 4.2.8-debug), recibido: ${BuildConfig.VERSION_NAME}",
            match
        )
        val (majStr, minStr, patchStr) = match!!.destructured
        val maj = majStr.toInt()
        val min = minStr.toInt()
        val patch = patchStr.toInt()
        val expectedCode = if (maj > 4 || (maj == 4 && min > 4) || (maj == 4 && min == 4 && patch >= 1)) {
            maj * 1000 + min * 100 + patch * 10
        } else {
            maj * 1000 + min * 100 + patch
        }
        assertEquals(expectedCode, BuildConfig.VERSION_CODE)
        assertTrue("VERSION_CODE debe ser >= 4208", BuildConfig.VERSION_CODE >= 4208)
        val persisted = AtlasPersistedState()
        assertEquals(29, persisted.schemaVersion)
    }

    // 2. Signed Module Catalog (48 modules, 11 categories, revocation verification)
    @Test
    fun catalogHas48SignedModulesAcross11CategoriesAndSupportsRevocationList() {
        assertEquals(11, DefaultModuleCatalog.STORE_CATEGORIES.size)
        assertEquals(48, DefaultModuleCatalog.curatedModules.size)

        val categoriesSeen = DefaultModuleCatalog.curatedModules.map { it.category }.toSet()
        assertEquals(DefaultModuleCatalog.STORE_CATEGORIES.toSet(), categoriesSeen)

        DefaultModuleCatalog.curatedModules.forEach { mod ->
            assertTrue("Missing beginnerSummary for ${mod.id}", mod.beginnerSummary.isNotBlank())
            assertTrue("Missing advancedDetail for ${mod.id}", mod.advancedDetail.isNotBlank())
            assertTrue("Missing requiredBridge for ${mod.id}", mod.requiredBridge.isNotBlank())
            val integrity = DefaultModuleCatalog.verifyModuleIntegrity(mod)
            assertTrue("SHA-256 invalid for ${mod.id}: ${integrity.reason}", integrity.valid)
        }

        val manifest = SignedModuleVerifier.buildCanonicalManifest(
            schemaVersion = 1,
            catalogVersion = SignedModuleVerifier.PINNED_MANIFEST_CATALOG_VERSION,
            publisher = "Price627-SAS",
            modules = DefaultModuleCatalog.curatedModules
        )
        val manifestSig = SignedModuleVerifier.verifyManifestSignature(
            canonicalManifest = manifest,
            signatureDerB64 = SignedModuleVerifier.PINNED_MANIFEST_SIGNATURE_DER_B64
        )
        assertTrue("Pinned ECDSA manifest verification failed: ${manifestSig.reasonAdvanced}", manifestSig.valid)

        val pinnedRevocation = SignedRevocationPayload(
            schemaVersion = 1,
            revocationVersion = "4.2.3",
            updatedAt = "2026-12-25T00:00:00Z",
            publisher = "Price627-SAS",
            revokedIds = emptyList(),
            signatureDerB64 = SignedModuleVerifier.PINNED_REVOCATION_SIGNATURE_DER_B64
        )
        val revSig = SignedModuleVerifier.verifyRevocationListSignature(pinnedRevocation)
        assertTrue("Pinned revocation list verification failed: ${revSig.reasonAdvanced}", revSig.valid)

        val sample = DefaultModuleCatalog.curatedModules.first()
        val revokedOutcome = SignedModuleVerifier.verifyModuleBeforeInstall(
            module = sample,
            canonicalManifest = manifest,
            signatureDerB64 = SignedModuleVerifier.PINNED_MANIFEST_SIGNATURE_DER_B64,
            revokedIds = setOf(sample.id)
        )
        assertFalse(revokedOutcome.valid)
        assertEquals(SignedModuleStatus.REVOKED_SECURITY, revokedOutcome.status)
    }

    // 3. Storage Cleaner Safety Classification
    @Test
    fun storageClassifierProtectsPersonalFilesAndAllowsSafeCacheOrOrphans() {
        val photo = AtlasStorageCleaner.classifyStoragePath(
            fullPath = "/storage/emulated/0/DCIM/Camera/IMG_2026.jpg",
            fileName = "IMG_2026.jpg",
            sizeBytes = 4_200_000L
        )
        assertEquals(StorageSafetyClass.PERSONAL_PROTECTED, photo.safetyClass)
        assertFalse(photo.safetyClass.autoSelectable)

        val pdf = AtlasStorageCleaner.classifyStoragePath(
            fullPath = "/storage/emulated/0/Documents/contrato.pdf",
            fileName = "contrato.pdf",
            sizeBytes = 850_000L
        )
        assertEquals(StorageSafetyClass.PERSONAL_PROTECTED, pdf.safetyClass)

        val bankDoc = AtlasStorageCleaner.classifyStoragePath(
            fullPath = "/storage/emulated/0/Download/estado_banco_bbva.txt",
            fileName = "estado_banco_bbva.txt",
            sizeBytes = 12_000L
        )
        assertEquals(StorageSafetyClass.PERSONAL_PROTECTED, bankDoc.safetyClass)

        val tempCache = AtlasStorageCleaner.classifyStoragePath(
            fullPath = "/data/user/0/com.atlascore.android/cache/temp_log.tmp",
            fileName = "temp_log.tmp",
            sizeBytes = 64_000L,
            inCacheDir = true
        )
        assertEquals(StorageSafetyClass.SAFE_CLEAN, tempCache.safetyClass)
        assertTrue(tempCache.safetyClass.autoSelectable)

        val orphan = AtlasStorageCleaner.classifyStoragePath(
            fullPath = "/storage/emulated/0/Android/data/com.uninstalled.game/files/blob.bin",
            fileName = "blob.bin",
            sizeBytes = 18_000_000L,
            installedPackages = setOf("com.atlascore.android", "com.whatsapp")
        )
        assertEquals("leftover", orphan.category)
        assertEquals(StorageSafetyClass.SAFE_CLEAN, orphan.safetyClass)
        assertEquals("com.uninstalled.game", orphan.packageOwner)
    }

    // 4. Freeze / Unfreeze Critical Guard & AllowlistExecutor
    @Test
    fun freezeGuardBlocksCriticalPackagesAndAlwaysPermitsUnfreeze() {
        val executor = AllowlistExecutor()
        val allowlist = AtlasDefaults.factoryAllowlist
        val blacklist = AtlasDefaults.factoryBlacklist

        listOf(
            "com.atlascore.android",
            "com.rosan.dhizuku",
            "moe.shizuku.privileged.api",
            "com.whatsapp",
            "com.bbva.bbvacontigo",
            "com.android.settings"
        ).forEach { criticalPkg ->
            assertTrue("Expected critical protection for $criticalPkg", AllowlistExecutor.isCriticalProtectedPackage(criticalPkg))
            val freezeAttempt = executor.validate("pm disable-user --user 0 $criticalPkg", allowlist, blacklist)
            assertFalse("Freeze MUST be blocked for $criticalPkg", freezeAttempt.allowed)
            val suspendAttempt = executor.validate("cmd package suspend $criticalPkg", allowlist, blacklist)
            assertFalse("Suspend MUST be blocked for $criticalPkg", suspendAttempt.allowed)
        }

        val normalFreeze = executor.validate("pm disable-user --user 0 com.example.bloatware", allowlist, blacklist)
        assertTrue(normalFreeze.allowed)

        val unfreeze = executor.validate("pm enable com.example.bloatware", allowlist, blacklist)
        assertTrue(unfreeze.allowed)

        val unsuspend = executor.validate("cmd package unsuspend com.example.bloatware", allowlist, blacklist)
        assertTrue(unsuspend.allowed)
    }

    // 5. Panel Check Honest Summary & Historical Benchmark Comparison
    @Test
    fun panelSummaryNeverClaimsTodoListoOnFailuresAndBenchmarkComparesPreviousRun() {
        val failedChecks = listOf(
            PanelCheckItem("cpu", "CPU", PanelCheckStatus.VERIFIED_WITH_PROBE, "8 núcleos", "OK", "OK"),
            PanelCheckItem("bat", "Batería", PanelCheckStatus.FAILED, "12%", "Baja", "Baja")
        )
        val failSummary = RealDeviceBenchmark.summarizePanelChecks(failedChecks)
        assertFalse(failSummary.contains("Todo listo", ignoreCase = true))
        assertTrue(failSummary.contains("Atención", ignoreCase = true))

        val partialChecks = listOf(
            PanelCheckItem("cpu", "CPU", PanelCheckStatus.VERIFIED_WITH_PROBE, "8 núcleos", "OK", "OK"),
            PanelCheckItem("dns", "Red", PanelCheckStatus.UNAVAILABLE, "Sin acceso", "Falta permiso", "No ACCESS_NETWORK_STATE")
        )
        val partialSummary = RealDeviceBenchmark.summarizePanelChecks(partialChecks)
        assertFalse(partialSummary.contains("Todo listo", ignoreCase = true))
        assertTrue(partialSummary.contains("parcial", ignoreCase = true))

        val older = RealBenchmarkHistoryEntry(
            id = "old",
            measuredAtMs = 1_000L,
            measuredAtIso = "2026-12-24T12:00:00Z",
            cpuMs = 18.0,
            memoryMbPerSec = 950.0,
            storageWriteMbPerSec = 38.0,
            freeStorageGb = 6.5,
            refreshHz = 60f,
            tempCelsius = 40f,
            batteryPct = 18
        )
        val newer = RealBenchmarkHistoryEntry(
            id = "new",
            measuredAtMs = 2_000L,
            measuredAtIso = "2026-12-25T12:00:00Z",
            cpuMs = 11.0,
            memoryMbPerSec = 1200.0,
            storageWriteMbPerSec = 72.0,
            freeStorageGb = 14.0,
            refreshHz = 120f,
            tempCelsius = 35f,
            batteryPct = 82
        )
        val report = RealDeviceBenchmark.buildComparisonReport(
            history = listOf(newer, older),
            cpuCores = 8,
            ramUsedRatio = 0.85f,
            storageFreeGb = 14.0,
            tempCelsius = 35f,
            batteryPct = 82,
            charging = false,
            supportedMaxHz = 120
        )
        assertNotNull(report)
        assertEquals(4, report!!.metrics.size)
        assertTrue(report.metrics.first().deltaLabel.contains("Mejoró"))
        assertTrue(report.recommendations.any { it.routeKey == "TAB_LIMPIAR_RAM" })
    }

    // 6. Local diagnostic redaction, Dhizuku Active-No-Permission, AntiJargon Paths
    @Test
    fun apiKeyVaultMasksSecretsDhizukuSeparatesActiveNoPermAndAntiJargonRedactsPaths() {
        val redacted = DiagnosticSanitizer.sanitize("key=AIzaSyTestSecretKey9876")
        assertTrue(redacted.contains("[API_KEY_REDACTADA]"))
        assertFalse(redacted.contains("AIzaSyTest"))

        val pendingPerm = DhizukuBridge.evaluateDhizukuState(
            installed = true,
            binderAlive = true,
            permissionGranted = false,
            versionName = "2.9"
        )
        assertEquals(DhizukuStateKind.ACTIVE_NO_PERMISSION, pendingPerm.kind)
        assertTrue(pendingPerm.binderAlive)
        assertFalse(pendingPerm.permissionGranted)

        val ready = DhizukuBridge.evaluateDhizukuState(
            installed = true,
            binderAlive = true,
            permissionGranted = true,
            versionName = "2.9"
        )
        assertEquals(DhizukuStateKind.ACTIVE_READY, ready.kind)

        val jargon = "MANAGE_EXTERNAL_STORAGE en /storage/emulated/0/Android/data/ usando SAF y StorageStatsManager"
        val plain = AntiJargon.humanizeForBeginners(jargon, isBeginner = true)
        assertFalse(plain.contains("MANAGE_EXTERNAL_STORAGE"))
        assertFalse(plain.contains("/storage/emulated/0/"))
        assertFalse(plain.contains("StorageStatsManager"))
    }
}
