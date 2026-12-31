package com.atlascore.android.core.system

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import java.time.Instant

data class DeviceMemoryBreakdown(
    val totalBytes: Long,
    val systemBytes: Long,
    val appsBytes: Long,
    val freeBytes: Long,
    val sourceLabel: String,
    val isMeasured: Boolean
)

data class RunningServiceAppItem(
    val packageName: String,
    val label: String,
    val ramBytes: Long?,
    val processCount: Int,
    val serviceCount: Int,
    val uptimeLabel: String?,
    val isSystem: Boolean
)

data class RunningServicesSnapshot(
    val memory: DeviceMemoryBreakdown,
    val apps: List<RunningServiceAppItem>,
    val sourceDetail: String,
    val limitationNote: String?,
    val timestampIso: String
)

/**
 * Real in-app Running Services & RAM inspector (v4.4.1).
 * Works around Honor/MagicOS redirecting public RunningServices intents to the alphabetical "All apps" list.
 * - Pure JVM parsers for `dumpsys meminfo` and `dumpsys activity services`.
 * - Never invents RAM figures, process counts, or uptimes: missing metrics stay null / honestly labeled.
 */
object RunningServicesInspector {

    private val totalRamRegex = Regex("""Total RAM:\s*([\d.,]+)\s*([kKmMgG]?[bB]?)""")
    private val freeRamRegex = Regex("""Free RAM:\s*([\d.,]+)\s*([kKmMgG]?[bB]?)""")
    private val usedRamRegex = Regex("""Used RAM:\s*([\d.,]+)\s*([kKmMgG]?[bB]?)""")
    private val lostRamRegex = Regex("""Lost RAM:\s*([\d.,]+)\s*([kKmMgG]?[bB]?)""")
    private val pssProcessLineRegex = Regex("""^\s*([\d.,]+)\s*([kKmMgG])\s*:\s*([a-zA-Z0-9._:$]+)(?:\s+\(pid\s+\d+.*\))?\s*$""")
    private val serviceRecordRegex = Regex("""ServiceRecord\{[0-9a-fA-F]+\s+u\d+\s+([a-zA-Z0-9._]+)/[^\s}]+""")
    private val createTimeRegex = Regex("""createTime=([^\s]+)(?:\s+startingBgTimeout=.*)?""")

    internal fun parseSizeToBytes(rawNumber: String, rawUnit: String): Long? {
        val cleaned = rawNumber.replace(",", "").trim()
        val value = cleaned.toDoubleOrNull() ?: return null
        val unit = rawUnit.trim().uppercase()
        val mult = when {
            unit.startsWith("G") -> 1024.0 * 1024.0 * 1024.0
            unit.startsWith("M") -> 1024.0 * 1024.0
            unit.startsWith("K") -> 1024.0
            else -> 1.0
        }
        return (value * mult).toLong().coerceAtLeast(0L)
    }

