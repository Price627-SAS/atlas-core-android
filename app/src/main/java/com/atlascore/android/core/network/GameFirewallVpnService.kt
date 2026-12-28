package com.atlascore.android.core.network

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.atlascore.android.MainActivity
import com.atlascore.android.R
import java.io.FileInputStream
import java.nio.ByteBuffer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class FirewallProtectionState {
    STOPPED,
    ACTIVE_DUAL_STACK,
    ACTIVE_IPV4_ONLY_LEAK_RISK,
    FAILED
}

data class FirewallRoutePlan(
    val ipv4Address: String,
    val ipv4Prefix: Int,
    val ipv4Route: String,
    val ipv4RoutePrefix: Int,
    val ipv4Dns: String,
    val ipv6Address: String?,
    val ipv6Prefix: Int?,
    val ipv6Route: String?,
    val ipv6RoutePrefix: Int?,
    val ipv6Dns: String?,
    val dualStack: Boolean
)

data class PersistedFirewallConfig(
    val enabled: Boolean,
    val blockedPackages: List<String>,
    val activeGamePackage: String?
)

data class FirewallRuntimeSnapshot(
    val state: FirewallProtectionState = FirewallProtectionState.STOPPED,
    val blockedPackages: List<String> = emptyList(),
    val activeGamePackage: String? = null,
    val dualStackActive: Boolean = false,
    val message: String = "Cortafuegos local desactivado."
) {
    val isRunning: Boolean
        get() = state == FirewallProtectionState.ACTIVE_DUAL_STACK ||
            state == FirewallProtectionState.ACTIVE_IPV4_ONLY_LEAK_RISK
}

enum class FirewallCommandAction {
    START_OR_UPDATE,
    KEEP_CURRENT_IDEMPOTENT,
    STOP_IDEMPOTENT,
    STOP_NO_VALID_CONFIG
}

data class FirewallCommandDecision(
    val action: FirewallCommandAction,
    val effectivePackages: List<String> = emptyList(),
    val effectiveActiveGame: String? = null,
    val sticky: Boolean = false,
    val reason: String = ""
)

/**
 * 100% offline local dual-stack VpnService sinkhole (IPv4 10.0.0.2/32 + IPv6 fd00:0:0:1::2/128).
 * Uses `Builder.addAllowedApplication(pkg)` strictly on user-selected background apps so
 * the active game and critical system services stay outside the tunnel with zero latency impact.
 * Never injects into games and never routes traffic to external servers.
 */
class GameFirewallVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.atlascore.android.vpn.START"
        const val ACTION_STOP = "com.atlascore.android.vpn.STOP"
        const val EXTRA_BLOCKED_PACKAGES = "extra_blocked_packages"
        const val EXTRA_ACTIVE_GAME_PKG = "extra_active_game_pkg"

        private const val CHANNEL_ID = "atlas_firewall_vpn_channel"
        private const val NOTIFICATION_ID = 3002
        private const val PREFS_NAME = "atlas_firewall_vpn_state"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_BLOCKED_PACKAGES = "blocked_packages"
        private const val KEY_ACTIVE_GAME_PKG = "active_game_pkg"

        const val IPV4_ADDRESS = "10.0.0.2"
        const val IPV4_PREFIX = 32
        const val IPV4_ROUTE = "0.0.0.0"
        const val IPV4_ROUTE_PREFIX = 0
        const val IPV4_DNS = "10.0.0.1"

        const val IPV6_ADDRESS = "fd00:0:0:1::2"
        const val IPV6_PREFIX = 128
        const val IPV6_ROUTE = "::"
        const val IPV6_ROUTE_PREFIX = 0
        const val IPV6_DNS = "fd00:0:0:1::1"

        private val packageRegex = Regex("""^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+$""")

        val protectedExclusions: Set<String> = setOf(
            "com.atlascore.android",
            "com.atlascore.android.debug",
            "moe.shizuku.privileged.api",
            "com.android.systemui",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.settings"
        )

        private val _snapshotFlow = MutableStateFlow(FirewallRuntimeSnapshot())
        val snapshotFlow: StateFlow<FirewallRuntimeSnapshot> = _snapshotFlow.asStateFlow()

        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        var currentState: FirewallProtectionState = FirewallProtectionState.STOPPED
            private set

        @Volatile
        var statusMessage: String = "Cortafuegos local desactivado."
            private set

        /**
         * Pure helper: sanitizes, deduplicates, and sorts blocked packages,
         * removing the active game and protected system/Atlas packages.
         */
        fun sanitizeBlockedPackages(
            rawPackages: Iterable<String>,
            activeGamePackage: String?
        ): List<String> {
            val activeClean = activeGamePackage?.trim()?.takeIf { it.isNotEmpty() }
            return rawPackages
                .map { it.trim() }
                .filter { pkg ->
                    pkg.isNotEmpty() &&
                        packageRegex.matches(pkg) &&
                        pkg != activeClean &&
                        pkg !in protectedExclusions
                }
                .distinct()
                .sorted()
        }

        /**
         * Pure helper: builds dual-stack (IPv4 + IPv6) or IPv4-only route plans with matching DNS.
         */
        fun buildRoutePlan(includeIpv6: Boolean): FirewallRoutePlan =
            if (includeIpv6) {
                FirewallRoutePlan(
                    ipv4Address = IPV4_ADDRESS,
                    ipv4Prefix = IPV4_PREFIX,
                    ipv4Route = IPV4_ROUTE,
                    ipv4RoutePrefix = IPV4_ROUTE_PREFIX,
                    ipv4Dns = IPV4_DNS,
                    ipv6Address = IPV6_ADDRESS,
                    ipv6Prefix = IPV6_PREFIX,
                    ipv6Route = IPV6_ROUTE,
                    ipv6RoutePrefix = IPV6_ROUTE_PREFIX,
                    ipv6Dns = IPV6_DNS,
                    dualStack = true
                )
            } else {
                FirewallRoutePlan(
                    ipv4Address = IPV4_ADDRESS,
                    ipv4Prefix = IPV4_PREFIX,
                    ipv4Route = IPV4_ROUTE,
                    ipv4RoutePrefix = IPV4_ROUTE_PREFIX,
                    ipv4Dns = IPV4_DNS,
                    ipv6Address = null,
                    ipv6Prefix = null,
                    ipv6Route = null,
                    ipv6RoutePrefix = null,
                    ipv6Dns = null,
                    dualStack = false
                )
            }

        /**
         * Pure helper: resolves `onStartCommand` transitions including null intent recovery
         * and start/stop idempotency without side effects.
         */
        fun resolveStartCommand(
            intentAction: String?,
            intentHasData: Boolean,
            rawPackages: List<String>,
            activeGamePackage: String?,
            currentlyRunning: Boolean,
            currentPackages: List<String>,
            currentActiveGame: String?,
            persistedConfig: PersistedFirewallConfig?,
            vpnPermissionGranted: Boolean
        ): FirewallCommandDecision {
            if (intentAction == ACTION_STOP) {
                return FirewallCommandDecision(
                    action = FirewallCommandAction.STOP_IDEMPOTENT,
                    sticky = false,
                    reason = "Detención solicitada por el usuario."
                )
            }

            // Null intent (system restart after START_STICKY kill)
            val usePersisted = !intentHasData && intentAction == null
            val targetRaw = if (usePersisted) {
                if (persistedConfig?.enabled == true) persistedConfig.blockedPackages else emptyList()
            } else {
                rawPackages
            }
            val targetGame = if (usePersisted) {
                persistedConfig?.activeGamePackage
            } else {
                activeGamePackage
            }

            if (!vpnPermissionGranted) {
                return FirewallCommandDecision(
                    action = FirewallCommandAction.STOP_NO_VALID_CONFIG,
                    sticky = false,
                    reason = "Permiso VPN no concedido; cortafuegos detenido."
                )
            }

            val safeTargets = sanitizeBlockedPackages(targetRaw, targetGame)
            if (safeTargets.isEmpty()) {
                return FirewallCommandDecision(
                    action = FirewallCommandAction.STOP_NO_VALID_CONFIG,
                    sticky = false,
                    reason = if (usePersisted) {
                        "No había apps guardadas para restaurar tras reinicio."
                    } else {
                        "No hay apps válidas seleccionadas para bloquear."
                    }
                )
            }

            val normalizedCurrent = sanitizeBlockedPackages(currentPackages, currentActiveGame)
            if (currentlyRunning && normalizedCurrent == safeTargets && currentActiveGame == targetGame) {
                return FirewallCommandDecision(
                    action = FirewallCommandAction.KEEP_CURRENT_IDEMPOTENT,
                    effectivePackages = safeTargets,
                    effectiveActiveGame = targetGame,
                    sticky = true,
                    reason = "Cortafuegos ya activo con la misma configuración."
                )
            }

            return FirewallCommandDecision(
                action = FirewallCommandAction.START_OR_UPDATE,
                effectivePackages = safeTargets,
                effectiveActiveGame = targetGame,
                sticky = true,
                reason = if (usePersisted) {
                    "Configuración restaurada tras reinicio del sistema."
                } else {
                    "Iniciando cortafuegos local."
                }
            )
        }

        /**
         * Honest user-facing status copy. Never reports full protection when IPv6 is uncaptured.
         */
        fun honestStatusMessage(
            state: FirewallProtectionState,
            blockedCount: Int,
            isBeginner: Boolean = true
        ): String = when (state) {
            FirewallProtectionState.STOPPED ->
                if (isBeginner) "Cortafuegos desactivado." else "Firewall VPN detenido."
            FirewallProtectionState.ACTIVE_DUAL_STACK ->
                if (isBeginner) {
                    "Bloqueando internet a $blockedCount app(s) (IPv4 e IPv6 cubiertos)."
                } else {
                    "Firewall local dual-stack activo: $blockedCount app(s) en 0.0.0.0/0 y ::/0 con DNS local."
                }
            FirewallProtectionState.ACTIVE_IPV4_ONLY_LEAK_RISK ->
                if (isBeginner) {
                    "Bloqueo parcial en $blockedCount app(s): este equipo no permitió cubrir IPv6 (posible fuga)."
                } else {
                    "Parcial (solo IPv4): $blockedCount app(s). Falló la captura ::/0; riesgo real de fuga IPv6."
                }
            FirewallProtectionState.FAILED ->
                if (isBeginner) {
                    "No se pudo activar el cortafuegos. No hay bloqueo aplicado."
                } else {
                    "Error al establecer el túnel VPN local. Sin filtrado activo."
                }
        }

        private fun publishState(
            state: FirewallProtectionState,
            blockedPackages: List<String>,
            activeGamePackage: String?,
            overrideMessage: String? = null
        ) {
            val running = state == FirewallProtectionState.ACTIVE_DUAL_STACK ||
                state == FirewallProtectionState.ACTIVE_IPV4_ONLY_LEAK_RISK
            val msg = overrideMessage ?: honestStatusMessage(state, blockedPackages.size, isBeginner = true)
            currentState = state
            isRunning = running
            statusMessage = msg
            _snapshotFlow.value = FirewallRuntimeSnapshot(
                state = state,
                blockedPackages = blockedPackages,
                activeGamePackage = activeGamePackage,
                dualStackActive = state == FirewallProtectionState.ACTIVE_DUAL_STACK,
                message = msg
            )
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tunLock = Any()
    private var tunInterface: ParcelFileDescriptor? = null
    private var drainJob: Job? = null
    private var activePackages: List<String> = emptyList()
    private var activeGamePkg: String? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val intentHasData = intent != null && (
            intent.hasExtra(EXTRA_BLOCKED_PACKAGES) || intent.hasExtra(EXTRA_ACTIVE_GAME_PKG)
        )
        val rawTargets = intent?.getStringArrayListExtra(EXTRA_BLOCKED_PACKAGES).orEmpty()
        val intentActiveGame = intent?.getStringExtra(EXTRA_ACTIVE_GAME_PKG)
        val persisted = loadPersistedConfig()
        val vpnPermissionGranted = runCatching { VpnService.prepare(this) == null }.getOrDefault(false)

        val decision = resolveStartCommand(
            intentAction = intent?.action,
            intentHasData = intentHasData,
            rawPackages = rawTargets,
            activeGamePackage = intentActiveGame,
            currentlyRunning = isRunning && tunInterface != null,
            currentPackages = activePackages,
            currentActiveGame = activeGamePkg,
            persistedConfig = persisted,
            vpnPermissionGranted = vpnPermissionGranted
        )

        return when (decision.action) {
            FirewallCommandAction.STOP_IDEMPOTENT -> {
                clearPersistedConfig()
                shutdownVpn(FirewallProtectionState.STOPPED)
                START_NOT_STICKY
            }
            FirewallCommandAction.STOP_NO_VALID_CONFIG -> {
                clearPersistedConfig()
                shutdownVpn(FirewallProtectionState.STOPPED, decision.reason)
                START_NOT_STICKY
            }
            FirewallCommandAction.KEEP_CURRENT_IDEMPOTENT -> {
                runCatching {
                    startForeground(
                        NOTIFICATION_ID,
                        buildNotification(currentState, activePackages.size)
                    )
                }
                START_STICKY
            }
            FirewallCommandAction.START_OR_UPDATE -> {
                // Promote to foreground immediately before establishing TUN to satisfy Android 8+ rules.
                runCatching {
                    startForeground(
                        NOTIFICATION_ID,
                        buildNotification(FirewallProtectionState.ACTIVE_DUAL_STACK, decision.effectivePackages.size)
                    )
                }
                val establishedState = startLocalSinkhole(
                    blockedPackages = decision.effectivePackages,
                    activeGamePackage = decision.effectiveActiveGame
                )
                if (establishedState == FirewallProtectionState.ACTIVE_DUAL_STACK ||
                    establishedState == FirewallProtectionState.ACTIVE_IPV4_ONLY_LEAK_RISK
                ) {
                    savePersistedConfig(decision.effectivePackages, decision.effectiveActiveGame)
                    runCatching {
                        val nm = getSystemService(NotificationManager::class.java)
                        nm?.notify(NOTIFICATION_ID, buildNotification(establishedState, activePackages.size))
                    }
                    START_STICKY
                } else {
                    clearPersistedConfig()
                    shutdownVpn(FirewallProtectionState.FAILED)
                    START_NOT_STICKY
                }
            }
        }
    }

    override fun onRevoke() {
        clearPersistedConfig()
        shutdownVpn(FirewallProtectionState.STOPPED, "Permiso VPN revocado por el sistema; cortafuegos detenido.")
        super.onRevoke()
    }

    override fun onDestroy() {
        shutdownVpn(FirewallProtectionState.STOPPED)
        scope.cancel()
        super.onDestroy()
    }

    private fun startLocalSinkhole(
        blockedPackages: List<String>,
        activeGamePackage: String?
    ): FirewallProtectionState {
        synchronized(tunLock) {
            drainJob?.cancel()
            drainJob = null
            runCatching { tunInterface?.close() }
            tunInterface = null
            activePackages = emptyList()
            activeGamePkg = null
        }

        // First attempt: true dual-stack (IPv4 + IPv6 + matching DNS servers).
        val dualResult = establishWithPlan(buildRoutePlan(includeIpv6 = true), blockedPackages)
        if (dualResult != null) {
            val (pfd, appliedPackages) = dualResult
            bindEstablishedTun(pfd, appliedPackages, activeGamePackage, FirewallProtectionState.ACTIVE_DUAL_STACK)
            return FirewallProtectionState.ACTIVE_DUAL_STACK
        }

        // Honest fallback: only IPv4 could be established — explicitly warn about possible IPv6 leak.
        val ipv4Result = establishWithPlan(buildRoutePlan(includeIpv6 = false), blockedPackages)
        if (ipv4Result != null) {
            val (pfd, appliedPackages) = ipv4Result
            bindEstablishedTun(pfd, appliedPackages, activeGamePackage, FirewallProtectionState.ACTIVE_IPV4_ONLY_LEAK_RISK)
            return FirewallProtectionState.ACTIVE_IPV4_ONLY_LEAK_RISK
        }

        return FirewallProtectionState.FAILED
    }

    private fun establishWithPlan(
        plan: FirewallRoutePlan,
        blockedPackages: List<String>
    ): Pair<ParcelFileDescriptor, List<String>>? {
        return runCatching {
            val builder = Builder()
                .setSession("Atlas Core Firewall Local")
                .setMtu(1500)
                .setBlocking(true)
                .addAddress(plan.ipv4Address, plan.ipv4Prefix)
                .addRoute(plan.ipv4Route, plan.ipv4RoutePrefix)
                .addDnsServer(plan.ipv4Dns)

            if (plan.dualStack && plan.ipv6Address != null && plan.ipv6Prefix != null &&
                plan.ipv6Route != null && plan.ipv6RoutePrefix != null && plan.ipv6Dns != null
            ) {
                builder.addAddress(plan.ipv6Address, plan.ipv6Prefix)
                builder.addRoute(plan.ipv6Route, plan.ipv6RoutePrefix)
                builder.addDnsServer(plan.ipv6Dns)
            }

            val applied = mutableListOf<String>()
            for (pkg in blockedPackages) {
                val added = runCatching {
                    builder.addAllowedApplication(pkg)
                    true
                }.getOrDefault(false)
                if (added) applied.add(pkg)
            }

            if (applied.isEmpty()) return@runCatching null
            val pfd = builder.establish() ?: return@runCatching null
            pfd to applied.toList()
        }.getOrNull()
    }

    private fun bindEstablishedTun(
        pfd: ParcelFileDescriptor,
        appliedPackages: List<String>,
        activeGamePackage: String?,
        state: FirewallProtectionState
    ) {
        synchronized(tunLock) {
            tunInterface = pfd
            activePackages = appliedPackages
            activeGamePkg = activeGamePackage
        }
        publishState(state, appliedPackages, activeGamePackage)

        drainJob = scope.launch {
            runCatching {
                FileInputStream(pfd.fileDescriptor).use { input ->
                    val buffer = ByteBuffer.allocate(32767)
                    while (isActive) {
                        val current = synchronized(tunLock) { tunInterface }
                        if (current == null || current !== pfd) break
                        val len = input.read(buffer.array())
                        if (len < 0) break
                        buffer.clear()
                    }
                }
            }
        }
    }

    private fun shutdownVpn(
        terminalState: FirewallProtectionState,
        overrideMessage: String? = null
    ) {
        synchronized(tunLock) {
            drainJob?.cancel()
            drainJob = null
            runCatching { tunInterface?.close() }
            tunInterface = null
            activePackages = emptyList()
            activeGamePkg = null
        }
        publishState(terminalState, emptyList(), null, overrideMessage)
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        runCatching { stopSelf() }
    }

    private fun savePersistedConfig(blockedPackages: List<String>, activeGamePackage: String?) {
        runCatching {
            getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ENABLED, true)
                .putStringSet(KEY_BLOCKED_PACKAGES, blockedPackages.toSet())
                .putString(KEY_ACTIVE_GAME_PKG, activeGamePackage)
                .apply()
        }
    }

    private fun loadPersistedConfig(): PersistedFirewallConfig? {
        return runCatching {
            val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (!prefs.contains(KEY_ENABLED)) return@runCatching null
            PersistedFirewallConfig(
                enabled = prefs.getBoolean(KEY_ENABLED, false),
                blockedPackages = prefs.getStringSet(KEY_BLOCKED_PACKAGES, emptySet()).orEmpty().toList(),
                activeGamePackage = prefs.getString(KEY_ACTIVE_GAME_PKG, null)
            )
        }.getOrNull()
    }

    private fun clearPersistedConfig() {
        runCatching {
            getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .clear()
                .apply()
        }
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val ch = NotificationChannel(
            CHANNEL_ID,
            "Cortafuegos local",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Bloqueo local de red sin servidores externos para las apps que elegiste."
            setShowBadge(false)
        }
        nm.createNotificationChannel(ch)
    }

    private fun buildNotification(state: FirewallProtectionState, count: Int): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, GameFirewallVpnService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = when (state) {
            FirewallProtectionState.ACTIVE_DUAL_STACK -> "Cortafuegos local activo (IPv4 + IPv6)"
            FirewallProtectionState.ACTIVE_IPV4_ONLY_LEAK_RISK -> "Cortafuegos parcial (posible fuga IPv6)"
            FirewallProtectionState.FAILED -> "Cortafuegos no pudo iniciarse"
            FirewallProtectionState.STOPPED -> "Cortafuegos local detenido"
        }
        val text = honestStatusMessage(state, count, isBeginner = true)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_firewall)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, "Detener", stopIntent)
            .build()
    }
}
