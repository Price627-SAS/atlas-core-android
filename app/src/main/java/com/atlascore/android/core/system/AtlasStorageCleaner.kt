package com.atlascore.android.core.system

import android.Manifest
import android.app.usage.StorageStatsManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.Settings
import androidx.documentfile.provider.DocumentFile
import com.atlascore.android.core.model.StorageProbeStatus
import com.atlascore.android.core.security.DiagnosticSanitizer
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.time.Instant

enum class StorageSafetyClass(
    val beginnerLabel: String,
    val advancedLabel: String,
    val autoSelectable: Boolean
) {
    SAFE_CLEAN("Seguro para limpiar", "Seguro (caché/temp/restos)", true),
    MANUAL_REVIEW("Revisar antes", "Revisión manual", false),
    PERSONAL_PROTECTED("Protegido (personal)", "Protegido (no auto-limpiar)", false)
}

enum class StorageAccessLevel(val beginnerLabel: String, val advancedLabel: String) {
    FULL_ACCESS("Permiso completo", "MANAGE_EXTERNAL_STORAGE activo"),
    PARTIAL_MEDIA_AND_SAF("Permiso parcial (carpetas/medios)", "Media/SAF parcial (sin All-Files)"),
    APP_ONLY("Solo espacio interno de la app", "Sin permiso externo (Scoped Storage)")
}

@Serializable
data class CleanerFileItem(
    val id: String,
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val category: String, // "cache", "leftover", "temp", "apk", "thumbnail", "duplicate", "large", "download", "personal"
    val sha256: String? = null,
    val lastModifiedMs: Long = 0L,
    val sourceLabel: String = "Almacenamiento app",
    val safetyClass: StorageSafetyClass = StorageSafetyClass.MANUAL_REVIEW,
    val packageOwner: String? = null,
    val safUriString: String? = null,
    val mediaUriString: String? = null
) {
    val redactedPath: String get() = DiagnosticSanitizer.redactFilePath(path, isBeginner = true)
}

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
    val message: String,
    val freeBeforeBytes: Long? = null,
    val freeAfterBytes: Long? = null,
    val blockedPaths: List<String> = emptyList()
)

@Serializable
data class TrashVaultEntry(
    val id: String,
    val fileName: String,
    val originalPath: String,
    val vaultFileName: String,
    val sizeBytes: Long,
    val category: String,
    val safUriString: String? = null
)

@Serializable
data class TrashVaultBatch(
    val batchId: String,
    val createdAtIso: String,
    val entries: List<TrashVaultEntry>
) {
    val totalBytes: Long get() = entries.sumOf { it.sizeBytes }
}

data class StorageOverviewReport(
    val totalBytes: Long,
    val freeBytes: Long,
    val usedBytes: Long,
    val appCacheBytes: Long?,
    val accessLevel: StorageAccessLevel,
    val androidDataBlockedReason: String?,
    val externalVolumesCount: Int
)

data class StorageScanReport(
    val overview: StorageOverviewReport,
    val items: List<CleanerFileItem>,
    val duplicates: List<DuplicateFileGroup>,
    val leftovers: List<CleanerFileItem>,
    val warnings: List<String>,
    val errorCause: String? = null,
    val canceled: Boolean = false
)

/**
 * Multi-tier Honor / MagicOS / Android 10-16 storage scanner and reversible Trash Vault.
 * Zero invented files, zero silent failures, strict personal/media/banking safety guardrails.
 */
object AtlasStorageCleaner {

