package com.atlascore.android.core.system

import com.atlascore.android.core.model.OemSettingEntry

/**
 * Discovers OEM-specific hidden settings across `system`, `secure`, and `global` namespaces
 * via an existing ShizukuBridge instance (read-only `settings list <namespace>`).
 */
object OemSettingsScanner {

    val DEFAULT_KEYWORDS = listOf(
        "game",
        "touch",
        "refresh",
        "gpu",
        "thermal",
        "fps",
        "charge",
        "pass_through"
    )

    private val allowedNamespaces = setOf("system", "secure", "global")
    private val keyRegex = Regex("""^[a-zA-Z0-9._-]+$""")

    fun filterOemSettings(
        rawOutput: String,
        namespace: String,
        query: String = "",
        keywords: List<String> = DEFAULT_KEYWORDS
    ): List<OemSettingEntry> {
        val safeNs = namespace.lowercase().takeIf { it in allowedNamespaces } ?: "global"
        val normalizedQuery = query.trim().lowercase()
        val lowerKeywords = keywords.map { it.lowercase() }

        return rawOutput
            .lineSequence()
            .map { it.trim() }
            .filter { "=" in it }
            .mapNotNull { line ->
                val idx = line.indexOf('=')
                if (idx <= 0) return@mapNotNull null
                val key = line.substring(0, idx).trim()
                val value = line.substring(idx + 1).trim()
                if (!keyRegex.matches(key)) return@mapNotNull null
                val lowerKey = key.lowercase()
                val matched = lowerKeywords.firstOrNull { kw -> kw in lowerKey }
                if (normalizedQuery.isNotEmpty()) {
                    if (normalizedQuery !in lowerKey && normalizedQuery !in value.lowercase()) {
                        return@mapNotNull null
                    }
                } else if (matched == null) {
                    return@mapNotNull null
                }
                OemSettingEntry(
                    namespace = safeNs,
                    key = key,
                    value = value,
                    matchedKeyword = matched ?: normalizedQuery
                )
            }
            .sortedBy { it.key.lowercase() }
            .toList()
    }

    fun buildReversibleTweakCommand(entry: OemSettingEntry, newValue: String): String {
        val safeNs = entry.namespace.lowercase().takeIf { it in allowedNamespaces } ?: "global"
        val safeKey = entry.key.trim()
        val safeVal = newValue.trim()
        return "settings put $safeNs $safeKey $safeVal"
    }

    suspend fun scanAllNamespaces(
        bridge: ShizukuBridge,
        query: String = ""
    ): List<OemSettingEntry> {
        val results = mutableListOf<OemSettingEntry>()
        for (ns in allowedNamespaces) {
            val res = bridge.executeViaUserServiceOrShell(listOf("settings", "list", ns), timeoutSeconds = 10L)
            if (res.exitCode == 0 && res.stdout.isNotBlank()) {
                results += filterOemSettings(res.stdout, namespace = ns, query = query)
            }
        }
        return results.distinctBy { "${it.namespace}:${it.key}" }.sortedBy { "${it.namespace}:${it.key}" }
    }
}
