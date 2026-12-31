package com.atlascore.android.core.system

import com.atlascore.android.core.model.StorageProbeStatus
import kotlin.math.round

/**
 * Module E + v4.2.8 helpers:
 * - Temporary Bank Mode with snapshot & timer that NEVER mutates resolution or DPI.
 * - Strictly independent resolution (wm size), DPI (wm density), and Smallest Width (sw dp) validation.
 */
data class BankModeSnapshot(
    val prevOverlayEnabled: Boolean,
    val prevCrosshairEnabled: Boolean,
    val prevZeroTouchEnabled: Boolean,
    val prevAnimationScale: String,
    val prevProfileId: String
)

data class BankModeSession(
    val active: Boolean,
    val startedAtMs: Long,
    val expiresAtMs: Long,
    val durationMinutes: Int,
    val snapshot: BankModeSnapshot
)

data class IndependentDisplayState(
    val resolutionOverride: String? = null,
    val previousResolution: String? = null,
    val dpiOverride: Int? = null,
    val previousDpi: Int? = null,
    val smallestWidthDp: Int? = null,
    val previousSmallestWidthDp: Int? = null,
    val resolutionProbe: StorageProbeStatus = StorageProbeStatus.NOT_APPLICABLE,
    val dpiProbe: StorageProbeStatus = StorageProbeStatus.NOT_APPLICABLE,
    val smallestWidthProbe: StorageProbeStatus = StorageProbeStatus.NOT_APPLICABLE
)

data class ResolutionPreset(
    val id: String,
    val label: String,
    val beginnerLabel: String,
    val resolutionValue: String
)

data class DisplayValidationResult<T>(
    val valid: Boolean,
    val normalized: T?,
    val reason: String
)

object BankModeAndDisplayManager {
    const val SAFE_RES_MIN_W = 480
    const val SAFE_RES_MAX_W = 2560
    const val SAFE_RES_MIN_H = 800
    const val SAFE_RES_MAX_H = 4096
    const val SAFE_DPI_MIN = 160
    const val SAFE_DPI_MAX = 640
    const val SAFE_SW_MIN = 320
    const val SAFE_SW_MAX = 720
    const val CONFIRM_TIMEOUT_SEC = 10

    val SMALLEST_WIDTH_PRESETS = listOf(320, 360, 392, 411, 480)

    val RESOLUTION_PRESETS = listOf(
        ResolutionPreset("hd_plus", "HD+ (720×1600)", "Ahorro visual", "720x1600"),
        ResolutionPreset("fhd_native", "FHD+ Nativa", "Estándar de fábrica", "reset"),
        ResolutionPreset("qhd_plus", "QHD+ (1440×3200)", "Alta nitidez", "1440x3200")
    )

    private val resolutionRegex = Regex("""^(\d{3,4})x(\d{3,4})$""")
    private val dpiRegex = Regex("""^\d{3}$""")
    private val swRegex = Regex("""^\d{3}$""")

    fun validateResolution(raw: String): DisplayValidationResult<String> {
        val trimmed = raw.trim().lowercase()
        if (trimmed.isEmpty() || trimmed == "reset" || trimmed == "nativa") {
            return DisplayValidationResult(true, null, "Resolución nativa.")
        }
        val match = resolutionRegex.matchEntire(trimmed)
            ?: return DisplayValidationResult(false, null, "Usa formato ANCHOxALTO (ej. 720x1600) o reset.")
        val w = match.groupValues[1].toIntOrNull()
        val h = match.groupValues[2].toIntOrNull()
        if (w == null || h == null || w !in SAFE_RES_MIN_W..SAFE_RES_MAX_W || h !in SAFE_RES_MIN_H..SAFE_RES_MAX_H) {
            return DisplayValidationResult(
                false,
                null,
                "Fuera de rango seguro ($SAFE_RES_MIN_W–$SAFE_RES_MAX_W x $SAFE_RES_MIN_H–$SAFE_RES_MAX_H)."
            )
        }
        return DisplayValidationResult(true, "${w}x${h}", "Rango seguro validado.")
    }

