package com.atlascore.android.core.system

import android.content.Context
import android.provider.Settings
import com.atlascore.android.core.model.AnimationScale

/**
 * Applies real Settings.Global animation scales when WRITE_SECURE_SETTINGS is granted.
 * Returns false honestly (no faking) when Android rejects the write in read-only mode.
 */
class AnimationController(private val context: Context) {

    fun readAllScales(): Triple<Float, Float, Float> {
        val cr = context.contentResolver
        val w = runCatching { Settings.Global.getFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, 1.0f) }.getOrDefault(1.0f)
        val t = runCatching { Settings.Global.getFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, 1.0f) }.getOrDefault(1.0f)
        val a = runCatching { Settings.Global.getFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f) }.getOrDefault(1.0f)
        return Triple(w, t, a)
    }

    fun readWindowScale(): Float = readAllScales().first

    fun applyAllScales(scale: AnimationScale): Boolean {
        return try {
            val cr = context.contentResolver
            val ok1 = Settings.Global.putFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, scale.floatValue)
            val ok2 = Settings.Global.putFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, scale.floatValue)
            val ok3 = Settings.Global.putFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, scale.floatValue)
            ok1 && ok2 && ok3
        } catch (_: SecurityException) {
            false
        }
    }

    fun verifyAllScales(expected: AnimationScale): Pair<Boolean, String> {
        val (w, t, a) = readAllScales()
        val exp = expected.floatValue
        val ok = kotlin.math.abs(w - exp) < 0.02f &&
            kotlin.math.abs(t - exp) < 0.02f &&
            kotlin.math.abs(a - exp) < 0.02f
        return ok to "w=$w t=$t a=$a (esperado=$exp)"
    }

    fun verifyWindowScale(expected: AnimationScale): Boolean = verifyAllScales(expected).first
}
