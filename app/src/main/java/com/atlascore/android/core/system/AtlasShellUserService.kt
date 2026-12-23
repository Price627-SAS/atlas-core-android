package com.atlascore.android.core.system

import androidx.annotation.Keep
import com.atlascore.android.IAtlasShellService
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.security.AllowlistExecutor
import kotlin.system.exitProcess

/**
 * Shizuku UserService running with shell UID 2000 privileges over Binder AIDL.
 * Every command is re-validated by [AllowlistExecutor] before spawning a process.
 */
@Keep
class AtlasShellUserService : IAtlasShellService.Stub() {

    private val allowlistExecutor = AllowlistExecutor()
    private val whitespaceRegex = Regex("""\s+""")

    override fun execAllowlisted(command: String?): String {
        val raw = command?.trim().orEmpty()
        if (raw.isEmpty()) {
            return "ERR|exit=-1|Comando vacío."
        }
        val validation = allowlistExecutor.validate(
            command = raw,
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist
        )
        if (!validation.allowed) {
            return "DENIED|exit=-1|${validation.reason}"
        }
        val tokens = validation.normalizedCommand.split(whitespaceRegex)
        if (tokens.isEmpty()) {
            return "ERR|exit=-1|Tokens vacíos."
        }
        return try {
            val timeoutMs = if (validation.normalizedCommand.startsWith("cmd package compile ")) 60_000L else 15_000L
            val process = ProcessBuilder(tokens).start()
            val result = ProcessRunner.executeProcess(
                process = process,
                timeoutMs = timeoutMs,
                usedPath = tokens.first(),
                commandLine = validation.normalizedCommand
            )
            "OK|exit=${result.exitCode}|out=${result.stdout}|err=${result.stderr}"
        } catch (t: Throwable) {
            "ERR|exit=-1|${t.javaClass.simpleName}: ${t.message ?: "Error UserService"}"
        }
    }

    override fun destroy() {
        exitProcess(0)
    }
}
