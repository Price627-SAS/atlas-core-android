package com.atlascore.android

import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.ThemePreset
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.security.DiagnosticSanitizer
import com.atlascore.android.core.system.EffectVerifier
import com.atlascore.android.ui.theme.ThemeResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V291DiarioDiagnosticoTest {

    private val executor = AllowlistExecutor()

    @Test
    fun `cmd game set rejects text performance mode and accepts numeric 2`() {
        val textMode = executor.validate(
            command = "cmd game set --mode performance --fps 90 --downscale 0.85 com.tencent.ig",
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist
        )
        assertFalse("Text mode must be rejected to prevent NumberFormatException", textMode.allowed)
        assertTrue(textMode.reason.contains("numérico") || textMode.reason.contains("1=estándar"))

        val numericMode = executor.validate(
            command = "cmd game set --mode 2 --fps 90 --downscale 0.85 com.tencent.ig",
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist
        )
        assertTrue("Numeric mode 2 must pass allowlist", numericMode.allowed)
    }

    @Test
    fun `normalizeGameModeNumeric maps text labels to Android integer strings`() {
        assertEquals("1", EffectVerifier.normalizeGameModeNumeric("standard"))
        assertEquals("2", EffectVerifier.normalizeGameModeNumeric("performance"))
        assertEquals("3", EffectVerifier.normalizeGameModeNumeric("battery"))
        assertEquals("2", EffectVerifier.normalizeGameModeNumeric("2"))
        assertNull(EffectVerifier.normalizeGameModeNumeric("ultra_fake"))
    }

    @Test
    fun `dns override guard blocks silent switch from private dns to opportunistic`() {
        assertTrue(EffectVerifier.shouldConfirmPrivateDnsOverride("hostname", "dns.adguard-dns.com", "opportunistic"))
        assertTrue(EffectVerifier.shouldConfirmPrivateDnsOverride("hostname", "one.one.one.one", "off"))
        assertFalse(EffectVerifier.shouldConfirmPrivateDnsOverride("opportunistic", "", "opportunistic"))
        assertFalse(EffectVerifier.shouldConfirmPrivateDnsOverride("hostname", "dns.quad9.net", "hostname"))
    }

    @Test
    fun `standby bucket verifier checks before and after honestly`() {
        val ok = EffectVerifier.verifyStandbyBucket("rare", beforeRaw = "10", afterRaw = "40", exitCode = 0)
        assertTrue(ok.ok)
        assertTrue(ok.detail.contains("antes=10"))
        assertTrue(ok.detail.contains("uso raro (40)"))

        val unchanged = EffectVerifier.verifyStandbyBucket("rare", beforeRaw = "10", afterRaw = "10", exitCode = 0)
        assertFalse(unchanged.ok)
        assertTrue(unchanged.detail.contains("Sin cambio confirmado"))
    }

    @Test
    fun `light themes resolve light and auto follows system or night hour`() {
        assertFalse(ThemeResolver.resolveUseDark(darkModeOverride = ThemePreset.CLARO.isDark, systemIsDark = true, hour24 = 23))
        assertFalse(ThemeResolver.resolveUseDark(darkModeOverride = ThemePreset.SINFONIA.isDark, systemIsDark = true, hour24 = 22))
        assertFalse(ThemeResolver.resolveUseDark(darkModeOverride = ThemePreset.LAB.isDark, systemIsDark = true, hour24 = 2))
        assertFalse(ThemeResolver.resolveUseDark(darkModeOverride = ThemePreset.CANDY.isDark, systemIsDark = true, hour24 = 21))

        assertTrue(ThemeResolver.resolveUseDark(darkModeOverride = null, systemIsDark = true, hour24 = 12))
        assertFalse(ThemeResolver.resolveUseDark(darkModeOverride = null, systemIsDark = false, hour24 = 12))
        assertTrue(ThemeResolver.resolveUseDark(darkModeOverride = null, systemIsDark = false, hour24 = 21))
    }

    @Test
    fun `diagnostic sanitizer redacts private dns host and tokens`() {
        val raw = "DNS=mysecret.nextdns.io user=john@example.com key=AIzaSy1234567890abcdef"
        val redacted = DiagnosticSanitizer.redact(raw, privateDnsHost = "mysecret.nextdns.io")
        assertFalse(redacted.contains("mysecret.nextdns.io"))
        assertFalse(redacted.contains("john@example.com"))
        assertFalse(redacted.contains("AIzaSy1234567890abcdef"))
        assertTrue(redacted.contains(DiagnosticSanitizer.REDACTED_DNS_LABEL))
    }

    @Test
    fun `parityMatrixV291 documents new v291 features and stays honest`() {
        assertNotNull(AtlasDefaults.parityMatrixV291.firstOrNull { it.feature.contains("Limpiar diario") })
        assertNotNull(AtlasDefaults.parityMatrixV291.firstOrNull { it.feature.contains("Prueba / Diagnóstico") })
        assertTrue(AtlasDefaults.parityMatrixV291.all { it.realPhoneStatus == "Pendiente validar" })
    }
}
