package com.atlascore.android

import com.atlascore.android.core.system.AtlasStorageCleaner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * CLN-01 unit tests for AtlasStorageCleaner pure safety helpers:
 * - copied size and SHA-256 verification before deleting any original
 * - path traversal / encoded separator / backslash / Windows drive guards
 * - safe vault child resolution inside base directory
 * - anti-overwrite renaming on restore (preserving existing files untouched)
 * - accurate freedBytes accounting (only after verified permanent deletion)
 */
class Cln01StorageCleanerSafetyTest {

    @Test
    fun verifyCopiedStreamIntegrity_acceptsMatchingSizeAndHash() {
        val hash = "a".repeat(64)
        val result = AtlasStorageCleaner.verifyCopiedStreamIntegrity(
            expectedSizeBytes = 2048L,
            copiedSizeBytes = 2048L,
            expectedSha256 = hash,
            copiedSha256 = hash.uppercase()
        )
        assertTrue(result.ok)
    }

    @Test
    fun verifyCopiedStreamIntegrity_rejectsTruncatedOrMismatchedSize() {
        val truncated = AtlasStorageCleaner.verifyCopiedStreamIntegrity(
            expectedSizeBytes = 4096L,
            copiedSizeBytes = 4000L
        )
        assertFalse(truncated.ok)
        assertTrue(truncated.reason.contains("original", ignoreCase = true))

        val negative = AtlasStorageCleaner.verifyCopiedStreamIntegrity(
            expectedSizeBytes = -1L,
            copiedSizeBytes = 0L
        )
        assertFalse(negative.ok)
    }

    @Test
    fun verifyCopiedStreamIntegrity_rejectsMismatchedOrMalformedSha256() {
        val expected = "b".repeat(64)
        val wrongHash = "c".repeat(64)

        val mismatch = AtlasStorageCleaner.verifyCopiedStreamIntegrity(
            expectedSizeBytes = 1024L,
            copiedSizeBytes = 1024L,
            expectedSha256 = expected,
            copiedSha256 = wrongHash
        )
        assertFalse(mismatch.ok)

        val malformed = AtlasStorageCleaner.verifyCopiedStreamIntegrity(
            expectedSizeBytes = 1024L,
            copiedSizeBytes = 1024L,
            expectedSha256 = expected,
            copiedSha256 = "not-a-valid-sha256"
        )
        assertFalse(malformed.ok)

        val missingActual = AtlasStorageCleaner.verifyCopiedStreamIntegrity(
            expectedSizeBytes = 1024L,
            copiedSizeBytes = 1024L,
            expectedSha256 = expected,
            copiedSha256 = null
        )
        assertFalse(missingActual.ok)
    }

    @Test
    fun pathTraversalAndSegmentGuards_rejectUnsafeInputsAndAcceptValid() {
        assertTrue(AtlasStorageCleaner.isSafeVaultSegment("batch_12345.bin"))
        assertFalse(AtlasStorageCleaner.isSafeVaultSegment(""))
        assertFalse(AtlasStorageCleaner.isSafeVaultSegment("."))
        assertFalse(AtlasStorageCleaner.isSafeVaultSegment(".."))
        assertFalse(AtlasStorageCleaner.isSafeVaultSegment("../escape"))
        assertFalse(AtlasStorageCleaner.isSafeVaultSegment("sub/file"))
        assertFalse(AtlasStorageCleaner.isSafeVaultSegment("sub\\file"))
        assertFalse(AtlasStorageCleaner.isSafeVaultSegment("C:evil"))
        assertFalse(AtlasStorageCleaner.isSafeVaultSegment("bad\u0000name"))
        assertFalse(AtlasStorageCleaner.isSafeVaultSegment("%2e%2e"))
        assertFalse(AtlasStorageCleaner.isSafeVaultSegment("foo%2fbar"))

        assertTrue(AtlasStorageCleaner.isSafeRestorePath("/storage/emulated/0/Download/old.tmp"))
        assertFalse(AtlasStorageCleaner.isSafeRestorePath(""))
        assertFalse(AtlasStorageCleaner.isSafeRestorePath("relative/path/file.tmp"))
        assertFalse(AtlasStorageCleaner.isSafeRestorePath("/storage/../etc/passwd"))
        assertFalse(AtlasStorageCleaner.isSafeRestorePath("/storage/./file.tmp"))
        assertFalse(AtlasStorageCleaner.isSafeRestorePath("/storage\\file.tmp"))
        assertFalse(AtlasStorageCleaner.isSafeRestorePath("C:/Windows/win.ini"))
        assertFalse(AtlasStorageCleaner.isSafeRestorePath("/storage/%2e%2e/secret"))
        assertFalse(AtlasStorageCleaner.isSafeRestorePath("/storage/bad\u0000.tmp"))

        assertEquals("archivo", AtlasStorageCleaner.sanitizeVaultFileName(".."))
        assertEquals("evil.bin", AtlasStorageCleaner.sanitizeVaultFileName("../../evil.bin"))
        assertFalse(AtlasStorageCleaner.sanitizeVaultFileName("a\\b\\c:*.tmp").contains("\\"))
    }

