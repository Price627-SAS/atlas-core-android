package com.atlascore.android.core.system

import com.atlascore.android.core.engine.StepOutcome
import com.atlascore.android.core.model.GameMode
import kotlin.math.abs

/**
 * Pure Kotlin real-effect verifier ensuring Atlas Core NEVER reports OK solely on exit=0
 * when Honor/MagicOS or another OEM ignores the setting key or keeps runtime state unchanged.
 */
object EffectVerifier {

    /**
     * Checks both the written global setting AND the live compositor state
     * (`WindowManager.isCrossWindowBlurEnabled` on Android 12+).
     */
    fun verifyBlurEffect(
        disableRequested: Boolean,
        settingValueRaw: String,
        crossWindowBlurEnabledAfter: Boolean?
    ): StepOutcome {
        val expectedKey = if (disableRequested) "1" else "0"
        val clean = settingValueRaw.trim()
        val settingMatched = clean == expectedKey
        if (!settingMatched) {
            return StepOutcome(
                ok = false,
                detail = "Clave disable_window_blurs leída=\"$clean\" (esperado=$expectedKey)."
            )
        }
        if (crossWindowBlurEnabledAfter == null) {
            return StepOutcome(
                ok = false,
                detail = "Clave escrita ($expectedKey), pero Android <12/OEM no expone estado real del blur (no se puede confirmar efecto visible)."
            )
        }
        val blurActuallyDisabled = !crossWindowBlurEnabledAfter
        return if (blurActuallyDisabled == disableRequested) {
            StepOutcome(
                ok = true,
                detail = "Efecto real verificado: disable_window_blurs=$clean, isCrossWindowBlurEnabled=$crossWindowBlurEnabledAfter."
            )
        } else {
            StepOutcome(
                ok = false,
                detail = "Clave escrita ($clean), pero el compositor OEM mantiene isCrossWindowBlurEnabled=$crossWindowBlurEnabledAfter. Bloqueado por OEM / Requiere root."
            )
        }
    }

    /**
     * Checks both `peak_refresh_rate` setting AND actual live `Display.refreshRate`.
     * Accepts numeric float equivalence ("120.0" == 120) and LTPO tolerance.
     */
    fun verifyRefreshRateEffect(
        targetHz: Int,
        settingValueRaw: String,
        actualDisplayHz: Float,
        supportedModesHz: List<Int>,
        toleranceHz: Float = 6.0f
    ): StepOutcome {
        val parsedSetting = settingValueRaw.trim().replace(',', '.').toFloatOrNull()
        val settingMatched = parsedSetting != null && abs(parsedSetting - targetHz.toFloat()) < 1.5f
        if (!settingMatched) {
            return StepOutcome(
                ok = false,
                detail = "peak_refresh_rate leído=\"${settingValueRaw.trim()}\" (esperado=$targetHz Hz)."
            )
        }
        if (supportedModesHz.isNotEmpty() && supportedModesHz.none { abs(it - targetHz) <= 2 }) {
            return StepOutcome(
                ok = false,
                detail = "Ajuste escrito ($targetHz Hz), pero el panel solo reporta modos ${supportedModesHz.joinToString("/")} Hz."
            )
        }
        val liveMatched = actualDisplayHz > 0f && abs(actualDisplayHz - targetHz.toFloat()) <= toleranceHz
        return if (liveMatched) {
            StepOutcome(
                ok = true,
                detail = "Efecto real verificado: peak=${parsedSetting} Hz, pantalla activa=${"%.1f".format(actualDisplayHz)} Hz."
            )
        } else {
            StepOutcome(
                ok = false,
                detail = "Ajuste escrito (${targetHz} Hz), pero pantalla real sigue en ${"%.1f".format(actualDisplayHz)} Hz (OEM/LTPO lo controla; abre Ajustes de pantalla)."
            )
        }
    }

