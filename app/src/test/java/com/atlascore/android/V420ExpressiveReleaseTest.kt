package com.atlascore.android

import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.DeviceBenchmarkRecord
import com.atlascore.android.core.model.DeviceSnapshot
import com.atlascore.android.core.model.AnimationScale
import com.atlascore.android.core.model.AiAutonomyLevel
import com.atlascore.android.core.model.AiNeuralWeights
import com.atlascore.android.core.model.ThemePreset
import com.atlascore.android.core.model.V4ThemePalette
import com.atlascore.android.core.data.SessionBenchmarkStore
import com.atlascore.android.core.ai.LocalAiEngine
import com.atlascore.android.ui.theme.ThemeResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V420ExpressiveReleaseTest {
    @Test
    fun releaseMetadataMatchesV420() {
        val baseVersion = BuildConfig.VERSION_NAME.removeSuffix("-debug")
        val match = Regex("""^(\d+)\.(\d+)\.(\d+)$""").matchEntire(baseVersion)
        assertTrue("VERSION_NAME inválido: ${BuildConfig.VERSION_NAME}", match != null)
        val (majStr, minStr, patchStr) = match!!.destructured
        val maj = majStr.toInt()
        val min = minStr.toInt()
        val patch = patchStr.toInt()
        val expectedCode = if (maj > 4 || (maj == 4 && min > 4) || (maj == 4 && min == 4 && patch >= 1)) {
            maj * 1000 + min * 100 + patch * 10
        } else {
            maj * 1000 + min * 100 + patch
        }
        assertEquals(expectedCode, BuildConfig.VERSION_CODE)
        assertTrue("VERSION_CODE debe ser >= 4208", BuildConfig.VERSION_CODE >= 4208)
    }

    @Test
    fun proportionalDisplayPlanKeepsDpiAndSizeIndependent() {
        val plan = AtlasDefaults.calculateProportionalScale(
            physicalWidth = 1440,
            physicalHeight = 3200,
            physicalDpi = 480,
            percent = 85
        )
        assertEquals(1224, plan.targetWidth)
        assertEquals(2720, plan.targetHeight)
        assertEquals(408, plan.targetDpi)
        assertTrue(plan.wmSizeCommand.contains("1224x2720"))
        assertTrue(plan.wmDensityCommand.contains("408"))
    }

    @Test
    fun expressiveThemePresetsRemainDistinct() {
        assertTrue(ThemePreset.CARBON.isDark)
        assertTrue(ThemePreset.AMOLED.isDark)
        assertTrue(ThemePreset.CARBON != ThemePreset.AMOLED)
        assertEquals(4, V4ThemePalette.entries.size)
        assertTrue(ThemeResolver.isBalancedThemeSet())
        assertTrue(ThemeResolver.resolveUseDark(null, false, 21))
        assertTrue(!ThemeResolver.resolveUseDark(null, false, 12))
    }

    @Test
    fun todoListoUsesExplicitScaleAndOtherwiseActiveProfile() {
        assertEquals(
            AnimationScale.X00,
            AtlasDefaults.resolveTodoListoTarget(
                AtlasPersistedState(activeProfileId = "equilibrado", preferredAnimationScale = AnimationScale.X00)
            )
        )
        assertEquals(
            AtlasDefaults.builtInProfiles.first { it.id == "rendimiento" }.animationScale,
            AtlasDefaults.resolveTodoListoTarget(AtlasPersistedState(activeProfileId = "rendimiento"))
        )
    }

    @Test
    fun deviceBenchmarkHistoryIsNewestFirstAndBounded() {
        fun record(id: String) = DeviceBenchmarkRecord(
            id = id,
            timestampEpochMs = id.removePrefix("bench").toLong(),
            cpuDurationMs = 10,
            cpuScoreOpsPerSec = 100,
            ioWriteReadMs = 20,
            networkTcpLatencyMs = null,
            before = DeviceSnapshot(batteryPct = 72),
            after = DeviceSnapshot(batteryPct = 71)
        )

        val result = SessionBenchmarkStore.appendDeviceBenchmark(
            listOf(record("bench1"), record("bench2")),
            record("bench3"),
            limit = 2
        )

        assertEquals(listOf("bench3", "bench1"), result.map { it.id })
        assertEquals(72, result.first().before.batteryPct)
        assertEquals(71, result.first().after.batteryPct)
        assertEquals(null, result.first().networkTcpLatencyMs)
    }

    @Test
    fun localAiUsesMeasuredCpuAndNetworkHistoryAndDoesNotPromiseFixedScale() {
        val benchmark = DeviceBenchmarkRecord(
            id = "latest",
            timestampEpochMs = 10L,
            cpuDurationMs = 12L,
            cpuScoreOpsPerSec = 2000L,
            ioWriteReadMs = 4L,
            networkTcpLatencyMs = 24L,
            before = DeviceSnapshot(),
            after = DeviceSnapshot()
        )
        val insight = LocalAiEngine.evaluate(
            snap = DeviceSnapshot(),
            weights = AiNeuralWeights(),
            benchmarkHistory = listOf(benchmark)
        )
        val reply = LocalAiEngine.respondToChat(
            userText = "optimiza todo listo",
            snap = DeviceSnapshot(),
            weights = AiNeuralWeights(),
            autonomy = AiAutonomyLevel.SOLO_AVISAR
        )

        assertTrue(insight.reason.contains("CPU bench 2000 op/s"))
        assertTrue(insight.reason.contains("RTT 24 ms"))
        assertTrue(insight.reason.contains("GPU N/D"))
        assertTrue(reply.assistantMessage.text.contains("tu selección"))
        assertTrue(!reply.assistantMessage.text.contains("0.5x"))
        assertEquals(null, reply.delegatedCommand)
    }
}
