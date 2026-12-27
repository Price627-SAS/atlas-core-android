package com.atlascore.android

import com.atlascore.android.core.ai.LILITH_AI_PROFILE_ID
import com.atlascore.android.core.automation.BootPersistenceReapplicator
import com.atlascore.android.core.automation.BootReapplyItemResult
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.StorageProbeStatus
import com.atlascore.android.core.system.CriticalPermissionId
import com.atlascore.android.core.system.DhizukuBridge
import com.atlascore.android.core.system.OemPermissionCheckResult
import com.atlascore.android.core.system.OemPermissionGuides
import com.atlascore.android.core.system.RealPermissionState
import com.atlascore.android.ui.overlay.HudBoundsCalculator
import com.atlascore.android.ui.overlay.HudDisplayMode
import com.atlascore.android.ui.overlay.HudInsetsPx
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for Atlas Core v4.2.9 — Bloque C (Fases 5, 6 y 7):
 * - Boot persistence plan (never overrides selected profile including Ajuste automático;
 *   keeps resolution, DPI and smallestWidth independent).
 * - Compact HUD real scale (0.55x..1.25x), MINIMAL/COMPACT/EXPANDED modes, and magnetic edges.
 * - Honest permission summary (autostart NOT_VERIFIABLE never counts as denied/missing).
 * - Zero AxManager / Sonda de audio / Añadir fuente HTTPS in active source files.
 */
class V429BlockCPersistenceHudAndRedirectsTest {

    @Test
    fun bootPersistencePreservesAjusteAutomaticoAndDisplayOverrides() {
        val state = AtlasPersistedState(
            activeProfileId = LILITH_AI_PROFILE_ID,
            uiScale = 1.1f,
            launcherIconId = "obsidian",
            resolutionOverride = "720x1600",
            dpiOverride = 380,
            smallestWidthOverrideDp = 411,
            enabledModuleIds = setOf("atlas.animation_scale_override", "atlas.trigger_engine")
        )

        val plan = BootPersistenceReapplicator.buildPlan(state)

        assertEquals(LILITH_AI_PROFILE_ID, plan.activeProfileId)
        assertEquals("obsidian", plan.launcherIconId)
        assertEquals(1.1f, plan.uiScale, 0.001f)
        assertEquals("720x1600", plan.resolutionOverride)
        assertEquals(380, plan.dpiOverride)
        assertEquals(411, plan.smallestWidthOverrideDp)
        assertEquals(2, plan.activeModuleIds.size)
    }

    @Test
    fun bootPersistenceSummaryReportsPendingPrivilegeHonestly() {
        val summary = BootPersistenceReapplicator.formatSummary(
            listOf(
                BootReapplyItemResult("theme", "Tema visual", "v4:APEX_CYBER", StorageProbeStatus.VERIFIED_WITH_PROBE),
                BootReapplyItemResult("resolution", "Resolución", "720x1600", StorageProbeStatus.NOT_APPLICABLE, pendingPrivilege = true)
            )
        )
        assertTrue(summary.contains("1 verificado"))
        assertTrue(summary.contains("1 pendiente(s) de Shizuku"))
    }

    @Test
    fun hudScaleAllowsTrueCompactRangeAndDefaultsSafely() {
        assertEquals(0.55f, HudBoundsCalculator.clampScale(0.2f), 0.001f)
        assertEquals(0.60f, HudBoundsCalculator.clampScale(0.60f), 0.001f)
        assertEquals(1.25f, HudBoundsCalculator.clampScale(2.0f), 0.001f)
        assertEquals(0.85f, HudBoundsCalculator.clampScale(Float.NaN), 0.001f)
        assertEquals(HudDisplayMode.MINIMAL, HudDisplayMode.fromRaw("minimal"))
        assertEquals(HudDisplayMode.COMPACT, HudDisplayMode.fromRaw("unknown"))
        assertEquals(HudDisplayMode.EXPANDED, HudDisplayMode.fromRaw("EXPANDED"))
    }

