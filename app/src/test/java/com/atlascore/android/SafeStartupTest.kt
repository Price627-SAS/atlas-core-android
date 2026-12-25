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

    @Test
    fun diagnosticSanitizerSanitizeStripsControlCharsRedactsSecretsAndPreservesJsonAndUrls() {
        val raw = "{\"pkg\":\"com.example\",\"err\":\"ok\u0000\u0007\u001B\",\"key\":\"AIzaSyAbCdEfGhIjKlMnOpQrStUv\",\"url\":\"https://api.example.com/v1?key=secret999&lang=es\",\"cite\":\"https://example.org/info\",\"hdr\":\"x-goog-api-key: secretHdrVal\",\"tok\":\"Bearer abcdef1234567890\",\"mail\":\"user@example.com\",\"dns\":\"priv.example.net\"}"
        val sanitized = DiagnosticSanitizer.sanitize(raw, privateDnsHost = "priv.example.net")

        assertFalse(sanitized.contains('\u0000'))
        assertFalse(sanitized.contains('\u0007'))
        assertFalse(sanitized.contains('\u001B'))
        assertFalse(sanitized.contains("AIzaSyAbCdEfGhIjKlMnOpQrStUv"))
        assertFalse(sanitized.contains("secret999"))
        assertFalse(sanitized.contains("secretHdrVal"))
        assertFalse(sanitized.contains("abcdef1234567890"))
        assertFalse(sanitized.contains("user@example.com"))
        assertFalse(sanitized.contains("priv.example.net"))

        assertTrue(sanitized.startsWith("{\"pkg\":\"com.example\",\"err\":\"ok\""))
        assertTrue(sanitized.endsWith("[DNS_PRIVADO_REDACTADO]\"}"))
        assertTrue(sanitized.contains("\"url\":\"https://api.example.com/v1?key=[API_KEY_REDACTADA]&lang=es\""))
        assertTrue(sanitized.contains("\"cite\":\"https://example.org/info\""))
        assertTrue(sanitized.contains("\"hdr\":\"x-goog-api-key: [API_KEY_REDACTADA]\""))
        assertTrue(sanitized.contains("\"tok\":\"Bearer [API_KEY_REDACTADA]\""))
        assertTrue(sanitized.contains("\"mail\":\"[CORREO_REDACTADO]\""))
    }
}
