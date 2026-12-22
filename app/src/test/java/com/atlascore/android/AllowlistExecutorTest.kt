package com.atlascore.android

import com.atlascore.android.core.model.AtlasDefaults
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
}
