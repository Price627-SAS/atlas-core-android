package com.atlascore.android

import com.atlascore.android.core.system.AtlasStorageCleaner
import com.atlascore.android.core.system.CleanerFileItem
import com.atlascore.android.core.system.StorageSafetyClass
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class V440ScannerCancellationTest {

    @Test
    fun cancelBeforeStart_returnsEmptyAndCleansUpResources() = runBlocking {
        val cleaned = AtomicBoolean(false)
        val visited = AtomicInteger(0)
        val (items, cancelled) = AtlasStorageCleaner.runCancellableFolderScan(
            folders = listOf(
                "Descargas" to {
                    visited.incrementAndGet()
                    listOf("a.tmp")
                }
            ),
            isCancelled = { true },
            onCleanup = { cleaned.set(true) }
        )
        assertTrue(cancelled)
        assertTrue(items.isEmpty())
        assertEquals(0, visited.get())
        assertTrue(cleaned.get())
    }

    @Test
    fun cancelMidScan_preservesPartialItemsAndReleasesResources() = runBlocking {
        val cancelFlag = AtomicBoolean(false)
        val cleaned = AtomicBoolean(false)
        val progressFolders = mutableListOf<String>()
        val (items, cancelled) = AtlasStorageCleaner.runCancellableFolderScan(
            folders = listOf(
                "Cachés" to {
                    listOf("c1.tmp", "c2.tmp")
                },
                "CarpetaLenta" to {
                    cancelFlag.set(true)
                    listOf("l1.tmp")
                },
                "NoDebeLeer" to {
                    listOf("never.tmp")
                }
            ),
            isCancelled = { cancelFlag.get() },
            onFolderStart = { name, _, _ -> progressFolders += name },
            onCleanup = { cleaned.set(true) }
        )
        assertTrue(cancelled)
        assertEquals(listOf("c1.tmp", "c2.tmp", "l1.tmp"), items)
        assertFalse(progressFolders.contains("NoDebeLeer"))
        assertTrue(cleaned.get())
    }

    @Test
    fun slowFolderTimeout_skipsHangingFolderAndContinuesSafely() = runBlocking {
        val timedOut = mutableListOf<String>()
        val cleaned = AtomicBoolean(false)
        val (items, cancelled) = AtlasStorageCleaner.runCancellableFolderScan(
            folders = listOf(
                "Rapida1" to { listOf("ok1.tmp") },
                "Colgada" to {
                    delay(500L)
                    listOf("late.tmp")
                },
                "Rapida2" to { listOf("ok2.tmp") }
            ),
            perFolderTimeoutMs = 60L,
            onFolderTimeout = { timedOut += it },
            onCleanup = { cleaned.set(true) }
        )
        assertFalse(cancelled)
        assertEquals(listOf("Colgada"), timedOut)
        assertEquals(listOf("ok1.tmp", "ok2.tmp"), items)
        assertTrue(cleaned.get())
    }

    @Test
    fun groupingAndTrashExpiry_areDeterministic() {
        val now = 1_700_000_000_000L
        assertEquals(now + 7L * 86_400_000L, AtlasStorageCleaner.computeTrashExpiryMs(now))

        val items = listOf(
            CleanerFileItem("1", "a.tmp", "/cache/a.tmp", 1024L, "cache", now, "Caché", StorageSafetyClass.SAFE_CLEAN),
            CleanerFileItem("2", "b.pdf", "/docs/b.pdf", 2048L, "personal", now, "Documentos", StorageSafetyClass.PERSONAL_PROTECTED)
        )
        val bySafety = AtlasStorageCleaner.groupItemsBySafety(items)
        assertEquals(1, bySafety[StorageSafetyClass.SAFE_CLEAN]?.size)
        assertEquals(1, bySafety[StorageSafetyClass.PERSONAL_PROTECTED]?.size)

        val byOrigin = AtlasStorageCleaner.groupItemsByOrigin(items)
        assertEquals(1, byOrigin["Caché"]?.size)
        assertEquals(1, byOrigin["Documentos"]?.size)
    }
}
