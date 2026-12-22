package com.atlascore.android

import com.atlascore.android.core.security.DiagnosticSanitizer
import com.atlascore.android.core.system.ShizukuStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeStartupTest {
    @Test
    fun diagnosticSanitizerRedactsPrivateDnsAndSecrets() {
        val raw = "PrivateDNS=mi-dns.ejemplo.net user=persona@correo.com key=AIzaSyAbCdEfGhIjKlMnOpQrStUv"
        val redacted = DiagnosticSanitizer.redact(raw, privateDnsHost = "mi-dns.ejemplo.net")

        assertFalse(redacted.contains("mi-dns.ejemplo.net"))
        assertFalse(redacted.contains("persona@correo.com"))
        assertFalse(redacted.contains("AIzaSyAbCdEfGhIjKlMnOpQrStUv"))
        assertTrue(redacted.contains("[DNS_PRIVADO_REDACTADO]"))
        assertTrue(redacted.contains("[CORREO_REDACTADO]"))
        assertTrue(redacted.contains("[API_KEY_REDACTADA]"))
    }

    @Test
    fun shizukuStatusDefaultsSafelyToNoBinderWithoutCrash() {
        val status = ShizukuStatus()
        assertFalse(status.binderAlive)
        assertFalse(status.permissionGranted)
    }

    @Test
    fun diagnosticSanitizerKeepsSystemReadOnlyLabels() {
        val raw = "PrivateDNS=No configurado"
        val redacted = DiagnosticSanitizer.redact(raw, privateDnsHost = "No configurado")
        assertTrue(redacted.contains("No configurado"))
    }
}
