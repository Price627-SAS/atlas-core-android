package com.atlascore.android.core.system

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.atlascore.android.IAtlasShellService
import com.atlascore.android.core.security.CommandExecutionResult
import java.io.IOException
import java.lang.reflect.InvocationTargetException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

data class ShizukuStatus(
    val binderAlive: Boolean = false,
    val permissionGranted: Boolean = false,
    val shizukuVersion: Int = -1,
    val uid: Int = -1,
    val shouldShowRationale: Boolean = false,
    val userServiceBound: Boolean = false,
    val error: String? = null
)

/**
 * Real Shizuku API 13.x integration + AIDL UserService (`AtlasShellUserService`).
 * Uses ProcessRunner with dedicated daemon stdout/stderr threads and blocking waitFor()
 * to avoid `IllegalArgumentException: process hasn't exited` on ShizukuRemoteProcess
 * across Android 10-17.
 */
class ShizukuBridge {

    companion object {
        const val REQUEST_CODE_SHIZUKU = 2000

        private val SYSTEM_BIN_CANDIDATES = setOf(
            "settings", "am", "cmd", "sm", "wm", "pm", "dumpsys", "logcat", "device_config", "getprop", "svc", "pkill", "pidof"
        )
    }

    private var onChangeCallback: (() -> Unit)? = null

    @Volatile
    private var shellService: IAtlasShellService? = null

    @Volatile
    private var boundArgs: Shizuku.UserServiceArgs? = null

    @Volatile
    private var boundContext: Context? = null

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            shellService = IAtlasShellService.Stub.asInterface(service)
            onChangeCallback?.invoke()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            shellService = null
            onChangeCallback?.invoke()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        boundContext?.let { ctx -> bindShellUserService(ctx) }
        onChangeCallback?.invoke()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        shellService = null
        onChangeCallback?.invoke()
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        if (grantResult == PackageManager.PERMISSION_GRANTED) {
            boundContext?.let { ctx -> bindShellUserService(ctx) }
        }
        onChangeCallback?.invoke()
    }

    fun registerListeners(onChanged: () -> Unit) {
        onChangeCallback = onChanged
        runCatching { Shizuku.addBinderReceivedListenerSticky(binderReceivedListener) }
        runCatching { Shizuku.addBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.addRequestPermissionResultListener(permissionResultListener) }
    }

    fun unregisterListeners() {
        boundContext?.let { unbindShellUserService(it) }
        runCatching { Shizuku.removeBinderReceivedListener(binderReceivedListener) }
        runCatching { Shizuku.removeBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionResultListener) }
        onChangeCallback = null
    }

    fun isUserServiceBound(): Boolean =
        shellService?.asBinder()?.isBinderAlive == true

    fun bindShellUserService(context: Context): Boolean {
        boundContext = context.applicationContext
        return runCatching {
            val status = queryStatus()
            if (!status.binderAlive || !status.permissionGranted || status.shizukuVersion < 11) {
                return false
            }
            if (isUserServiceBound()) return true
            val args = Shizuku.UserServiceArgs(
                ComponentName(context.packageName, AtlasShellUserService::class.java.name)
            )
                .daemon(false)
                .processNameSuffix("atlas_shell")
                .debuggable(false)
                .version(3000)
            boundArgs = args
            Shizuku.bindUserService(args, userServiceConnection)
            true
        }.getOrDefault(false)
    }

    fun unbindShellUserService(context: Context) {
        runCatching {
            val args = boundArgs ?: Shizuku.UserServiceArgs(
                ComponentName(context.packageName, AtlasShellUserService::class.java.name)
            )
            Shizuku.unbindUserService(args, userServiceConnection, true)
        }
        shellService = null
    }

    fun queryStatus(): ShizukuStatus {
        return try {
            val alive = Shizuku.pingBinder()
            if (!alive) {
                return ShizukuStatus(binderAlive = false, permissionGranted = false, userServiceBound = false)
            }
            if (Shizuku.isPreV11()) {
                return ShizukuStatus(
                    binderAlive = true,
                    permissionGranted = false,
                    userServiceBound = false,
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
                shouldShowRationale = rationale,
                userServiceBound = isUserServiceBound()
            )
        } catch (t: Throwable) {
            ShizukuStatus(
                binderAlive = false,
                permissionGranted = false,
                userServiceBound = false,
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
     * Picks an appropriate bounded timeout for known long-running Android shell commands.
     */
    fun recommendedTimeoutSeconds(argv: List<String>, defaultSeconds: Long = 15L): Long {
        val joined = argv.joinToString(" ")
        return when {
            joined.startsWith("cmd package bg-dexopt-job") || joined.startsWith("/system/bin/cmd package bg-dexopt-job") -> 90L
            joined.startsWith("cmd package compile") || joined.startsWith("/system/bin/cmd package compile") -> 60L
            joined.startsWith("sm fstrim") || joined.startsWith("/system/bin/sm fstrim") -> 45L
            joined.startsWith("dumpsys") || joined.startsWith("/system/bin/dumpsys") -> 25L
            else -> defaultSeconds
        }
    }

    suspend fun executeViaUserServiceOrShell(
        argv: List<String>,
        timeoutSeconds: Long = recommendedTimeoutSeconds(argv)
    ): CommandExecutionResult = withContext(Dispatchers.IO) {
        if (argv.isEmpty()) {
            return@withContext CommandExecutionResult(-1, "", "Comando vacío.")
        }
        val service = shellService
        val cmdLine = argv.joinToString(" ")
        if (service != null && service.asBinder().isBinderAlive && timeoutSeconds <= 20L) {
            val userServiceResult = runCatching {
                val raw = service.execAllowlisted(cmdLine).orEmpty()
                parseUserServiceResponse(raw, cmdLine)
            }.getOrNull()
            if (userServiceResult != null && userServiceResult.exitCode == 0) {
                return@withContext userServiceResult
            }
        }
        executeValidatedCommand(argv, timeoutSeconds)
    }

    private fun parseUserServiceResponse(raw: String, cmdLine: String): CommandExecutionResult? {
        if (!raw.startsWith("OK|exit=")) return null
        val exitMarker = "OK|exit="
        val outMarker = "|out="
        val errMarker = "|err="
        val outIdx = raw.indexOf(outMarker)
        val errIdx = raw.indexOf(errMarker)
        if (outIdx <= exitMarker.length || errIdx <= outIdx) return null
        val exitCode = raw.substring(exitMarker.length, outIdx).toIntOrNull() ?: return null
        val stdout = raw.substring(outIdx + outMarker.length, errIdx)
        val stderr = raw.substring(errIdx + errMarker.length)
        return CommandExecutionResult(
            exitCode = exitCode,
            stdout = stdout,
            stderr = stderr,
            usedPath = "aidl:AtlasShellUserService",
            commandLine = cmdLine
        )
    }

    suspend fun executeValidatedCommand(
        argv: List<String>,
        timeoutSeconds: Long = recommendedTimeoutSeconds(argv)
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
                    firstAttempt.stderr.contains("Cannot run program", ignoreCase = true))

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

    private fun invokeNewProcess(
        argv: List<String>,
        timeoutSeconds: Long
    ): CommandExecutionResult {
        val usedPath = argv.firstOrNull().orEmpty()
        val cmdLine = argv.joinToString(" ")
        return try {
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

            ProcessRunner.executeProcess(
                process = process,
                timeoutMs = timeoutSeconds * 1_000L,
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
