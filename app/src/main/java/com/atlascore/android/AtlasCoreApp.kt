package com.atlascore.android

import android.app.Application
import com.atlascore.android.core.security.DiagnosticSanitizer
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.Instant

class AtlasCoreApp : Application() {
    override fun onCreate() {
        super.onCreate()
        installSafeCrashRecorder()
    }

    private fun installSafeCrashRecorder() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val sanitized = DiagnosticSanitizer.redact(
                    "Timestamp: ${Instant.now()}\nThread: ${thread.name}\n$sw"
                )
                File(filesDir, "last_crash.log").writeText(sanitized.take(8000), Charsets.UTF_8)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }
}
