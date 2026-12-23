package com.atlascore.android.core.network

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.atlascore.android.R
import java.io.FileInputStream
import java.nio.ByteBuffer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 100% offline local VpnService sinkhole (`10.0.0.2/32`).
 * Uses `Builder.addAllowedApplication(pkg)` strictly on user-selected background apps so
 * the active game and critical system services bypass the TUN interface with zero latency impact.
 */
class GameFirewallVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.atlascore.android.vpn.START"
        const val ACTION_STOP = "com.atlascore.android.vpn.STOP"
        const val EXTRA_BLOCKED_PACKAGES = "extra_blocked_packages"
        const val EXTRA_ACTIVE_GAME_PKG = "extra_active_game_pkg"

        private const val CHANNEL_ID = "atlas_firewall_vpn_channel"
        private const val NOTIFICATION_ID = 3002

        @Volatile
        var isRunning: Boolean = false
            private set

        private val protectedExclusions = setOf(
            "com.atlascore.android",
            "com.atlascore.android.debug",
            "moe.shizuku.privileged.api",
            "com.android.systemui",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.settings"
        )
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tunInterface: ParcelFileDescriptor? = null
    private var drainJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            shutdownVpn()
            return START_NOT_STICKY
        }

        val activeGame = intent?.getStringExtra(EXTRA_ACTIVE_GAME_PKG)
        val rawTargets = intent?.getStringArrayListExtra(EXTRA_BLOCKED_PACKAGES).orEmpty()
        val safeBlocked = rawTargets
            .map { it.trim() }
            .filter { it.isNotEmpty() && "." in it && it != activeGame && it !in protectedExclusions }
            .distinct()

        if (safeBlocked.isEmpty()) {
            shutdownVpn()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification(safeBlocked.size))
        startLocalSinkhole(safeBlocked)
        return START_STICKY
    }

    override fun onRevoke() {
        shutdownVpn()
        super.onRevoke()
    }

    override fun onDestroy() {
        shutdownVpn()
        scope.cancel()
        super.onDestroy()
    }

    private fun startLocalSinkhole(blockedPackages: List<String>) {
        drainJob?.cancel()
        runCatching { tunInterface?.close() }
        tunInterface = null

        val builder = Builder()
            .setSession("Atlas Core Firewall Local")
            .setMtu(1500)
            .addAddress("10.0.0.2", 32)
            .addRoute("0.0.0.0", 0)

        var addedCount = 0
        for (pkg in blockedPackages) {
            val added = runCatching {
                builder.addAllowedApplication(pkg)
                true
            }.getOrDefault(false)
            if (added) addedCount++
        }

        if (addedCount == 0) {
            shutdownVpn()
            return
        }

        val pfd = runCatching { builder.establish() }.getOrNull()
        if (pfd == null) {
            shutdownVpn()
            return
        }
        tunInterface = pfd
        isRunning = true

        drainJob = scope.launch {
            val input = FileInputStream(pfd.fileDescriptor)
            val buffer = ByteBuffer.allocate(32767)
            runCatching {
                while (isActive && tunInterface != null) {
                    val len = input.read(buffer.array())
                    if (len < 0) break
                    buffer.clear()
                }
            }
        }
    }

    private fun shutdownVpn() {
        isRunning = false
        drainJob?.cancel()
        drainJob = null
        runCatching { tunInterface?.close() }
        tunInterface = null
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun createChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(
            CHANNEL_ID,
            "Firewall Local VPN",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Contención local sin root para apps secundarias durante partidas."
            setShowBadge(false)
        }
        nm.createNotificationChannel(ch)
    }

    private fun buildNotification(count: Int): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Firewall VPN local activo")
            .setContentText("Aislando tráfico de $count apps secundarias (100% offline)")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }
}
