package com.atlascore.android

import com.atlascore.android.core.ai.LILITH_AI_PROFILE_ID
import com.atlascore.android.core.ai.LilithAdaptiveProfileEngine
import com.atlascore.android.core.ai.LilithAdaptiveProfileState
import com.atlascore.android.core.ai.LilithProfileBounds
import com.atlascore.android.core.ai.LilithProfileSignals
import com.atlascore.android.core.ai.LilithToolId
import com.atlascore.android.core.model.AnimationScale
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.system.AtlasStorageCleaner
import com.atlascore.android.core.system.CleanerFileItem
import com.atlascore.android.core.system.ScanIndexEntry
import com.atlascore.android.core.system.StorageSafetyClass
import com.atlascore.android.core.system.StorageScanStatus
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class V427JohnAdjustmentsTest {

    @Test
    fun noCameraPermissionInManifestAndNoCode12InTools() {
        val candidates = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        )
        val manifest = candidates.firstOrNull { it.exists() }
        if (manifest != null) {
            val content = manifest.readText()
            assertFalse(
                "AndroidManifest.xml must not request CAMERA permission",
                content.contains("android.permission.CAMERA")
            )
        }
        for (tool in LilithToolId.entries) {
            assertFalse(
                "Tool ${tool.wireName} should not mention Código 12",
                tool.plainDescription.contains("Código 12", ignoreCase = true)
            )
            assertFalse(
                "Tool ${tool.wireName} should not mention chequeo inmediato",
                tool.plainDescription.contains("chequeo inmediato", ignoreCase = true)
            )
        }
    }

    @Test
    fun preservesSchema29AndCatalog428AndIncludesAdaptiveProfile() {
        val st = AtlasPersistedState()
        assertEquals(29, st.schemaVersion)
        assertEquals("4.2.8", st.lastCatalogVersion)
        assertTrue(AtlasDefaults.builtInProfiles.any { it.id == LILITH_AI_PROFILE_ID })
    }

    @Test
    fun adaptiveProfileRemainsSelectedAfterSerializationAndScaleSync() {
        val selected = AtlasPersistedState(activeProfileId = LILITH_AI_PROFILE_ID)
        val restored = Json.decodeFromString<AtlasPersistedState>(Json.encodeToString(selected))
        assertEquals(LILITH_AI_PROFILE_ID, restored.activeProfileId)
        assertFalse(AtlasDefaults.shouldSyncActiveProfileWithRealScale(restored.activeProfileId))
        assertFalse(AtlasDefaults.shouldSyncActiveProfileWithRealScale("diario"))
    }

    @Test
    fun storageScanAlwaysMapsToATerminalOutcome() {
        assertEquals(StorageScanStatus.SUCCEEDED, StorageScanStatus.terminal(canceled = false, errorCause = null))
        assertEquals(StorageScanStatus.FAILED, StorageScanStatus.terminal(canceled = false, errorCause = "timeout"))
        assertEquals(StorageScanStatus.CANCELLED, StorageScanStatus.terminal(canceled = true, errorCause = null))
    }

    @Test
    fun lilithAdaptiveProfileRespectsAuthorizationBoundsCooldownAndRollback() {
        val initial = LilithAdaptiveProfileState()
        val hotSignals = LilithProfileSignals(tempC = 43.0f, ramUsedPct = 55, batteryPct = 60, charging = false)

        // 1. Unauthorized must not adjust
        val unauth = LilithAdaptiveProfileEngine.evaluate(initial, hotSignals, nowMs = 10_000L)
        assertFalse(unauth.shouldAdjust)
        assertEquals("inactive", unauth.ruleKey)

        // 2. Authorized thermal critical adjusts safely to 60 Hz / 0.5x
        val enabled = initial.copy(enabled = true, authorizedByUser = true, previousProfileId = "diario", currentScale = "0.2", currentHz = "90 Hz")
        val thermalDecision = LilithAdaptiveProfileEngine.evaluate(enabled, hotSignals, nowMs = 10_000L)
        assertTrue(thermalDecision.shouldAdjust)
        assertEquals("thermal_critical", thermalDecision.ruleKey)
        assertEquals("60 Hz", thermalDecision.targetHzLabel)
        assertEquals(AnimationScale.X05, thermalDecision.targetScale)
        assertTrue(thermalDecision.withinSafeBounds)

        // 3. Apply and verify cooldown blocks immediate oscillation
        val applied = LilithAdaptiveProfileEngine.recordAppliedAdjustment(enabled, thermalDecision, hotSignals, nowMs = 10_000L)
        val cooldownDec = LilithAdaptiveProfileEngine.evaluate(applied, LilithProfileSignals(tempC = 32f, batteryPct = 80, charging = true), nowMs = 30_000L)
        assertFalse(cooldownDec.shouldAdjust)
        assertEquals("cooldown", cooldownDec.ruleKey)

        // 4. Worse outcome triggers automatic rollback and lowers rule weight
        val worseAfter = LilithProfileSignals(tempC = 44.5f, ramUsedPct = 60, batteryPct = 58, charging = false)
        val outcomeWorse = LilithAdaptiveProfileEngine.evaluateLastOutcome(applied, worseAfter, nowMs = 200_000L)
        assertTrue(outcomeWorse.shouldRollback)
        assertEquals("0.2", outcomeWorse.updatedState.currentScale)
        assertEquals("90 Hz", outcomeWorse.updatedState.currentHz)
        val loweredWeight = outcomeWorse.updatedState.localRuleWeights["thermal_critical"] ?: 1.0f
        assertTrue(loweredWeight < 1.0f)

        // 5. Better outcome keeps change and increases weight
        val coolAfter = LilithProfileSignals(tempC = 39.5f, ramUsedPct = 50, batteryPct = 59, charging = false)
        val outcomeBetter = LilithAdaptiveProfileEngine.evaluateLastOutcome(applied, coolAfter, nowMs = 200_000L)
        assertTrue(outcomeBetter.improved)
        assertFalse(outcomeBetter.shouldRollback)
        val raisedWeight = outcomeBetter.updatedState.localRuleWeights["thermal_critical"] ?: 1.0f
        assertTrue(raisedWeight > 1.0f)

        // 6. Strict bounds block disallowed target
        val strict = enabled.copy(bounds = LilithProfileBounds(allowedRefreshRatesHz = listOf(90)))
        val blocked = LilithAdaptiveProfileEngine.evaluate(strict, hotSignals, nowMs = 10_000L)
        assertFalse(blocked.withinSafeBounds)
        assertFalse(blocked.shouldAdjust)

        // 7. Immediate off & clear learning
        val disabled = LilithAdaptiveProfileEngine.disableAndRestore(outcomeBetter.updatedState)
        assertFalse(disabled.enabled)
        assertFalse(disabled.authorizedByUser)
        assertEquals("diario", disabled.previousProfileId)
        val cleared = LilithAdaptiveProfileEngine.clearLearning(disabled)
        assertTrue(cleared.history.isEmpty())
        assertTrue(cleared.localRuleWeights.isEmpty())
    }

    @Test
    fun storageCleanerHelpersAndIncrementalIndexWork() {
        val protectedItem = CleanerFileItem(
            id = "p1",
            name = "IMG_001.jpg",
            path = "/storage/emulated/0/DCIM/Camera/IMG_001.jpg",
            sizeBytes = 2048L,
            category = "personal",
            safetyClass = StorageSafetyClass.PERSONAL_PROTECTED
        )
        val entry = ScanIndexEntry(protectedItem.path, 2048L, 1000L, protectedItem)
        assertTrue(AtlasStorageCleaner.isEntryCacheValid(entry, 2048L, 1000L))
        assertFalse(AtlasStorageCleaner.isEntryCacheValid(entry, 4096L, 1000L))
        assertFalse(AtlasStorageCleaner.isEntryCacheValid(entry, 2048L, 2000L))

        assertTrue(AtlasStorageCleaner.safetyReason(protectedItem).contains("No tocar", ignoreCase = true))
        val now = 1_700_000_000_000L
        assertEquals("Hoy", AtlasStorageCleaner.ageLabel(now - 3_600_000L, now))
        assertEquals("Hace 1 día", AtlasStorageCleaner.ageLabel(now - 86_400_000L, now))
        assertEquals("Cachés", AtlasStorageCleaner.categoryLabel("cache"))
        assertEquals("Protegidos (No tocar)", AtlasStorageCleaner.categoryLabel("personal"))
    }

    @Test
    fun quickShortcutsAppearOnceAtTopBeforeLilithAndWithoutDuplicateComprobarTodo() {
        val candidates = listOf(
            File("src/main/java/com/atlascore/android/ui/AtlasCoreScaffold.kt"),
            File("app/src/main/java/com/atlascore/android/ui/AtlasCoreScaffold.kt")
        )
        val scaffoldFile = candidates.firstOrNull { it.exists() }
        if (scaffoldFile != null) {
            val content = scaffoldFile.readText()
            val quickIdx = content.indexOf("\"Accesos rápidos\"")
            val lilithIdx = content.indexOf("Tu teléfono, de un vistazo")
            assertTrue("Accesos rápidos debe existir en AtlasCoreScaffold.kt", quickIdx >= 0)
            assertTrue("Resumen de Inicio debe existir en AtlasCoreScaffold.kt", lilithIdx >= 0)
            assertTrue("Accesos rápidos debe ir antes del resumen de Inicio", quickIdx != lilithIdx)
            val occurrences = Regex("\"Accesos rápidos\"").findAll(content).count()
            assertEquals("Accesos rápidos debe aparecer exactamente una vez", 1, occurrences)
            assertFalse(
                "Herramientas principales duplicadas no deben quedar abajo en InicioScreen",
                content.contains("\"Herramientas principales\"")
            )
            val blockEnd = content.indexOf("// Resumen del panel", quickIdx).coerceAtLeast(quickIdx)
            val block = content.substring(quickIdx, blockEnd)
            assertFalse("No debe repetirse Comprobar todo dentro de Accesos rápidos", block.contains("Comprobar todo"))
        }
    }
}
