package com.atlascore.android

import android.os.StrictMode

/**
 * Debug-only StrictMode helper for catching accidental main-thread disk/network calls
 * during local audits. Compiled only in the `debug` source set — zero release footprint.
 */
object DebugStrictModeInitializer {
    fun enable() {
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .penaltyLog()
                .build()
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectActivityLeaks()
                .detectLeakedClosableObjects()
                .penaltyLog()
                .build()
        )
    }
}
