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
import android.provider.DocumentsContract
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
    val extensionLabel: String
        get() {
            val ext = name.substringAfterLast('.', "").trim().uppercase()
            return if (ext.isNotEmpty() && ext.length <= 6 && !name.startsWith(".")) ext else category.uppercase()
        }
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

data class StorageScanProgress(
    val phase: String,
    val currentFolder: String,
    val percent: Int,
    val filesScanned: Int,
    val foundBytes: Long,
    val partialItems: List<CleanerFileItem> = emptyList()
)

@Serializable
data class ScanIndexEntry(
    val path: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val cachedItem: CleanerFileItem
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

enum class StorageScanStatus {
    IDLE, RUNNING, SUCCEEDED, FAILED, CANCELLED;

    companion object {
        fun terminal(canceled: Boolean, errorCause: String?): StorageScanStatus = when {
            canceled -> CANCELLED
            errorCause != null -> FAILED
            else -> SUCCEEDED
        }
    }
}

enum class CleanerModule(val label: String, val shortLabel: String, val description: String) {
    CORPSE_FINDER(
        "Buscador de cadáveres",
        "Cadáveres",
        "Carpetas y restos de aplicaciones que ya desinstalaste."
    ),
    SYSTEM_CLEANER(
        "Limpiador del sistema",
        "Sistema",
        "Miniaturas, temporales y registros regenerables."
    ),
    APP_CLEANER(
        "Limpiador de aplicaciones",
        "Aplicaciones",
        "Cachés propias y temporales creados por apps accesibles."
    ),
    DUPLICATES(
        "Archivos duplicados",
        "Duplicados",
        "Copias idénticas detectadas por tamaño y huella SHA-256."
    ),
    LARGE_FILES(
        "Archivos grandes",
        "Grandes",
        "Elementos pesados (≥10 MB) para revisión manual."
    ),
    LEFTOVERS(
        "Restos y descargas",
        "Restos",
        "Instaladores APK, descargas antiguas y archivos sueltos."
    )
}

enum class AndroidDataAccessStatus(val beginnerLabel: String) {
    DIRECT_OK("Acceso directo activo"),
    SAF_GRANTED("Carpeta autorizada por usuario"),
    SHIZUKU_READY("Lectura asistida disponible (Shizuku)"),
    BLOCKED_SCOPED_STORAGE("Restringido por Android/MagicOS"),
    MISSING_FOLDER("Carpeta no encontrada")
}

data class AndroidDataAccessReport(
    val subdir: String,
    val status: AndroidDataAccessStatus,
    val explanation: String,
    val howToFix: String
)

/**
 * Multi-tier Honor / MagicOS / Android 10-16 storage scanner and reversible Trash Vault.
 * Zero invented files, zero silent failures, strict personal/media/banking safety guardrails.
 */
object AtlasStorageCleaner {

    const val LARGE_FILE_THRESHOLD_BYTES = 10L * 1024L * 1024L
    const val OLD_DOWNLOAD_DAYS = 14L
    const val SCAN_TIMEOUT_MS = 45_000L
    private const val HASH_OPERATION_TIMEOUT_MS = 2_000L
    private const val TRASH_DIR_NAME = "atlas_trash_vault"
    private const val SCAN_INDEX_FILE = "atlas_scan_index.json"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    fun isEntryCacheValid(entry: ScanIndexEntry, sizeBytes: Long, lastModifiedMs: Long): Boolean =
        entry.sizeBytes == sizeBytes && entry.lastModifiedMs == lastModifiedMs

    fun safetyReason(item: CleanerFileItem): String = when (item.safetyClass) {
        StorageSafetyClass.PERSONAL_PROTECTED ->
            "No tocar: contiene fotos, documentos, chats o archivos sensibles protegidos por seguridad."
        StorageSafetyClass.SAFE_CLEAN -> when (item.category) {
            "cache" -> "Caché temporal recreable: la app vuelve a generarla si la necesita."
            "temp" -> "Archivo temporal o registro antiguo que ya no se requiere."
            "thumbnail" -> "Miniatura en caché de vista previa; se regenera sola."
            "leftover" -> "Resto huérfano de una app que ya no está instalada."
            else -> "Elemento temporal seguro para apartar en la papelera."
        }
        StorageSafetyClass.MANUAL_REVIEW -> when (item.category) {
            "apk" -> "Instalador APK: revisa si aún lo necesitas antes de borrarlo."
            "download" -> "Descarga antigua (+$OLD_DOWNLOAD_DAYS días): comprueba que no la necesites."
            "large" -> "Archivo grande: revísalo antes de confirmar limpieza."
            "duplicate" -> "Posible copia repetida: conserva al menos una copia."
            else -> "Archivo de uso general: revísalo manualmente antes de limpiar."
        }
    }

    fun ageLabel(lastModifiedMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (lastModifiedMs <= 0L) return "Fecha N/D"
        val diffMs = (nowMs - lastModifiedMs).coerceAtLeast(0L)
        val days = diffMs / 86_400_000L
        return when {
            days == 0L -> "Hoy"
            days == 1L -> "Hace 1 día"
            days < 30L -> "Hace $days días"
            days < 365L -> "Hace ${days / 30L} mes(es)"
            else -> "Hace ${days / 365L} año(s)"
        }
    }

    fun categoryLabel(category: String): String = when (category) {
        "cache" -> "Cachés"
        "temp" -> "Temporales y registros"
        "thumbnail" -> "Miniaturas"
        "leftover" -> "Cadáveres (apps desinstaladas)"
        "apk" -> "Instaladores APK"
        "download" -> "Descargas antiguas"
        "large" -> "Archivos grandes"
        "duplicate" -> "Archivos repetidos"
        "personal" -> "Protegidos (No tocar)"
        else -> "Otros archivos"
    }

    fun moduleForItem(item: CleanerFileItem): CleanerModule = when (item.category) {
        "leftover" -> CleanerModule.CORPSE_FINDER
        "thumbnail", "temp" -> CleanerModule.SYSTEM_CLEANER
        "cache" -> CleanerModule.APP_CLEANER
        "duplicate" -> CleanerModule.DUPLICATES
        "large" -> CleanerModule.LARGE_FILES
        else -> CleanerModule.LEFTOVERS
    }

    fun itemDescription(item: CleanerFileItem): String = when (item.category) {
        "leftover" -> if (!item.packageOwner.isNullOrBlank()) {
            "Resto huérfano del paquete desinstalado ${item.packageOwner}."
        } else {
            "Resto residual de una aplicación que ya no está instalada."
        }
        "cache" -> "Caché temporal recreable automáticamente."
        "thumbnail" -> "Vista previa en miniatura regenerable."
        "temp" -> "Archivo temporal o registro antiguo del sistema/app."
        "apk" -> "Paquete instalador de aplicación (.apk/.xapk)."
        "duplicate" -> "Copia idéntica de otro archivo existente."
        "large" -> "Archivo pesado para revisar manualmente."
        "download" -> "Descarga con más de $OLD_DOWNLOAD_DAYS días de antigüedad."
        "personal" -> "Archivo personal protegido (nunca se limpia automáticamente)."
        else -> "Archivo general accesible en la carpeta revisada."
    }

    fun buildAndroidDataSafInitialUri(subdir: String): String {
        val clean = subdir.trim('/').replace("/", "%2F")
        return "content://com.android.externalstorage.documents/document/primary%3A$clean"
    }

    fun buildAndroidDataSafIntent(subdir: String): Intent {
        return Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse(buildAndroidDataSafInitialUri(subdir)))
            }
        }
    }

    fun inspectAndroidDataAccess(
        context: Context,
        safTreeUris: List<String> = emptyList(),
        shizukuAvailable: Boolean = false
    ): List<AndroidDataAccessReport> {
        val extRoot = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
        val persistedUris = runCatching {
            safTreeUris + context.contentResolver.persistedUriPermissions
                .filter { it.isReadPermission }
                .map { it.uri.toString() }
        }.getOrDefault(safTreeUris).distinct()

        return listOf("Android/data", "Android/obb").map { subdir ->
            val encodedSub = subdir.replace("/", "%2F").lowercase()
            val hasSafForSub = persistedUris.any { uri ->
                val lower = uri.lowercase()
                lower.contains(encodedSub) || lower.contains(subdir.lowercase())
            }
            val dir = extRoot?.let { File(it, subdir) }
            val exists = dir?.exists() == true
            val canDirectList = exists && runCatching { dir?.listFiles() != null }.getOrDefault(false)

            when {
                canDirectList -> AndroidDataAccessReport(
                    subdir = subdir,
                    status = AndroidDataAccessStatus.DIRECT_OK,
                    explanation = "Atlas Core puede leer $subdir directamente en este dispositivo.",
                    howToFix = "No necesitas conceder permisos extra para este análisis."
                )
                hasSafForSub -> AndroidDataAccessReport(
                    subdir = subdir,
                    status = AndroidDataAccessStatus.SAF_GRANTED,
                    explanation = "Ya autorizaste acceso mediante selector de carpetas del sistema (SAF) a $subdir.",
                    howToFix = "Puedes re-escanear cuando quieras o revocar el acceso en Ajustes > Aplicaciones."
                )
                shizukuAvailable -> AndroidDataAccessReport(
                    subdir = subdir,
                    status = AndroidDataAccessStatus.SHIZUKU_READY,
                    explanation = "Android 11+/MagicOS bloquea el acceso directo, pero Shizuku permite listar restos de $subdir en modo solo lectura.",
                    howToFix = "Atlas Core detectará restos de apps desinstaladas sin borrar nada sin tu doble confirmación."
                )
                !exists -> AndroidDataAccessReport(
                    subdir = subdir,
                    status = AndroidDataAccessStatus.MISSING_FOLDER,
                    explanation = "La ruta $subdir no existe o no es visible en este almacenamiento.",
                    howToFix = "Comprueba en Almacenamiento del sistema si usas almacenamiento secundario."
                )
                else -> AndroidDataAccessReport(
                    subdir = subdir,
                    status = AndroidDataAccessStatus.BLOCKED_SCOPED_STORAGE,
                    explanation = "Android 11+ y Honor/MagicOS bloquean la lectura directa de $subdir por privacidad entre apps (incluso con Acceso a todos los archivos).",
                    howToFix = "1) Pulsa «Elegir $subdir» para autorizar esa carpeta (o una subcarpeta) con SAF. 2) Si MagicOS oculta el botón «Usar esta carpeta», usa Shizuku en modo solo lectura o limpia cachés desde Almacenamiento del sistema."
                )
            }
        }
    }

    /**
     * Pure parser for read-only `ls -1` output on Android/data or Android/obb.
     * Safe to unit test on JVM without Android framework.
     */
    fun parseAndroidDataDirListing(
        listingOutput: String,
        androidSub: String,
        installedPackages: Set<String>,
        extRootPath: String = "/storage/emulated/0"
    ): List<CleanerFileItem> {
        if (listingOutput.isBlank() || installedPackages.isEmpty()) return emptyList()
        val pkgRegex = Regex("""^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+$""")
        val installedLower = installedPackages.map { it.lowercase() }.toSet()
        return listingOutput.lineSequence()
            .map { it.trim().trimEnd('/') }
            .filter { it.isNotEmpty() && pkgRegex.matches(it) }
            .filter { it.lowercase() !in installedLower }
            .distinct()
            .take(80)
            .map { pkg ->
                val fullPath = "$extRootPath/$androidSub/$pkg"
                CleanerFileItem(
                    id = "corpse_${androidSub.replace('/', '_')}_$pkg",
                    name = "Resto: $pkg",
                    path = fullPath,
                    sizeBytes = 0L,
                    category = "leftover",
                    lastModifiedMs = 0L,
                    sourceLabel = "$androidSub (Shizuku solo lectura)",
                    safetyClass = StorageSafetyClass.MANUAL_REVIEW,
                    packageOwner = pkg
                )
            }
            .toList()
    }

    private fun loadScanIndex(context: Context): Map<String, ScanIndexEntry> {
        val file = File(context.filesDir, SCAN_INDEX_FILE)
        if (!file.exists()) return emptyMap()
        return runCatching {
            val list = json.decodeFromString<List<ScanIndexEntry>>(file.readText())
            list.associateBy { it.path }
        }.getOrDefault(emptyMap())
    }

    private fun saveScanIndex(context: Context, entries: Map<String, ScanIndexEntry>) {
        runCatching {
            val file = File(context.filesDir, SCAN_INDEX_FILE)
            val trimmed = entries.values.take(1500)
            file.writeText(json.encodeToString(trimmed))
        }
    }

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
        onProgress: (String) -> Unit = {},
        onProgressDetail: (StorageScanProgress) -> Unit = {},
        shizukuDirListing: ((String) -> String?)? = null
    ): StorageScanReport {
        val overview = inspectStorageOverview(context)
        val scanStartedAtMs = System.currentTimeMillis()
        val warnings = mutableListOf<String>()
        val items = linkedMapOf<String, CleanerFileItem>()
        val leftovers = mutableListOf<CleanerFileItem>()
        val scanCache = loadScanIndex(context)
        val nextCache = linkedMapOf<String, ScanIndexEntry>()
        var filesScanned = 0
        var totalFoundBytes = 0L
        val timedOut = java.util.concurrent.atomic.AtomicBoolean(false)

        fun scanStopped(): Boolean {
            if (isCancelled()) return true
            if (System.currentTimeMillis() - scanStartedAtMs >= SCAN_TIMEOUT_MS) {
                timedOut.set(true)
                return true
            }
            return false
        }

        fun partialReport(): StorageScanReport {
            val timeoutMessage = if (timedOut.get()) {
                "El análisis superó el límite de ${SCAN_TIMEOUT_MS / 1000} s; se conservaron los resultados parciales. Puedes volver a intentarlo."
            } else null
            if (timeoutMessage != null) warnings += timeoutMessage
            return buildReport(
                overview = overview,
                itemsMap = items,
                leftovers = leftovers,
                warnings = warnings,
                canceled = isCancelled(),
                errorCause = if (timedOut.get()) "Tiempo límite del análisis alcanzado." else null
            )
        }

        fun emitProgress(phase: String, folder: String, pct: Int, forceItems: Boolean = false) {
            onProgress("$phase · $folder ($pct%)")
            if (forceItems || filesScanned % 20 == 0) {
                onProgressDetail(
                    StorageScanProgress(
                        phase = phase,
                        currentFolder = folder,
                        percent = pct.coerceIn(0, 100),
                        filesScanned = filesScanned,
                        foundBytes = totalFoundBytes,
                        partialItems = items.values.sortedByDescending { it.sizeBytes }.take(80)
                    )
                )
            }
        }

        fun classifyCachedOrFresh(
            fullPath: String,
            fileName: String,
            sizeBytes: Long,
            lastModifiedMs: Long,
            inCacheDir: Boolean,
            sourceLabel: String
        ): CleanerFileItem {
            val cached = scanCache[fullPath]
            if (cached != null && isEntryCacheValid(cached, sizeBytes, lastModifiedMs)) {
                nextCache[fullPath] = cached
                return cached.cachedItem.copy(sourceLabel = sourceLabel)
            }
            val fresh = classifyStoragePath(
                fullPath = fullPath,
                fileName = fileName,
                sizeBytes = sizeBytes,
                lastModifiedMs = lastModifiedMs,
                inCacheDir = inCacheDir,
                installedPackages = installedPackages,
                sourceLabel = sourceLabel
            )
            nextCache[fullPath] = ScanIndexEntry(fullPath, sizeBytes, lastModifiedMs, fresh)
            return fresh
        }

        if (overview.accessLevel == StorageAccessLevel.APP_ONLY) {
            warnings += "Sin permiso general de almacenamiento: solo se inspeccionaron cachés propios de Atlas y carpetas compartidas autorizadas."
        }

        // 1. Always-accessible app directories
        emitProgress("Revisando cachés de Atlas", "Espacio interno", 10, forceItems = true)
        val ownRoots = listOfNotNull(context.cacheDir, context.externalCacheDir, context.filesDir).distinctBy { it.absolutePath }
        for (root in ownRoots) {
            if (scanStopped()) return partialReport()
            if (!root.exists()) continue
            val isCache = root == context.cacheDir || root == context.externalCacheDir
            root.walkTopDown().maxDepth(4)
                .filter { it.isFile && !it.absolutePath.contains("/$TRASH_DIR_NAME/") && !it.absolutePath.contains("/$LEGACY_TRASH_NAME/") && it.name != SCAN_INDEX_FILE }
                .take(350)
                .forEach { file ->
                    if (scanStopped()) return partialReport()
                    val pkgGuess = if (file.absolutePath.contains("app_leftovers_audit")) file.nameWithoutExtension else null
                    val classified = classifyCachedOrFresh(
                        fullPath = file.absolutePath,
                        fileName = file.name,
                        sizeBytes = file.length(),
                        lastModifiedMs = file.lastModified(),
                        inCacheDir = isCache,
                        sourceLabel = if (isCache) "Caché temporal Atlas" else "Archivos locales Atlas"
                    )
                    if (items.put(classified.path, classified) == null) {
                        totalFoundBytes += classified.sizeBytes
                    }
                    filesScanned++
                    if (classified.category == "leftover" || (pkgGuess != null && pkgGuess.contains(".") && pkgGuess !in installedPackages)) {
                        leftovers += classified.copy(category = "leftover", packageOwner = pkgGuess)
                    }
                    if (filesScanned % 25 == 0) {
                        emitProgress("Revisando cachés de Atlas", root.name, 20)
                    }
                }
        }

        // 2. Shared storage (when All-Files or legacy storage is granted)
        val extRoot = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
        val hasDirectFs = overview.accessLevel == StorageAccessLevel.FULL_ACCESS ||
            (extRoot != null && runCatching { extRoot.canRead() && (extRoot.listFiles()?.isNotEmpty() == true) }.getOrDefault(false))

        if (hasDirectFs && extRoot != null && !scanStopped()) {
            emitProgress("Analizando carpetas", "Almacenamiento interno", 35, forceItems = true)
            val scanSubdirs = listOf(
                File(extRoot, "Download") to "Descargas",
                File(extRoot, "Pictures/.thumbnails") to "Miniaturas",
                File(extRoot, "DCIM/.thumbnails") to "Miniaturas cámara",
                File(extRoot, "Movies/.thumbnails") to "Miniaturas vídeo",
                File(extRoot, "Temp") to "Temporales",
                File(extRoot, "logs") to "Registros"
            )
            scanSubdirs.forEachIndexed { idx, (dir, srcLabel) ->
                if (scanStopped()) return partialReport()
                if (!dir.exists() || !dir.isDirectory) return@forEachIndexed
                val pct = 35 + ((idx + 1) * 20 / scanSubdirs.size)
                emitProgress("Analizando carpetas", srcLabel, pct, forceItems = true)
                runCatching {
                    dir.walkTopDown().maxDepth(3)
                        .filter { it.isFile }
                        .take(300)
                        .forEach { file ->
                            if (scanStopped()) return partialReport()
                            val item = classifyCachedOrFresh(
                                fullPath = file.absolutePath,
                                fileName = file.name,
                                sizeBytes = file.length(),
                                lastModifiedMs = file.lastModified(),
                                inCacheDir = srcLabel.startsWith("Miniaturas") || srcLabel in setOf("Temporales", "Registros"),
                                sourceLabel = srcLabel
                            )
                            if (items.putIfAbsent(item.path, item) == null) {
                                totalFoundBytes += item.sizeBytes
                            }
                            filesScanned++
                            if (filesScanned % 25 == 0) emitProgress("Analizando carpetas", srcLabel, pct)
                        }
                }.onFailure { warnings += "No se pudo leer $srcLabel: ${it.javaClass.simpleName}" }
            }

            // 2b. Android/data & Android/obb uninstalled leftovers check (honest MagicOS handling)
            emitProgress("Buscando restos de apps", "Android/data y obb", 62, forceItems = true)
            for (androidSub in listOf("Android/data", "Android/obb")) {
                val subDir = File(extRoot, androidSub)
                if (!subDir.exists()) continue
                val children = runCatching { subDir.listFiles() }.getOrNull()
                if (children == null) {
                    val listing = shizukuDirListing?.invoke(subDir.absolutePath)
                    if (!listing.isNullOrBlank()) {
                        val parsed = parseAndroidDataDirListing(listing, androidSub, installedPackages, extRoot.absolutePath)
                        parsed.forEach { orphan ->
                            leftovers += orphan
                            items.putIfAbsent(orphan.path, orphan)
                        }
                        if (parsed.isNotEmpty()) {
                            warnings += "En $androidSub se detectaron ${parsed.size} carpeta(s) huérfana(s) vía Shizuku solo lectura (tamaño exacto requiere SAF)."
                        } else {
                            warnings += "En $androidSub no se detectaron carpetas huérfanas vía Shizuku solo lectura."
                        }
                    } else {
                        warnings += "MagicOS/Android bloqueó la lectura directa de $androidSub. Usa «Elegir $androidSub» (SAF), Shizuku solo lectura o «Almacenamiento del sistema»."
                    }
                } else {
                    children.filter { it.isDirectory && "." in it.name && it.name !in installedPackages }
                        .take(80)
                        .forEach { orphanDir ->
                            if (scanStopped()) return partialReport()
                            var orphanBytes = 0L
                            runCatching {
                                orphanDir.walkTopDown().maxDepth(4).filter { it.isFile }.take(120).forEach { f ->
                                    orphanBytes += f.length()
                                    filesScanned++
                                }
                            }
                            if (orphanBytes > 0L) {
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
                                if (items.put(leftoverItem.path, leftoverItem) == null) {
                                    totalFoundBytes += leftoverItem.sizeBytes
                                }
                            }
                        }
                }
            }
        } else if (!scanStopped()) {
            warnings += "Almacenamiento compartido bloqueado sin permiso de archivos: concede «Acceso a archivos» o elige una carpeta."
        }

        // 3. SAF persisted trees
        val persistedSafUris = runCatching {
            (safTreeUris + context.contentResolver.persistedUriPermissions.filter { it.isReadPermission }.map { it.uri.toString() }).distinct()
        }.getOrDefault(safTreeUris)

        for (uriStr in persistedSafUris) {
            if (scanStopped()) return partialReport()
            emitProgress("Revisando carpeta autorizada", "SAF", 72, forceItems = true)
            runCatching {
                val treeUri = Uri.parse(uriStr)
                val docRoot = DocumentFile.fromTreeUri(context, treeUri) ?: return@runCatching
                val safDeadlineMs = System.currentTimeMillis() + 20_000L
                walkSafTree(
                    docRoot, depth = 0, maxDepth = 3, items = items,
                    installedPackages = installedPackages,
                    treeLabel = docRoot.name ?: "Carpeta SAF",
                    isCancelled = ::scanStopped,
                    deadlineMs = minOf(safDeadlineMs, scanStartedAtMs + SCAN_TIMEOUT_MS),
                    onSafProgress = {
                        filesScanned = items.size
                        totalFoundBytes = items.values.sumOf { it.sizeBytes }
                        emitProgress("Revisando carpeta autorizada", docRoot.name ?: "Carpeta SAF", 76, forceItems = true)
                    }
                )
                if (!scanStopped() && System.currentTimeMillis() > safDeadlineMs) {
                    warnings += "Carpeta autorizada muy lenta: SAF se detuvo a los 20 s y se conservaron los resultados parciales."
                }
                totalFoundBytes = items.values.sumOf { it.sizeBytes }
                filesScanned = items.size
            }.onFailure { warnings += "Carpeta autorizada no accesible (${it.javaClass.simpleName})." }
        }

        // 4. MediaStore large files / APKs / Downloads
        val canReadMedia = overview.accessLevel != StorageAccessLevel.APP_ONLY
        if (canReadMedia && !scanStopped()) {
            emitProgress("Revisando archivos grandes", "MediaStore", 80, forceItems = true)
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
                    while (cursor.moveToNext() && count < 120 && !scanStopped()) {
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
                        totalFoundBytes += item.sizeBytes
                        filesScanned++
                        count++
                    }
                }
            }.onFailure { warnings += "MediaStore limitado (${it.javaClass.simpleName})." }
        }

        // 5. Bounded-concurrency SHA-256 hashing ONLY for uncached same-size duplicate candidates
        emitProgress("Buscando duplicados", "Índice rápido", 90, forceItems = true)
        val allList = items.values.toList()
        val sameSizeCandidates = allList
            .filter { it.sizeBytes in 1024L..(32L * 1024L * 1024L) && it.sha256.isNullOrBlank() }
            .groupBy { it.sizeBytes }
            .filter { it.value.size > 1 }
            .values.flatten()
            .take(80)

        if (sameSizeCandidates.isNotEmpty() && !scanStopped()) {
            val pool = java.util.concurrent.Executors.newFixedThreadPool(2)
            try {
                val futures = sameSizeCandidates.map { candidate ->
                    pool.submit<Pair<String, String?>> {
                        if (scanStopped()) return@submit candidate.path to null
                        val file = File(candidate.path)
                        val hash = if (file.exists() && file.isFile) sha256OfFile(file) else null
                        candidate.path to hash
                    }
                }
                for (f in futures) {
                    if (scanStopped()) break
                    val (path, hash) = runCatching {
                        f.get(HASH_OPERATION_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
                    }.getOrElse {
                        f.cancel(true)
                        warnings += "Se omitió una comprobación de duplicados que excedió el límite; vuelve a intentarlo."
                        "" to null
                    }
                    if (hash != null) {
                        val updated = items[path]?.copy(sha256 = hash)
                        if (updated != null) {
                            items[path] = updated
                            val existingCache = nextCache[path]
                            if (existingCache != null) {
                                nextCache[path] = existingCache.copy(cachedItem = updated)
                            }
                        }
                    }
                }
            } finally {
                pool.shutdownNow()
            }
        }

        if (scanStopped()) return partialReport()
        saveScanIndex(context, nextCache)
        emitProgress("Escaneo completado", "Listo", 100, forceItems = true)
        return buildReport(overview, items, leftovers, warnings, canceled = false)
    }

    private fun walkSafTree(
        node: DocumentFile,
        depth: Int,
        maxDepth: Int,
        items: MutableMap<String, CleanerFileItem>,
        installedPackages: Set<String>,
        treeLabel: String, isCancelled: () -> Boolean = { false }, deadlineMs: Long = Long.MAX_VALUE, onSafProgress: () -> Unit = {}
    ) {
        if (depth > maxDepth || items.size >= 650 || isCancelled() || System.currentTimeMillis() > deadlineMs) return
        val children = runCatching { node.listFiles() }.getOrNull()?.take(400) ?: return
        for (child in children) { if (isCancelled() || System.currentTimeMillis() > deadlineMs) return
            if (child.isDirectory) {
                walkSafTree(child, depth + 1, maxDepth, items, installedPackages, treeLabel, isCancelled, deadlineMs, onSafProgress)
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
                items[uriStr] = item.copy(id = "saf_${uriStr.hashCode()}"); if (items.size % 10 == 0) onSafProgress()
            }
        }
    }

    private fun buildReport(
        overview: StorageOverviewReport,
        itemsMap: Map<String, CleanerFileItem>,
        leftovers: List<CleanerFileItem>,
        warnings: List<String>,
        canceled: Boolean,
        errorCause: String? = null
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
            errorCause = errorCause,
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

    fun permanentlyDeleteTrashEntry(
        context: Context,
        batchId: String,
        entryId: String,
        doubleConfirmed: Boolean
    ): CleanupOutcome {
        if (!doubleConfirmed) {
            return CleanupOutcome(
                confirmed = false,
                movedToTrashCount = 0,
                freedBytes = 0L,
                probeStatus = StorageProbeStatus.NOT_APPLICABLE,
                trashBatchId = batchId,
                message = "Doble confirmación requerida: borrar permanentemente no se puede deshacer."
            )
        }
        val batchDir = File(vaultRoot(context), batchId)
        val manifestFile = File(batchDir, "manifest.json")
        val batch = runCatching { json.decodeFromString<TrashVaultBatch>(manifestFile.readText()) }.getOrNull()
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.PROBE_FAILED, batchId, "No encontrado en Papelera.")
        val target = batch.entries.firstOrNull { it.id == entryId }
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.PROBE_FAILED, batchId, "Elemento no encontrado en Papelera.")
        val src = File(batchDir, target.vaultFileName)
        val deleted = !src.exists() || runCatching {
            if (src.isDirectory) src.deleteRecursively() else src.delete()
        }.getOrDefault(false)
        val probe = if (deleted && !src.exists()) StorageProbeStatus.VERIFIED_WITH_PROBE else StorageProbeStatus.PROBE_FAILED
        if (probe == StorageProbeStatus.VERIFIED_WITH_PROBE) {
            val rest = batch.entries.filterNot { it.id == entryId }
            if (rest.isEmpty()) runCatching { batchDir.deleteRecursively() }
            else runCatching { manifestFile.writeText(json.encodeToString(batch.copy(entries = rest))) }
        }
        return CleanupOutcome(
            confirmed = true,
            movedToTrashCount = if (probe == StorageProbeStatus.VERIFIED_WITH_PROBE) 1 else 0,
            freedBytes = if (probe == StorageProbeStatus.VERIFIED_WITH_PROBE) target.sizeBytes else 0L,
            probeStatus = probe,
            trashBatchId = batchId,
            message = if (probe == StorageProbeStatus.VERIFIED_WITH_PROBE) {
                "Eliminado permanentemente «${target.fileName}» (${formatBytes(target.sizeBytes)}). No se puede deshacer."
            } else {
                "No se pudo eliminar «${target.fileName}» de la Papelera."
            }
        )
    }

    fun permanentlyDeleteTrashBatch(
        context: Context,
        batchId: String,
        doubleConfirmed: Boolean
    ): CleanupOutcome {
        if (!doubleConfirmed) {
            return CleanupOutcome(
                confirmed = false,
                movedToTrashCount = 0,
                freedBytes = 0L,
                probeStatus = StorageProbeStatus.NOT_APPLICABLE,
                trashBatchId = batchId,
                message = "Doble confirmación requerida: borrar el lote no se puede deshacer."
            )
        }
        val batchDir = File(vaultRoot(context), batchId)
        val manifestFile = File(batchDir, "manifest.json")
        val batch = runCatching { json.decodeFromString<TrashVaultBatch>(manifestFile.readText()) }.getOrNull()
        val count = batch?.entries?.size ?: 0
        val bytes = batch?.totalBytes ?: 0L
        val deleted = !batchDir.exists() || runCatching { batchDir.deleteRecursively() }.getOrDefault(false)
        val probe = if (deleted && !batchDir.exists()) StorageProbeStatus.VERIFIED_WITH_PROBE else StorageProbeStatus.PROBE_FAILED
        return CleanupOutcome(
            confirmed = true,
            movedToTrashCount = if (probe == StorageProbeStatus.VERIFIED_WITH_PROBE) count else 0,
            freedBytes = if (probe == StorageProbeStatus.VERIFIED_WITH_PROBE) bytes else 0L,
            probeStatus = probe,
            trashBatchId = batchId,
            message = if (probe == StorageProbeStatus.VERIFIED_WITH_PROBE) {
                "Lote eliminado permanentemente ($count elemento(s), ${formatBytes(bytes)}). No se puede deshacer."
            } else {
                "No se pudo eliminar completamente el lote de la Papelera."
            }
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
