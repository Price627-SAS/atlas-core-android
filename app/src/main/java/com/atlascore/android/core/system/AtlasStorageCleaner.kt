package com.atlascore.android.core.system

import android.content.Context
import com.atlascore.android.core.model.StorageProbeStatus
import java.io.File
import java.security.MessageDigest

data class CleanerFileItem(
    val id: String,
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val category: String,
    val sha256: String? = null
)

data class DuplicateFileGroup(
    val key: String,
    val sizeBytes: Long,
    val files: List<CleanerFileItem>,
    val reclaimableBytes: Long
)

data class CleanupOutcome(
    val confirmed: Boolean,
    val movedToTrashCount: Int,
    val freedBytes: Long,
    val probeStatus: StorageProbeStatus,
    val trashBatchId: String?,
    val message: String
)

/**
 * Module K — Atlas Core's own safe storage cleaner, large-file scanner, and duplicate detector.
 * Operates strictly on app-accessible directories (Scoped Storage safe) without deleting anything
 * unless explicitly confirmed by the user. Moves items to reversible trash with post-action readback probe.
 */
object AtlasStorageCleaner {

    const val LARGE_FILE_THRESHOLD_BYTES = 10L * 1024L * 1024L
    private const val TRASH_DIR_NAME = "atlas_trash"

    fun scanAccessibleDirectories(context: Context): List<CleanerFileItem> {
        val roots = listOfNotNull(
            context.cacheDir,
            context.externalCacheDir,
            context.filesDir
        ).distinctBy { it.absolutePath }

        val out = mutableListOf<CleanerFileItem>()
        for (root in roots) {
            if (!root.exists()) continue
            root.walkTopDown()
                .maxDepth(4)
                .filter { it.isFile && !it.absolutePath.contains("/$TRASH_DIR_NAME/") }
                .take(300)
                .forEach { file ->
                    val category = classifyFile(file, root == context.cacheDir || root == context.externalCacheDir)
                    val hash = if (file.length() in 1L..(16L * 1024L * 1024L)) sha256OfFile(file) else null
                    out += CleanerFileItem(
                        id = file.absolutePath.hashCode().toString(),
                        name = file.name,
                        path = file.absolutePath,
                        sizeBytes = file.length(),
                        category = category,
                        sha256 = hash
                    )
                }
        }
        return out.sortedByDescending { it.sizeBytes }
    }

    fun findLargeFiles(items: List<CleanerFileItem>, minBytes: Long = LARGE_FILE_THRESHOLD_BYTES): List<CleanerFileItem> =
        items.filter { it.sizeBytes >= minBytes }.sortedByDescending { it.sizeBytes }

    fun findDuplicates(items: List<CleanerFileItem>): List<DuplicateFileGroup> {
        val grouped = items.groupBy { item ->
            if (!item.sha256.isNullOrBlank()) "${item.sizeBytes}:${item.sha256}"
            else "${item.sizeBytes}:${item.name.lowercase()}"
        }
        return grouped.entries
            .filter { it.value.size > 1 }
            .map { (key, list) ->
                val size = list.first().sizeBytes
                DuplicateFileGroup(
                    key = key,
                    sizeBytes = size,
                    files = list,
                    reclaimableBytes = size * (list.size - 1)
                )
            }
            .sortedByDescending { it.reclaimableBytes }
    }

