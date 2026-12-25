package com.atlascore.android

import com.atlascore.android.core.ai.GeminiAgentClient
import com.atlascore.android.core.ai.LilithExecutionOutcome
import com.atlascore.android.core.ai.LilithToolId
import com.atlascore.android.core.ai.LilithToolRegistry
import com.atlascore.android.core.ai.LilithToolRisk
import com.atlascore.android.core.ai.LilithUserDecision
import com.atlascore.android.core.ai.ToolValidationResult
import com.atlascore.android.core.data.AtlasRepository
import com.atlascore.android.core.model.AiChatMessage
import com.atlascore.android.core.model.AiProviderKind
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.OnlineAiConfig
import com.atlascore.android.core.system.CriticalPermissionId
import com.atlascore.android.core.system.OemPermissionCheckResult
import com.atlascore.android.core.system.OemPermissionGuides
import com.atlascore.android.core.system.RealPermissionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V427LilithToolsAndFixesTest {

    // 1. Tool registry & strict allowlist validation
    @Test
    fun registryBlocksUnknownToolsExtraArgsAndCriticalPackages() {
        val unknown = LilithToolRegistry.validateToolCall("exec_shell", mapOf("cmd" to "rm -rf /"))
        assertTrue(unknown is ToolValidationResult.Invalid)
        assertTrue((unknown as ToolValidationResult.Invalid).blockedForSafety)

        val extraArg = LilithToolRegistry.validateToolCall(
            "navigate_section",
            mapOf("section" to "panel", "evil" to "1")
        )
        assertTrue(extraArg is ToolValidationResult.Invalid)
        assertTrue((extraArg as ToolValidationResult.Invalid).blockedForSafety)

        val criticalFreeze = LilithToolRegistry.validateToolCall(
            "freeze_app",
            mapOf("packageName" to "com.atlascore.android")
        )
        assertTrue(criticalFreeze is ToolValidationResult.Invalid)
        assertTrue((criticalFreeze as ToolValidationResult.Invalid).blockedForSafety)

        val validProfile = LilithToolRegistry.validateToolCall(
            "apply_profile",
            mapOf("profileId" to "ahorro")
        )
        assertTrue(validProfile is ToolValidationResult.Valid)
        assertEquals("ahorro", (validProfile as ToolValidationResult.Valid).args["profileId"])
    }

    // 2. Risk & confirmation policy (default deny, no global opt-in, double confirm for CRITICAL, timeout)
    @Test
    fun confirmationPolicyEnforcesRiskLevelsAndTimeout() {
        // Read-only tools can run without mutating confirmation
        assertTrue(LilithToolRegistry.canSkipConfirmation(LilithToolId.GET_DEVICE_STATUS, emptySet()))
        assertTrue(LilithToolRegistry.canSkipConfirmation(LilithToolId.GET_PERMISSIONS_STATUS, emptySet()))

        // Mutating LOW requires confirmation unless THAT EXACT tool is opted in
        assertFalse(LilithToolRegistry.canSkipConfirmation(LilithToolId.SET_THEME_PRESET, emptySet()))
        assertTrue(LilithToolRegistry.canSkipConfirmation(LilithToolId.SET_THEME_PRESET, setOf("set_theme_preset")))
        assertFalse(LilithToolRegistry.canSkipConfirmation(LilithToolId.SET_UX_MODE, setOf("set_theme_preset")))

        // MEDIUM / HIGH / CRITICAL NEVER skip confirmation even if mistakenly listed in opt-in set
        val allNames = LilithToolId.entries.map { it.wireName }.toSet()
        assertFalse(LilithToolRegistry.canSkipConfirmation(LilithToolId.APPLY_PROFILE, allNames))
        assertFalse(LilithToolRegistry.canSkipConfirmation(LilithToolId.FREEZE_APP, allNames))
        assertFalse(LilithToolRegistry.canSkipConfirmation(LilithToolId.RESET_LILITH_PREFERENCES, allNames))

        assertTrue(LilithToolRegistry.requiresDoubleConfirmation(LilithToolId.RESET_LILITH_PREFERENCES))
        assertFalse(LilithToolRegistry.requiresDoubleConfirmation(LilithToolId.SET_THEME_PRESET))

        val proposal = LilithToolRegistry.buildHumanProposal(
            tool = LilithToolId.RESET_LILITH_PREFERENCES,
            args = mapOf("scope" to "low_risk_approvals"),
            originalPrompt = "restablece preferencias",
            nowMs = 1_000L
        )
        assertTrue(proposal.requiresDoubleConfirm)
        assertFalse(LilithToolRegistry.isConfirmationExpired(proposal, 30_000L))
        assertTrue(LilithToolRegistry.isConfirmationExpired(proposal, 61_000L))
    }

    // 3. Audit journal & reversibility marking
    @Test
    fun auditEntryMarksReversibilityAccurately() {
        val reversibleEntry = LilithToolRegistry.buildAuditEntry(
            tool = LilithToolId.APPLY_PROFILE,
            args = mapOf("profileId" to "gamer"),
            decision = LilithUserDecision.APPROVED,
            outcome = LilithExecutionOutcome.OK,
            resultSummary = "Perfil aplicado",
            beforeStateJson = """{"profileId":"equilibrado"}""",
            afterStateJson = """{"profileId":"gamer"}"""
        )
        assertTrue(reversibleEntry.reversible)
        assertEquals(LilithToolRisk.MEDIUM, reversibleEntry.risk)

        val irreversibleEntry = LilithToolRegistry.buildAuditEntry(
            tool = LilithToolId.RESET_LILITH_PREFERENCES,
            args = mapOf("scope" to "low_risk_approvals"),
            decision = LilithUserDecision.APPROVED,
            outcome = LilithExecutionOutcome.OK,
            resultSummary = "Preferencias limpiadas"
        )
        assertFalse(irreversibleEntry.reversible)

        val cancelledEntry = LilithToolRegistry.buildAuditEntry(
            tool = LilithToolId.APPLY_PROFILE,
            args = mapOf("profileId" to "gamer"),
            decision = LilithUserDecision.TIMED_OUT,
            outcome = LilithExecutionOutcome.CANCELLED,
            resultSummary = "Expirada",
            beforeStateJson = """{"profileId":"equilibrado"}"""
        )
        assertFalse(cancelledEntry.reversible)
    }

    // 4. Autostart 3/4 false-negative fix
    @Test
    fun permissionSummaryNeverCountsUnknownAutostartAsDenied() {
        val perms = listOf(
            OemPermissionCheckResult(
                id = CriticalPermissionId.BATTERY,
                titleBeginner = "Batería",
                titleAdvanced = "Battery",
                plainReason = "",
                state = RealPermissionState.GRANTED,
                manualFallback = "",
                techHint = ""
            ),
            OemPermissionCheckResult(
                id = CriticalPermissionId.OVERLAY,
                titleBeginner = "Ventana flotante",
                titleAdvanced = "Overlay",
                plainReason = "",
                state = RealPermissionState.GRANTED,
                manualFallback = "",
                techHint = ""
            ),
            OemPermissionCheckResult(
                id = CriticalPermissionId.ACCESSIBILITY,
                titleBeginner = "Accesibilidad",
                titleAdvanced = "Accessibility",
                plainReason = "",
                state = RealPermissionState.GRANTED,
                manualFallback = "",
                techHint = ""
            ),
            OemPermissionCheckResult(
                id = CriticalPermissionId.AUTOSTART,
                titleBeginner = "Inicio automático",
                titleAdvanced = "Autostart",
                plainReason = "",
                state = RealPermissionState.NOT_VERIFIABLE,
                manualFallback = "",
                techHint = ""
            )
        )
        val summary = OemPermissionGuides.summarizePermissions(perms)
        assertEquals(4, summary.totalCount)
        assertEquals(3, summary.verifiableCount)
        assertEquals(3, summary.grantedCount)
        assertEquals(0, summary.deniedCount)
        assertEquals(1, summary.unknownCount)
        assertTrue(summary.allVerifiableGranted)
        assertEquals("3/3 verificables · 1 manual", summary.valueText)
        assertTrue(summary.techSummary.contains("UNKNOWN"))
    }

    // 5. Gemini default model & migration (schemaVersion stays 29)
    @Test
    fun geminiDefaultIs35FlashLiteAndMigrationPreservesValidCustomModel() {
        assertEquals("gemini-3.5-flash-lite", AiProviderKind.GEMINI.defaultModel)
        assertEquals("gemini-3.5-flash-lite", OnlineAiConfig().modelName)
        assertEquals(29, AtlasPersistedState().schemaVersion)

        // Default legacy model migrates automatically
        assertEquals(
            "gemini-3.5-flash-lite",
            AtlasRepository.migrateGeminiModelIfNeeded(AiProviderKind.GEMINI, "gemini-2.5-flash", customized = false)
        )
        // Deprecated models always migrate even if customized
        assertEquals(
            "gemini-3.5-flash-lite",
            AtlasRepository.migrateGeminiModelIfNeeded(AiProviderKind.GEMINI, "gemini-1.5-pro", customized = true)
        )
        assertEquals(
            "gemini-3.5-flash-lite",
            AtlasRepository.migrateGeminiModelIfNeeded(AiProviderKind.GEMINI, "gemini-2.0-flash", customized = true)
        )
        // Valid user-chosen model is preserved
        assertEquals(
            "gemini-2.5-pro",
            AtlasRepository.migrateGeminiModelIfNeeded(AiProviderKind.GEMINI, "gemini-2.5-pro", customized = true)
        )
        // Model name sanitization strips "models/" prefix
        assertEquals(
            "gemini-3.5-flash-lite",
            GeminiAgentClient.sanitizeModelName(AiProviderKind.GEMINI, "models/gemini-3.5-flash-lite")
        )
    }

    // 6. Gemini HTTP 400 payload hardening
    @Test
    fun geminiPayloadNormalizationPreventsHttp400Structures() {
        val history = listOf(
            AiChatMessage(id = "0", role = "assistant", text = "Saludo inicial de Lilith", timestampIso = ""),
            AiChatMessage(id = "1", role = "user", text = "   ", timestampIso = ""),
            AiChatMessage(id = "2", role = "user", text = "Hola\u0000", timestampIso = ""),
            AiChatMessage(id = "3", role = "user", text = "¿Cómo estás?", timestampIso = ""),
            AiChatMessage(id = "4", role = "assistant", text = "Error previo", timestampIso = "", errorMessage = "HTTP 500"),
            AiChatMessage(id = "5", role = "assistant", text = "Todo bien", timestampIso = "")
        )
        val normalized = GeminiAgentClient.normalizeGeminiContents(history)
        assertEquals(2, normalized.size)
        assertEquals("user", normalized[0].role)
        assertEquals("Hola\n\n¿Cómo estás?", normalized[0].text)
        assertEquals("model", normalized[1].role)
        assertEquals("Todo bien", normalized[1].text)
        assertTrue(GeminiAgentClient.validateGeminiContents(normalized).isSuccess)

        val fnBody = GeminiAgentClient.buildGeminiFunctionResponseBody(
            systemInstruction = "Sistema",
            historyBeforeCall = history,
            functionName = "get_device_status",
            functionArgsJson = "{}",
            functionResultJsonObject = """{"status":"ok","batteryPct":85}"""
        )
        assertTrue(fnBody.contains("\"systemInstruction\""))
        assertTrue(fnBody.contains("\"functionResponse\""))
        assertTrue(fnBody.contains("\"response\":{\"status\":\"ok\",\"batteryPct\":85}"))
        assertFalse(fnBody.contains("system_instruction"))
    }

    // 7. Weather & live query routing (never invents weather)
    @Test
    fun weatherRoutingIsHonestWithoutSearchOrLocation() {
        val noSearch = LilithToolRegistry.evaluateLiveQuery(
            userPrompt = "¿Cuál es el clima hoy en Madrid?",
            hasGeminiSearchGrounding = false,
            hasLocationPermission = false
        )
        assertTrue(noSearch.isWeatherQuery)
        assertTrue(noSearch.requiresLiveData)
        assertNotNull(noSearch.honestFallbackMessage)

        val noCityNoLoc = LilithToolRegistry.evaluateLiveQuery(
            userPrompt = "¿Va a llover hoy?",
            hasGeminiSearchGrounding = true,
            hasLocationPermission = false
        )
        assertTrue(noCityNoLoc.isWeatherQuery)
        assertNull(noCityNoLoc.extractedCity)
        assertNotNull(noCityNoLoc.honestFallbackMessage)

        val withCityAndSearch = LilithToolRegistry.evaluateLiveQuery(
            userPrompt = "clima en Bogotá",
            hasGeminiSearchGrounding = true,
            hasLocationPermission = false
        )
        assertTrue(withCityAndSearch.isWeatherQuery)
        assertEquals("Bogotá", withCityAndSearch.extractedCity)
        assertNull(withCityAndSearch.honestFallbackMessage)
    }
}
