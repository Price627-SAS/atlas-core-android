package com.atlascore.android.ui.theme

import com.atlascore.android.core.model.ThemePreset
import java.util.Calendar

/**
 * Pure Kotlin resolver for Auto / Day / Night mode so unit tests can verify
 * system dark theme and local hour fallback deterministically.
 */
object ThemeResolver {
    const val NIGHT_START_HOUR = 19
    const val NIGHT_END_HOUR = 7

    fun isNightHour(hour24: Int): Boolean {
        val h = hour24.coerceIn(0, 23)
        return h >= NIGHT_START_HOUR || h < NIGHT_END_HOUR
    }

    fun currentHour24(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    /**
     * Resolves whether dark mode should be active:
     * - `darkModeOverride == true` -> always Night
     * - `darkModeOverride == false` -> always Day
     * - `darkModeOverride == null` (Auto) -> follows system dark theme OR night hours (19:00-06:59)
     */
    fun resolveUseDark(
        darkModeOverride: Boolean?,
        systemIsDark: Boolean,
        hour24: Int = currentHour24()
    ): Boolean = when (darkModeOverride) {
        true -> true
        false -> false
        null -> systemIsDark || isNightHour(hour24)
    }

    /**
     * Returns whether a preset is one of the 4 dark presets, 4 light presets, or Material You.
     */
    fun isBalancedThemeSet(presets: List<ThemePreset> = ThemePreset.entries): Boolean {
        val nonDynamic = presets.filter { it != ThemePreset.MATERIAL_YOU }
        return nonDynamic.count { it.isDark } == 4 && nonDynamic.count { !it.isDark } == 4
    }
}