    @Test
    fun resolveSafeVaultChild_enforcesContainmentInsideBaseDir() {
        val tempBase = Files.createTempDirectory("atlas_cln01_vault").toFile()
        try {
            val valid = AtlasStorageCleaner.resolveSafeVaultChild(tempBase, "trash_batch_1")
            assertTrue(valid.isSuccess)
            assertTrue(valid.getOrThrow().canonicalPath.startsWith(tempBase.canonicalPath + File.separator))

            assertTrue(AtlasStorageCleaner.resolveSafeVaultChild(tempBase, "../outside").isFailure)
            assertTrue(AtlasStorageCleaner.resolveSafeVaultChild(tempBase, "..").isFailure)
            assertTrue(AtlasStorageCleaner.resolveSafeVaultChild(tempBase, "a/b").isFailure)
            assertTrue(AtlasStorageCleaner.resolveSafeVaultChild(tempBase, "a\\b").isFailure)
        } finally {
            tempBase.deleteRecursively()
        }
    }

    @Test
    fun resolveNonOverwritingDestinationAndName_avoidSilentOverwrite() {
        val tempDir = Files.createTempDirectory("atlas_cln01_restore").toFile()
        try {
            val original = File(tempDir, "reporte.tmp")
            original.writeText("contenido original")

            val firstCandidate = AtlasStorageCleaner.resolveNonOverwritingDestination(original)
            assertEquals("reporte (restaurado 1).tmp", firstCandidate.name)
            assertEquals("contenido original", original.readText())

            firstCandidate.writeText("primera copia")
            val secondCandidate = AtlasStorageCleaner.resolveNonOverwritingDestination(original)
            assertEquals("reporte (restaurado 2).tmp", secondCandidate.name)

            val noExt = File(tempDir, "archivo")
            noExt.writeText("x")
            assertEquals("archivo (restaurado 1)", AtlasStorageCleaner.resolveNonOverwritingDestination(noExt).name)
        } finally {
            tempDir.deleteRecursively()
        }

        val existing = setOf("nota.log", "Nota (restaurado 1).log")
        assertEquals("nota (restaurado 2).log", AtlasStorageCleaner.resolveNonOverwritingName(existing, "nota.log"))
        assertEquals("nueva.log", AtlasStorageCleaner.resolveNonOverwritingName(existing, "nueva.log"))
    }

    @Test
    fun computePermanentFreedBytes_countsOnlyVerifiedPermanentDeletion() {
        assertEquals(0L, AtlasStorageCleaner.computePermanentFreedBytes(5_000L, deleteSucceeded = false))
        assertEquals(5_000L, AtlasStorageCleaner.computePermanentFreedBytes(5_000L, deleteSucceeded = true))
        assertEquals(0L, AtlasStorageCleaner.computePermanentFreedBytes(-100L, deleteSucceeded = true))
        assertEquals(0L, AtlasStorageCleaner.computePermanentFreedBytes(0L, deleteSucceeded = true))
    }
}
