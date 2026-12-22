package com.atlascore.android.core.security

import com.atlascore.android.core.model.AllowlistRule
import com.atlascore.android.core.model.BlacklistEntry
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

data class ValidationOutcome(
    val allowed: Boolean,
    val reason: String,
    val matchedRule: AllowlistRule? = null
)

data class CommandExecutionResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val timedOut: Boolean = false
)

class AllowlistExecutor(
    private val timeoutSeconds: Long = 10L
) {
    private val injectionRegex = Regex("""[;&|`$<>\\!\n\r]""")

    private val allowedAnimValues = setOf("0.1", "0.2", "0.5", "1.0")
    private val allowedBinaryValues = setOf("0", "1")
    private val allowedBuckets = setOf("active", "working_set", "frequent", "rare", "restricted")

    fun hasInjectionCharacters(raw: String): Boolean = injectionRegex.containsMatchIn(raw)

    fun validate(
        command: String,
        allowlist: List<AllowlistRule>,
        blacklist: List<BlacklistEntry>
    ): ValidationOutcome {
        val clean = command.trim()
        if (clean.isEmpty()) {
            return ValidationOutcome(false, "Comando vacío.")
        }
        if (hasInjectionCharacters(clean)) {
            return ValidationOutcome(
                false,
                "Rechazado por AllowlistExecutor: metacaracteres de inyección detectados."
            )
        }

        val lower = clean.lowercase()
        val blocked = blacklist.firstOrNull { entry ->
            entry.protected && lower.contains(entry.target.lowercase())
        }
        if (blocked != null) {
            return ValidationOutcome(
                false,
                "Protegido por Lista Negra: ${blocked.target} (${blocked.reason})."
            )
        }

        val rule = allowlist.firstOrNull { r ->
            if (!r.enabled) return@firstOrNull false
            val fullPrefix = "${r.prefix.trim()} ${r.subcommand.trim()}".trim()
            clean == fullPrefix || clean.startsWith("$fullPrefix ")
        } ?: return ValidationOutcome(
            false,
            "Comando fuera de la Lista Blanca activa o regla desactivada."
        )

        val paramCheck = validateParameters(rule, clean)
        if (!paramCheck.first) {
            return ValidationOutcome(false, paramCheck.second)
        }

        return ValidationOutcome(
            allowed = true,
            reason = "Autorizado por ${rule.id} (${rule.risk}).",
            matchedRule = rule
        )
    }

    private fun validateParameters(rule: AllowlistRule, clean: String): Pair<Boolean, String> {
        val prefix = "${rule.prefix.trim()} ${rule.subcommand.trim()}".trim()
        val rest = clean.removePrefix(prefix).trim()
        return when (rule.id) {
            "wl.anim_window", "wl.anim_transition", "wl.anim_animator" -> {
                if (rest in allowedAnimValues) true to "" else false to "Valor de animación inválido: $rest"
            }
            "wl.wifi_throttle" -> {
                if (rest in allowedBinaryValues) true to "" else false to "Valor binario inválido: $rest"
            }
            "wl.standby_bucket" -> {
                val parts = rest.split(Regex("\\s+"))
                if (parts.size == 2 && parts[1] in allowedBuckets) true to ""
                else false to "Standby bucket inválido: $rest"
            }
            "wl.fstrim" -> {
                if (rest.isEmpty()) true to "" else false to "sm fstrim no acepta argumentos."
            }
            else -> true to ""
        }
    }

    /**
     * Bounded-timeout runner with concurrent stdout/stderr drainage.
     * Note: executed only after validate() succeeds and only when a real UID 2000 bridge is available.
     */
    suspend fun runValidatedShell(argv: List<String>): CommandExecutionResult = withContext(Dispatchers.IO) {
        val process = ProcessBuilder(argv).start()
        val outDeferred = async {
            BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
        }
        val errDeferred = async {
            BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
        }
        val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            return@withContext CommandExecutionResult(-1, "", "Tiempo límite agotado (${timeoutSeconds}s).", timedOut = true)
        }
        CommandExecutionResult(
            exitCode = process.exitValue(),
            stdout = outDeferred.await().trim(),
            stderr = errDeferred.await().trim()
        )
    }
}
