package com.atlascore.android.core.system

import com.atlascore.android.core.engine.StepOutcome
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
}
