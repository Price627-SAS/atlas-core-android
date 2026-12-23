package com.atlascore.android.core.system

import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.security.AllowlistExecutor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Probes real presented FPS frame-by-frame via `dumpsys SurfaceFlinger --timestats`
 * using [ShizukuBridge.executeViaUserServiceOrShell] (AtlasShellUserService UID 2000)
 * when a game session and HUD are active.
 *
 * All parsing methods are pure, exception-safe, and gracefully degrade to `null`
 * (display refresh rate fallback) when the OEM blocks or omits TimeStats output.
 */
object SurfaceFlingerFpsProbe {

    private val allowlistExecutor = AllowlistExecutor()
    private val defaultBridge = ShizukuBridge()

    private val averageFpsRegex = Regex(
        """averageFPS\s*[:=]\s*([0-9]+(?:[.,][0-9]+)?)""",
        RegexOption.IGNORE_CASE
    )
    private val layerBlockHeaderRegex = Regex(
        """layerName\s*[:=]\s*([^\r\n]+)""",
        RegexOption.IGNORE_CASE
    )
    private val histogramBinRegex = Regex(
        """([0-9]+(?:[.,][0-9]+)?)\s*ms\s*[:=]\s*([0-9]+)"""
    )
    private val totalFramesTimeRegex = Regex(
        """totalFrames\s*[:=]\s*(\d+).*?totalTime\s*[:=]\s*([0-9]+(?:[.,][0-9]+)?)\s*(ms|s)?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    suspend fun enableCapture(
        bridge: ShizukuBridge = defaultBridge
    ): Boolean = withContext(Dispatchers.IO) {
        val argv = listOf("dumpsys", "SurfaceFlinger", "--timestats", "-clear", "-enable")
        val check = allowlistExecutor.validate(
            command = argv.joinToString(" "),
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist
        )
        if (!check.allowed) return@withContext false
        runCatching {
            val result = bridge.executeViaUserServiceOrShell(argv, timeoutSeconds = 10L)
            result.exitCode == 0
        }.getOrDefault(false)
    }

    suspend fun sampleRealFps(
        packageName: String? = null,
        bridge: ShizukuBridge = defaultBridge
    ): Float? = withContext(Dispatchers.IO) {
        val argv = listOf("dumpsys", "SurfaceFlinger", "--timestats", "-dump")
        val check = allowlistExecutor.validate(
            command = argv.joinToString(" "),
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist
        )
        if (!check.allowed) return@withContext null
        runCatching {
            val result = bridge.executeViaUserServiceOrShell(argv, timeoutSeconds = 10L)
            if (result.exitCode != 0 || result.stdout.isBlank()) {
                null
            } else {
                parseTimestatsOutput(result.stdout, packageName)
            }
        }.getOrNull()
    }

    suspend fun disableCapture(
        bridge: ShizukuBridge = defaultBridge
    ): Boolean = withContext(Dispatchers.IO) {
        val argv = listOf("dumpsys", "SurfaceFlinger", "--timestats", "-disable")
        val check = allowlistExecutor.validate(
            command = argv.joinToString(" "),
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist
        )
        if (!check.allowed) return@withContext false
        runCatching {
            val result = bridge.executeViaUserServiceOrShell(argv, timeoutSeconds = 10L)
            result.exitCode == 0
        }.getOrDefault(false)
    }

    /**
     * Pure parser for `dumpsys SurfaceFlinger --timestats -dump`.
     * Prefers layer sections matching [packageName] when present, falling back to
     * global `averageFPS` or `presentToPresent` histogram weighted FPS.
     */
    fun parseTimestatsOutput(raw: String, packageName: String? = null): Float? {
        if (raw.isBlank()) return null

        val targetPkg = packageName?.trim()?.takeIf { it.isNotEmpty() }
        val scopedSection = if (targetPkg != null) extractLayerSectionForPackage(raw, targetPkg) else null

        if (scopedSection != null) {
            parseSectionFps(scopedSection)?.let { return it }
        }
        return parseSectionFps(raw)
    }

    private fun extractLayerSectionForPackage(raw: String, packageName: String): String? {
        val headers = layerBlockHeaderRegex.findAll(raw).toList()
        if (headers.isEmpty()) {
            val pkgIdx = raw.indexOf(packageName)
            if (pkgIdx < 0) return null
            val endIdx = (pkgIdx + 1200).coerceAtMost(raw.length)
            return raw.substring(pkgIdx, endIdx)
        }

        val matchingSections = mutableListOf<String>()
        for (i in headers.indices) {
            val header = headers[i]
            val layerTitle = header.groupValues[1]
            val start = header.range.first
            val end = if (i + 1 < headers.size) headers[i + 1].range.first else raw.length
            if (layerTitle.contains(packageName, ignoreCase = false)) {
                matchingSections += raw.substring(start, end)
            }
        }
        // Prefer sections that actually report a valid FPS or histogram
        return matchingSections.firstOrNull { parseSectionFps(it) != null } ?: matchingSections.firstOrNull()
    }

    private fun parseSectionFps(section: String): Float? {
        averageFpsRegex.find(section)?.let { match ->
            val fps = match.groupValues[1].replace(',', '.').toFloatOrNull()
            if (fps != null && fps.isFinite() && fps in 1.0f..240.0f) {
                return fps
            }
        }

        val histLine = section.lineSequence()
            .firstOrNull { it.contains("presentToPresent", ignoreCase = true) }
            ?: section
        val bins = histogramBinRegex.findAll(histLine).toList()
        if (bins.isNotEmpty()) {
            var totalCount = 0L
            var weightedMs = 0.0
            for (b in bins) {
                val ms = b.groupValues[1].replace(',', '.').toDoubleOrNull() ?: continue
                val count = b.groupValues[2].toLongOrNull() ?: continue
                if (ms > 0.0 && count > 0L) {
                    totalCount += count
                    weightedMs += ms * count
                }
            }
            if (totalCount > 0L && weightedMs > 0.0) {
                val avgFrameMs = weightedMs / totalCount.toDouble()
                val fps = (1000.0 / avgFrameMs).toFloat()
                if (fps.isFinite() && fps in 1.0f..240.0f) {
                    return fps
                }
            }
        }

        totalFramesTimeRegex.find(section)?.let { match ->
            val frames = match.groupValues[1].toDoubleOrNull() ?: return null
            val rawTime = match.groupValues[2].replace(',', '.').toDoubleOrNull() ?: return null
            val unit = match.groupValues[3].lowercase()
            val seconds = if (unit == "s") rawTime else rawTime / 1000.0
            if (frames > 0.0 && seconds > 0.0) {
                val fps = (frames / seconds).toFloat()
                if (fps.isFinite() && fps in 1.0f..240.0f) {
                    return fps
                }
            }
        }
        return null
    }
}
