package com.atlascore.android

import com.atlascore.android.core.model.AnimationScale
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.ui.theme.ThemeResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V27RealPhoneFixesTest {

    private val executor = AllowlistExecutor()

    @Test
    fun themeResolverAutoFollowsSystemAndNightHours() {
        // Explicit overrides always win
        assertTrue(ThemeResolver.resolveUseDark(darkModeOverride = true, systemIsDark = false, hour24 = 12))
        assertFalse(ThemeResolver.resolveUseDark(darkModeOverride = false, systemIsDark = true, hour24 = 23))

        // Auto follows system dark mode
        assertTrue(ThemeResolver.resolveUseDark(darkModeOverride = null, systemIsDark = true, hour24 = 12))
        // Auto switches to dark at night hours even if system is light
        assertTrue(ThemeResolver.resolveUseDark(darkModeOverride = null, systemIsDark = false, hour24 = 21))
        assertTrue(ThemeResolver.resolveUseDark(darkModeOverride = null, systemIsDark = false, hour24 = 5))
        // Auto uses light during daytime when system is light
        assertFalse(ThemeResolver.resolveUseDark(darkModeOverride = null, systemIsDark = false, hour24 = 13))
        assertTrue(ThemeResolver.isBalancedThemeSet())
    }

    @Test
    fun animationScaleZeroIsAllowlistedAndParsed() {
        val al = AtlasDefaults.factoryAllowlist
        val bl = AtlasDefaults.factoryBlacklist
        assertTrue(executor.validate("settings put global window_animation_scale 0.0", al, bl).allowed)
        assertTrue(executor.validate("settings put global transition_animation_scale 0", al, bl).allowed)
        assertTrue(executor.validate("settings put global animator_duration_scale 0.0", al, bl).allowed)
        assertEquals(0.0f, executor.parseAnimationScaleOutput("0.0")!!, 0.001f)
        assertEquals(0.0f, executor.parseAnimationScaleOutput("0")!!, 0.001f)
    }

    @Test
    fun profilesAreOptimizedWithoutHalfSecondDominance() {
        val profiles = AtlasDefaults.builtInProfiles
        val count05 = profiles.count { it.animationScale == AnimationScale.X05 }
        assertEquals("0.5x should no longer dominate built-in profiles", 0, count05)
        assertEquals(AnimationScale.X02, profiles.first { it.id == "diario" }.animationScale)
        assertEquals(AnimationScale.X00, profiles.first { it.id == "jugar" }.animationScale)
        assertEquals(AnimationScale.X00, profiles.first { it.id == "rendimiento" }.animationScale)
        assertEquals(AnimationScale.X01, profiles.first { it.id == "ahorro" }.animationScale)
    }

    @Test
    fun todoListoRespectsUserPreferenceAndActiveProfileNeverImposing05() {
        val custom = AtlasPersistedState(
            activeProfileId = "personalizado",
            preferredAnimationScale = AnimationScale.X00
        )
        assertEquals(AnimationScale.X00, AtlasDefaults.resolveTodoListoTarget(custom))

        val ahorro = AtlasPersistedState(
            activeProfileId = "ahorro",
            preferredAnimationScale = null
        )
        assertEquals(AnimationScale.X01, AtlasDefaults.resolveTodoListoTarget(ahorro))

        val diario = AtlasPersistedState(
            activeProfileId = "diario",
            preferredAnimationScale = null
        )
        assertEquals(AnimationScale.X02, AtlasDefaults.resolveTodoListoTarget(diario))
    }

    @Test
    fun verificationReadRulesAreAllowlistedWhileSystemUiMutationsStayBlocked() {
        val al = AtlasDefaults.factoryAllowlist
        val bl = AtlasDefaults.factoryBlacklist
        assertTrue(executor.validate("pidof com.android.systemui", al, bl).allowed)
        assertTrue(executor.validate("am get-standby-bucket com.example.app", al, bl).allowed)
        assertTrue(executor.validate("cmd appops get com.example.app RUN_IN_BACKGROUND", al, bl).allowed)
        assertTrue(executor.validate("pm list packages -d", al, bl).allowed)
        assertFalse(executor.validate("pm disable-user --user 0 com.android.systemui", al, bl).allowed)
        assertFalse(executor.validate("am set-standby-bucket com.android.systemui rare", al, bl).allowed)
    }

    @Test
    fun parityMatrixV27IsPresentAndUsesCorrectGenesis() {
        assertEquals("GENESIS_ATLAS_CORE_V2_9", AtlasDefaults.GENESIS_HASH)
        assertTrue(AtlasDefaults.parityMatrixV28.size >= 7)
        assertTrue(AtlasDefaults.parityMatrixV28.all { it.phase == "v2.8 Honor/MagicOS" })
    }
}
