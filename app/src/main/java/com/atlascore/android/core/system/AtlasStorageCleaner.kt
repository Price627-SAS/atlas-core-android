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
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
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
    val safUriString: String? = null,
    val sha256: String? = null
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
            val treeLabelHint = runCatching {
                val treeUri = Uri.parse(uriStr)
                DocumentFile.fromTreeUri(context, treeUri)?.name ?: "Carpeta autorizada"
            }.getOrDefault("Carpeta autorizada")
            emitProgress("Leyendo carpeta autorizada", treeLabelHint, 72, forceItems = true)
            runCatching {
                val treeUri = Uri.parse(uriStr)
                val docRoot = DocumentFile.fromTreeUri(context, treeUri) ?: return@runCatching
                val safDeadlineMs = System.currentTimeMillis() + 14_000L
                walkSafTree(
                    docRoot, depth = 0, maxDepth = 3, items = items,
                    installedPackages = installedPackages,
                    treeLabel = docRoot.name ?: treeLabelHint,
                    isCancelled = ::scanStopped,
                    deadlineMs = minOf(safDeadlineMs, scanStartedAtMs + SCAN_TIMEOUT_MS),
                    folderTimeoutMs = 8_000L,
                    onSafProgress = { activeFolder ->
                        filesScanned = items.size
                        totalFoundBytes = items.values.sumOf { it.sizeBytes }
                        val dynamicPct = (72 + ((items.size.coerceAtMost(200)) * 7) / 200).coerceIn(72, 79)
                        emitProgress("Leyendo carpeta", activeFolder, dynamicPct, forceItems = true)
                    }
                )
                if (!scanStopped() && System.currentTimeMillis() > safDeadlineMs) {
                    warnings += "Carpeta «$treeLabelHint» muy lenta: se detuvo a los 14 s y se conservaron los resultados parciales."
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
        treeLabel: String,
        isCancelled: () -> Boolean = { false },
        deadlineMs: Long = Long.MAX_VALUE,
        folderTimeoutMs: Long = 8_000L,
        onSafProgress: (String) -> Unit = {}
    ) {
        val now = System.currentTimeMillis()
        if (depth > maxDepth || items.size >= 650 || isCancelled() || now > deadlineMs) return
        val folderName = node.name?.takeIf { it.isNotBlank() } ?: treeLabel
        val folderDeadlineMs = minOf(deadlineMs, now + folderTimeoutMs.coerceAtLeast(1_000L))
        onSafProgress(folderName)
        val children = runCatching { node.listFiles() }.getOrNull()?.take(400) ?: return
        if (isCancelled() || System.currentTimeMillis() > deadlineMs || System.currentTimeMillis() > folderDeadlineMs) return
        for (child in children) {
            if (isCancelled() || System.currentTimeMillis() > deadlineMs || System.currentTimeMillis() > folderDeadlineMs) return
            if (child.isDirectory) {
                walkSafTree(
                    node = child,
                    depth = depth + 1,
                    maxDepth = maxDepth,
                    items = items,
                    installedPackages = installedPackages,
                    treeLabel = treeLabel,
                    isCancelled = isCancelled,
                    deadlineMs = deadlineMs,
                    folderTimeoutMs = folderTimeoutMs,
                    onSafProgress = onSafProgress
                )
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
                if (items.size % 10 == 0) onSafProgress(folderName)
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

    // ---- CLN-01 Pure Safety Helpers (JVM testable) ----

    data class CopyVerificationResult(
        val ok: Boolean,
        val reason: String
    )

    private val clnWinDriveRegex = Regex("""^[a-zA-Z]:""")

    /**
     * Verifies copied file size (and SHA-256 when provided) before deleting any original.
     */
    fun verifyCopiedStreamIntegrity(
        expectedSizeBytes: Long,
        copiedSizeBytes: Long,
        expectedSha256: String? = null,
        copiedSha256: String? = null
    ): CopyVerificationResult {
        if (expectedSizeBytes < 0L || copiedSizeBytes < 0L) {
            return CopyVerificationResult(false, "Tamaño de archivo no válido; no se borró el original.")
        }
        if (copiedSizeBytes != expectedSizeBytes) {
            return CopyVerificationResult(
                false,
                "La copia quedó incompleta ($copiedSizeBytes B de $expectedSizeBytes B). Se conservó el archivo original."
            )
        }
        val expHash = expectedSha256?.trim().orEmpty()
        if (expHash.isNotEmpty()) {
            val actHash = copiedSha256?.trim().orEmpty()
            val hexRegex = Regex("^[0-9a-fA-F]{64}$")
            if (!hexRegex.matches(expHash) || !hexRegex.matches(actHash)) {
                return CopyVerificationResult(
                    false,
                    "No se pudo comprobar la huella del archivo copiado. Se conservó el original."
                )
            }
            val equal = MessageDigest.isEqual(
                expHash.lowercase().toByteArray(Charsets.US_ASCII),
                actHash.lowercase().toByteArray(Charsets.US_ASCII)
            )
            if (!equal) {
                return CopyVerificationResult(
                    false,
                    "La huella de la copia no coincide con la del original. Se conservó el archivo original."
                )
            }
        }
        return CopyVerificationResult(true, "Copia verificada íntegramente.")
    }

    /**
     * Checks that a single vault file/batch name contains no path traversal or separators.
     */
    fun isSafeVaultSegment(segment: String): Boolean {
        if (segment.isBlank()) return false
        if ('\u0000' in segment || '/' in segment || '\\' in segment) return false
        if (segment == "." || segment == "..") return false
        if (clnWinDriveRegex.containsMatchIn(segment)) return false
        val lower = segment.lowercase()
        if ("%2e" in lower || "%2f" in lower || "%5c" in lower) return false
        return true
    }

    fun sanitizeVaultFileName(rawName: String): String {
        val base = rawName.replace('\\', '/').substringAfterLast('/').replace("\u0000", "").trim()
        if (base.isBlank() || base == "." || base == "..") return "archivo"
        val cleaned = base.replace("..", "_").replace(Regex("""[<>:"|?*\u0001-\u001F]"""), "_")
        return if (cleaned.isBlank() || cleaned.all { it == '.' || it == '_' }) "archivo" else cleaned.take(180)
    }

    /**
     * Validates that a filesystem path for restoring contains no traversal or encoded separators.
     */
    fun isSafeRestorePath(path: String): Boolean {
        if (path.isBlank()) return false
        if ('\u0000' in path || '\\' in path) return false
        if (clnWinDriveRegex.containsMatchIn(path)) return false
        val lower = path.lowercase()
        if ("%2e" in lower || "%2f" in lower || "%5c" in lower) return false
        if (!path.startsWith('/')) return false
        val segments = path.removePrefix("/").split('/')
        return segments.isNotEmpty() && segments.all { it.isNotEmpty() && it != "." && it != ".." }
    }

    fun resolveSafeVaultChild(baseDir: File, relativeName: String): Result<File> = runCatching {
        require(isSafeVaultSegment(relativeName)) { "Nombre inseguro en papelera: $relativeName" }
        val canonicalBase = baseDir.canonicalFile
        val candidate = File(canonicalBase, relativeName).canonicalFile
        val basePrefix = canonicalBase.path.let { if (it.endsWith(File.separator)) it else it + File.separator }
        require(candidate.path.startsWith(basePrefix)) { "La ruta intenta salir de la papelera segura." }
        candidate
    }

    /**
     * Avoids silently overwriting existing files on restore by appending a clear suffix.
     */
    fun resolveNonOverwritingDestination(dest: File): File {
        if (!dest.exists()) return dest
        val parent = dest.parentFile ?: return dest
        val name = dest.name
        val dotIdx = name.lastIndexOf('.')
        val stem = if (dotIdx > 0) name.substring(0, dotIdx) else name
        val ext = if (dotIdx > 0) name.substring(dotIdx) else ""
        for (i in 1..999) {
            val candidate = File(parent, "$stem (restaurado $i)$ext")
            if (!candidate.exists()) return candidate
        }
        return File(parent, "$stem (restaurado ${System.currentTimeMillis()})$ext")
    }

    fun resolveNonOverwritingName(existingNames: Set<String>, fileName: String): String {
        val lowerExisting = existingNames.map { it.lowercase() }.toSet()
        if (fileName.lowercase() !in lowerExisting) return fileName
        val dotIdx = fileName.lastIndexOf('.')
        val stem = if (dotIdx > 0) fileName.substring(0, dotIdx) else fileName
        val ext = if (dotIdx > 0) fileName.substring(dotIdx) else ""
        for (i in 1..999) {
            val candidate = "$stem (restaurado $i)$ext"
            if (candidate.lowercase() !in lowerExisting) return candidate
        }
        return "$stem (restaurado ${System.currentTimeMillis()})$ext"
    }

    /**
     * Only counts disk bytes genuinely freed by verified permanent deletion.
     */
    fun computePermanentFreedBytes(deletedEntriesBytes: Long, deleteSucceeded: Boolean): Long =
        if (deleteSucceeded) deletedEntriesBytes.coerceAtLeast(0L) else 0L

    private fun isSymbolicLinkSafe(file: File): Boolean =
        runCatching { java.nio.file.Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)

    private fun copyStreamWithDigest(input: java.io.InputStream, output: java.io.OutputStream): Pair<Long, String> {
        val digest = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            output.write(buf, 0, read)
            digest.update(buf, 0, read)
            total += read
        }
        output.flush()
        val hex = digest.digest().joinToString("") { "%02x".format(it) }
        return total to hex
    }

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
                    totalBytes += movedSaf.sizeBytes
                } else {
                    blockedPaths += item.redactedPath
                    allProbedGone = false
                }
                continue
            }

            if (!isSafeRestorePath(item.path)) {
                blockedPaths += item.redactedPath
                allProbedGone = false
                continue
            }
            val file = File(item.path)
            if (!file.exists() || isSymbolicLinkSafe(file)) {
                blockedPaths += item.redactedPath
                allProbedGone = false
                continue
            }
            if (file.isDirectory && item.category == "leftover") {
                val safeDirName = "${moved}_${sanitizeVaultFileName(file.name)}"
                val subVault = resolveSafeVaultChild(batchDir, safeDirName).getOrNull()
                if (subVault == null) {
                    blockedPaths += item.redactedPath
                    allProbedGone = false
                    continue
                }
                val expectedDirBytes = runCatching {
                    file.walkTopDown().filter { it.isFile && !isSymbolicLinkSafe(it) }.sumOf { it.length() }
                }.getOrDefault(-1L)
                val copied = runCatching {
                    if (expectedDirBytes < 0L) return@runCatching false
                    val didCopy = file.copyRecursively(subVault, overwrite = false)
                    val actualDirBytes = subVault.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                    val check = verifyCopiedStreamIntegrity(expectedDirBytes, actualDirBytes)
                    if (!didCopy || !check.ok) {
                        subVault.deleteRecursively()
                        return@runCatching false
                    }
                    file.deleteRecursively()
                }.getOrDefault(false)
                if (copied && !file.exists()) {
                    entries += TrashVaultEntry(
                        id = "e_$moved",
                        fileName = sanitizeVaultFileName(item.name),
                        originalPath = item.path,
                        vaultFileName = subVault.name,
                        sizeBytes = expectedDirBytes.coerceAtLeast(0L),
                        category = item.category
                    )
                    moved++
                    totalBytes += expectedDirBytes.coerceAtLeast(0L)
                } else {
                    runCatching { subVault.deleteRecursively() }
                    blockedPaths += item.redactedPath
                    allProbedGone = false
                }
                continue
            }

            if (!file.isFile) {
                blockedPaths += item.redactedPath
                allProbedGone = false
                continue
            }
            val size = file.length()
            val safeFileName = sanitizeVaultFileName(file.name)
            val vaultName = "${moved}_$safeFileName"
            val dest = resolveSafeVaultChild(batchDir, vaultName).getOrNull()
            if (dest == null) {
                blockedPaths += item.redactedPath
                allProbedGone = false
                continue
            }
            var copiedSha256: String? = item.sha256
            val renamed = runCatching { file.renameTo(dest) }.getOrDefault(false)
            val ok = if (renamed && !file.exists() && dest.length() == size) {
                true
            } else {
                // Cross-filesystem move fallback: copy + verify exact size (and SHA-256 if known) + delete
                val copied = runCatching {
                    val (copiedBytes, digestHex) = file.inputStream().use { input ->
                        dest.outputStream().use { output -> copyStreamWithDigest(input, output) }
                    }
                    copiedSha256 = digestHex
                    val check = verifyCopiedStreamIntegrity(
                        expectedSizeBytes = size,
                        copiedSizeBytes = copiedBytes,
                        expectedSha256 = item.sha256,
                        copiedSha256 = digestHex
                    )
                    if (!check.ok || dest.length() != size) {
                        dest.delete()
                        return@runCatching false
                    }
                    file.delete()
                }.getOrDefault(false)
                if (!copied) runCatching { dest.delete() }
                copied
            }
            if (ok && !file.exists()) {
                entries += TrashVaultEntry(
                    id = "e_$moved",
                    fileName = safeFileName,
                    originalPath = file.absolutePath,
                    vaultFileName = vaultName,
                    sizeBytes = size,
                    category = item.category,
                    sha256 = copiedSha256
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
            moved == 0 -> "No se pudo mover ningún archivo (se conservaron los originales intactos)."
            blockedPaths.isNotEmpty() -> "Se movieron $moved archivo(s) (${formatBytes(totalBytes)}) a Papelera (siguen ocupando espacio hasta vaciarla); ${blockedPaths.size} no se movieron y se conservaron intactos."
            else -> "Se movieron $moved archivo(s) (${formatBytes(totalBytes)}) a la Papelera. El espacio real solo se libera al vaciarla definitivamente."
        }
        return CleanupOutcome(
            confirmed = true,
            movedToTrashCount = moved,
            // CLN-01: moving to Trash Vault does NOT free disk space yet!
            freedBytes = 0L,
            probeStatus = probe,
            trashBatchId = if (moved > 0) batchId else null,
            message = msg,
            freeBeforeBytes = freeBefore,
            freeAfterBytes = freeAfter,
            blockedPaths = blockedPaths
        )
    }

    private fun copySafToVaultAndDelete(context: Context, item: CleanerFileItem, batchDir: File, idx: Int): TrashVaultEntry? {
        val safeName = sanitizeVaultFileName(item.name)
        val vaultName = "${idx}_$safeName"
        val dest = resolveSafeVaultChild(batchDir, vaultName).getOrNull() ?: return null
        return runCatching {
            val uri = Uri.parse(item.safUriString ?: return null)
            val doc = DocumentFile.fromSingleUri(context, uri) ?: return null
            val docLen = doc.length()
            val expectedSize = when {
                docLen > 0L -> docLen
                item.sizeBytes >= 0L -> item.sizeBytes
                else -> return null
            }
            val (copiedBytes, copiedSha256) = context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> copyStreamWithDigest(input, output) }
            } ?: run {
                runCatching { dest.delete() }
                return null
            }
            // CLN-01: STRICTLY verify exact size (and hash if available) BEFORE deleting the SAF original!
            val verification = verifyCopiedStreamIntegrity(
                expectedSizeBytes = expectedSize,
                copiedSizeBytes = copiedBytes,
                expectedSha256 = item.sha256,
                copiedSha256 = copiedSha256
            )
            if (!verification.ok || dest.length() != copiedBytes) {
                runCatching { dest.delete() }
                return null
            }
            if (!doc.delete()) {
                runCatching { dest.delete() }
                return null
            }
            TrashVaultEntry(
                id = "e_$idx",
                fileName = safeName,
                originalPath = item.path,
                vaultFileName = vaultName,
                sizeBytes = dest.length(),
                category = item.category,
                safUriString = item.safUriString,
                sha256 = copiedSha256
            )
        }.getOrElse {
            runCatching { dest.delete() }
            null
        }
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

    private data class RestoreEntryResult(
        val ok: Boolean,
        val renamedTo: String? = null,
        val errorReason: String? = null
    )

    private fun tryRestoreSingleEntry(context: Context, batchDir: File, entry: TrashVaultEntry): RestoreEntryResult {
        val src = resolveSafeVaultChild(batchDir, entry.vaultFileName).getOrNull()
            ?: return RestoreEntryResult(false, errorReason = "Ruta interna en papelera no válida; se conservó el archivo.")
        if (!src.exists() || isSymbolicLinkSafe(src)) {
            return RestoreEntryResult(false, errorReason = "No se encontró el respaldo en papelera para «${entry.fileName}».")
        }

        // Case A: SAF entry — attempt real restore to the original SAF tree (never dump into generic cache!)
        if (entry.safUriString != null || entry.originalPath.startsWith("/SAF/")) {
            val persistedTree = runCatching {
                val treeLabel = entry.originalPath.removePrefix("/SAF/").substringBefore('/', "")
                context.contentResolver.persistedUriPermissions
                    .filter { it.isWritePermission }
                    .mapNotNull { perm -> DocumentFile.fromTreeUri(context, perm.uri) }
                    .firstOrNull { doc ->
                        val docName = doc.name.orEmpty()
                        treeLabel.isNotBlank() && docName.equals(treeLabel, ignoreCase = true)
                    }
            }.getOrNull()
                ?: return RestoreEntryResult(
                    false,
                    errorReason = "No hay permiso de escritura sobre la carpeta original de «${entry.fileName}». El archivo sigue seguro en la papelera; vuelve a autorizar esa carpeta."
                )

            return runCatching {
                val existingNames = persistedTree.listFiles().mapNotNull { it.name }.toSet()
                val safeTargetName = resolveNonOverwritingName(existingNames, sanitizeVaultFileName(entry.fileName))
                val created = persistedTree.createFile("application/octet-stream", safeTargetName)
                    ?: return@runCatching RestoreEntryResult(
                        false,
                        errorReason = "Android no permitió crear «$safeTargetName» en su carpeta original. El archivo sigue en la papelera."
                    )
                val (copiedBytes, copiedSha) = context.contentResolver.openOutputStream(created.uri)?.use { output ->
                    src.inputStream().use { input -> copyStreamWithDigest(input, output) }
                } ?: run {
                    runCatching { created.delete() }
                    return@runCatching RestoreEntryResult(false, errorReason = "No se pudo escribir en la carpeta original; el archivo sigue en papelera.")
                }
                val check = verifyCopiedStreamIntegrity(src.length(), copiedBytes, entry.sha256, copiedSha)
                if (!check.ok) {
                    runCatching { created.delete() }
                    return@runCatching RestoreEntryResult(false, errorReason = check.reason)
                }
                if (!src.delete()) {
                    return@runCatching RestoreEntryResult(
                        true,
                        renamedTo = if (safeTargetName != entry.fileName) safeTargetName else null
                    )
                }
                RestoreEntryResult(
                    true,
                    renamedTo = if (safeTargetName != entry.fileName) safeTargetName else null
                )
            }.getOrElse {
                RestoreEntryResult(false, errorReason = "No se pudo restaurar «${entry.fileName}» a su carpeta original; sigue seguro en papelera.")
            }
        }

        // Case B: Normal filesystem path — validate path traversal, symlink, anti-overwrite, and verify size before removing vault copy
        if (!isSafeRestorePath(entry.originalPath)) {
            return RestoreEntryResult(false, errorReason = "Ruta original no segura para «${entry.fileName}»; el archivo sigue en papelera.")
        }
        val rawDest = File(entry.originalPath)
        val parentDir = rawDest.parentFile
            ?: return RestoreEntryResult(false, errorReason = "La carpeta original de «${entry.fileName}» no está disponible; sigue en papelera.")
        if (parentDir.exists() && isSymbolicLinkSafe(parentDir)) {
            return RestoreEntryResult(false, errorReason = "La carpeta original es un enlace simbólico y se bloqueó por seguridad.")
        }
        if (!parentDir.exists() && !runCatching { parentDir.mkdirs() }.getOrDefault(false)) {
            return RestoreEntryResult(false, errorReason = "No hay permiso para recrear la carpeta original de «${entry.fileName}»; sigue en papelera.")
        }
        val finalDest = resolveNonOverwritingDestination(rawDest)
        val wasRenamed = finalDest.absolutePath != rawDest.absolutePath

        if (src.isDirectory) {
            val expectedBytes = src.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            val ok = runCatching {
                val copied = src.copyRecursively(finalDest, overwrite = false)
                val actualBytes = finalDest.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                if (!copied || !verifyCopiedStreamIntegrity(expectedBytes, actualBytes).ok) {
                    finalDest.deleteRecursively()
                    return@runCatching false
                }
                src.deleteRecursively()
            }.getOrDefault(false)
            return if (ok) {
                RestoreEntryResult(true, renamedTo = if (wasRenamed) finalDest.name else null)
            } else {
                runCatching { finalDest.deleteRecursively() }
                RestoreEntryResult(false, errorReason = "No se pudo restaurar la carpeta «${entry.fileName}»; sigue segura en papelera.")
            }
        }

        val expectedSize = src.length()
        val ok = runCatching {
            val (copiedBytes, copiedSha) = src.inputStream().use { input ->
                finalDest.outputStream().use { output -> copyStreamWithDigest(input, output) }
            }
            val check = verifyCopiedStreamIntegrity(expectedSize, copiedBytes, entry.sha256, copiedSha)
            if (!check.ok || finalDest.length() != expectedSize) {
                finalDest.delete()
                return@runCatching false
            }
            src.delete()
        }.getOrDefault(false)
        return if (ok) {
            RestoreEntryResult(true, renamedTo = if (wasRenamed) finalDest.name else null)
        } else {
            runCatching { finalDest.delete() }
            RestoreEntryResult(false, errorReason = "No se pudo restaurar «${entry.fileName}» a su ubicación original; sigue en papelera.")
        }
    }

    fun restoreTrashBatchById(context: Context, batchId: String): CleanupOutcome {
        val batchDir = resolveSafeVaultChild(vaultRoot(context), batchId).getOrNull()
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.PROBE_FAILED, batchId, "Identificador de lote no válido.")
        val manifestFile = File(batchDir, "manifest.json")
        val batch = runCatching { json.decodeFromString<TrashVaultBatch>(manifestFile.readText()) }.getOrNull()
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.PROBE_FAILED, batchId, "No se encontró el lote en Papelera.")

        var restored = 0
        var renamedCount = 0
        val remaining = mutableListOf<TrashVaultEntry>()
        val errors = mutableListOf<String>()
        for (entry in batch.entries) {
            val res = tryRestoreSingleEntry(context, batchDir, entry)
            if (res.ok) {
                restored++
                if (res.renamedTo != null) renamedCount++
            } else {
                remaining += entry
                res.errorReason?.let { errors += it }
            }
        }
        if (remaining.isEmpty()) {
            runCatching { batchDir.deleteRecursively() }
        } else {
            runCatching { manifestFile.writeText(json.encodeToString(batch.copy(entries = remaining))) }
        }
        val msg = when {
            restored == 0 -> errors.firstOrNull() ?: "No se pudo restaurar el lote; los archivos siguen en la papelera."
            remaining.isNotEmpty() -> "Se restauraron $restored archivo(s); ${remaining.size} quedaron seguros en la papelera porque su destino original no está accesible."
            renamedCount > 0 -> "Se restauraron $restored archivo(s) ($renamedCount con sufijo «restaurado» para evitar sobrescribir archivos existentes)."
            else -> "Se restauraron $restored archivo(s) a su ubicación original."
        }
        return CleanupOutcome(
            confirmed = true,
            movedToTrashCount = restored,
            // CLN-01: restoring never frees disk space!
            freedBytes = 0L,
            probeStatus = if (restored > 0 && remaining.isEmpty()) StorageProbeStatus.VERIFIED_WITH_PROBE else StorageProbeStatus.PROBE_FAILED,
            trashBatchId = batchId,
            message = msg,
            blockedPaths = remaining.map { it.fileName }
        )
    }

    fun restoreSingleTrashEntry(context: Context, batchId: String, entryId: String): CleanupOutcome {
        val batchDir = resolveSafeVaultChild(vaultRoot(context), batchId).getOrNull()
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.PROBE_FAILED, batchId, "Identificador de lote no válido.")
        val manifestFile = File(batchDir, "manifest.json")
        val batch = runCatching { json.decodeFromString<TrashVaultBatch>(manifestFile.readText()) }.getOrNull()
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.PROBE_FAILED, batchId, "No encontrado en Papelera.")
        val target = batch.entries.firstOrNull { it.id == entryId }
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.PROBE_FAILED, batchId, "Archivo no encontrado en Papelera.")
        val res = tryRestoreSingleEntry(context, batchDir, target)
        if (res.ok) {
            val rest = batch.entries.filterNot { it.id == entryId }
            if (rest.isEmpty()) runCatching { batchDir.deleteRecursively() }
            else runCatching { manifestFile.writeText(json.encodeToString(batch.copy(entries = rest))) }
        }
        val msg = when {
            res.ok && res.renamedTo != null -> "Restaurado como «${res.renamedTo}» para no sobrescribir el archivo existente."
            res.ok -> "Restaurado «${target.fileName}» a su ubicación original."
            else -> res.errorReason ?: "No se pudo restaurar «${target.fileName}»; sigue seguro en papelera."
        }
        return CleanupOutcome(
            confirmed = true,
            movedToTrashCount = if (res.ok) 1 else 0,
            // CLN-01: restoring never frees disk space!
            freedBytes = 0L,
            probeStatus = if (res.ok) StorageProbeStatus.VERIFIED_WITH_PROBE else StorageProbeStatus.PROBE_FAILED,
            trashBatchId = batchId,
            message = msg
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
        val batchDir = resolveSafeVaultChild(vaultRoot(context), batchId).getOrNull()
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.PROBE_FAILED, batchId, "Identificador de lote no válido.")
        val manifestFile = File(batchDir, "manifest.json")
        val batch = runCatching { json.decodeFromString<TrashVaultBatch>(manifestFile.readText()) }.getOrNull()
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.PROBE_FAILED, batchId, "No encontrado en Papelera.")
        val target = batch.entries.firstOrNull { it.id == entryId }
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.PROBE_FAILED, batchId, "Elemento no encontrado en Papelera.")
        val src = resolveSafeVaultChild(batchDir, target.vaultFileName).getOrNull()
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.PROBE_FAILED, batchId, "Ruta interna no válida en Papelera.")
        val actualSizeOnDisk = if (src.exists()) {
            if (src.isDirectory) src.walkTopDown().filter { it.isFile }.sumOf { it.length() } else src.length()
        } else 0L
        val deleted = !src.exists() || runCatching {
            if (src.isDirectory) src.deleteRecursively() else src.delete()
        }.getOrDefault(false)
        val probe = if (deleted && !src.exists()) StorageProbeStatus.VERIFIED_WITH_PROBE else StorageProbeStatus.PROBE_FAILED
        val realFreed = computePermanentFreedBytes(actualSizeOnDisk, probe == StorageProbeStatus.VERIFIED_WITH_PROBE)
        if (probe == StorageProbeStatus.VERIFIED_WITH_PROBE) {
            val rest = batch.entries.filterNot { it.id == entryId }
            if (rest.isEmpty()) runCatching { batchDir.deleteRecursively() }
            else runCatching { manifestFile.writeText(json.encodeToString(batch.copy(entries = rest))) }
        }
        return CleanupOutcome(
            confirmed = true,
            movedToTrashCount = if (probe == StorageProbeStatus.VERIFIED_WITH_PROBE) 1 else 0,
            freedBytes = realFreed,
            probeStatus = probe,
            trashBatchId = batchId,
            message = if (probe == StorageProbeStatus.VERIFIED_WITH_PROBE) {
                "Eliminado permanentemente «${target.fileName}» (${formatBytes(realFreed)} liberados). No se puede deshacer."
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
        val batchDir = resolveSafeVaultChild(vaultRoot(context), batchId).getOrNull()
            ?: return CleanupOutcome(true, 0, 0L, StorageProbeStatus.PROBE_FAILED, batchId, "Identificador de lote no válido.")
        val manifestFile = File(batchDir, "manifest.json")
        val batch = runCatching { json.decodeFromString<TrashVaultBatch>(manifestFile.readText()) }.getOrNull()
        val count = batch?.entries?.size ?: 0
        val actualDiskBytes = if (batchDir.exists()) {
            batchDir.walkTopDown().filter { it.isFile && it.name != "manifest.json" }.sumOf { it.length() }
        } else 0L
        val deleted = !batchDir.exists() || runCatching { batchDir.deleteRecursively() }.getOrDefault(false)
        val probe = if (deleted && !batchDir.exists()) StorageProbeStatus.VERIFIED_WITH_PROBE else StorageProbeStatus.PROBE_FAILED
        val realFreed = computePermanentFreedBytes(actualDiskBytes, probe == StorageProbeStatus.VERIFIED_WITH_PROBE)
        return CleanupOutcome(
            confirmed = true,
            movedToTrashCount = if (probe == StorageProbeStatus.VERIFIED_WITH_PROBE) count else 0,
            freedBytes = realFreed,
            probeStatus = probe,
            trashBatchId = batchId,
            message = if (probe == StorageProbeStatus.VERIFIED_WITH_PROBE) {
                "Lote eliminado permanentemente ($count elemento(s), ${formatBytes(realFreed)} liberados). No se puede deshacer."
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
        val vRoot = vaultRoot(context)
        val legacyRoot = File(context.cacheDir, LEGACY_TRASH_NAME)
        val vaultBytes = if (vRoot.exists()) vRoot.walkTopDown().filter { it.isFile && it.name != "manifest.json" }.sumOf { it.length() } else 0L
        val legacyBytes = if (legacyRoot.exists()) legacyRoot.walkTopDown().filter { it.isFile }.sumOf { it.length() } else 0L
        val totalActualBytes = vaultBytes + legacyBytes

        val okVault = !vRoot.exists() || runCatching { vRoot.deleteRecursively() }.getOrDefault(false)
        val okLegacy = !legacyRoot.exists() || runCatching { legacyRoot.deleteRecursively() }.getOrDefault(false)
        val allGone = okVault && okLegacy && countTrashFiles(context) == 0
        val probe = if (allGone) StorageProbeStatus.VERIFIED_WITH_PROBE else StorageProbeStatus.PROBE_FAILED
        val realFreed = computePermanentFreedBytes(totalActualBytes, allGone)
        return CleanupOutcome(
            confirmed = true,
            movedToTrashCount = if (allGone) filesCount else 0,
            freedBytes = realFreed,
            probeStatus = probe,
            trashBatchId = null,
            message = if (allGone) {
                "Papelera vaciada de forma permanente ($filesCount elemento(s), ${formatBytes(realFreed)} liberados). No se puede deshacer."
            } else {
                "No se pudieron eliminar todos los archivos de la papelera; los restantes siguen protegidos."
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

    const val DEFAULT_TRASH_RETENTION_DAYS = 7L

    fun computeTrashExpiryMs(movedAtMs: Long, retentionDays: Long = DEFAULT_TRASH_RETENTION_DAYS): Long =
        movedAtMs + retentionDays.coerceAtLeast(1L) * 86_400_000L

    fun groupItemsBySafety(items: List<CleanerFileItem>): Map<StorageSafetyClass, List<CleanerFileItem>> =
        items.groupBy { it.safetyClass }

    fun groupItemsByOrigin(items: List<CleanerFileItem>): Map<String, List<CleanerFileItem>> =
        items.groupBy { it.sourceLabel.ifBlank { "Sin origen" } }

    suspend fun <T> runCancellableFolderScan(
        folders: List<Pair<String, suspend () -> List<T>>>,
        isCancelled: () -> Boolean = { false },
        perFolderTimeoutMs: Long = 8_000L,
        onFolderStart: (String, Int, Int) -> Unit = { _, _, _ -> },
        onFolderTimeout: (String) -> Unit = {},
        onCleanup: () -> Unit = {}
    ): Pair<List<T>, Boolean> {
        val collected = mutableListOf<T>()
        var cancelled = false
        try {
            val total = folders.size
            for ((idx, entry) in folders.withIndex()) {
                currentCoroutineContext().ensureActive()
                if (isCancelled()) {
                    cancelled = true
                    break
                }
                val (folderName, reader) = entry
                onFolderStart(folderName, idx + 1, total)
                val result = withTimeoutOrNull(perFolderTimeoutMs.coerceAtLeast(1L)) {
                    reader()
                }
                if (result == null) {
                    onFolderTimeout(folderName)
                } else {
                    collected.addAll(result)
                }
                if (isCancelled()) {
                    cancelled = true
                    break
                }
                yield()
            }
        } finally {
            onCleanup()
        }
        return collected to cancelled
    }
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
