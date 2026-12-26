package com.atlascore.android

import com.atlascore.android.core.ai.AgentToolCall
import com.atlascore.android.core.ai.AgentToolRegistry
import com.atlascore.android.core.ai.ApexAiAgent
import com.atlascore.android.core.ai.OfflineRuleAndLlmEngine
import com.atlascore.android.core.automation.ContextualAutomationEngine
import com.atlascore.android.core.data.DefaultModuleCatalog
import com.atlascore.android.core.data.SessionBenchmarkStore
import com.atlascore.android.core.model.AgentAutonomyMode
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.ContextualTriggerKind
import com.atlascore.android.core.model.DeviceSnapshot
import com.atlascore.android.core.model.V4ThemePalette
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.system.OemSettingsScanner
import com.atlascore.android.ui.theme.ThemeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V40ApexSingularityTest {

    private val executor = AllowlistExecutor()
    private val allowlist = AtlasDefaults.factoryAllowlist
    private val blacklist = AtlasDefaults.factoryBlacklist

    @Test
    fun `agent tool registry has 16 tools and blocks dangerous commands`() {
        assertEquals(16, AgentToolRegistry.allTools.size)

        val validOverlay = AgentToolRegistry.validateCall(
            AgentToolCall("configure_game_overlay", mapOf("packageName" to "com.tencent.ig", "downscale" to "0.85", "fps" to "90")),
            allowlist = allowlist,
            blacklist = blacklist,
            executor = executor
        )
        assertTrue(validOverlay.ok)

        val injected = AgentToolRegistry.validateCall(
            AgentToolCall("execute_allowlisted_command", mapOf("command" to "settings put global window_animation_scale 0.2; rm -rf /")),
            allowlist = allowlist,
            blacklist = blacklist,
            executor = executor
        )
        assertFalse(injected.ok)

        val validScan = AgentToolRegistry.validateCall(
            AgentToolCall("scan_oem_settings", mapOf("namespace" to "global")),
            allowlist = allowlist,
            blacklist = blacklist,
            executor = executor
        )
        assertTrue(validScan.ok)
    }

    @Test
    fun `offline semantic parser handles themes oled hud refresh and cooling`() {
        val snap = DeviceSnapshot(tempCelsius = 42.2f, batteryPct = 64)

        val themePlan = OfflineRuleAndLlmEngine.parseIntent("Activa tema Emerald Pulse con negro OLED", snap)
        assertTrue(themePlan.calls.any { it.toolName == "set_theme_palette" && it.args["palette"] == "EMERALD_PULSE" })
        assertTrue(themePlan.calls.any { it.toolName == "toggle_oled_black" && it.args["enabled"] == "true" })

        val coolPlan = OfflineRuleAndLlmEngine.parseIntent("El teléfono está muy caliente, enfríalo", snap)
        assertTrue(coolPlan.calls.any { it.toolName == "apply_profile" && it.args["profileId"] == "ahorro" })
        assertTrue(coolPlan.calls.any { it.toolName == "set_refresh_rate" && it.args["hz"] == "60" })

        val gamePlan = OfflineRuleAndLlmEngine.parseIntent("Prepara para jugar a 120 hz con HUD", snap)
        assertTrue(gamePlan.calls.any { it.toolName == "set_refresh_rate" && it.args["hz"] == "120" })
        assertTrue(gamePlan.calls.any { it.toolName == "toggle_hud_overlay" && it.args["enabled"] == "true" })
    }

    @Test
    fun `apex ai agent respects 3-tier autonomy and guardian tick`() {
        val snap = DeviceSnapshot(tempCelsius = 33f, batteryPct = 80)

        val copilot = ApexAiAgent.evaluateRequest(
            prompt = "Activa tema Solar Flare",
            snapshot = snap,
            autonomyMode = AgentAutonomyMode.COPILOTO_SEGURO,
            allowlist = allowlist,
            blacklist = blacklist,
            executor = executor
        )
        assertFalse(copilot.shouldAutoExecute)

        val pilot = ApexAiAgent.evaluateRequest(
            prompt = "Activa tema Solar Flare",
            snapshot = snap,
            autonomyMode = AgentAutonomyMode.PILOTO_INTELIGENTE,
            allowlist = allowlist,
            blacklist = blacklist,
            executor = executor
        )
        assertTrue(pilot.shouldAutoExecute)

        assertNull(ApexAiAgent.evaluateGuardianTick(tempCelsius = 36f, currentFps = 90f, targetFps = 90))
        val alert = ApexAiAgent.evaluateGuardianTick(tempCelsius = 41.5f, currentFps = 60f, targetFps = 90)
        assertNotNull(alert)
        assertEquals("set_refresh_rate", alert?.toolName)
    }

    @Test
    fun `store module catalog passes canonical sha256 verification and rejects tampering`() {
        assertEquals(48, DefaultModuleCatalog.curatedModules.size)
        DefaultModuleCatalog.curatedModules.forEach { mod ->
            val check = DefaultModuleCatalog.verifyModuleIntegrity(mod)
            assertTrue("Hash inválido para ${mod.id}: ${check.reason}", check.valid)
        }

        val sample = DefaultModuleCatalog.curatedModules.first()
        val exported = DefaultModuleCatalog.exportModuleJson(sample)
        assertTrue(DefaultModuleCatalog.importModuleJson(exported).isSuccess)

        val tampered = sample.copy(commands = sample.commands + "settings put global window_animation_scale 0.0")
        assertFalse(DefaultModuleCatalog.verifyModuleIntegrity(tampered).valid)
    }

    @Test
    fun `session benchmark store computes avg fps 1 percent low and temp peak`() {
        val fpsSamples = (1..100).map { if (it <= 2) 30f else 118f }
        val bench = SessionBenchmarkStore.buildBenchmark(
            packageName = "com.activision.callofduty.shooter",
            gameName = "COD Mobile",
            durationSec = 900L,
            fpsSamples = fpsSamples,
            tempSamplesC = listOf(34.0f, 38.5f, 40.2f, 39.1f),
            batteryStartPct = 85,
            batteryEndPct = 76,
            profileUsed = "jugar"
        )
        assertEquals(30.0f, bench.onePercentLowFps, 0.2f)
        assertTrue(bench.avgFps > 110f)
        assertEquals(40.2f, bench.peakTempC, 0.1f)
        assertEquals(-9, bench.batteryDeltaPct)
    }

    @Test
    fun `oem settings scanner filters relevant keys and builds reversible tweak command`() {
        val sampleDump = """
            wifi_on=1
            game_driver_all_apps=1
            peak_refresh_rate=120.0
            touch_sensitivity_mode=1
            charge_pass_through=0
            unrelated_setting=abc
        """.trimIndent()
        val filtered = OemSettingsScanner.filterOemSettings(sampleDump, namespace = "global")
        assertEquals(4, filtered.size)
        assertTrue(filtered.any { it.key == "charge_pass_through" })
        val cmd = OemSettingsScanner.buildReversibleTweakCommand(filtered.first { it.key == "peak_refresh_rate" }, "90")
        assertEquals("settings put global peak_refresh_rate 90", cmd)
    }

    @Test
    fun `theme engine resolves all 4 palettes oled pure black and adaptive state accents`() {
        assertEquals(4, V4ThemePalette.entries.size)
        V4ThemePalette.entries.forEach { p ->
            val darkOled = ThemeEngine.resolveSpec(palette = p, useDark = true, oledBlack = true)
            assertEquals("#000000", darkOled.bgHex)
            val light = ThemeEngine.resolveSpec(palette = p, useDark = false, oledBlack = true)
            assertFalse(light.oledBlack)
        }
        val saving = ThemeEngine.resolveSpec(V4ThemePalette.APEX_CYBER, useDark = true, adaptiveEnabled = true, activeProfileId = "ahorro", tempCelsius = 33f)
        assertEquals("#00E676", saving.accentHex)
        val hot = ThemeEngine.resolveSpec(V4ThemePalette.APEX_CYBER, useDark = true, adaptiveEnabled = true, activeProfileId = "jugar", tempCelsius = 42.5f)
        assertEquals("#FF6E40", hot.accentHex)
    }

    @Test
    fun `contextual automation evaluates power events and auto aot only for tracked games`() {
        val rules = AtlasDefaults.defaultContextualRules
        val tracked = setOf("com.activision.callofduty.shooter")

        val defaultUnplugPlans = ContextualAutomationEngine.evaluate(ContextualTriggerKind.POWER_DISCONNECTED, rules)
        assertTrue("Al desconectar cargador por defecto no debe pisar el perfil del usuario", defaultUnplugPlans.isEmpty())

        val enabledUnplugRules = rules.map {
            if (it.id == "ctx.power_disconnected_save") it.copy(enabled = true) else it
        }
        val unplugPlans = ContextualAutomationEngine.evaluate(ContextualTriggerKind.POWER_DISCONNECTED, enabledUnplugRules)
        assertEquals(1, unplugPlans.size)
        assertEquals("diario", unplugPlans.first().profileId)

        val aotHit = ContextualAutomationEngine.evaluate(ContextualTriggerKind.PACKAGE_REPLACED, rules, "com.activision.callofduty.shooter", tracked)
        assertEquals(1, aotHit.size)
        assertEquals("cmd package compile -m speed-profile -f com.activision.callofduty.shooter", aotHit.first().aotCompileCommand)

        val aotMiss = ContextualAutomationEngine.evaluate(ContextualTriggerKind.PACKAGE_REPLACED, rules, "com.example.notgame", tracked)
        assertTrue(aotMiss.isEmpty())
    }

    @Test
    fun `v40 preserves schemaVersion 29 and honest parity matrix`() {
        val state = AtlasPersistedState()
        assertEquals(29, state.schemaVersion)
        assertEquals(6, AtlasDefaults.parityMatrixV400.size)
        assertTrue(AtlasDefaults.parityMatrixV400.all { it.realPhoneStatus == "Pendiente validar" })
    }
}