    @Test
    fun hudBoundsAndMagneticSnapRespectHeaderAndNavInsets() {
        val bounds = HudBoundsCalculator.computeSafeBounds(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            hudWidthPx = 160,
            hudHeightPx = 48,
            insets = HudInsetsPx(
                statusBarPx = 80,
                navBarPx = 120,
                headerClearancePx = 160,
                floatingNavClearancePx = 200,
                edgeMarginPx = 24
            )
        )
        assertTrue(bounds.minY >= 264)
        assertTrue(bounds.maxY <= 2128)

        // Near left edge -> snaps magnetically to minX
        val snappedLeft = HudBoundsCalculator.snapToEdges(bounds.minX + 18, 600, bounds, snapThresholdPx = 28)
        assertEquals(bounds.minX, snappedLeft.x)
        assertEquals(600, snappedLeft.y)

        // Near right+bottom corner -> snaps magnetically to (maxX, maxY)
        val snappedCorner = HudBoundsCalculator.snapToEdges(bounds.maxX - 12, bounds.maxY - 10, bounds, snapThresholdPx = 28)
        assertEquals(bounds.maxX, snappedCorner.x)
        assertEquals(bounds.maxY, snappedCorner.y)

        // Middle of screen -> stays free at exact user position
        val freePos = HudBoundsCalculator.snapToEdges(500, 900, bounds, snapThresholdPx = 28)
        assertEquals(500, freePos.x)
        assertEquals(900, freePos.y)
    }

    @Test
    fun permissionSummaryNeverCountsAutostartAsDeniedOrMissing() {
        val summary = OemPermissionGuides.summarizePermissions(
            listOf(
                OemPermissionCheckResult(
                    CriticalPermissionId.BATTERY, "Batería", "BATTERY", "r",
                    RealPermissionState.GRANTED, "m", "t"
                ),
                OemPermissionCheckResult(
                    CriticalPermissionId.OVERLAY, "HUD", "OVERLAY", "r",
                    RealPermissionState.GRANTED, "m", "t"
                ),
                OemPermissionCheckResult(
                    CriticalPermissionId.AUTOSTART, "Inicio automático", "AUTOSTART", "r",
                    RealPermissionState.NOT_VERIFIABLE, "m", "t"
                )
            )
        )
        assertEquals(2, summary.grantedCount)
        assertEquals(0, summary.deniedCount)
        assertEquals(1, summary.unknownCount)
        assertEquals(2, summary.verifiableCount)
        assertTrue(summary.allVerifiableGranted)
    }

    @Test
    fun dhizukuNotInstalledReportsOptionalHonestState() {
        val status = DhizukuBridge.evaluateDhizukuState(
            installed = false,
            binderAlive = false,
            permissionGranted = false
        )
        assertFalse(status.installed)
        assertFalse(status.permissionGranted)
        assertNull(status.versionName)
    }

    @Test
    fun activeUiFilesHaveNoAxManagerOrCommunitySourcesOrAudioProbe() {
        val projectRoot = generateSequence(File(System.getProperty("user.dir") ?: ".")) { it.parentFile }
            .firstOrNull { File(it, "app/src/main").exists() }
            ?: File(".")

        val modulosScreen = File(projectRoot, "app/src/main/java/com/atlascore/android/ui/ModulosScreen.kt")
        if (modulosScreen.exists()) {
            val content = modulosScreen.readText()
            assertFalse(content.contains("Sonda de audio", ignoreCase = true))
            assertFalse(content.contains("Añadir fuente HTTPS", ignoreCase = true))
        }

        val modulosView = File(projectRoot, "src/components/ModulosView.tsx")
        if (modulosView.exists()) {
            val content = modulosView.readText()
            assertFalse(content.contains("Añadir fuente"))
            assertFalse(content.contains("tab === 'fuentes'"))
        }

        val mainKtFiles = File(projectRoot, "app/src/main").walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }
        mainKtFiles.forEach { f ->
            val txt = f.readText()
            assertFalse("Found AxManager in ${f.name}", txt.contains("AxManager", ignoreCase = true))
            assertFalse("Found frb.axeron in ${f.name}", txt.contains("frb.axeron", ignoreCase = true))
        }
    }
}