    /**
     * Verifies SystemUI soft reset strictly by PID change. `exit=1` or unchanged PID
     * always yields honest failure with OEM / root guidance.
     */
    fun verifySystemUiRestart(
        exitCode: Int,
        stderr: String,
        pidBefore: String,
        pidAfter: String,
        oemHint: String
    ): StepOutcome {
        val before = pidBefore.trim()
        val after = pidAfter.trim()
        if (exitCode != 0) {
            val reason = stderr.trim().ifBlank { "exit=$exitCode" }
            return StepOutcome(
                ok = false,
                detail = "Bloqueado por OEM / Requiere root ($reason). Usa «Contraer cortina» o el acceso de Accesibilidad. $oemHint"
            )
        }
        if (before.isNotBlank() && after.isNotBlank() && before != after) {
            return StepOutcome(
                ok = true,
                detail = "SystemUI reiniciado realmente (PID $before → $after)."
            )
        }
        return StepOutcome(
            ok = false,
            detail = "PID sin cambio (antes=\"$before\", después=\"$after\"). Bloqueado por OEM / Requiere root. $oemHint"
        )
    }

    /**
     * Classifies whether a feature is honestly limited to root on standard Android UID 2000.
     */
    fun requiresRootNote(featureKey: String): String? = when (featureKey) {
        "lmkd", "zram", "cpu_governor", "gpu_governor" -> "Requiere root (kernel/SELinux bloquea escritura UID 2000)."
        "systemui_pkill_oem" -> "Puede requerir root en Honor/MagicOS y HyperOS si pkill devuelve exit=1."
        "blur_oem" -> "Requiere root si el compositor MagicOS/OEM ignora disable_window_blurs."
        else -> null
    }

    data class GfxFramestatsSummary(
        val packageName: String,
        val totalFrames: Int,
        val jankyFrames: Int,
        val jankPercent: Float,
        val percentile90Ms: Int?,
        val percentile95Ms: Int?,
        val summary: String
    )

    fun parseGfxInfoFramestats(packageName: String, raw: String): GfxFramestatsSummary {
        val total = Regex("""Total frames rendered:\s*(\d+)""", RegexOption.IGNORE_CASE)
            .find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val jankMatch = Regex("""Janky frames:\s*(\d+)\s*\(([0-9.,]+)%\)""", RegexOption.IGNORE_CASE).find(raw)
        val janky = jankMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val jankPct = jankMatch?.groupValues?.get(2)?.replace(',', '.')?.toFloatOrNull()
            ?: if (total > 0) (janky * 100f) / total else 0f
        val p90 = Regex("""90th percentile:\s*(\d+)ms""", RegexOption.IGNORE_CASE)
            .find(raw)?.groupValues?.get(1)?.toIntOrNull()
        val p95 = Regex("""95th percentile:\s*(\d+)ms""", RegexOption.IGNORE_CASE)
            .find(raw)?.groupValues?.get(1)?.toIntOrNull()
        val summary = if (total > 0) {
            "Frames: $total · Jank: $janky (${"%.1f".format(jankPct)}%) · P90=${p90 ?: "?"} ms · P95=${p95 ?: "?"} ms"
        } else {
            "Sin datos recientes para $packageName (abre el juego unos segundos y vuelve a medir)."
        }
        return GfxFramestatsSummary(packageName, total, janky, jankPct, p90, p95, summary)
    }

    fun verifyGameOverlay(
        packageName: String,
        targetFps: Int,
        downscale: String,
        dumpsysGameOut: String
    ): StepOutcome {
        val hasPkg = dumpsysGameOut.contains(packageName, ignoreCase = false)
        if (!hasPkg) {
            return StepOutcome(
                ok = false,
                detail = "dumpsys game no lista $packageName tras cmd game set (el OEM puede ignorar game_overlay sin soporte GameService)."
            )
        }
        val fpsToken = if (targetFps > 0) "fps=$targetFps" else ""
        val scaleToken = "downscaleFactor=$downscale"
        val matchesScale = downscale == "disable" || dumpsysGameOut.contains(downscale) || dumpsysGameOut.contains(scaleToken)
        val matchesFps = fpsToken.isEmpty() || dumpsysGameOut.contains(fpsToken) || dumpsysGameOut.contains(targetFps.toString())
        return if (matchesScale && matchesFps) {
            StepOutcome(true, "dumpsys game confirma $packageName (fps=$targetFps, downscale=$downscale).")
        } else {
            StepOutcome(false, "dumpsys game muestra entrada para $packageName pero sin coincidir exacto fps=$targetFps / downscale=$downscale.")
        }
    }

