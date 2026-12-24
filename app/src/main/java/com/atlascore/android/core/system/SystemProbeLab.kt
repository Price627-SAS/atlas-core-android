package com.atlascore.android.core.system

import java.io.File

data class SystemLowLevelReport(
    val cpuGovernor: String = "Solo lectura / bloqueado por SELinux",
    val cpuFreqRangeMhz: String = "No expuesto",
    val zramStatus: String = "Solo lectura / no expuesto",
    val memAvailableMb: Long = 0L,
    val swapTotalMb: Long = 0L,
    val hwuiBackend: String = "configuración HWUI no expuesta"
)

/**
 * Honest read-only low-level probe for CPU governors, frequencies, zRAM/swap, and GPU renderer.
 * Never fakes kernel write access without root.
 */
object SystemProbeLab {

    fun inspectLowLevel(): SystemLowLevelReport {
        val gov = readFirstLineSafe("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor")
            ?: "No expuesto sin root (SELinux)"

        val minKhz = readFirstLineSafe("/sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq")?.toLongOrNull()
        val maxKhz = readFirstLineSafe("/sys/devices/system/cpu/cpu0/cpufreq/scaling_max_freq")?.toLongOrNull()
        val curKhz = readFirstLineSafe("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq")?.toLongOrNull()

        val freqLabel = when {
            minKhz != null && maxKhz != null && curKhz != null ->
                "${curKhz / 1000} MHz (${minKhz / 1000}–${maxKhz / 1000} MHz)"
            maxKhz != null -> "Máx ${maxKhz / 1000} MHz"
            else -> "No expuesto por SELinux"
        }

        var memAvailMb = 0L
        var swapTotalMb = 0L
        runCatching {
            val lines = File("/proc/meminfo").readLines()
            lines.forEach { line ->
                when {
                    line.startsWith("MemAvailable:") -> memAvailMb = parseKbLineToMb(line)
                    line.startsWith("SwapTotal:") -> swapTotalMb = parseKbLineToMb(line)
                }
            }
        }

        val zramComp = readFirstLineSafe("/sys/block/zram0/comp_algorithm")
        val zramSwapActive = runCatching {
            File("/proc/swaps").takeIf { it.canRead() }
                ?.useLines { lines -> lines.drop(1).any { it.substringBefore(' ').contains("zram", ignoreCase = true) } }
        }.getOrNull()
        val zramLabel = when {
            zramSwapActive == true && !zramComp.isNullOrBlank() ->
                "zRAM activa · algoritmo visible: $zramComp · swap total: ${swapTotalMb} MB"
            zramSwapActive == true -> "zRAM activa · algoritmo no expuesto · swap total: ${swapTotalMb} MB"
            swapTotalMb > 0L -> "Swap total: ${swapTotalMb} MB · zRAM no confirmada"
            !zramComp.isNullOrBlank() -> "Algoritmo zRAM visible ($zramComp), actividad no confirmada"
            else -> "Swap/zRAM no expuestos"
        }

        val backend = readSystemPropViaReflex("debug.hwui.renderer")
            ?.takeIf { it.isNotBlank() }
            ?.let { "backend HWUI configurado: $it" }
            ?: "backend HWUI no expuesto"

        return SystemLowLevelReport(
            cpuGovernor = gov,
            cpuFreqRangeMhz = freqLabel,
            zramStatus = zramLabel,
            memAvailableMb = memAvailMb,
            swapTotalMb = swapTotalMb,
            hwuiBackend = backend
        )
    }

    private fun readFirstLineSafe(path: String): String? =
        runCatching {
            val f = File(path)
            if (f.exists() && f.canRead()) f.bufferedReader().use { it.readLine()?.trim() } else null
        }.getOrNull()

    private fun parseKbLineToMb(line: String): Long {
        val kb = Regex("""(\d+)""").find(line)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        return kb / 1024L
    }

    private fun readSystemPropViaReflex(key: String): String? =
        runCatching {
            val cls = Class.forName("android.os.SystemProperties")
            val get = cls.getMethod("get", String::class.java, String::class.java)
            (get.invoke(null, key, "") as? String)?.trim()
        }.getOrNull()
}