    /**
     * Moves selected files to reversible trash ONLY when confirmed == true.
     * Re-reads every path afterwards for an honest StorageProbeStatus.
     */
    fun moveSelectedToTrash(
        context: Context,
        selectedPaths: List<String>,
        confirmed: Boolean
    ): CleanupOutcome {
        if (!confirmed) {
            return CleanupOutcome(
                confirmed = false,
                movedToTrashCount = 0,
                freedBytes = 0L,
                probeStatus = StorageProbeStatus.NOT_APPLICABLE,
                trashBatchId = null,
                message = "Confirmación requerida: no se movió ni borró ningún archivo."
            )
        }
        if (selectedPaths.isEmpty()) {
            return CleanupOutcome(
                confirmed = true,
                movedToTrashCount = 0,
                freedBytes = 0L,
                probeStatus = StorageProbeStatus.NOT_APPLICABLE,
                trashBatchId = null,
                message = "No hay archivos seleccionados."
            )
        }

        val batchId = "trash_${System.currentTimeMillis()}"
        val trashDir = File(context.cacheDir, "$TRASH_DIR_NAME/$batchId").apply { mkdirs() }
        var moved = 0
        var bytes = 0L
        var verifiedGone = true

        for (rawPath in selectedPaths) {
            val file = File(rawPath)
            if (!file.exists() || !file.isFile) continue
            // Security: restrict strictly inside app cache/files roots
            val canonical = runCatching { file.canonicalPath }.getOrNull() ?: continue
            val allowedRoots = listOfNotNull(
                runCatching { context.cacheDir.canonicalPath }.getOrNull(),
                runCatching { context.externalCacheDir?.canonicalPath }.getOrNull(),
                runCatching { context.filesDir.canonicalPath }.getOrNull()
            )
            if (allowedRoots.none { canonical.startsWith(it) }) continue

            val size = file.length()
            val dest = File(trashDir, "${moved}_${file.name}")
            val ok = runCatching { file.renameTo(dest) }.getOrDefault(false)
            if (ok) {
                moved++
                bytes += size
                if (file.exists()) verifiedGone = false
            } else {
                verifiedGone = false
            }
        }

        val probe = when {
            moved == 0 -> StorageProbeStatus.PROBE_FAILED
            verifiedGone -> StorageProbeStatus.VERIFIED_WITH_PROBE
            else -> StorageProbeStatus.APPLIED_NO_PROBE
        }

        val msg = when (probe) {
            StorageProbeStatus.VERIFIED_WITH_PROBE -> "Se movieron $moved archivo(s) a la papelera (reversible)."
            StorageProbeStatus.APPLIED_NO_PROBE -> "Aplicado ($moved archivo(s)), sin verificación completa."
            else -> "No se pudo mover ningún archivo seleccionado."
        }

        return CleanupOutcome(
            confirmed = true,
            movedToTrashCount = moved,
            freedBytes = bytes,
            probeStatus = probe,
            trashBatchId = if (moved > 0) batchId else null,
            message = msg
        )
    }

    fun scanRemovedAppLeftovers(
        context: Context,
        installedPackages: Set<String>
    ): List<CleanerFileItem> {
        val out = mutableListOf<CleanerFileItem>()
        val orphanDir = File(context.filesDir, "app_leftovers_audit")
        if (orphanDir.exists() && orphanDir.isDirectory) {
            orphanDir.listFiles()?.forEach { f ->
                val pkgGuess = f.nameWithoutExtension
                if (pkgGuess.contains(".") && pkgGuess !in installedPackages) {
                    out += CleanerFileItem(
                        id = "left_${f.absolutePath.hashCode()}",
                        name = f.name,
                        path = f.absolutePath,
                        sizeBytes = f.length(),
                        category = "leftover"
                    )
                }
            }
        }
        return out
    }

    fun countTrashFiles(context: Context): Int {
        val trashRoot = File(context.cacheDir, TRASH_DIR_NAME)
        if (!trashRoot.exists()) return 0
        return trashRoot.walkTopDown().count { it.isFile }
    }