    fun downscaleStringForPercent(percent: Int): String = when {
        percent <= 65 -> "0.65"
        percent <= 75 -> "0.75"
        percent <= 85 -> "0.85"
        else -> "1.0"
    }

    fun buildGameOverlayRule(percent: Int, targetFps: Int): String {
        val safeScale = downscaleStringForPercent(percent)
        val safeFps = when (targetFps) {
            in 105..144 -> 120
            in 75..104 -> 90
            in 46..74 -> 60
            in 35..45 -> 45
            in 1..34 -> 30
            else -> 120
        }
        return "mode=2,downscaleFactor=$safeScale,fps=$safeFps:mode=3,downscaleFactor=0.65,fps=60"
    }

    fun buildGameOverlayPutCommand(packageName: String, percent: Int, targetFps: Int): String =
        "device_config put game_overlay $packageName ${buildGameOverlayRule(percent, targetFps)}"

    fun buildGameOverlayDeleteCommand(packageName: String): String =
        "device_config delete game_overlay $packageName"

    fun verifyGameOverlayConfig(
        packageName: String,
        expectedDownscale: String,
        expectedFps: Int,
        dumpsysGameOut: String
    ): StepOutcome {
        val pkgIndex = dumpsysGameOut.indexOf(packageName)
        if (pkgIndex < 0) {
            return StepOutcome(
                ok = false,
                detail = "OEM/GameManager no aplicó device_config game_overlay para $packageName; usando respaldo proporcional wm size."
            )
        }
        val window = dumpsysGameOut.substring(pkgIndex, (pkgIndex + 400).coerceAtMost(dumpsysGameOut.length))
        val scaleMatches = window.contains("downscaleFactor=$expectedDownscale") ||
            window.contains(expectedDownscale)
        val fpsMatches = expectedFps <= 0 || window.contains("fps=$expectedFps") || window.contains(expectedFps.toString())
        return if (scaleMatches && fpsMatches) {
            StepOutcome(
                ok = true,
                detail = "game_overlay nativo verificado para $packageName (downscale=$expectedDownscale, fps=$expectedFps)."
            )
        } else {
            StepOutcome(
                ok = false,
                detail = "game_overlay no confirmó downscale=$expectedDownscale/fps=$expectedFps en dumpsys game; activando respaldo wm size."
            )
        }
    }

    fun parseWmSizeSummary(raw: String): String {
        val physical = Regex("""Physical size:\s*(\d+x\d+)""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)
        val override = Regex("""Override size:\s*(\d+x\d+)""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)
        return when {
            override != null && physical != null -> "Override: $override (Física: $physical)"
            physical != null -> "Física: $physical"
            else -> "No expuesto"
        }
    }

