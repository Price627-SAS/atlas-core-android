package com.atlascore.android.core.security

/**
 * Pure JVM sanitizer for diagnostic logs, UI displays, and crash reports.
 * Always redacts personal DNS hostnames, emails, headers, paths in Beginner mode, and API keys.
 */
object DiagnosticSanitizer {
    private val emailRegex = Regex("""[\w.\-+]+@[\w.\-]+\.\w+""")
    private val googleKeyRegex = Regex("""AIza[0-9A-Za-z\-_]{12,}""")
    private val skKeyRegex = Regex("""sk-[0-9A-Za-z\-_]{12,}""")
    private val gskKeyRegex = Regex("""gsk_[0-9A-Za-z\-_]{12,}""")
    private val bearerRegex = Regex("""Bearer\s+[A-Za-z0-9\-_.~+/=]{10,}""", RegexOption.IGNORE_CASE)
    private val xGoogKeyHeaderRegex = Regex("""(x-goog-api-key\s*[:=]\s*)([^\s,;"'}\]]+)""", RegexOption.IGNORE_CASE)
    private val queryKeyRegex = Regex("""([?&]key=)([^&\s"'}\]]+)""", RegexOption.IGNORE_CASE)
    private val unsafeControlCharsRegex = Regex("""[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]""")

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

    /**
     * Converts raw Android file paths into friendly beginner labels so Principiante mode never exposes
     * raw `/storage/emulated/0/...` or `/data/user/0/...` paths.
     */
    fun redactFilePath(rawPath: String, isBeginner: Boolean): String {
        if (!isBeginner) return rawPath
        val normalized = rawPath.replace('\\', '/')
        val lower = normalized.lowercase()
        return when {
            lower.contains("/android/data/") -> {
                val pkg = normalized.substringAfter("/Android/data/", "").substringBefore('/')
                    .ifBlank { normalized.substringAfter("/android/data/", "").substringBefore('/') }
                if (pkg.isNotBlank()) "Carpeta de datos de app ($pkg)" else "Carpeta de datos de apps"
            }
            lower.contains("/android/obb/") -> {
                val pkg = normalized.substringAfter("/Android/obb/", "").substringBefore('/')
                    .ifBlank { normalized.substringAfter("/android/obb/", "").substringBefore('/') }
                if (pkg.isNotBlank()) "Archivos adicionales de juego ($pkg)" else "Archivos adicionales de apps"
            }
            lower.contains("/download") -> "Carpeta Descargas"
            lower.contains("/dcim") || lower.contains("/pictures") -> "Galería y fotos"
            lower.contains("/movies") -> "Videos"
            lower.contains("/music") -> "Música y audios"
            lower.contains("/documents") -> "Documentos"
            lower.contains("/whatsapp") || lower.contains("/telegram") -> "Mensajería (protegida)"
            lower.contains("/cache") || lower.contains("/code_cache") -> "Caché temporal"
            lower.contains("/atlas_trash_vault") -> "Papelera reversible de Atlas"
            lower.startsWith("content://") -> "Carpeta autorizada por ti"
            else -> "Almacenamiento del teléfono"
        }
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
        out = bearerRegex.replace(out, "Bearer [API_KEY_REDACTADA]")
        out = xGoogKeyHeaderRegex.replace(out) { m -> "${m.groupValues[1]}[API_KEY_REDACTADA]" }
        out = queryKeyRegex.replace(out) { m -> "${m.groupValues[1]}[API_KEY_REDACTADA]" }
        return out
    }

    /**
     * Shared sanitizer for AI payloads, tool arguments, error details, and audit entries.
     * Strips unsafe control characters (preserving tabs/newlines) and redacts secrets,
     * emails, headers, and custom DNS hostnames without breaking JSON punctuation or URLs.
     */
    fun sanitize(raw: String, privateDnsHost: String? = null): String {
        val cleaned = unsafeControlCharsRegex.replace(raw, "")
        return redact(cleaned, privateDnsHost)
    }
}
