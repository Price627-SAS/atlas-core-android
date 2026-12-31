package com.atlascore.android

import com.atlascore.android.core.data.DefaultModuleCatalog
import com.atlascore.android.core.data.SignedModuleStatus
import com.atlascore.android.core.data.SignedModuleVerifier
import com.atlascore.android.core.model.StorageProbeStatus
import com.atlascore.android.core.system.AtlasStorageCleaner
import com.atlascore.android.core.system.CleanerFileItem
import com.atlascore.android.core.ui.AntiJargon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleIJKLSignedCleanerTest {

    // ---- Module I: ECDSA P-256 Signature Verification ----

    @Test
    fun signedCatalog_acceptsAuthenticPinnedManifest() {
        val manifest = SignedModuleVerifier.buildCanonicalManifest(
            schemaVersion = 1,
            catalogVersion = SignedModuleVerifier.PINNED_MANIFEST_CATALOG_VERSION,
            publisher = "Price627-SAS",
            modules = DefaultModuleCatalog.curatedModules
        )
        val result = SignedModuleVerifier.verifyManifestSignature(
            canonicalManifest = manifest,
            signatureDerB64 = SignedModuleVerifier.PINNED_MANIFEST_SIGNATURE_DER_B64
        )
        assertTrue(result.valid)
        assertEquals(SignedModuleStatus.VERIFIED, result.status)
    }

    @Test
    fun signedCatalog_rejectsTamperedManifestAndMissingSignature() {
        val tampered = SignedModuleVerifier.buildCanonicalManifest(
            schemaVersion = 1,
            catalogVersion = SignedModuleVerifier.PINNED_MANIFEST_CATALOG_VERSION,
            publisher = "Price627-SAS",
            modules = DefaultModuleCatalog.curatedModules.mapIndexed { idx, m ->
                if (idx == 0) m.copy(sha256 = "0".repeat(64)) else m
            }
        )
        val rejectedTamper = SignedModuleVerifier.verifyManifestSignature(
            canonicalManifest = tampered,
            signatureDerB64 = SignedModuleVerifier.PINNED_MANIFEST_SIGNATURE_DER_B64
        )
        assertFalse(rejectedTamper.valid)
        assertEquals(SignedModuleStatus.REJECTED_SIGNATURE, rejectedTamper.status)

        val rejectedMissing = SignedModuleVerifier.verifyManifestSignature(
            canonicalManifest = tampered,
            signatureDerB64 = ""
        )
        assertFalse(rejectedMissing.valid)
        assertEquals(SignedModuleStatus.REJECTED_SIGNATURE, rejectedMissing.status)
    }

    @Test
    fun signedCatalog_rejectsModuleWithAlteredCommands() {
        val original = DefaultModuleCatalog.curatedModules.first()
        val altered = original.copy(commands = listOf("settings put global bad_key 1"))
        val manifest = SignedModuleVerifier.buildCanonicalManifest(
            schemaVersion = 1,
            catalogVersion = SignedModuleVerifier.PINNED_MANIFEST_CATALOG_VERSION,
            publisher = "Price627-SAS",
            modules = DefaultModuleCatalog.curatedModules
        )
        val result = SignedModuleVerifier.verifyModuleBeforeInstall(
            module = altered,
            canonicalManifest = manifest,
            signatureDerB64 = SignedModuleVerifier.PINNED_MANIFEST_SIGNATURE_DER_B64
        )
        assertFalse(result.valid)
        assertEquals(SignedModuleStatus.REJECTED_SIGNATURE, result.status)
    }

    // ---- Module J: Anti-jargon Journal & Honest TRIM Probe ----

    @Test
    fun journalBeginnerSummary_hidesCryptoAndPsevjJargon() {
        val raw = "P-S-E-V-J AES-256-GCM SHA-256 exit=0 pm trim-caches"
        val clean = AntiJargon.humanizeForBeginners(raw, isBeginner = true)
        assertFalse(clean.contains("AES-256-GCM", ignoreCase = true))
        assertFalse(clean.contains("P-S-E-V-J", ignoreCase = true))
        assertFalse(clean.contains("exit=0", ignoreCase = true))
    }

    @Test
    fun trimWithoutProbe_isExplicitlyUnverified() {
        val status = AntiJargon.formatStorageTrimStatus(
            probeStatus = StorageProbeStatus.APPLIED_NO_PROBE,
            isBeginner = true
        )
        assertFalse(status.verified)
        assertTrue(status.summary.contains("no está verificado", ignoreCase = true))
    }

    // ---- Module K: Large Files & Duplicate Grouping ----

    @Test
    fun cleaner_groupsDuplicatesBySha256AndFindsLargeFiles() {
        val items = listOf(
            CleanerFileItem(id = "1", name = "foto_a.jpg", path = "/cache/foto_a.jpg", sizeBytes = 2_000_000L, category = "cache", sha256 = "aaa111"),
            CleanerFileItem(id = "2", name = "foto_b.jpg", path = "/cache/foto_b.jpg", sizeBytes = 2_000_000L, category = "cache", sha256 = "aaa111"),
            CleanerFileItem(id = "3", name = "video.mp4", path = "/files/video.mp4", sizeBytes = 15_000_000L, category = "large", sha256 = "bbb222"),
            CleanerFileItem(id = "4", name = "unico.txt", path = "/files/unico.txt", sizeBytes = 1_000L, category = "other", sha256 = "ccc333")
        )
        val large = AtlasStorageCleaner.findLargeFiles(items)
        assertEquals(1, large.size)
        assertEquals("video.mp4", large.first().name)

        val dupes = AtlasStorageCleaner.findDuplicates(items)
        assertEquals(1, dupes.size)
        assertEquals(2, dupes.first().files.size)
        assertEquals(2_000_000L, dupes.first().reclaimableBytes)
    }
}