    /**
     * Pure JVM parser for `dumpsys meminfo` output.
     * Returns memory breakdown (Total / System / Apps / Free) + per-package real PSS bytes.
     */
    fun parseDumpsysMeminfo(
        output: String,
        fallbackTotalBytes: Long = 0L,
        fallbackAvailBytes: Long = 0L
    ): Pair<DeviceMemoryBreakdown, Map<String, Pair<Long, Set<String>>>> {
        val totalFromDump = totalRamRegex.find(output)?.let { parseSizeToBytes(it.groupValues[1], it.groupValues[2]) }
        val freeFromDump = freeRamRegex.find(output)?.let { parseSizeToBytes(it.groupValues[1], it.groupValues[2]) }
        val usedFromDump = usedRamRegex.find(output)?.let { parseSizeToBytes(it.groupValues[1], it.groupValues[2]) }
        val lostFromDump = lostRamRegex.find(output)?.let { parseSizeToBytes(it.groupValues[1], it.groupValues[2]) }

        // Parse per-process PSS only inside the "Total PSS by process:" section when present.
        val perPkgPss = mutableMapOf<String, Long>()
        val perPkgProcs = mutableMapOf<String, MutableSet<String>>()
        var inProcessSection = false
        for (line in output.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.startsWith("Total PSS by process:", ignoreCase = true)) {
                inProcessSection = true
                continue
            }
            if (inProcessSection && (trimmed.isEmpty() || trimmed.startsWith("Total PSS by OOM", ignoreCase = true) || trimmed.startsWith("Total PSS by category", ignoreCase = true))) {
                if (perPkgPss.isNotEmpty()) break
                continue
            }
            if (!inProcessSection) continue
            val m = pssProcessLineRegex.find(line) ?: continue
            val bytes = parseSizeToBytes(m.groupValues[1], m.groupValues[2]) ?: continue
            val procName = m.groupValues[3]
            val pkg = procName.substringBefore(':').trim()
            if ("." !in pkg) continue
            perPkgPss[pkg] = (perPkgPss[pkg] ?: 0L) + bytes
            perPkgProcs.getOrPut(pkg) { mutableSetOf() }.add(procName)
        }

        val totalBytes = (totalFromDump ?: fallbackTotalBytes).coerceAtLeast(0L)
        val freeBytes = (freeFromDump ?: fallbackAvailBytes).coerceIn(0L, totalBytes.coerceAtLeast(fallbackAvailBytes))
        val appsSumBytes = perPkgPss.values.sum()
        val systemBytes = when {
            usedFromDump != null && appsSumBytes > 0L -> (usedFromDump - appsSumBytes + (lostFromDump ?: 0L)).coerceAtLeast(0L)
            totalBytes > 0L && appsSumBytes > 0L -> (totalBytes - freeBytes - appsSumBytes).coerceAtLeast(0L)
            totalBytes > 0L -> (totalBytes - freeBytes).coerceAtLeast(0L)
            else -> 0L
        }
        val appsBytes = if (appsSumBytes > 0L) appsSumBytes else 0L
        val measured = totalFromDump != null || appsSumBytes > 0L || fallbackTotalBytes > 0L

        val breakdown = DeviceMemoryBreakdown(
            totalBytes = totalBytes,
            systemBytes = systemBytes,
            appsBytes = appsBytes,
            freeBytes = freeBytes,
            sourceLabel = when {
                totalFromDump != null && appsSumBytes > 0L -> "Medido vía Shizuku (dumpsys meminfo)"
                fallbackTotalBytes > 0L -> "Medido vía ActivityManager.MemoryInfo"
                else -> "Sin lectura disponible"
            },
            isMeasured = measured
        )

