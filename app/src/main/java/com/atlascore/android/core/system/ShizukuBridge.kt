package com.atlascore.android.core.system

import android.content.pm.PackageManager
import com.atlascore.android.core.security.CommandExecutionResult
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.lang.reflect.InvocationTargetException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

data class ShizukuStatus(
    val binderAlive: Boolean = false,
    val permissionGranted: Boolean = false,
    val shizukuVersion: Int = -1,
    val uid: Int = -1,
    val shouldShowRationale: Boolean = false,
    val error: String? = null
)

/**
 * Real Shizuku API 13.x integration.
 * Registers listeners safely, requests API_V23 authorization on demand, and runs
 * AllowlistExecutor-validated commands via Shizuku.newProcess (invoked via reflection
 * because newProcess is private in dev.rikka.shizuku:api 13.1.5) with automatic
 * /system/bin fallback and full exitCode/stdout/stderr capture.
 * Always degrades cleanly to READ_ONLY_NO_SHIZUKU if unavailable.
 */
class ShizukuBridge {

    companion object {
        const val REQUEST_CODE_SHIZUKU = 2000

        private val SYSTEM_BIN_CANDIDATES = setOf(
            "settings", "am", "cmd", "sm", "wm", "pm", "dumpsys", "logcat", "device_config"
        )
    }

    private var onChangeCallback: (() -> Unit)? = null

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        onChangeCallback?.invoke()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        onChangeCallback?.invoke()
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == REQUEST_CODE_SHIZUKU && grantResult == PackageManager.PERMISSION_GRANTED) {
            onChangeCallback?.invoke()
        } else {
            onChangeCallback?.invoke()
        }
    }

    fun registerListeners(onChanged: () -> Unit) {
        onChangeCallback = onChanged
        runCatching { Shizuku.addBinderReceivedListenerSticky(binderReceivedListener) }
        runCatching { Shizuku.addBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.addRequestPermissionResultListener(permissionResultListener) }
    }

    fun unregisterListeners() {
        runCatching { Shizuku.removeBinderReceivedListener(binderReceivedListener) }
        runCatching { Shizuku.removeBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionResultListener) }
        onChangeCallback = null
    }

    fun queryStatus(): ShizukuStatus {
        return try {
            val alive = Shizuku.pingBinder()
            if (!alive) {
                return ShizukuStatus(binderAlive = false, permissionGranted = false)
            }
            if (Shizuku.isPreV11()) {
                return ShizukuStatus(
                    binderAlive = true,
                    permissionGranted = false,
                    error = "Versión de Shizuku anterior a v11 no soportada."
                )
            }
            val granted = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            val version = runCatching { Shizuku.getVersion() }.getOrDefault(-1)
            val uid = if (granted) runCatching { Shizuku.getUid() }.getOrDefault(-1) else -1
            val rationale = if (!granted) {
                runCatching { Shizuku.shouldShowRequestPermissionRationale() }.getOrDefault(false)
            } else false
            ShizukuStatus(
                binderAlive = true,
                permissionGranted = granted,
                shizukuVersion = version,
                uid = uid,
                shouldShowRationale = rationale
            )
        } catch (t: Throwable) {
            ShizukuStatus(
                binderAlive = false,
                permissionGranted = false,
                error = "${t.javaClass.simpleName}: ${t.message ?: "Error al consultar Shizuku"}"
            )
        }
    }

    fun requestAuthorization(): Boolean {
        return try {
            if (!Shizuku.pingBinder() || Shizuku.isPreV11()) return false
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return true
            Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Executes an already allowlist-validated argv command under Shizuku UID 2000
     * with bounded timeout, concurrent stdout/stderr draining, and /system/bin fallback.
     */
    suspend fun executeValidatedCommand(
        argv: List<String>,
        timeoutSeconds: Long = 10L
    ): CommandExecutionResult = withContext(Dispatchers.IO) {
        if (argv.isEmpty()) {
            return@withContext CommandExecutionResult(-1, "", "Comando vacío.")
        }
        val status = queryStatus()
        if (!status.binderAlive || !status.permissionGranted) {
            return@withContext CommandExecutionResult(
                exitCode = -1,
                stdout = "",
                stderr = "Shizuku no está conectado o autorizado (binder=${status.binderAlive}, granted=${status.permissionGranted}).",
                commandLine = argv.joinToString(" ")
            )
        }

        val firstAttempt = invokeNewProcess(argv, timeoutSeconds)
        val cmdName = argv.first()
        val needsFallbackPath =
            !cmdName.startsWith("/") &&
                cmdName in SYSTEM_BIN_CANDIDATES &&
                firstAttempt.exitCode != 0 &&
                !firstAttempt.timedOut &&
                (firstAttempt.stderr.contains("No such file", ignoreCase = true) ||
                    firstAttempt.stderr.contains("not found", ignoreCase = true) ||
                    firstAttempt.stderr.contains("IOException", ignoreCase = true) ||
                    firstAttempt.stderr.contains("Permission denied", ignoreCase = true))

        if (needsFallbackPath) {
            val absArgv = listOf("/system/bin/$cmdName") + argv.drop(1)
            val secondAttempt = invokeNewProcess(absArgv, timeoutSeconds)
            if (secondAttempt.exitCode == 0) {
                return@withContext secondAttempt
            }
            return@withContext secondAttempt.copy(
                stderr = "${secondAttempt.stderr} | fallback_from=\"${firstAttempt.stderr}\"".trim()
            )
        }
        firstAttempt
    }

    private suspend fun invokeNewProcess(
        argv: List<String>,
        timeoutSeconds: Long
    ): CommandExecutionResult = withContext(Dispatchers.IO) {
        val usedPath = argv.firstOrNull().orEmpty()
        val cmdLine = argv.joinToString(" ")
        try {
            val newProcessMethod = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }

            val process = newProcessMethod.invoke(
                null,
                argv.toTypedArray(),
                null,
                null
            ) as Process

            val outDeferred = async {
                runCatching {
                    BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
                }.getOrDefault("")
            }
            val errDeferred = async {
                runCatching {
                    BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
                }.getOrDefault("")
            }

            val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                runCatching { process.destroyForcibly() }
                return@withContext CommandExecutionResult(
                    exitCode = -1,
                    stdout = outDeferred.await().trim(),
                    stderr = "Tiempo límite agotado (${timeoutSeconds}s).",
                    timedOut = true,
                    usedPath = usedPath,
                    commandLine = cmdLine
                )
            }

            CommandExecutionResult(
                exitCode = process.exitValue(),
                stdout = outDeferred.await().trim(),
                stderr = errDeferred.await().trim(),
                usedPath = usedPath,
                commandLine = cmdLine
            )
        } catch (ite: InvocationTargetException) {
            val cause = ite.targetException ?: ite
            CommandExecutionResult(
                exitCode = -1,
                stdout = "",
                stderr = "${cause.javaClass.simpleName}: ${cause.message ?: "InvocationTargetException en Shizuku.newProcess"}",
                usedPath = usedPath,
                commandLine = cmdLine
            )
        } catch (io: IOException) {
            CommandExecutionResult(
                exitCode = -1,
                stdout = "",
                stderr = "IOException: ${io.message ?: "Fallo al iniciar proceso"}",
                usedPath = usedPath,
                commandLine = cmdLine
            )
        } catch (t: Throwable) {
            CommandExecutionResult(
                exitCode = -1,
                stdout = "",
                stderr = "${t.javaClass.simpleName}: ${t.message ?: "Error en Shizuku.newProcess"}",
                usedPath = usedPath,
                commandLine = cmdLine
            )
        }
    }
}
