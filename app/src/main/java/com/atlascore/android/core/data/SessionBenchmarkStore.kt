package com.atlascore.android.core.data

import com.atlascore.android.core.model.DeviceBenchmarkRecord
import com.atlascore.android.core.model.SessionBenchmark
import java.time.Instant
import java.util.UUID
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Pure Kotlin post-session gaming telemetry aggregator.
 * Records avg FPS, 1% Low FPS, start/peak temperature, battery delta, and profile used.
 */
object SessionBenchmarkStore {

    const val MAX_STORED_BENCHMARKS = 40

    fun appendDeviceBenchmark(
        existing: List<DeviceBenchmarkRecord>,
        next: DeviceBenchmarkRecord,
        limit: Int = MAX_STORED_BENCHMARKS
    ): List<DeviceBenchmarkRecord> = (listOf(next) + existing).take(limit.coerceAtLeast(1))

    fun computeAverageFps(samples: List<Float>): Float {
        val valid = samples.filter { it.isFinite() && it > 0f }
        if (valid.isEmpty()) return 0f
        return ((valid.sum() / valid.size) * 10f).roundToInt() / 10f
    }

    /**
     * Computes true 1% Low FPS by averaging the slowest 1% of sampled frames (at least 1 sample).
     */
    fun computeOnePercentLowFps(samples: List<Float>): Float {
        val valid = samples.filter { it.isFinite() && it > 0f }.sorted()
        if (valid.isEmpty()) return 0f
        val count = floor(valid.size * 0.01).toInt().coerceAtLeast(1)
        val lowestSlice = valid.take(count)
        return ((lowestSlice.sum() / lowestSlice.size) * 10f).roundToInt() / 10f
    }

    fun buildBenchmark(
        packageName: String,
        gameName: String,
        durationSec: Long,
        fpsSamples: List<Float>,
        tempSamplesC: List<Float>,
        batteryStartPct: Int,
        batteryEndPct: Int,
        profileUsed: String,
        startedAtIso: String = Instant.now().toString()
    ): SessionBenchmark {
        val validTemps = tempSamplesC.filter { it.isFinite() && it > 0f }
        val startTemp = validTemps.firstOrNull() ?: 0f
        val peakTemp = validTemps.maxOrNull() ?: startTemp
        return SessionBenchmark(
            id = "bench_${UUID.randomUUID().toString().take(8)}",
            packageName = packageName,
            gameName = gameName,
            startedAtIso = startedAtIso,
            durationSec = durationSec.coerceAtLeast(1L),
            avgFps = computeAverageFps(fpsSamples),
            onePercentLowFps = computeOnePercentLowFps(fpsSamples),
            startTempC = ((startTemp * 10f).roundToInt() / 10f),
            peakTempC = ((peakTemp * 10f).roundToInt() / 10f),
            batteryStartPct = batteryStartPct.coerceIn(0, 100),
            batteryEndPct = batteryEndPct.coerceIn(0, 100),
            profileUsed = profileUsed
        )
    }

    fun appendBounded(
        existing: List<SessionBenchmark>,
        next: SessionBenchmark,
        limit: Int = MAX_STORED_BENCHMARKS
    ): List<SessionBenchmark> = (listOf(next) + existing).take(limit.coerceAtLeast(1))
}
