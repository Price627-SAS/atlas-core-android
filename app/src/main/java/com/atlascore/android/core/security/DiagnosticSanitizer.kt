package com.atlascore.android.core.security

/**
 * Pure JVM sanitizer for diagnostic logs and crash reports.
 * Always redacts personal DNS hostnames, emails, and API key patterns before export or display.
 */
object DiagnosticSanitizer {
    private val emailRegex = Regex("""[\w.\-+]+@[\w.\-]+\.\w+""")
    private val googleKeyRegex = Regex("""AIza[0-9A-Za-z\-_]{12,}""")
    private val skKeyRegex = Regex("""sk-[0-9A-Za-z\-_]{12,}""")
    private val gskKeyRegex = Regex("""gsk_[0-9A-Za-z\-_]{12,}""")

    fun redact(raw: String, privateDnsHost: String? = null): String {
        var out = raw
        val dns = privateDnsHost?.trim().orEmpty()
        if (dns.isNotEmpty() &&
            !dns.startsWith("No ") &&
            !dns.startsWith("Sin ") &&
            !dns.startsWith("Automático")
        ) {
            out = out.replace(dns, "[DNS_PRIVADO_REDACTADO]", ignoreCase = true)
        }
        out = emailRegex.replace(out, "[CORREO_REDACTADO]")
        out = googleKeyRegex.replace(out, "[API_KEY_REDACTADA]")
        out = skKeyRegex.replace(out, "[API_KEY_REDACTADA]")
        out = gskKeyRegex.replace(out, "[API_KEY_REDACTADA]")
        return out
    }
}