        val pkgMap = perPkgPss.mapValues { (pkg, bytes) ->
            bytes to (perPkgProcs[pkg]?.toSet() ?: emptySet())
        }
        return breakdown to pkgMap
    }

    /**
     * Pure JVM parser for `dumpsys activity services` output.
     * Extracts real running service counts per package and raw uptime text ONLY if present.
     */
    fun parseDumpsysActivityServices(output: String): Map<String, Pair<Int, String?>> {
        val counts = mutableMapOf<String, Int>()
        val uptimes = mutableMapOf<String, String>()
        var currentPkg: String? = null

        for (line in output.lineSequence()) {
            val sr = serviceRecordRegex.find(line)
            if (sr != null) {
                val pkg = sr.groupValues[1].trim()
                currentPkg = pkg
                counts[pkg] = (counts[pkg] ?: 0) + 1
                continue
            }
            if (currentPkg != null && uptimes[currentPkg] == null) {
                val ct = createTimeRegex.find(line)
                if (ct != null) {
                    val raw = ct.groupValues[1].trim()
                    if (raw.isNotEmpty() && raw != "0") {
                        uptimes[currentPkg] = raw.removePrefix("-")
                    }
                }
            }
        }

        return counts.mapValues { (pkg, count) -> count to uptimes[pkg] }
    }

    suspend fun inspectReal(
        context: Context,
        shizukuAvailable: Boolean,
        execShizukuOutput: suspend (List<String>) -> String?
    ): RunningServicesSnapshot {
        val (availBytes, totalBytes, _) = AtlasRamBooster.readMemoryInfo(context)
        val nowIso = Instant.now().toString()
        val pm = context.packageManager

        var memOutput: String? = null
        var svcOutput: String? = null
        if (shizukuAvailable) {
            memOutput = runCatching { execShizukuOutput(listOf("dumpsys", "meminfo")) }.getOrNull()
            svcOutput = runCatching { execShizukuOutput(listOf("dumpsys", "activity", "services")) }.getOrNull()
        }

        val (breakdown, pssByPkg) = if (!memOutput.isNullOrBlank()) {
            parseDumpsysMeminfo(memOutput, fallbackTotalBytes = totalBytes, fallbackAvailBytes = availBytes)
        } else {
            DeviceMemoryBreakdown(
                totalBytes = totalBytes,
                systemBytes = (totalBytes - availBytes).coerceAtLeast(0L),
                appsBytes = 0L,
                freeBytes = availBytes,
                sourceLabel = "Medido vía ActivityManager.MemoryInfo (sin desglose por app)",
                isMeasured = totalBytes > 0L
            ) to emptyMap()
        }

        val servicesByPkg = if (!svcOutput.isNullOrBlank()) {
            parseDumpsysActivityServices(svcOutput)
        } else {
            // Fallback without Shizuku: Android 8+ only returns own/visible services honestly.
            runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                @Suppress("DEPRECATION")
                val list = am?.getRunningServices(100).orEmpty()
                list.groupBy { it.service.packageName }
                    .mapValues { (_, items) -> items.size to null }
            }.getOrDefault(emptyMap())
        }

        val allPkgs = (pssByPkg.keys + servicesByPkg.keys).toSortedSet()
        val items = allPkgs.map { pkg ->
            val appInfo: ApplicationInfo? = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(pkg, 0)
                }
            }.getOrNull()
            val label = appInfo?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() } ?: pkg
            val isSystem = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val pssEntry = pssByPkg[pkg]
            val svcEntry = servicesByPkg[pkg]
            RunningServiceAppItem(
                packageName = pkg,
                label = label,
                ramBytes = pssEntry?.first,
                processCount = pssEntry?.second?.size ?: if ((svcEntry?.first ?: 0) > 0) 1 else 0,
                serviceCount = svcEntry?.first ?: 0,
                uptimeLabel = svcEntry?.second,
                isSystem = isSystem
            )
        }.sortedWith(compareByDescending<RunningServiceAppItem> { it.ramBytes ?: -1L }.thenByDescending { it.serviceCount }.thenBy { it.label.lowercase() })

        val sourceDetail = when {
            !memOutput.isNullOrBlank() && !svcOutput.isNullOrBlank() ->
                "Lectura real vía Shizuku (dumpsys meminfo + activity services)"
            !memOutput.isNullOrBlank() ->
                "Memoria leída vía Shizuku (dumpsys meminfo); servicios no devueltos."
            else ->
                "Sin Shizuku: memoria global vía MemoryInfo. Android 8+ oculta los procesos y servicios de otras apps."
        }

        val limitationNote = when {
            !shizukuAvailable ->
                "Conecta Shizuku para ver el desglose real de RAM (Sistema / Apps / Libre), procesos y servicios activos de cada app. No se muestran cifras inventadas."
            items.isEmpty() ->
                "Shizuku no devolvió procesos ni servicios en esta lectura. Pulsa Actualizar o revisa el permiso de Shizuku."
            else -> null
        }

        return RunningServicesSnapshot(
            memory = breakdown,
            apps = items,
            sourceDetail = sourceDetail,
            limitationNote = limitationNote,
            timestampIso = nowIso
        )
    }
}