    fun validateDpi(raw: String): DisplayValidationResult<Int> {
        val trimmed = raw.trim().lowercase()
        if (trimmed.isEmpty() || trimmed == "reset" || trimmed == "nativo") {
            return DisplayValidationResult(true, null, "DPI nativo.")
        }
        if (!dpiRegex.matches(trimmed)) {
            return DisplayValidationResult(false, null, "Introduce un entero entre $SAFE_DPI_MIN y $SAFE_DPI_MAX.")
        }
        val dpi = trimmed.toIntOrNull()
        if (dpi == null || dpi !in SAFE_DPI_MIN..SAFE_DPI_MAX) {
            return DisplayValidationResult(false, null, "Fuera de rango seguro ($SAFE_DPI_MIN–$SAFE_DPI_MAX).")
        }
        return DisplayValidationResult(true, dpi, "Rango seguro validado.")
    }

    fun validateSmallestWidth(raw: String): DisplayValidationResult<Int> {
        val trimmed = raw.trim().lowercase()
        if (trimmed.isEmpty() || trimmed == "reset" || trimmed == "nativo" || trimmed == "auto") {
            return DisplayValidationResult(true, null, "Ancho mínimo nativo.")
        }
        if (!swRegex.matches(trimmed)) {
            return DisplayValidationResult(false, null, "Introduce un ancho mínimo entre $SAFE_SW_MIN y $SAFE_SW_MAX dp.")
        }
        val sw = trimmed.toIntOrNull()
        if (sw == null || sw !in SAFE_SW_MIN..SAFE_SW_MAX) {
            return DisplayValidationResult(false, null, "Fuera de rango seguro ($SAFE_SW_MIN–$SAFE_SW_MAX dp).")
        }
        return DisplayValidationResult(true, sw, "Ancho mínimo validado (${sw} dp).")
    }

    fun calculateCurrentSmallestWidthDp(widthPx: Int, heightPx: Int, dpi: Int): Int {
        val minSide = minOf(widthPx, heightPx).coerceAtLeast(480)
        val safeDpi = dpi.coerceIn(120, 960)
        return round(minSide * 160.0 / safeDpi).toInt()
    }

    fun calculateDpiForSmallestWidth(widthPx: Int, heightPx: Int, targetSwDp: Int): Int {
        val minSide = minOf(widthPx, heightPx).coerceAtLeast(480)
        val safeSw = targetSwDp.coerceIn(SAFE_SW_MIN, SAFE_SW_MAX)
        return round(minSide * 160.0 / safeSw).toInt().coerceIn(SAFE_DPI_MIN, SAFE_DPI_MAX)
    }

    fun describeDisplayCoherence(
        widthPx: Int,
        heightPx: Int,
        dpi: Int,
        resolutionOverride: String? = null,
        dpiOverride: Int? = null
    ): UnifiedDisplayTruth = TruthEngine.deriveDisplayTruth(
        widthPx = widthPx,
        heightPx = heightPx,
        dpi = dpi,
        resolutionOverride = resolutionOverride,
        dpiOverride = dpiOverride
    )

    fun createBankSession(
        snapshot: BankModeSnapshot,
        durationMinutes: Int,
        nowMs: Long = System.currentTimeMillis()
    ): BankModeSession {
        val safeMin = durationMinutes.coerceIn(5, 120)
        return BankModeSession(
            active = true,
            startedAtMs = nowMs,
            expiresAtMs = nowMs + safeMin * 60_000L,
            durationMinutes = safeMin,
            snapshot = snapshot
        )
    }

    fun applyResolutionOnly(
        current: IndependentDisplayState,
        nextResolution: String?,
        probe: StorageProbeStatus = StorageProbeStatus.APPLIED_NO_PROBE
    ): IndependentDisplayState {
        return current.copy(
            previousResolution = current.resolutionOverride,
            resolutionOverride = nextResolution,
            resolutionProbe = probe
        )
    }

    fun applyDpiOnly(
        current: IndependentDisplayState,
        nextDpi: Int?,
        probe: StorageProbeStatus = StorageProbeStatus.APPLIED_NO_PROBE
    ): IndependentDisplayState {
        return current.copy(
            previousDpi = current.dpiOverride,
            dpiOverride = nextDpi,
            dpiProbe = probe
        )
    }

    fun applySmallestWidthOnly(
        current: IndependentDisplayState,
        nextSwDp: Int?,
        nextDpi: Int?,
        probe: StorageProbeStatus = StorageProbeStatus.APPLIED_NO_PROBE
    ): IndependentDisplayState {
        return current.copy(
            previousSmallestWidthDp = current.smallestWidthDp,
            smallestWidthDp = nextSwDp,
            previousDpi = current.dpiOverride,
            dpiOverride = nextDpi,
            smallestWidthProbe = probe,
            dpiProbe = probe
        )
    }
}
