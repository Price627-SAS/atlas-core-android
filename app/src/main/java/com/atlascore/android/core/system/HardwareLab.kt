package com.atlascore.android.core.system

import android.content.Context
import java.io.File
import java.io.IOException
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

        val tempFile = File.createTempFile("atlas_io_bench_", ".tmp", context.cacheDir)
        var ioFailure: Exception? = null
        val payload = ByteArray(1024 * 512) { (it % 127).toByte() }
        val ioStart = System.nanoTime()
        val ioElapsedMs: Long
        try {
            tempFile.outputStream().use { it.write(payload) }
            val readBack = tempFile.inputStream().use { it.readBytes() }
            check(payload.contentEquals(readBack)) { "La verificación de lectura/escritura no coincide." }
            ioElapsedMs = ((System.nanoTime() - ioStart) / 1_000_000L).coerceAtLeast(1L)
        } catch (error: Exception) {
            ioFailure = error
            throw error
        } finally {
            if (tempFile.exists() && !tempFile.delete()) {
                val cleanupError = IOException("No se pudo eliminar el archivo temporal del benchmark.")
                if (ioFailure != null) ioFailure.addSuppressed(cleanupError) else throw cleanupError
            }
        }

        val summary = "CPU JVM: ${cpuElapsedMs} ms ($opsPerSec op/s) · I/O privado 512 KiB verificado: ${ioElapsedMs} ms · checksum=${String.format(Locale.US, "%.0f", acc % 10000)}"
        return BenchmarkReport(cpuElapsedMs, opsPerSec, ioElapsedMs, summary)
    }
}
