package com.atlascore.android.core.system

import android.content.Context
import android.provider.Settings
import com.atlascore.android.core.model.AnimationScale

/**
 * Applies real Settings.Global animation scales when WRITE_SECURE_SETTINGS is granted.
 * Returns false honestly (no faking) when Android rejects the write in read-only mode.
 */
class AnimationController(private val context: Context) {

    fun readWindowScale(): Float = try {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.WINDOW_ANIMATION_SCALE, 1.0f)
    } catch (_: Exception) {
        1.0f
    }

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

    fun verifyWindowScale(expected: AnimationScale): Boolean {
        return try {
            val actual = Settings.Global.getFloat(context.contentResolver, Settings.Global.WINDOW_ANIMATION_SCALE, -1f)
            kotlin.math.abs(actual - expected.floatValue) < 0.02f
        } catch (_: Exception) {
            false
        }
    }
}
