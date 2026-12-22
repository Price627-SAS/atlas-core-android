package com.atlascore.android.core.system

import com.atlascore.android.core.security.CommandExecutionResult
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Hardened process executor built specifically to eliminate
 * `IllegalArgumentException: process hasn't exited` and pipe deadlocks on
 * ShizukuRemoteProcess (Android 10-17) as well as standard JVM Processes.
 *
 * Strategy:
 * 1. Two dedicated daemon threads drain stdout/stderr concurrently into bounded buffers.
 * 2. One dedicated waiter daemon thread calls blocking `process.waitFor()`.
 * 3. Calling thread joins waiter up to `timeoutMs`.
 * 4. If timeout expires, destroys process forcibly, drains briefly, and marks `timedOut=true`.
 * 5. Never calls `exitValue()` before `waitFor()` completes; includes a safe retry guard
 *    against OEM/Shizuku quirks throwing IllegalArgumentException / IllegalThreadStateException.
 */
object ProcessRunner {

    private const val DEFAULT_MAX_OUTPUT_BYTES = 65_536
    private const val STREAM_JOIN_GRACE_MS = 1_500L
    private const val DESTROY_JOIN_GRACE_MS = 500L
    private const val EXIT_RETRY_WINDOW_MS = 500L
    private const val EXIT_RETRY_STEP_MS = 25L

    fun executeProcess(
        process: Process,
        timeoutMs: Long,
        usedPath: String = "",
        commandLine: String = "",
        maxOutputBytes: Int = DEFAULT_MAX_OUTPUT_BYTES
    ): CommandExecutionResult {
        val outBuf = BoundedTextCollector(maxOutputBytes)
        val errBuf = BoundedTextCollector(maxOutputBytes)

        val outThread = Thread({
            drainStream(process.inputStream, outBuf)
        }, "atlas-proc-out").apply {
            isDaemon = true
            start()
        }

        val errThread = Thread({
            drainStream(process.errorStream, errBuf)
        }, "atlas-proc-err").apply {
            isDaemon = true
            start()
        }

        val exitCodeRef = AtomicInteger(Int.MIN_VALUE)
        val waiterErrorRef = AtomicReference<Throwable?>(null)

        val waiterThread = Thread({
            try {
                val code = process.waitFor()
                exitCodeRef.set(code)
            } catch (t: Throwable) {
                waiterErrorRef.set(t)
            }
        }, "atlas-proc-wait").apply {
            isDaemon = true
            start()
        }

        val safeTimeoutMs = timeoutMs.coerceAtLeast(100L)
        val finishedInTime = try {
            waiterThread.join(safeTimeoutMs)
            !waiterThread.isAlive
        } catch (ie: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        }

        if (!finishedInTime) {
            runCatching { process.destroyForcibly() }
                .onFailure { runCatching { process.destroy() } }
            runCatching { waiterThread.join(DESTROY_JOIN_GRACE_MS) }
            waiterThread.interrupt()
            runCatching { outThread.join(DESTROY_JOIN_GRACE_MS) }
            runCatching { errThread.join(DESTROY_JOIN_GRACE_MS) }
            return CommandExecutionResult(
                exitCode = -1,
                stdout = outBuf.toUtf8Trimmed(),
                stderr = buildString {
                    val existing = errBuf.toUtf8Trimmed()
                    if (existing.isNotEmpty()) append(existing).append(" | ")
                    append("Tiempo límite agotado (${safeTimeoutMs / 1000.0}s).")
                },
                timedOut = true,
                usedPath = usedPath,
                commandLine = commandLine
            )
        }

        // Process signaled completion via waitFor(); allow streams to flush completely.
        runCatching { outThread.join(STREAM_JOIN_GRACE_MS) }
        runCatching { errThread.join(STREAM_JOIN_GRACE_MS) }

        val waiterError = waiterErrorRef.get()
        val resolvedExitCode: Int
        val extraErr: String?

        if (waiterError == null && exitCodeRef.get() != Int.MIN_VALUE) {
            resolvedExitCode = exitCodeRef.get()
            extraErr = null
        } else {
            val safeResult = resolveExitValueWithRetry(process)
            resolvedExitCode = safeResult.first
            extraErr = safeResult.second ?: waiterError?.let {
                "${it.javaClass.simpleName}: ${it.message ?: "waitFor falló"}"
            }
        }

        val stdout = outBuf.toUtf8Trimmed()
        val rawStderr = errBuf.toUtf8Trimmed()
        val finalStderr = when {
            extraErr.isNullOrBlank() -> rawStderr
            rawStderr.isBlank() -> extraErr
            else -> "$rawStderr | $extraErr"
        }

        return CommandExecutionResult(
            exitCode = resolvedExitCode,
            stdout = stdout,
            stderr = finalStderr,
            timedOut = false,
            usedPath = usedPath,
            commandLine = commandLine
        )
    }

    private fun resolveExitValueWithRetry(process: Process): Pair<Int, String?> {
        val deadline = System.currentTimeMillis() + EXIT_RETRY_WINDOW_MS
        var lastError: Throwable? = null
        while (true) {
            try {
                return process.exitValue() to null
            } catch (t: Throwable) {
                val isNotExitedQuirk =
                    t is IllegalThreadStateException ||
                        (t is IllegalArgumentException &&
                            (t.message?.contains("hasn't exited", ignoreCase = true) == true ||
                                t.message?.contains("not exited", ignoreCase = true) == true))
                lastError = t
                if (!isNotExitedQuirk || System.currentTimeMillis() >= deadline) {
                    return -1 to "${t.javaClass.simpleName}: ${t.message ?: "No se pudo leer exitValue"}"
                }
                try {
                    Thread.sleep(EXIT_RETRY_STEP_MS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return -1 to "Interrumpido esperando exitValue: ${lastError.message}"
                }
            }
        }
    }

    private fun drainStream(stream: InputStream?, collector: BoundedTextCollector) {
        if (stream == null) return
        runCatching {
            val buffer = ByteArray(4096)
            stream.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    collector.append(buffer, read)
                }
            }
        }
    }

    private class BoundedTextCollector(private val maxBytes: Int) {
        private val lock = Any()
        private val out = ByteArrayOutputStream()
        private var truncated = false

        fun append(data: ByteArray, length: Int) {
            synchronized(lock) {
                val remaining = maxBytes - out.size()
                if (remaining > 0) {
                    val toWrite = minOf(remaining, length)
                    out.write(data, 0, toWrite)
                    if (toWrite < length) truncated = true
                } else {
                    truncated = true
                }
            }
        }

        fun toUtf8Trimmed(): String {
            synchronized(lock) {
                val text = String(out.toByteArray(), StandardCharsets.UTF_8).trim()
                return if (truncated && text.isNotEmpty()) "$text [truncado]" else text
            }
        }
    }
}
