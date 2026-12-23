package com.atlascore.android.core.network

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat

data class WifiLockAcquireResult(
    val acquired: Boolean,
    val held: Boolean,
    val reason: String
)

/**
 * Acquires and cleanly releases [WifiManager.WIFI_MODE_FULL_LOW_LATENCY] (API 29+)
 * during active multiplayer gaming sessions to reduce packet jitter without root.
 */
class NetworkLatencyController(context: Context) {

    private val appContext = context.applicationContext
    private val lockMonitor = Any()
    private var activeWifiLock: WifiManager.WifiLock? = null

    val isHeld: Boolean
        get() = synchronized(lockMonitor) {
            activeWifiLock?.isHeld == true
        }

    fun isWifiActive(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    @Suppress("DEPRECATION")
    fun acquireIfWifi(): WifiLockAcquireResult = synchronized(lockMonitor) {
        if (activeWifiLock?.isHeld == true) {
            return@synchronized WifiLockAcquireResult(
                acquired = true,
                held = true,
                reason = "WifiLock de baja latencia ya activo."
            )
        }
        val hasWifiPerm = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_WIFI_STATE
        ) == PackageManager.PERMISSION_GRANTED
        val hasWakePerm = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.WAKE_LOCK
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasWifiPerm || !hasWakePerm) {
            return@synchronized WifiLockAcquireResult(
                acquired = false,
                held = false,
                reason = "Permisos ACCESS_WIFI_STATE / WAKE_LOCK no concedidos."
            )
        }
        if (!isWifiActive()) {
            return@synchronized WifiLockAcquireResult(
                acquired = false,
                held = false,
                reason = "Sin transporte Wi-Fi activo (WifiLock omitido)."
            )
        }
        val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return@synchronized WifiLockAcquireResult(
                acquired = false,
                held = false,
                reason = "WifiManager no disponible."
            )

        return@synchronized runCatching {
            val lock = wifiManager.createWifiLock(
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY,
                "AtlasCore:ApexLowLatency"
            )
            lock.setReferenceCounted(false)
            lock.acquire()
            activeWifiLock = lock
            val heldNow = lock.isHeld
            WifiLockAcquireResult(
                acquired = heldNow,
                held = heldNow,
                reason = if (heldNow) "WifiLock WIFI_MODE_FULL_LOW_LATENCY adquirido." else "El sistema no retuvo WifiLock."
            )
        }.getOrElse { err ->
            activeWifiLock = null
            WifiLockAcquireResult(
                acquired = false,
                held = false,
                reason = "No se pudo adquirir WifiLock: ${err.message ?: err.javaClass.simpleName}"
            )
        }
    }

    fun release(): Boolean = synchronized(lockMonitor) {
        val lock = activeWifiLock ?: return@synchronized false
        val released = runCatching {
            if (lock.isHeld) {
                lock.release()
            }
            true
        }.getOrDefault(false)
        activeWifiLock = null
        released
    }

    companion object {
        /**
         * Pure transition helper verified by JVM unit tests without hardware WifiManager.
         */
        fun evaluateTransition(
            wifiConnected: Boolean,
            alreadyHeld: Boolean,
            requestAcquire: Boolean
        ): WifiLockAcquireResult {
            if (!requestAcquire) {
                return WifiLockAcquireResult(
                    acquired = false,
                    held = false,
                    reason = if (alreadyHeld) "WifiLock liberado al salir de la sesión." else "WifiLock inactivo."
                )
            }
            if (!wifiConnected) {
                return WifiLockAcquireResult(false, false, "Sin Wi-Fi activo.")
            }
            return WifiLockAcquireResult(true, true, "WifiLock WIFI_MODE_FULL_LOW_LATENCY activo.")
        }
    }
}