    fun parseWmSizeOverride(raw: String): String? =
        Regex("""Override size:\s*(\d+x\d+)""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)

    fun parseWmDensityOverride(raw: String): Int? =
        Regex("""Override density:\s*(\d+)""", RegexOption.IGNORE_CASE).find(raw)
            ?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 160..640 }

    fun parseWmPhysicalSize(raw: String): Pair<Int, Int>? =
        Regex("""Physical size:\s*(\d+)x(\d+)""", RegexOption.IGNORE_CASE).find(raw)?.let { match ->
            val width = match.groupValues[1].toIntOrNull()
            val height = match.groupValues[2].toIntOrNull()
            if (width != null && height != null && width in 480..4096 && height in 480..4096) {
                width to height
            } else null
        }

    fun parseWmPhysicalDensity(raw: String): Int? =
        Regex("""Physical density:\s*(\d+)""", RegexOption.IGNORE_CASE).find(raw)
            ?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 160..640 }

    fun parseWmDensitySummary(raw: String): String {
        val physical = parseWmPhysicalDensity(raw)
        val override = parseWmDensityOverride(raw)
        return when {
            physical != null && override != null -> "Override: $override dpi (Física: $physical dpi)"
            physical != null -> "Física: $physical dpi"
            else -> "No expuesta"
        }
    }

    fun verifyCachedAppsFreezer(expected: String, readBackRaw: String): StepOutcome {
        val clean = readBackRaw.trim().lowercase()
        return if (clean == expected.lowercase()) {
            StepOutcome(true, "Congelador de apps en caché verificado=$clean.")
        } else {
            StepOutcome(false, "Congelador leído=\"$clean\" (esperado=$expected).")
        }
    }

    /**
     * Verifies Android App Standby bucket strictly by reading `am get-standby-bucket`
     * before and after the change. Explains honestly when OEM blocks or ignores the request.
     */
    fun verifyStandbyBucket(
        expectedBucket: String,
        beforeRaw: String,
        afterRaw: String,
        exitCode: Int
    ): StepOutcome {
        val before = beforeRaw.trim().ifBlank { "desconocido" }
        val after = afterRaw.trim()
        val expectedCodes = when (expectedBucket.lowercase()) {
            "active" -> setOf("10", "active")
            "working_set" -> setOf("20", "working_set")
            "frequent" -> setOf("30", "frequent")
            "rare" -> setOf("40", "rare")
            "restricted" -> setOf("45", "restricted")
            else -> setOf(expectedBucket.lowercase())
        }
        val label = when (after.lowercase()) {
            "5", "exempted" -> "exenta (5)"
            "10", "active" -> "activa (10)"
            "20", "working_set" -> "uso frecuente (20)"
            "30", "frequent" -> "habitual (30)"
            "40", "rare" -> "uso raro (40)"
            "45", "restricted" -> "restringida (45)"
            else -> after.ifBlank { "sin respuesta" }
        }
        return if (exitCode == 0 && after.lowercase() in expectedCodes) {
            StepOutcome(
                ok = true,
                detail = "Ahorro de fondo verificado: antes=$before → después=$label."
            )
        } else {
            StepOutcome(
                ok = false,
                detail = "Sin cambio confirmado (antes=$before → después=$label, esperado=$expectedBucket). El sistema u OEM puede mantener esta app protegida o retrasar el cambio."
            )
        }
    }

    /**
     * True when the device currently uses a custom private DNS hostname (DoT).
     */
    fun isCustomPrivateDnsActive(currentModeRaw: String?, currentHostRaw: String?): Boolean {
        val mode = currentModeRaw?.trim()?.lowercase().orEmpty()
        val host = currentHostRaw?.trim().orEmpty()
        if (mode == "hostname") return true
        return host.isNotEmpty() &&
            !host.startsWith("No ") &&
            !host.startsWith("Sin ") &&
            !host.startsWith("Solo lectura") &&
            !host.startsWith("Automático") &&
            host != "null"
    }

    /**
     * Never silently switch a user's custom private DNS back to opportunistic/off without explicit confirmation.
     */
    fun shouldConfirmPrivateDnsOverride(
        currentModeRaw: String?,
        currentHostRaw: String?,
        targetMode: String
    ): Boolean {
        val target = targetMode.trim().lowercase()
        val disablingCustom = target == "opportunistic" || target == "off"
        return disablingCustom && isCustomPrivateDnsActive(currentModeRaw, currentHostRaw)
    }

    /**
     * Normalizes GameManager mode strings to numeric codes required by `cmd game set --mode`.
     * Prevents `NumberFormatException: For input string: "performance"`.
     */
    fun normalizeGameModeNumeric(raw: String): String? = GameMode.fromRaw(raw)?.numericString
}