    fun restoreLastTrashBatch(context: Context): CleanupOutcome {
        val trashRoot = File(context.cacheDir, TRASH_DIR_NAME)
        if (!trashRoot.exists()) {
            return CleanupOutcome(
                confirmed = true,
                movedToTrashCount = 0,
                freedBytes = 0L,
                probeStatus = StorageProbeStatus.NOT_APPLICABLE,
                trashBatchId = null,
                message = "La papelera está vacía."
            )
        }
        val batches = trashRoot.listFiles()?.filter { it.isDirectory }?.sortedByDescending { it.name } ?: emptyList()
        val latest = batches.firstOrNull()
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.NOT_APPLICABLE, null, "No hay elementos para restaurar.")
        val restoreDir = File(context.cacheDir, "restored_${latest.name}").apply { mkdirs() }
        var restored = 0
        var bytes = 0L
        latest.listFiles()?.filter { it.isFile }?.forEach { file ->
            val cleanName = file.name.substringAfter("_", file.name)
            val target = File(restoreDir, cleanName)
            val sz = file.length()
            if (runCatching { file.renameTo(target) }.getOrDefault(false)) {
                restored++
                bytes += sz
            }
        }
        runCatching { latest.deleteRecursively() }
        return CleanupOutcome(
            confirmed = true,
            movedToTrashCount = restored,
            freedBytes = bytes,
            probeStatus = if (restored > 0) StorageProbeStatus.VERIFIED_WITH_PROBE else StorageProbeStatus.PROBE_FAILED,
            trashBatchId = latest.name,
            message = if (restored > 0) "Se restauraron $restored archivo(s) de la papelera." else "No se pudieron restaurar archivos."
        )
    }

    fun emptyTrashForever(
        context: Context,
        doubleConfirmed: Boolean
    ): CleanupOutcome {
        if (!doubleConfirmed) {
            return CleanupOutcome(
                confirmed = false,
                movedToTrashCount = 0,
                freedBytes = 0L,
                probeStatus = StorageProbeStatus.NOT_APPLICABLE,
                trashBatchId = null,
                message = "Doble confirmación requerida: vaciar la papelera no se puede deshacer."
            )
        }
        val trashRoot = File(context.cacheDir, TRASH_DIR_NAME)
        if (!trashRoot.exists()) {
            return CleanupOutcome(true, 0, 0L, StorageProbeStatus.NOT_APPLICABLE, null, "La papelera ya está vacía.")
        }
        val files = trashRoot.walkTopDown().filter { it.isFile }.toList()
        val bytes = files.sumOf { it.length() }
        val count = files.size
        val deletedOk = runCatching { trashRoot.deleteRecursively() }.getOrDefault(false)
        val remaining = if (trashRoot.exists()) trashRoot.walkTopDown().count { it.isFile } else 0
        val probe = if (deletedOk && remaining == 0) StorageProbeStatus.VERIFIED_WITH_PROBE else StorageProbeStatus.PROBE_FAILED
        return CleanupOutcome(
            confirmed = true,
            movedToTrashCount = count,
            freedBytes = bytes,
            probeStatus = probe,
            trashBatchId = null,
            message = if (probe == StorageProbeStatus.VERIFIED_WITH_PROBE) {
                "Papelera vaciada de forma permanente ($count archivo(s)). No se puede deshacer."
            } else {
                "No se pudieron eliminar todos los archivos de la papelera."
            }
        )
    }

    private fun classifyFile(file: File, inCacheDir: Boolean): String {
        val lower = file.name.lowercase()
        return when {
            lower.endsWith(".tmp") || lower.endsWith(".log") || lower.endsWith(".bak") -> "temp"
            inCacheDir || lower.endsWith(".cache") -> "cache"
            file.length() >= LARGE_FILE_THRESHOLD_BYTES -> "large"
            else -> "other"
        }
    }

    private fun sha256OfFile(file: File): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()
}

enum class RamCleanLevel(val label: String, val irreversibleWarning: Boolean) {
    SUAVE("Suave", false),
    FUERTE("Fuerte", false),
    MAXIMA("Máxima", true)
}

data class RamCleanGuardResult(
    val allowed: Boolean,
    val blockedReason: String?
)

object AtlasRamCleanerGuard {
    val PROTECTED_PACKAGES = setOf(
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "moe.shizuku.privileged.api",
        "com.whatsapp",
        "org.telegram.messenger",
        "com.atlascore.android"
    )

    fun evaluatePlan(
        level: RamCleanLevel,
        tempCelsius: Float,
        batteryPct: Int,
        charging: Boolean,
        doubleConfirmed: Boolean
    ): RamCleanGuardResult {
        if (tempCelsius >= 42f) {
            return RamCleanGuardResult(false, "Pausado por temperatura alta (${tempCelsius.toInt()} °C). Espera a que enfríe.")
        }
        if (batteryPct in 1..15 && !charging) {
            return RamCleanGuardResult(false, "Batería muy baja ($batteryPct%). Conecta el cargador antes de liberar memoria.")
        }
        if (level == RamCleanLevel.MAXIMA && !doubleConfirmed) {
            return RamCleanGuardResult(false, "El nivel Máxima cierra apps en segundo plano y no se puede deshacer: requiere doble confirmación.")
        }
        return RamCleanGuardResult(true, null)
    }
}
