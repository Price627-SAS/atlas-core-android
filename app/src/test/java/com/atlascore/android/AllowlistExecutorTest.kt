package com.atlascore.android

import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AllowlistRule
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.security.AllowlistExecutor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AllowlistExecutorTest {
    private val executor = AllowlistExecutor()

    @Test
    fun allowsValidAnimationScaleCommand() {
        val result = executor.validate(
            command = "settings put global window_animation_scale 0.5",
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist
        )
        assertTrue(result.allowed)
    }

    @Test
    fun rejectsInjectionMetacharacters() {
        val result = executor.validate(
            command = "settings put global window_animation_scale 0.5; rm -rf /",
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist
        )
        assertFalse(result.allowed)
        assertTrue(result.reason.contains("inyección"))
    }

    @Test
    fun rejectsInvalidAnimationParameter() {
        val result = executor.validate(
            command = "settings put global window_animation_scale 9.9",
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist
        )
        assertFalse(result.allowed)
    }

    @Test
    fun rejectsProtectedBlacklistTarget() {
        val result = executor.validate(
            command = "am set-standby-bucket com.android.systemui rare",
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist
        )
        assertFalse(result.allowed)
        assertTrue(result.reason.contains("Lista Negra"))
    }

    @Test
    fun rejectsDisabledRule() {
        val result = executor.validate(
            command = "device_config put lmkd_native debug 1",
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist
        )
        assertFalse(result.allowed)
    }

    @Test
    fun rejectsCustomRuleWithoutTypedParameterValidator() {
        val customRule = AllowlistRule(
            id = "wl.custom_uninstall",
            prefix = "pm",
            subcommand = "uninstall",
            allowedValues = "*",
            risk = RiskLevel.AVANZADO,
            enabled = true,
            description = "Regla personalizada",
            isFactory = false
        )

        val result = executor.validate(
            command = "pm uninstall com.example.app",
            allowlist = listOf(customRule),
            blacklist = emptyList()
        )

        assertFalse(result.allowed)
        assertTrue(result.reason.contains("validador tipado"))
    }
}
