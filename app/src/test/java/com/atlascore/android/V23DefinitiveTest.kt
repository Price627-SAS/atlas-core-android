package com.atlascore.android

import com.atlascore.android.core.ai.LocalAiEngine
import com.atlascore.android.core.engine.AutomationEngine
import com.atlascore.android.core.engine.PsevjEngine
import com.atlascore.android.core.engine.PsevjRequest
import com.atlascore.android.core.engine.StepOutcome
import com.atlascore.android.core.model.AiAutonomyLevel
import com.atlascore.android.core.model.AiNeuralWeights
import com.atlascore.android.core.model.AllowlistRule
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AutomationRule
import com.atlascore.android.core.model.DeviceSnapshot
import com.atlascore.android.core.model.JournalStatus
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.model.TriggerType
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.security.DiagnosticSanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V23DefinitiveTest {
    private val executor = AllowlistExecutor()
    private val psevj = PsevjEngine(executor, nowProvider = { "2026-12-22T02:00:00Z" })

    @Test
    fun allowsAllThreeAnimationKeysAndAllFourScales() {
        val keys = listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")
        val values = listOf("0.0", "0.1", "0.2", "0.5", "1.0")
        for (k in keys) {
            for (v in values) {
                val putRes = executor.validate(
                    "settings put global $k $v",
                    AtlasDefaults.factoryAllowlist,
                    AtlasDefaults.factoryBlacklist
                )
                assertTrue("Expected allowed for $k=$v: ${putRes.reason}", putRes.allowed)
            }
            val getRes = executor.validate(
                "settings get global $k",
                AtlasDefaults.factoryAllowlist,
                AtlasDefaults.factoryBlacklist
            )
            assertTrue("Expected get allowed for $k: ${getRes.reason}", getRes.allowed)
        }
    }

    @Test
    fun normalizesExtraWhitespaceAndParsesLocaleFloats() {
        val res = executor.validate(
            "settings   put   global   window_animation_scale   0.5",
            AtlasDefaults.factoryAllowlist,
            AtlasDefaults.factoryBlacklist
        )
        assertTrue(res.allowed)
        assertEquals(0.5f, executor.parseAnimationScaleOutput("0.5")!!, 0.001f)
        assertEquals(0.5f, executor.parseAnimationScaleOutput("0,5")!!, 0.001f)
        assertEquals(1.0f, executor.parseAnimationScaleOutput("null")!!, 0.001f)
        assertNull(executor.parseAnimationScaleOutput(""))
    }

    @Test
    fun mergeFactoryRulesRescuesStaleOrDisabledAnimationRulesAndKeepsCustom() {
        val stale = listOf(
            AllowlistRule(
                id = "wl.anim_window",
                prefix = "settings put global",
                subcommand = "window_animation_scale",
                allowedValues = "0.5",
                risk = RiskLevel.SEGURO,
                enabled = false,
                description = "stale"
            ),
            AllowlistRule(
                id = "wl.user_custom",
                prefix = "settings get global",
                subcommand = "zen_mode",
                allowedValues = "read",
                risk = RiskLevel.SEGURO,
                enabled = true,
                description = "custom",
                isFactory = false
            )
        )
        val merged = executor.mergeFactoryRules(stale, AtlasDefaults.factoryAllowlist)
        val anim = merged.first { it.id == "wl.anim_window" }
        assertTrue(anim.enabled)
        assertTrue(merged.any { it.id == "wl.anim_get_global" })
        assertTrue(merged.any { it.id == "wl.user_custom" })
    }

    @Test
    fun detailedPsevjRecordsExactExecutionCauseOnRollback() {
        val res = psevj.runDetailed(
            request = PsevjRequest(
                action = "Escalas 0.5x",
                moduleId = "atlas.animation_scale_override",
                command = "settings put global window_animation_scale 0.5",
                risk = RiskLevel.SEGURO,
                requiresUid2000 = true
            ),
            privilegeMode = PrivilegeMode.SHIZUKU_UID2000,
            tempCelsius = 33f,
            batteryPct = 80,
            charging = false,
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist,
            previousEntry = null,
            execute = { StepOutcome(false, "exit=255 err=\"Permission denied\"") },
            verify = { StepOutcome(false, "no ejecutado") },
            rollback = {}
        )
        assertFalse(res.ok)
        assertEquals(JournalStatus.ROLLED_BACK, res.status)
        assertTrue(res.entry.diagnosticDetail.contains("exit=255"))
        assertTrue(res.entry.diagnosticDetail.contains("Permission denied"))
    }

    @Test
    fun phaseBAllowlistValidatesGameArtDpiAndBlocksProtectedFreeze() {
        assertTrue(
            executor.validate(
                "cmd game mode performance com.activision.callofduty.shooter",
                AtlasDefaults.factoryAllowlist,
                AtlasDefaults.factoryBlacklist
            ).allowed
        )
        assertTrue(
            executor.validate(
                "cmd package compile -m speed-profile com.mojang.minecraftpe",
                AtlasDefaults.factoryAllowlist,
                AtlasDefaults.factoryBlacklist
            ).allowed
        )
        assertTrue(
            executor.validate(
                "wm density 420",
                AtlasDefaults.factoryAllowlist,
                AtlasDefaults.factoryBlacklist
            ).allowed
        )
        assertFalse(
            executor.validate(
                "pm disable-user --user 0 com.android.systemui",
                AtlasDefaults.factoryAllowlist,
                AtlasDefaults.factoryBlacklist
            ).allowed
        )
    }

    @Test
    fun masksPrivateDnsHostByDefaultAndKeepsSystemLabels() {
        assertEquals(
            DiagnosticSanitizer.REDACTED_DNS_LABEL,
            DiagnosticSanitizer.maskPrivateDnsHost("dns.personal-ejemplo.net")
        )
        assertEquals("No configurado", DiagnosticSanitizer.maskPrivateDnsHost("No configurado"))
        assertEquals("Automático (protegido)", DiagnosticSanitizer.maskPrivateDnsHost("Automático (protegido)"))
    }

    @Test
    fun activeProfileStaysCoherentWithRealAnimationScale() {
        assertEquals("rendimiento", AtlasDefaults.profileIdForAnimationScale(0.0f))
        assertEquals("ahorro", AtlasDefaults.profileIdForAnimationScale(0.1f))
        assertEquals("diario", AtlasDefaults.profileIdForAnimationScale(0.2f))
        assertEquals("personalizado", AtlasDefaults.profileIdForAnimationScale(0.5f))
        assertEquals("equilibrado", AtlasDefaults.profileIdForAnimationScale(1.0f))
    }

    @Test
    fun localAiLearnsFromFeedbackAndRespectsAutonomyLevel() {
        val initial = AiNeuralWeights()
        val updated = LocalAiEngine.updateWeightsFromFeedback(initial, succeeded = true, tempCelsius = 34f)
        assertEquals(1, updated.samplesSeen)
        assertTrue(updated.wSuccessFeedback > initial.wSuccessFeedback)

        val snap = DeviceSnapshot(
            batteryPct = 70,
            tempCelsius = 34f,
            ramUsedMb = 3000,
            ramTotalMb = 8000,
            privilegeMode = PrivilegeMode.SHIZUKU_UID2000
        )
        val passive = LocalAiEngine.respondToChat("optimiza mi equipo", snap, updated, AiAutonomyLevel.SOLO_AVISAR)
        assertNull(passive.delegatedCommand)

        val active = LocalAiEngine.respondToChat("optimiza mi equipo", snap, updated, AiAutonomyLevel.APLICAR_SEGURO)
        assertEquals("RUN_TODO_LISTO", active.delegatedCommand)
    }

    @Test
    fun automationEngineEnforcesHysteresisAndGlobalPause() {
        val rule = AutomationRule(
            id = "r1",
            name = "Batería baja",
            trigger = TriggerType.BATERIA_BAJA,
            threshold = "20%",
            actionProfileId = "ahorro",
            actionSummary = "Ahorro",
            enabled = true,
            lastTriggeredEpochMs = 1_000_000L
        )
        val snap = DeviceSnapshot(batteryPct = 15, charging = false)
        assertTrue(
            AutomationEngine.evaluateRules(listOf(rule), snap, paused = false, nowEpochMs = 1_030_000L).isEmpty()
        )
        assertEquals(
            1,
            AutomationEngine.evaluateRules(listOf(rule), snap, paused = false, nowEpochMs = 1_150_000L).size
        )
        assertTrue(
            AutomationEngine.evaluateRules(listOf(rule), snap, paused = true, nowEpochMs = 1_200_000L).isEmpty()
        )
    }
}