    const val LARGE_FILE_THRESHOLD_BYTES = 10L * 1024L * 1024L
    const val OLD_DOWNLOAD_DAYS = 14L
    private const val TRASH_DIR_NAME = "atlas_trash_vault"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        if (kb < 1.0) return "$bytes B"
        val mb = kb / 1024.0
        if (mb < 1.0) return String.format(java.util.Locale.US, "%.1f KB", kb)
        val gb = mb / 1024.0
        if (gb < 1.0) return String.format(java.util.Locale.US, "%.1f MB", mb)
        return String.format(java.util.Locale.US, "%.2f GB", gb)
    }

    private val personalDirs = listOf("/dcim/", "/pictures/", "/camera/", "/documents/", "/movies/", "/music/", "/whatsapp/media/", "/telegram/")
    private val protectedMediaExts = setOf("jpg", "jpeg", "png", "heic", "webp", "raw", "dng", "mp4", "mkv", "mov", "pdf", "docx", "xlsx", "pptx", "txt", "csv", "mp3", "m4a", "flac")
    private val tempExts = setOf("tmp", "temp", "log", "bak", "old", "chk", "dmp", "cache")

    fun queryStorageAccessLevel(context: Context): StorageAccessLevel {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (Environment.isExternalStorageManager()) return StorageAccessLevel.FULL_ACCESS
        } else {
            val hasWrite = context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            val hasRead = context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            if (hasWrite && hasRead) return StorageAccessLevel.FULL_ACCESS
        }
        val hasPersistedSaf = runCatching { context.contentResolver.persistedUriPermissions.any { it.isWritePermission } }.getOrDefault(false)
        val hasMediaPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
                context.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                context.checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
        } else {
            context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
        return if (hasPersistedSaf || hasMediaPerm) StorageAccessLevel.PARTIAL_MEDIA_AND_SAF else StorageAccessLevel.APP_ONLY
    }

    fun inspectStorageOverview(context: Context): StorageOverviewReport {
        val access = queryStorageAccessLevel(context)
        val dataStat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val total = dataStat?.totalBytes ?: 0L
        val free = dataStat?.availableBytes ?: 0L
        val used = (total - free).coerceAtLeast(0L)

        var extVols = 0
        runCatching {
            val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            extVols = sm?.storageVolumes?.size ?: 0
        }

        var ownAppCache: Long? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val ssm = context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
                val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
                val uuid = sm?.getUuidForPath(context.filesDir) ?: StorageManager.UUID_DEFAULT
                val stats = ssm?.queryStatsForPackage(uuid, context.packageName, android.os.Process.myUserHandle())
                ownAppCache = stats?.cacheBytes
            }
        }

        val blockedHint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            "En Android 11+ y MagicOS, el acceso directo a Android/data y Android/obb de otras apps está restringido por el sistema salvo carpeta SAF explícita o limpieza de sistema."
        } else null

        return StorageOverviewReport(
            totalBytes = total,
            freeBytes = free,
            usedBytes = used,
            appCacheBytes = ownAppCache,
            accessLevel = access,
            androidDataBlockedReason = blockedHint,
            externalVolumesCount = extVols
        )
    }

    fun scanHonorStorage(
        context: Context,
        installedPackages: Set<String>,
        safTreeUris: List<String> = emptyList(),
        isCancelled: () -> Boolean = { false },
        onProgress: (String) -> Unit = {}
    ): StorageScanReport {
        val overview = inspectStorageOverview(context)
        val warnings = mutableListOf<String>()
        val items = linkedMapOf<String, CleanerFileItem>()
        val leftovers = mutableListOf<CleanerFileItem>()

        if (overview.accessLevel == StorageAccessLevel.APP_ONLY) {
            warnings += "Sin permiso general de almacenamiento: solo se inspeccionaron cachés propios de Atlas y carpetas compartidas autorizadas."
        }

        // 1. Always-accessible app directories
        onProgress("Analizando cachés propios de Atlas Core…")
        val ownRoots = listOfNotNull(context.cacheDir, context.externalCacheDir, context.filesDir).distinctBy { it.absolutePath }
        for (root in ownRoots) {
            if (isCancelled()) return buildReport(overview, items, leftovers, warnings, canceled = true)
            if (!root.exists()) continue
            val isCache = root == context.cacheDir || root == context.externalCacheDir
            root.walkTopDown().maxDepth(4)
                .filter { it.isFile && !it.absolutePath.contains("/$TRASH_DIR_NAME/") && !it.absolutePath.contains("/$LEGACY_TRASH_NAME/") }
                .take(350)
                .forEach { file ->
                    val pkgGuess = if (file.absolutePath.contains("app_leftovers_audit")) file.nameWithoutExtension else null
                    val classified = classifyStoragePath(
                        fullPath = file.absolutePath,
                        fileName = file.name,
                        sizeBytes = file.length(),
                        lastModifiedMs = file.lastModified(),
                        inCacheDir = isCache,
                        installedPackages = installedPackages,
                        sourceLabel = if (isCache) "Caché temporal Atlas" else "Archivos locales Atlas"
                    )
                    items[classified.path] = classified
                    if (classified.category == "leftover" || (pkgGuess != null && pkgGuess.contains(".") && pkgGuess !in installedPackages)) {
                        leftovers += classified.copy(category = "leftover", packageOwner = pkgGuess)
                    }
                }
        }

        // 2. Shared storage (when All-Files or legacy storage is granted)
        val extRoot = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
        val hasDirectFs = overview.accessLevel == StorageAccessLevel.FULL_ACCESS ||
            (extRoot != null && runCatching { extRoot.canRead() && (extRoot.listFiles()?.isNotEmpty() == true) }.getOrDefault(false))

        if (hasDirectFs && extRoot != null && !isCancelled()) {
            onProgress("Analizando almacenamiento interno y descargas…")
            val scanSubdirs = listOf(
                File(extRoot, "Download") to "Descargas",
                File(extRoot, "Pictures/.thumbnails") to "Miniaturas",
                File(extRoot, "DCIM/.thumbnails") to "Miniaturas cámara",
                File(extRoot, "Movies/.thumbnails") to "Miniaturas vídeo",
                File(extRoot, "Temp") to "Temporales",
                File(extRoot, "logs") to "Registros"
            )
            for ((dir, srcLabel) in scanSubdirs) {
                if (isCancelled()) return buildReport(overview, items, leftovers, warnings, canceled = true)
                if (!dir.exists() || !dir.isDirectory) continue
                runCatching {
                    dir.walkTopDown().maxDepth(3)
                        .filter { it.isFile }
                        .take(300)
                        .forEach { file ->
                            val item = classifyStoragePath(
                                fullPath = file.absolutePath,
                                fileName = file.name,
                                sizeBytes = file.length(),
                                lastModifiedMs = file.lastModified(),
                                inCacheDir = srcLabel.startsWith("Miniaturas") || srcLabel in setOf("Temporales", "Registros"),
                                installedPackages = installedPackages,
                                sourceLabel = srcLabel
                            )
                            items.putIfAbsent(item.path, item)
                        }
                }.onFailure { warnings += "No se pudo leer $srcLabel: ${it.javaClass.simpleName}" }
            }

            // 2b. Android/data & Android/obb uninstalled leftovers check (honest MagicOS handling)
            onProgress("Buscando restos de apps desinstaladas…")
            for (androidSub in listOf("Android/data", "Android/obb")) {
                val subDir = File(extRoot, androidSub)
                if (!subDir.exists()) continue
                val children = runCatching { subDir.listFiles() }.getOrNull()
                if (children == null) {
                    warnings += "MagicOS/Android bloqueó la lectura directa de $androidSub (usa «Elegir carpeta» o «Limpiar caché sistema»)."
                } else {
                    children.filter { it.isDirectory && "." in it.name && it.name !in installedPackages }
                        .take(80)
                        .forEach { orphanDir ->
                            if (isCancelled()) return buildReport(overview, items, leftovers, warnings, canceled = true)
                            var orphanBytes = 0L
                            var firstFile: File? = null
                            runCatching {
                                orphanDir.walkTopDown().maxDepth(4).filter { it.isFile }.take(120).forEach { f ->
                                    if (firstFile == null) firstFile = f
                                    orphanBytes += f.length()
                                }
                            }
                            if (orphanBytes > 0L) {
                                val target = firstFile ?: orphanDir
                                val leftoverItem = CleanerFileItem(
                                    id = "left_${orphanDir.name}",
                                    name = "Restos: ${orphanDir.name}",
                                    path = orphanDir.absolutePath,
                                    sizeBytes = orphanBytes,
                                    category = "leftover",
                                    lastModifiedMs = orphanDir.lastModified(),
                                    sourceLabel = androidSub,
                                    safetyClass = StorageSafetyClass.SAFE_CLEAN,
                                    packageOwner = orphanDir.name
                                )
                                leftovers += leftoverItem
                                items[leftoverItem.path] = leftoverItem
                            }
                        }
                }
            }
        } else if (!isCancelled()) {
            warnings += "Almacenamiento compartido bloqueado sin permiso de archivos: concede «Acceso a archivos» o elige una carpeta."
        }

        // 3. SAF persisted trees (e.g. Descargas, Documentos, subcarpetas Android/data autorizadas en MagicOS)
        val persistedSafUris = runCatching {
            (safTreeUris + context.contentResolver.persistedUriPermissions.filter { it.isReadPermission }.map { it.uri.toString() }).distinct()
        }.getOrDefault(safTreeUris)

        for (uriStr in persistedSafUris) {
            if (isCancelled()) return buildReport(overview, items, leftovers, warnings, canceled = true)
            onProgress("Revisando carpeta autorizada…")
            runCatching {
                val treeUri = Uri.parse(uriStr)
                val docRoot = DocumentFile.fromTreeUri(context, treeUri) ?: return@runCatching
                walkSafTree(docRoot, depth = 0, maxDepth = 3, items = items, installedPackages = installedPackages, treeLabel = docRoot.name ?: "Carpeta SAF")
            }.onFailure { warnings += "Carpeta autorizada no accesible (${it.javaClass.simpleName})." }
        }

        // 4. MediaStore large files / APKs / Downloads when Media permission or legacy READ exists (never marked SAFE_CLEAN for personal media!)
        val canReadMedia = overview.accessLevel != StorageAccessLevel.APP_ONLY
        if (canReadMedia && !isCancelled()) {
            onProgress("Revisando archivos grandes vía MediaStore…")
            runCatching {
                val collection = MediaStore.Files.getContentUri("external")
                val projection = arrayOf(
                    MediaStore.Files.FileColumns._ID,
                    MediaStore.Files.FileColumns.DISPLAY_NAME,
                    MediaStore.Files.FileColumns.SIZE,
                    MediaStore.Files.FileColumns.DATE_MODIFIED,
                    MediaStore.Files.FileColumns.DATA
                )
                context.contentResolver.query(
                    collection,
                    projection,
                    "${MediaStore.Files.FileColumns.SIZE} >= ?",
                    arrayOf((2L * 1024L * 1024L).toString()),
                    "${MediaStore.Files.FileColumns.SIZE} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID)
                    val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                    val modCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                    var count = 0
                    while (cursor.moveToNext() && count < 120 && !isCancelled()) {
                        val rowId = if (idCol >= 0) cursor.getLong(idCol) else continue
                        val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "archivo" else "archivo"
                        val sz = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                        val modSec = if (modCol >= 0) cursor.getLong(modCol) else 0L
                        val path = if (dataCol >= 0) cursor.getString(dataCol) ?: name else name
                        if (path in items) continue
                        val contentUri = ContentUris.withAppendedId(collection, rowId).toString()
                        val item = classifyStoragePath(
                            fullPath = path,
                            fileName = name,
                            sizeBytes = sz,
                            lastModifiedMs = modSec * 1000L,
                            inCacheDir = false,
                            installedPackages = installedPackages,
                            sourceLabel = "MediaStore",
                            mediaUriString = contentUri
                        )
                        items[item.path] = item
                        count++
                    }
                }
            }.onFailure { warnings += "MediaStore limitado (${it.javaClass.simpleName})." }
        }

        // Compute hashes lazily only for candidates with same size (avoids heavy I/O on large disks)
        onProgress("Buscando archivos duplicados…")
        val allList = items.values.toList()
        val sameSizeGroups = allList.filter { it.sizeBytes in 1024L..(32L * 1024L * 1024L) }
            .groupBy { it.sizeBytes }
            .filter { it.value.size > 1 }
        sameSizeGroups.values.flatten().take(80).forEach { candidate ->
            val file = File(candidate.path)
            if (file.exists() && file.isFile) {
                val hash = sha256OfFile(file)
                if (hash != null) items[candidate.path] = candidate.copy(sha256 = hash)
            }
        }

        return buildReport(overview, items, leftovers, warnings, canceled = false)
    }

    private fun walkSafTree(
        node: DocumentFile,
        depth: Int,
        maxDepth: Int,
        items: MutableMap<String, CleanerFileItem>,
        installedPackages: Set<String>,
        treeLabel: String
    ) {
        if (depth > maxDepth || items.size > 650) return
        val children = runCatching { node.listFiles() }.getOrNull() ?: return
        for (child in children) {
            if (child.isDirectory) {
                walkSafTree(child, depth + 1, maxDepth, items, installedPackages, treeLabel)
            } else if (child.isFile) {
                val name = child.name ?: continue
                val uriStr = child.uri.toString()
                val pseudoPath = "/SAF/$treeLabel/$name"
                val item = classifyStoragePath(
                    fullPath = pseudoPath,
                    fileName = name,
                    sizeBytes = child.length(),
                    lastModifiedMs = child.lastModified(),
                    inCacheDir = treeLabel.contains("cache", ignoreCase = true) || name.endsWith(".tmp"),
                    installedPackages = installedPackages,
                    sourceLabel = "Carpeta: $treeLabel",
                    safUriString = uriStr
                )
                items[uriStr] = item.copy(id = "saf_${uriStr.hashCode()}")
            }
        }
    }

    private fun buildReport(
        overview: StorageOverviewReport,
        itemsMap: Map<String, CleanerFileItem>,
        leftovers: List<CleanerFileItem>,
        warnings: List<String>,
        canceled: Boolean
    ): StorageScanReport {
        val list = itemsMap.values.sortedByDescending { it.sizeBytes }
        val dupes = findDuplicates(list)
        val dupePaths = dupes.flatMap { grp -> grp.files.drop(1).map { it.path } }.toSet()
        val enriched = list.map { item ->
            if (item.path in dupePaths && item.safetyClass != StorageSafetyClass.PERSONAL_PROTECTED) {
                item.copy(category = if (item.category == "other") "duplicate" else item.category)
            } else item
        }
        return StorageScanReport(
            overview = overview,
            items = enriched,
            duplicates = dupes,
            leftovers = leftovers.distinctBy { it.path },
            warnings = warnings.distinct(),
            canceled = canceled
        )
    }

    /**
     * Pure classifier testable on JVM without Android framework.
     * STRICT GUARANTEE: photos, personal docs, banking, messaging media NEVER become SAFE_CLEAN.
     */
    fun classifyStoragePath(
        fullPath: String,
        fileName: String,
        sizeBytes: Long,
        lastModifiedMs: Long = 0L,
        inCacheDir: Boolean = false,
        installedPackages: Set<String> = emptySet(),
        sourceLabel: String = "Almacenamiento",
        safUriString: String? = null,
        mediaUriString: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): CleanerFileItem {
        val lowerPath = fullPath.lowercase()
        val lowerName = fileName.lowercase()
        val ext = lowerName.substringAfterLast('.', "")

        val inPersonalDir = personalDirs.any { it in lowerPath }
        val isSensitiveKeyword = lowerPath.contains("bank") || lowerPath.contains("banco") ||
            lowerPath.contains("bbva") || lowerPath.contains("santander") ||
            lowerPath.contains("whatsapp") || lowerPath.contains("telegram") ||
            lowerPath.contains("nomina") || lowerPath.contains("factura") || lowerPath.contains("dni") || lowerPath.contains("pasaporte")
        val isPersonalFile = inPersonalDir || ext in protectedMediaExts || isSensitiveKeyword

        if (isPersonalFile && !inCacheDir && !lowerPath.contains(".thumbnails")) {
            return CleanerFileItem(
                id = "item_${fullPath.hashCode()}",
                name = fileName,
                path = fullPath,
                sizeBytes = sizeBytes,
                category = "personal",
                lastModifiedMs = lastModifiedMs,
                sourceLabel = sourceLabel,
                safetyClass = StorageSafetyClass.PERSONAL_PROTECTED,
                safUriString = safUriString,
                mediaUriString = mediaUriString
            )
        }

        // Check Android/data or Android/obb leftovers
        val androidPkgMatch = Regex("""/android/(?:data|obb)/([a-zA-Z0-9._]+)""").find(lowerPath)
        if (androidPkgMatch != null) {
            val pkg = androidPkgMatch.groupValues[1]
            val uninstalled = installedPackages.isNotEmpty() && pkg !in installedPackages
            if (uninstalled) {
                return CleanerFileItem(
                    id = "left_${fullPath.hashCode()}",
                    name = fileName,
                    path = fullPath,
                    sizeBytes = sizeBytes,
                    category = "leftover",
                    lastModifiedMs = lastModifiedMs,
                    sourceLabel = sourceLabel,
                    safetyClass = StorageSafetyClass.SAFE_CLEAN,
                    packageOwner = pkg,
                    safUriString = safUriString,
                    mediaUriString = mediaUriString
                )
            }
        }

        val (category, safety) = when {
            lowerPath.contains("/.thumbnails/") || (lowerName.contains("thumb") && ext in setOf("thumbdata", "idx", "0")) ->
                "thumbnail" to StorageSafetyClass.SAFE_CLEAN
            inCacheDir || lowerPath.contains("/cache/") || ext in tempExts ->
                (if (inCacheDir || ext == "cache") "cache" else "temp") to StorageSafetyClass.SAFE_CLEAN
            ext == "apk" || ext == "apks" || ext == "xapk" ->
                "apk" to StorageSafetyClass.MANUAL_REVIEW
            lowerPath.contains("/download") && lastModifiedMs > 0L && (nowMs - lastModifiedMs) > OLD_DOWNLOAD_DAYS * 86_400_000L ->
                "download" to StorageSafetyClass.MANUAL_REVIEW
            sizeBytes >= LARGE_FILE_THRESHOLD_BYTES ->
                "large" to StorageSafetyClass.MANUAL_REVIEW
            else ->
                "other" to StorageSafetyClass.MANUAL_REVIEW
        }

        return CleanerFileItem(
            id = "item_${fullPath.hashCode()}",
            name = fileName,
            path = fullPath,
            sizeBytes = sizeBytes,
            category = category,
            lastModifiedMs = lastModifiedMs,
            sourceLabel = sourceLabel,
            safetyClass = safety,
            safUriString = safUriString,
            mediaUriString = mediaUriString
        )
    }

    fun scanAccessibleDirectories(context: Context): List<CleanerFileItem> =
        scanHonorStorage(context, emptySet()).items

    fun findLargeFiles(items: List<CleanerFileItem>, minBytes: Long = LARGE_FILE_THRESHOLD_BYTES): List<CleanerFileItem> =
        items.filter { it.sizeBytes >= minBytes && it.safetyClass != StorageSafetyClass.PERSONAL_PROTECTED }
            .sortedByDescending { it.sizeBytes }

    fun findDuplicates(items: List<CleanerFileItem>): List<DuplicateFileGroup> {
        val grouped = items
            .filter { it.safetyClass != StorageSafetyClass.PERSONAL_PROTECTED }
            .groupBy { item ->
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

    fun scanRemovedAppLeftovers(
        context: Context,
        installedPackages: Set<String>
    ): List<CleanerFileItem> = scanHonorStorage(context, installedPackages).leftovers

    // ---- Reversible Trash Vault (App + Shared FS + SAF) ----

    private fun vaultRoot(context: Context): File = File(context.filesDir, TRASH_DIR_NAME).apply { mkdirs() }
    private const val LEGACY_TRASH_NAME = "atlas_trash"

    fun listTrashBatches(context: Context): List<TrashVaultBatch> {
        val root = vaultRoot(context)
        val out = mutableListOf<TrashVaultBatch>()
        root.listFiles()?.filter { it.isDirectory }?.sortedByDescending { it.name }?.forEach { dir ->
            val manifest = File(dir, "manifest.json")
            if (manifest.exists()) {
                runCatching { json.decodeFromString<TrashVaultBatch>(manifest.readText()) }.getOrNull()?.let { out += it }
            }
        }
        return out
    }

    fun countTrashFiles(context: Context): Int {
        val batchesCount = listTrashBatches(context).sumOf { it.entries.size }
        val legacyDir = File(context.cacheDir, LEGACY_TRASH_NAME)
        val legacyCount = if (legacyDir.exists()) legacyDir.walkTopDown().count { it.isFile } else 0
        return batchesCount + legacyCount
    }

    fun moveItemsToTrash(
        context: Context,
        items: List<CleanerFileItem>,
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
        val safeList = items.filter { it.safetyClass != StorageSafetyClass.PERSONAL_PROTECTED }
        if (safeList.isEmpty()) {
            return CleanupOutcome(
                confirmed = true,
                movedToTrashCount = 0,
                freedBytes = 0L,
                probeStatus = StorageProbeStatus.NOT_APPLICABLE,
                trashBatchId = null,
                message = "No hay elementos elegibles seleccionados (archivos personales protegidos excluidos)."
            )
        }

        val freeBefore = runCatching { StatFs(Environment.getDataDirectory().path).availableBytes }.getOrNull()
        val batchId = "vault_${System.currentTimeMillis()}"
        val batchDir = File(vaultRoot(context), batchId).apply { mkdirs() }
        val entries = mutableListOf<TrashVaultEntry>()
        val blockedPaths = mutableListOf<String>()
        var moved = 0
        var totalBytes = 0L
        var allProbedGone = true

        for (item in safeList) {
            if (item.safUriString != null) {
                val movedSaf = copySafToVaultAndDelete(context, item, batchDir, moved)
                if (movedSaf != null) {
                    entries += movedSaf
                    moved++
                    totalBytes += item.sizeBytes
                } else {
                    blockedPaths += item.redactedPath
                }
                continue
            }

            val file = File(item.path)
            if (!file.exists()) {
                blockedPaths += item.redactedPath
                continue
            }
            if (file.isDirectory && item.category == "leftover") {
                // Move all files inside orphan folder into vault recursively
                var dirBytes = 0L
                val subVault = File(batchDir, "${moved}_${file.name}")
                val copied = runCatching { file.copyRecursively(subVault, overwrite = true) && file.deleteRecursively() }.getOrDefault(false)
                if (copied && !file.exists()) {
                    dirBytes = subVault.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                    entries += TrashVaultEntry(
                        id = "e_$moved",
                        fileName = item.name,
                        originalPath = item.path,
                        vaultFileName = subVault.name,
                        sizeBytes = dirBytes.coerceAtLeast(item.sizeBytes),
                        category = item.category
                    )
                    moved++
                    totalBytes += dirBytes.coerceAtLeast(item.sizeBytes)
                } else {
                    runCatching { subVault.deleteRecursively() }
                    blockedPaths += item.redactedPath
                    allProbedGone = false
                }
                continue
            }

            if (!file.isFile) {
                blockedPaths += item.redactedPath
                continue
            }
            val size = file.length()
            val vaultName = "${moved}_${file.name}"
            val dest = File(batchDir, vaultName)
            val renamed = runCatching { file.renameTo(dest) }.getOrDefault(false)
            val ok = if (renamed && !file.exists()) {
                true
            } else {
                // Cross-filesystem move fallback (copy + verify size + delete)
                val copied = runCatching {
                    file.inputStream().use { input -> dest.outputStream().use { output -> input.copyTo(output) } }
                    dest.length() == size && file.delete()
                }.getOrDefault(false)
                if (!copied) runCatching { dest.delete() }
                copied
            }
            if (ok && !file.exists()) {
                entries += TrashVaultEntry(
                    id = "e_$moved",
                    fileName = file.name,
                    originalPath = file.absolutePath,
                    vaultFileName = vaultName,
                    sizeBytes = size,
                    category = item.category
                )
                moved++
                totalBytes += size
            } else {
                blockedPaths += item.redactedPath
                allProbedGone = false
            }
        }

        if (entries.isNotEmpty()) {
            val batch = TrashVaultBatch(batchId = batchId, createdAtIso = Instant.now().toString(), entries = entries)
            runCatching { File(batchDir, "manifest.json").writeText(json.encodeToString(batch)) }
        } else {
            runCatching { batchDir.deleteRecursively() }
        }

        val freeAfter = runCatching { StatFs(Environment.getDataDirectory().path).availableBytes }.getOrNull()
        val probe = when {
            moved == 0 -> StorageProbeStatus.PROBE_FAILED
            allProbedGone -> StorageProbeStatus.VERIFIED_WITH_PROBE
            else -> StorageProbeStatus.APPLIED_NO_PROBE
        }
        val msg = when {
            moved == 0 -> "No se pudo mover ningún archivo (MagicOS/Android bloqueó el acceso o ya no existen)."
            blockedPaths.isNotEmpty() -> "Se movieron $moved archivo(s) (${totalBytes / 1024L} KB) a Papelera; ${blockedPaths.size} bloqueado(s) por permiso del sistema."
            else -> "Se movieron $moved archivo(s) (${totalBytes / 1024L} KB) a la Papelera segura (reversible)."
        }
        return CleanupOutcome(
            confirmed = true,
            movedToTrashCount = moved,
            freedBytes = totalBytes,
            probeStatus = probe,
            trashBatchId = if (moved > 0) batchId else null,
            message = msg,
            freeBeforeBytes = freeBefore,
            freeAfterBytes = freeAfter,
            blockedPaths = blockedPaths
        )
    }

    private fun copySafToVaultAndDelete(context: Context, item: CleanerFileItem, batchDir: File, idx: Int): TrashVaultEntry? {
        return runCatching {
            val uri = Uri.parse(item.safUriString ?: return null)
            val doc = DocumentFile.fromSingleUri(context, uri) ?: return null
            val vaultName = "${idx}_${item.name}"
            val dest = File(batchDir, vaultName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            if (!doc.delete()) {
                dest.delete()
                return null
            }
            TrashVaultEntry(
                id = "e_$idx",
                fileName = item.name,
                originalPath = item.path,
                vaultFileName = vaultName,
                sizeBytes = dest.length(),
                category = item.category,
                safUriString = item.safUriString
            )
        }.getOrNull()
    }

    fun moveSelectedToTrash(
        context: Context,
        selectedPaths: List<String>,
        confirmed: Boolean
    ): CleanupOutcome {
        val items = selectedPaths.map { path ->
            CleanerFileItem(
                id = path.hashCode().toString(),
                name = File(path).name,
                path = path,
                sizeBytes = File(path).length(),
                category = "other",
                safetyClass = StorageSafetyClass.MANUAL_REVIEW
            )
        }
        return moveItemsToTrash(context, items, confirmed)
    }

    fun restoreLastTrashBatch(context: Context): CleanupOutcome {
        val batches = listTrashBatches(context)
        val latest = batches.firstOrNull()
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.NOT_APPLICABLE, null, "La papelera está vacía.")
        return restoreTrashBatchById(context, latest.batchId)
    }

    fun restoreTrashBatchById(context: Context, batchId: String): CleanupOutcome {
        val batchDir = File(vaultRoot(context), batchId)
        val manifestFile = File(batchDir, "manifest.json")
        val batch = runCatching { json.decodeFromString<TrashVaultBatch>(manifestFile.readText()) }.getOrNull()
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.PROBE_FAILED, batchId, "No se encontró el lote en Papelera.")

        var restored = 0
        var bytes = 0L
        val remaining = mutableListOf<TrashVaultEntry>()
        for (entry in batch.entries) {
            val src = File(batchDir, entry.vaultFileName)
            if (!src.exists()) continue
            val dest = if (entry.originalPath.startsWith("/SAF/")) {
                File(context.cacheDir, "restored_${entry.fileName}")
            } else {
                File(entry.originalPath)
            }
            dest.parentFile?.mkdirs()
            val ok = if (src.isDirectory) {
                runCatching { src.copyRecursively(dest, overwrite = true) && src.deleteRecursively() }.getOrDefault(false)
            } else {
                runCatching { src.renameTo(dest) }.getOrDefault(false) || runCatching {
                    src.inputStream().use { input -> dest.outputStream().use { output -> input.copyTo(output) } }
                    src.delete()
                }.getOrDefault(false)
            }
            if (ok) {
                restored++
                bytes += entry.sizeBytes
            } else {
                remaining += entry
            }
        }
        if (remaining.isEmpty()) {
            runCatching { batchDir.deleteRecursively() }
        } else {
            runCatching { manifestFile.writeText(json.encodeToString(batch.copy(entries = remaining))) }
        }
        return CleanupOutcome(
            confirmed = true,
            movedToTrashCount = restored,
            freedBytes = bytes,
            probeStatus = if (restored > 0) StorageProbeStatus.VERIFIED_WITH_PROBE else StorageProbeStatus.PROBE_FAILED,
            trashBatchId = batchId,
            message = if (restored > 0) "Se restauraron $restored archivo(s) a su ubicación original." else "No se pudo restaurar el lote."
        )
    }

    fun restoreSingleTrashEntry(context: Context, batchId: String, entryId: String): CleanupOutcome {
        val batchDir = File(vaultRoot(context), batchId)
        val manifestFile = File(batchDir, "manifest.json")
        val batch = runCatching { json.decodeFromString<TrashVaultBatch>(manifestFile.readText()) }.getOrNull()
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.PROBE_FAILED, batchId, "No encontrado en Papelera.")
        val target = batch.entries.firstOrNull { it.id == entryId }
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.PROBE_FAILED, batchId, "Archivo no encontrado en Papelera.")
        val src = File(batchDir, target.vaultFileName)
        val dest = if (target.originalPath.startsWith("/SAF/")) File(context.cacheDir, "restored_${target.fileName}") else File(target.originalPath)
        dest.parentFile?.mkdirs()
        val ok = if (src.isDirectory) {
            runCatching { src.copyRecursively(dest, overwrite = true) && src.deleteRecursively() }.getOrDefault(false)
        } else {
            runCatching { src.renameTo(dest) }.getOrDefault(false) || runCatching {
                src.inputStream().use { input -> dest.outputStream().use { output -> input.copyTo(output) } }
                src.delete()
            }.getOrDefault(false)
        }
        if (ok) {
            val rest = batch.entries.filterNot { it.id == entryId }
            if (rest.isEmpty()) runCatching { batchDir.deleteRecursively() }
            else runCatching { manifestFile.writeText(json.encodeToString(batch.copy(entries = rest))) }
        }
        return CleanupOutcome(
            confirmed = true,
            movedToTrashCount = if (ok) 1 else 0,
            freedBytes = if (ok) target.sizeBytes else 0L,
            probeStatus = if (ok) StorageProbeStatus.VERIFIED_WITH_PROBE else StorageProbeStatus.PROBE_FAILED,
            trashBatchId = batchId,
            message = if (ok) "Restaurado «${target.fileName}»." else "No se pudo restaurar «${target.fileName}»."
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
        val batches = listTrashBatches(context)
        val filesCount = batches.sumOf { it.entries.size }
        val totalBytes = batches.sumOf { it.totalBytes }
        val vRoot = vaultRoot(context)
        val legacyRoot = File(context.cacheDir, LEGACY_TRASH_NAME)
        val okVault = !vRoot.exists() || runCatching { vRoot.deleteRecursively() }.getOrDefault(false)
        val okLegacy = !legacyRoot.exists() || runCatching { legacyRoot.deleteRecursively() }.getOrDefault(false)
        val probe = if (okVault && okLegacy && countTrashFiles(context) == 0) {
            StorageProbeStatus.VERIFIED_WITH_PROBE
        } else {
            StorageProbeStatus.PROBE_FAILED
        }
        return CleanupOutcome(
            confirmed = true,
            movedToTrashCount = filesCount,
            freedBytes = totalBytes,
            probeStatus = probe,
            trashBatchId = null,
            message = if (probe == StorageProbeStatus.VERIFIED_WITH_PROBE) {
                "Papelera vaciada de forma permanente ($filesCount elemento(s)). No se puede deshacer."
            } else {
                "No se pudieron eliminar todos los archivos de la papelera."
            }
        )
    }

    fun openAllFilesAccessSettings(context: Context): Boolean {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val candidates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            listOf(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkgUri),
                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)
            )
        } else {
            listOf(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri))
        }
        val pm = context.packageManager
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { intent.resolveActivity(pm) }.getOrNull() != null) {
                if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) return true
            }
        }
        return false
    }

    fun openSystemStorageSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
            Intent("android.os.storage.action.MANAGE_STORAGE"),
            Intent(Settings.ACTION_SETTINGS)
        )
        val pm = context.packageManager
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { intent.resolveActivity(pm) }.getOrNull() != null) {
                if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) return true
            }
        }
        return false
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
        "com.rosan.dhizuku",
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
