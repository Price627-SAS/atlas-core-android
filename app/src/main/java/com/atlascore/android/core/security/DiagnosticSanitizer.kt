package com.atlascore.android.core.security

/**
 * Pure JVM sanitizer for diagnostic logs, UI displays, and crash reports.
 * Always redacts personal DNS hostnames, emails, and API key patterns by default.
 */
object DiagnosticSanitizer {
    private val emailRegex = Regex("""[\w.\-+]+@[\w.\-]+\.\w+""")
    private val googleKeyRegex = Regex("""AIza[0-9A-Za-z\-_]{12,}""")
    private val skKeyRegex = Regex("""sk-[0-9A-Za-z\-_]{12,}""")
    private val gskKeyRegex = Regex("""gsk_[0-9A-Za-z\-_]{12,}""")

    const val REDACTED_DNS_LABEL = "[DNS_PRIVADO_REDACTADO]"

    fun isSystemDnsLabel(value: String?): Boolean {
        val dns = value?.trim().orEmpty()
        return dns.isEmpty() ||
            dns.startsWith("No ") ||
            dns.startsWith("Sin ") ||
            dns.startsWith("Solo lectura") ||
            dns.startsWith("Automático") ||
            dns.startsWith("Desactivado") ||
            dns == REDACTED_DNS_LABEL
    }

    /**
     * Masks custom private DNS hostnames by default in UI and exports.
     */
    fun maskPrivateDnsHost(privateDnsHost: String?): String {
        val dns = privateDnsHost?.trim().orEmpty()
        if (dns.isEmpty()) return "No configurado"
        return if (isSystemDnsLabel(dns)) dns else REDACTED_DNS_LABEL
    }

    fun redact(raw: String, privateDnsHost: String? = null): String {
        var out = raw
        val dns = privateDnsHost?.trim().orEmpty()
        if (!isSystemDnsLabel(dns)) {
            out = out.replace(dns, REDACTED_DNS_LABEL, ignoreCase = true)
        }
        out = emailRegex.replace(out, "[CORREO_REDACTADO]")
        out = googleKeyRegex.replace(out, "[API_KEY_REDACTADA]")
        out = skKeyRegex.replace(out, "[API_KEY_REDACTADA]")
        out = gskKeyRegex.replace(out, "[API_KEY_REDACTADA]")
        return out
    }
}
