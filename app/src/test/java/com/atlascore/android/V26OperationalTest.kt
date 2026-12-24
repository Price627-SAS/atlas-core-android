package com.atlascore.android

import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.ThemePreset
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.system.NetworkDnsProbe
import com.atlascore.android.core.system.OemCompatibility
import com.atlascore.android.core.system.ProcessRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V26OperationalTest {

    private val executor = AllowlistExecutor()

    private fun portableProcess(unixCommand: Array<String>, windowsCommand: Array<String>): java.lang.Process {
        val command = if ((System.getProperty("os.name") ?: "").startsWith("Windows", ignoreCase = true)) {
            windowsCommand
        } else {
            unixCommand
        }
        return ProcessBuilder(*command).start()
    }

    @Test
    fun processRunnerCompletesSlowProcessWithRealExitCodeAndStdout() {
        val process = portableProcess(
            unixCommand = arrayOf("sh", "-c", "sleep 0.25; echo atlas-ok"),
            windowsCommand = arrayOf("powershell.exe", "-NoProfile", "-Command", "Start-Sleep -Milliseconds 250; Write-Output atlas-ok")
        )
        val res = ProcessRunner.executeProcess(
            process = process,
            timeoutMs = 3_000L,
            usedPath = "sh",
            commandLine = "slow-check"
        )
        assertFalse(res.timedOut)
        assertEquals(0, res.exitCode)
        assertEquals("atlas-ok", res.stdout)
    }

    @Test
    fun processRunnerDrainsLargeConcurrentOutputWithoutDeadlockAndTruncates() {
        val process = if ((System.getProperty("os.name") ?: "").startsWith("Windows", ignoreCase = true)) {
            ProcessBuilder(
                "powershell.exe",
                "-NoProfile",
                "-Command",
                "\$o=('A'*140000); \$e=('B'*140000); [Console]::Out.Write(\$o); [Console]::Error.Write(\$e)"
            ).start()
        } else {
            val cmd = "head -c 140000 /dev/zero | tr '\\0' 'A'; head -c 140000 /dev/zero | tr '\\0' 'B' >&2"
            ProcessBuilder("sh", "-c", cmd).start()
        }
        val res = ProcessRunner.executeProcess(
            process = process,
            timeoutMs = 5_000L,
            usedPath = "sh",
            commandLine = "large-output",
            maxOutputBytes = 65_536
        )
        assertFalse(res.timedOut)
        assertEquals(0, res.exitCode)
        assertTrue(res.stdout.endsWith("[truncado]"))
        assertTrue(res.stderr.endsWith("[truncado]"))
    }

    @Test
    fun processRunnerEnforcesTimeoutAndDestroysStuckProcess() {
        val process = portableProcess(
            unixCommand = arrayOf("sh", "-c", "sleep 5"),
            windowsCommand = arrayOf("powershell.exe", "-NoProfile", "-Command", "Start-Sleep -Seconds 5")
        )
        val start = System.currentTimeMillis()
        val res = ProcessRunner.executeProcess(
            process = process,
            timeoutMs = 250L,
            usedPath = "sh",
            commandLine = "timeout-check"
        )
        val elapsed = System.currentTimeMillis() - start
        assertTrue(res.timedOut)
        assertEquals(-1, res.exitCode)
        assertTrue("Expected quick timeout destroy, got ${elapsed}ms", elapsed < 2_500L)
    }

    @Test
    fun processRunnerRetriesShizukuIllegalArgumentExceptionProcessHasntExited() {
        val exitAttempts = AtomicInteger(0)
        val quirkyProcess = object : Process() {
            override fun getOutputStream(): OutputStream = ByteArrayOutputStream()
            override fun getInputStream(): InputStream = ByteArrayInputStream("ok-after-quirk\n".toByteArray())
            override fun getErrorStream(): InputStream = ByteArrayInputStream(ByteArray(0))
            override fun waitFor(): Int {
                throw IllegalArgumentException("process hasn't exited")
            }
            override fun exitValue(): Int {
                val attempt = exitAttempts.incrementAndGet()
                if (attempt <= 2) {
                    throw IllegalArgumentException("process hasn't exited")
                }
                return 0
            }
            override fun destroy() {}
        }

        val res = ProcessRunner.executeProcess(
            process = quirkyProcess,
            timeoutMs = 2_000L,
            usedPath = "shizuku",
            commandLine = "quirk-test"
        )
        assertFalse(res.timedOut)
        assertEquals(0, res.exitCode)
        assertEquals(3, exitAttempts.get())
        assertEquals("ok-after-quirk", res.stdout)
    }

    @Test
    fun allowlistV26ValidatesDnsRefreshBlurSvcKillAllAndSystemUiSpecialCase() {
        val al = AtlasDefaults.factoryAllowlist
        val bl = AtlasDefaults.factoryBlacklist

        assertTrue(executor.validate("settings put global private_dns_mode hostname", al, bl).allowed)
        assertTrue(executor.validate("settings put global private_dns_mode opportunistic", al, bl).allowed)
        assertTrue(executor.validate("settings put global private_dns_specifier dns.quad9.net", al, bl).allowed)
        assertFalse(executor.validate("settings put global private_dns_specifier bad_host", al, bl).allowed)
        assertFalse(executor.validate("settings put global private_dns_specifier dns.quad9.net; id", al, bl).allowed)

        assertTrue(executor.validate("settings put system peak_refresh_rate 120", al, bl).allowed)
        assertFalse(executor.validate("settings put system peak_refresh_rate 240", al, bl).allowed)
        assertTrue(executor.validate("settings put global disable_window_blurs 1", al, bl).allowed)
        assertTrue(executor.validate("svc wifi enable", al, bl).allowed)
        assertFalse(executor.validate("svc bluetooth enable", al, bl).allowed)
        assertTrue(executor.validate("am kill-all", al, bl).allowed)

        // Exact SystemUI soft restart is allowlisted even while com.android.systemui stays protected.
        assertTrue(executor.validate("pkill -TERM com.android.systemui", al, bl).allowed)
        assertFalse(executor.validate("pkill -9 com.android.systemui", al, bl).allowed)
        assertFalse(executor.validate("pm disable-user --user 0 com.android.systemui", al, bl).allowed)
    }

    @Test
    fun themePresetsAreBalancedFourDarkFourLightPlusMaterialYou() {
        val nonDynamic = ThemePreset.entries.filter { it != ThemePreset.MATERIAL_YOU }
        assertEquals(4, nonDynamic.count { it.isDark })
        assertEquals(4, nonDynamic.count { !it.isDark })
        assertTrue(ThemePreset.entries.contains(ThemePreset.MATERIAL_YOU))
    }

    @Test
    fun defaultStateUsesSchemaV26AndForcesCarbonDark() {
        val state = AtlasPersistedState()
        assertEquals(29, state.schemaVersion)
        assertEquals(ThemePreset.CARBON, state.themePreset)
        assertEquals(true, state.darkModeOverride)
        assertEquals("GENESIS_ATLAS_CORE_V2_9", AtlasDefaults.GENESIS_HASH)
    }

    @Test
    fun dnsCatalogHasTenUniqueProfilesAndOemMatrixCoversAllVendorsAndGpus() {
        assertEquals(10, NetworkDnsProbe.dnsProfiles.size)
        assertEquals(10, NetworkDnsProbe.dnsProfiles.map { it.id }.toSet().size)

        assertEquals("Honor", OemCompatibility.classify("HONOR", "HONOR").vendor)
        assertEquals("Samsung", OemCompatibility.classify("Samsung", "samsung").vendor)
        assertTrue(OemCompatibility.classify("Xiaomi", "POCO").vendor.contains("Xiaomi"))
        assertTrue(OemCompatibility.classify("OPPO", "realme").vendor.contains("Oppo"))
        assertTrue(OemCompatibility.classify("vivo", "iQOO").vendor.contains("Vivo"))
        assertTrue(OemCompatibility.classify("Google", "pixel").vendor.contains("Pixel"))
        assertEquals("Motorola", OemCompatibility.classify("Motorola", "motorola").vendor)

        assertTrue(OemCompatibility.classifyGpuFamily("Qualcomm SM8650", "qcom", "").contains("Adreno"))
        assertTrue(OemCompatibility.classifyGpuFamily("MediaTek Dimensity 9300", "mt6989", "").contains("Mali"))
        assertTrue(OemCompatibility.classifyGpuFamily("Samsung Exynos 2400", "s5e9945", "").contains("Xclipse"))
        assertTrue(OemCompatibility.classifyGpuFamily("IMG BXM", "powervr", "").contains("PowerVR"))
    }
}
