package com.atlascore.android.core.system

import android.content.Context
import java.io.File
import java.util.Locale
import kotlin.math.sqrt

data class BenchmarkReport(
    val cpuDurationMs: Long,
    val cpuScoreOpsPerSec: Long,
    val ioWriteReadMs: Long,
    val summary: String
)

/**
 * Honest on-device CPU & app-private I/O micro-benchmark (no simulated numbers).
 */
object HardwareLab {

    fun runMicroBenchmark(context: Context): BenchmarkReport {
        val cpuStart = System.nanoTime()
        var acc = 0.0
        for (i in 1..250_000) {
            acc += sqrt(i.toDouble()) * 1.0001
        }
        val cpuElapsedMs = ((System.nanoTime() - cpuStart) / 1_000_000L).coerceAtLeast(1L)
        val opsPerSec = (250_000L * 1000L) / cpuElapsedMs

        val ioStart = System.nanoTime()
        val tempFile = File(context.cacheDir, "atlas_io_bench.tmp")
        runCatching {
            val payload = ByteArray(1024 * 512) { (it % 127).toByte() } // 512 KB
            tempFile.writeBytes(payload)
            tempFile.readBytes()
            tempFile.delete()
        }
        val ioElapsedMs = ((System.nanoTime() - ioStart) / 1_000_000L).coerceAtLeast(1L)

        val summary = "CPU: ${cpuElapsedMs} ms (${opsPerSec} op/s) · IO 512 KB: ${ioElapsedMs} ms · checksum=${String.format(Locale.US, "%.0f", acc % 10000)}"
        return BenchmarkReport(cpuElapsedMs, opsPerSec, ioElapsedMs, summary)
    }
}
