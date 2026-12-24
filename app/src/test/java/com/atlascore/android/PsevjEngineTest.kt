package com.atlascore.android

import com.atlascore.android.core.engine.PsevjEngine
import com.atlascore.android.core.engine.PsevjRequest
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.JournalStatus
import com.atlascore.android.core.model.JournalActor
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.RiskLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PsevjEngineTest {
    private val engine = PsevjEngine(nowProvider = { "2026-12-22T00:00:00Z" })

    @Test
    fun succeedsAndVerifiesFullPsevjCycle() {
        var state = "1.0"
        val res = engine.run(
            request = PsevjRequest(
                action = "Animaciones 0.5x",
                moduleId = "atlas.animation_scale_override",
                command = "settings put global window_animation_scale 0.5",
                risk = RiskLevel.SEGURO,
                actor = JournalActor.USER,
                keyPath = "settings.animation_scale",
                beforeValue = "1.0",
                afterValue = "0.5",
                requiresUid2000 = true
            ),
            privilegeMode = PrivilegeMode.SHIZUKU_UID2000,
            tempCelsius = 34f,
            batteryPct = 70,
            charging = false,
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist,
            previousEntry = null,
            execute = {
                state = "0.5"
                true
            },
            verify = { state == "0.5" },
            rollback = { state = "1.0" }
        )

        assertTrue(res.ok)
        assertEquals(JournalStatus.OK, res.status)
        assertEquals(JournalActor.USER, res.entry.actor)
        assertEquals("0.5", state)
        assertEquals(5, res.entry.steps.size)
    }

    @Test
    fun rollsBackAutomaticallyOnFailedVerification() {
        var state = "1.0"
        var rolledBack = false
        val res = engine.run(
            request = PsevjRequest(
                action = "Animaciones 0.5x",
                moduleId = "atlas.animation_scale_override",
                command = "settings put global window_animation_scale 0.5",
                risk = RiskLevel.SEGURO,
                beforeValue = "1.0",
                afterValue = "0.5",
                requiresUid2000 = true
            ),
            privilegeMode = PrivilegeMode.WRITE_SECURE_SETTINGS,
            tempCelsius = 34f,
            batteryPct = 70,
            charging = false,
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist,
            previousEntry = null,
            execute = {
                state = "0.5"
                true
            },
            verify = { false },
            rollback = {
                state = "1.0"
                rolledBack = true
            }
        )

        assertFalse(res.ok)
        assertTrue(rolledBack)
        assertEquals("1.0", state)
        assertEquals(JournalStatus.FAILED_VERIFICATION, res.status)
        assertTrue(res.entry.rolledBack)
    }

    @Test
    fun blocksUid2000ActionWithoutShizuku() {
        val res = engine.run(
            request = PsevjRequest(
                action = "Animaciones 0.5x",
                moduleId = "atlas.animation_scale_override",
                command = "settings put global window_animation_scale 0.5",
                risk = RiskLevel.SEGURO,
                requiresUid2000 = true
            ),
            privilegeMode = PrivilegeMode.READ_ONLY_NO_SHIZUKU,
            tempCelsius = 34f,
            batteryPct = 70,
            charging = false,
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist,
            previousEntry = null,
            execute = { true },
            verify = { true },
            rollback = {}
        )

        assertFalse(res.ok)
        assertEquals(JournalStatus.BLOCKED_PRIVILEGE, res.status)
    }
}
