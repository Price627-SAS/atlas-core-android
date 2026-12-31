package com.atlascore.android.core.system

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import com.atlascore.android.core.security.AllowlistExecutor
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.time.Instant
import kotlin.math.abs

enum class BoostBridgeUsed(val label: String) {
    SHIZUKU_UID2000("Shizuku (UID 2000)"),
    ACTIVITY_MANAGER_ONLY("API estándar Android (sin Shizuku)"),
    NONE("Sin permiso de ejecución")
}

enum class BoostProtectionCategory(val labelBeginner: String, val labelAdvanced: String) {
    ATLAS_SELF("Atlas Core", "Propia app Atlas Core"),
    SYSTEM_ESSENTIAL("Funciones esenciales del teléfono", "Núcleo / sistema esencial"),
    LAUNCHER("Pantalla de inicio y gestos", "Launcher predeterminado / instalado (CATEGORY_HOME)"),
    ACCESSIBILITY("Accesibilidad (ej. doble toque para apagar)", "Servicios de accesibilidad habilitados"),
    DEVICE_ADMIN("Administración de pantalla (bloqueo/gestos)", "Device Admin activo"),
    IME_KEYBOARD("Teclado", "Teclado IME predeterminado o habilitado"),
    SHIZUKU_BRIDGE("Permisos de Atlas (Shizuku/Dhizuku)", "Puente Shizuku / Dhizuku"),
    VPN_ACTIVE("Conexión privada / cortafuegos activo", "VPN / VpnService activo o candidato"),
    BANKING("Bancos y pagos", "Banca y finanzas"),
    CALL_ALARM("Llamadas, reloj y alarmas", "Telecomunicaciones / marcador / alarmas"),
    MESSAGING("Mensajería principal", "SMS predeterminado / mensajería protegida"),
    GAME("Juegos", "Juegos (sin inyección)")
}

data class BoostProtectionEntry(
    val packageName: String,
    val label: String,
    val category: BoostProtectionCategory,
    val reasonBeginner: String,
    val reasonAdvanced: String,
    val canOverrideIndividually: Boolean
)

data class BoostProtectionSnapshot(
    val defaultLauncherPackage: String? = null,
    val installedLauncherPackages: Set<String> = emptySet(),
    val enabledAccessibilityPackages: Set<String> = emptySet(),
    val activeDeviceAdminPackages: Set<String> = emptySet(),
    val activeImePackages: Set<String> = emptySet(),
    val activeVpnPackages: Set<String> = emptySet(),
    val vpnCandidatePackages: Set<String> = emptySet(),
    val activeCallOrAlarmPackages: Set<String> = emptySet(),
    val ongoingCallActive: Boolean = false,
    val callStateUnverified: Boolean = false,
    val bankingPackages: Set<String> = emptySet(),
    val messagingPackages: Set<String> = emptySet()
) {
    val hasCriticalGestureOrAccessibility: Boolean
        get() = defaultLauncherPackage != null ||
            installedLauncherPackages.isNotEmpty() ||
            enabledAccessibilityPackages.isNotEmpty() ||
            activeDeviceAdminPackages.isNotEmpty() ||
            activeImePackages.isNotEmpty() ||
            activeVpnPackages.isNotEmpty() ||
            vpnCandidatePackages.isNotEmpty() ||
            ongoingCallActive ||
            callStateUnverified
}

data class CallProtectionStatus(
    val ongoingCallActive: Boolean,
    val callStateUnverified: Boolean
)

data class BoostReadBackStatus(
    val defaultLauncherPackage: String?,
    val defaultLauncherAlive: Boolean?,
    val accessibilityServicesBefore: Set<String>,
    val accessibilityServicesAfter: Set<String>,
    val missingAccessibilityServices: Set<String>,
    val honestSummary: String,
    val accessibilityAliveByPackage: Map<String, Boolean?> = emptyMap(),
    val deadAccessibilityPackages: Set<String> = emptySet()
) {
    val hasServiceLossAlert: Boolean
        get() = defaultLauncherAlive == false ||
            missingAccessibilityServices.isNotEmpty() ||
            deadAccessibilityPackages.isNotEmpty()
}

data class BoostAppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val closed: Boolean,
    val reason: String,
    val protectionCategory: BoostProtectionCategory? = null
)

data class BoostTargetDecision(
    val shouldAttemptStop: Boolean,
    val skipReason: String?,
    val protectionCategory: BoostProtectionCategory? = null,
    val canOverrideIndividually: Boolean = false
)

data class RamBoostReport(
    val level: RamCleanLevel,
    val beforeAvailBytes: Long,
    val afterAvailBytes: Long,
    val totalBytes: Long,
    val reclaimedBytes: Long,
    val closedApps: List<BoostAppEntry>,
    val nonClosableApps: List<BoostAppEntry>,
    val cacheTrimResult: String,
    val bridgeUsed: BoostBridgeUsed,
    val timestampIso: String,
    val blockedByGuardReason: String? = null,
    val doubleConfirmed: Boolean = false,
    val protectedApps: List<BoostAppEntry> = emptyList(),
    val readBack: BoostReadBackStatus? = null,
    val recoveryHint: String? = null
) {
    val summaryLine: String
        get() = when {
            blockedByGuardReason != null -> blockedByGuardReason
            else -> {
                val deltaText = AtlasRamBooster.formatRamDelta(reclaimedBytes)
                val beforeMb = beforeAvailBytes / (1024L * 1024L)
                val afterMb = afterAvailBytes / (1024L * 1024L)
                val protCount = protectedApps.size
                val protText = if (protCount > 0) ", $protCount protegida(s)" else ""
                "Nivel ${level.label} (${bridgeUsed.label}) · RAM libre: $beforeMb MB → $afterMb MB ($deltaText) · " +
                    "${closedApps.size} cerrada(s)$protText, ${nonClosableApps.size} no cerrable(s)."
            }
        }
}

/**
 * Aggressive RAM & cache refresh engine (Suave / Fuerte / Máxima) — v4.4.1.
 * - Measures real RAM via ActivityManager.MemoryInfo before and after (never fabricates freed MB).
 * - Protects launchers (e.g. Nova Launcher), enabled accessibility services (double-tap-to-lock),
 *   Device Admins, active keyboards (IME), Shizuku/Dhizuku, Atlas Core, active VPNs, banking,
 *   calls/alarms, and games across ALL levels — INCLUDING Máxima — unless unlocked individually.
 * - Never fires blind `am kill-all` when critical services (launcher/accessibility/VPN/admin) exist.
 * - Performs real post-boost read-back for default launcher and accessibility services.
 */
object AtlasRamBooster {

    private val packageNameRegex = Regex("""^[a-zA-Z0-9._]+$""")
    private val coreKernelPackages = setOf("android")
    private val unoverridableCorePackages = setOf(
        "android",
        "com.android.systemui",
        "com.android.keychain",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.providers.telephony",
        "com.android.incallui",
        "com.atlascore.android",
        "com.atlascore.android.debug"
    )

    val KNOWN_SHIZUKU_PACKAGES = setOf(
        "moe.shizuku.privileged.api",
        "com.rosan.dhizuku"
    )

    private val bankingKeywordRegex = Regex(
        """(bank|banco|bbva|santander|caixabank|banamex|banorte|hsbc|scotiabank|mercadopago|paypal|wallet|bizum|revolut|azteca|inbursa|banregio|bancoppel|nubank|binance|coinbase|stori|klar)""",
        RegexOption.IGNORE_CASE
    )

    private val messagingKeywordRegex = Regex(
        """(whatsapp|telegram|signal|messenger|messages|mms)""",
        RegexOption.IGNORE_CASE
    )

    private val vpnOwnerRegex = Regex(
        """(?:UnderlyingNetwork|VPN|ownerPkg|mPackage|packageName)\s*[:=]\s*([a-zA-Z0-9._]+\.[a-zA-Z0-9._]+)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Generic recovery guide for ANY launcher or app whose accessibility/gesture service stopped.
     * Specific app names appear strictly as examples for beginners — never as detection conditions.
     */
    val ACCESSIBILITY_RECOVERY_STEPS_BEGINNER: List<String> = listOf(
        "1. Abre Ajustes → Accesibilidad → Apps instaladas (o Servicios instalados) y busca tu pantalla de inicio o app afectada (por ejemplo, Nova Launcher o Bitwarden).",
        "2. Aunque el interruptor aparezca encendido, apágalo y vuélvelo a encender para intentar reactivar el servicio.",
        "3. Abre esa app para que vuelva a cargar sus gestos, autocompletado o bloqueo por doble toque.",
        "4. Revisa Batería → Lanzamiento de apps y déjala en modo manual / «Sin restricciones».",
        "5. Si sigue sin responder (ocurre en algunos MagicOS), reinicia el teléfono: tras el reinicio el servicio vuelve a enlazar."
    )

    // Backward-compatible alias for earlier callers/tests.
    val NOVA_RECOVERY_STEPS_BEGINNER: List<String> = ACCESSIBILITY_RECOVERY_STEPS_BEGINNER

    fun computeRamDeltaBytes(beforeAvailBytes: Long, afterAvailBytes: Long): Long =
        afterAvailBytes - beforeAvailBytes

    fun formatRamDelta(deltaBytes: Long): String = when {
        deltaBytes > 0L -> "+${AtlasStorageCleaner.formatBytes(deltaBytes)} libres"
        deltaBytes == 0L -> "0 B (sin cambio medible)"
        else -> "-${AtlasStorageCleaner.formatBytes(abs(deltaBytes))} (el sistema recargó servicios)"
    }

    fun isSafePackageName(pkg: String): Boolean =
        pkg.length in 3..150 && "." in pkg && packageNameRegex.matches(pkg)

    fun hasKillBackgroundPermission(context: Context): Boolean =
        context.checkSelfPermission(android.Manifest.permission.KILL_BACKGROUND_PROCESSES) == PackageManager.PERMISSION_GRANTED

    fun tryKillBackgroundProcess(context: Context, am: ActivityManager?, pkg: String): Boolean {
        if (am == null) return false
        if (!hasKillBackgroundPermission(context)) return false
        return try {
            am.killBackgroundProcesses(pkg)
            true
        } catch (e: SecurityException) {
            false
        } catch (e: Throwable) {
            false
        }
    }

    /**
     * Pure JVM helper resolving call protection honestly and conservatively:
     * if neither AudioManager confirms a call nor TelecomManager.isInCall can be queried
     * (missing READ_PHONE_STATE or SecurityException), `callStateUnverified` stays true so
     * sensitive call/dialer packages remain protected and cannot be unlocked blindly.
     */
    fun resolveCallProtectionStatus(
        audioCallActive: Boolean,
        telecomInCall: Boolean?
    ): CallProtectionStatus = CallProtectionStatus(
        ongoingCallActive = audioCallActive || (telecomInCall == true),
        callStateUnverified = !audioCallActive && telecomInCall == null
    )

    /**
     * Pure JVM helper to parse Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES (colon-separated components).
     */
    fun parseEnabledAccessibilityPackages(rawSetting: String?): Set<String> {
        if (rawSetting.isNullOrBlank()) return emptySet()
        return rawSetting.split(':')
            .mapNotNull { entry ->
                val trimmed = entry.trim()
                if (trimmed.isEmpty()) return@mapNotNull null
                val pkg = trimmed.substringBefore('/').trim()
                if (pkg.isNotEmpty() && "." in pkg) pkg else null
            }
            .toSet()
    }

    /**
     * Pure JVM helper to parse default/enabled IME package from ComponentName string.
     */
    fun parseImePackage(rawComponent: String?): String? {
        if (rawComponent.isNullOrBlank()) return null
        val pkg = rawComponent.trim().substringBefore('/').trim()
        return if (pkg.isNotEmpty() && "." in pkg) pkg else null
    }

    /**
     * Pure JVM helper to extract active VPN owner package names from `dumpsys connectivity` / `dumpsys vpn`.
     */
    fun parseActiveVpnPackagesFromDumpsys(output: String?): Set<String> {
        if (output.isNullOrBlank()) return emptySet()
        val found = mutableSetOf<String>()
        for (line in output.lineSequence()) {
            val trimmed = line.trim()
            if (!trimmed.contains("vpn", ignoreCase = true) && !trimmed.contains("mPackage", ignoreCase = true) && !trimmed.contains("ownerPkg", ignoreCase = true)) {
                continue
            }
            vpnOwnerRegex.findAll(trimmed).forEach { match ->
                val pkg = match.groupValues[1].trim()
                if (isSafePackageName(pkg) && pkg != "android" && pkg != "com.android.vpndialogs") {
                    found += pkg
                }
            }
        }
        return found
    }

    /**
     * Pure JVM helper extracting packages that have live running services from `dumpsys activity services`.
     */
    fun parseLiveServicePackagesFromDumpsys(output: String?): Set<String> {
        if (output.isNullOrBlank()) return emptySet()
        return RunningServicesInspector.parseDumpsysActivityServices(output).keys
    }

    /**
     * Pure JVM helper building the mandatory separate per-app override warning shown before
     * allowing a user to unlock ANY protected app individually.
     */
    fun buildPerAppOverrideWarning(entry: BoostProtectionEntry): String {
        val roleImpact = when (entry.category) {
            BoostProtectionCategory.LAUNCHER ->
                "Forzar el cierre de tu pantalla de inicio puede detener gestos (como doble toque para apagar) y dejarlos inactivos aunque el interruptor siga encendido."
            BoostProtectionCategory.ACCESSIBILITY ->
                "Forzar el cierre de una app con servicio de accesibilidad habilitado puede dejar el servicio muerto en segundo plano aunque el interruptor siga marcado."
            BoostProtectionCategory.DEVICE_ADMIN ->
                "Forzar el cierre de un administrador de dispositivo activo puede desactivar el bloqueo de pantalla o funciones de seguridad."
            BoostProtectionCategory.IME_KEYBOARD ->
                "Forzar el cierre de tu teclado activo puede impedir escribir temporalmente hasta que el sistema lo recargue."
            BoostProtectionCategory.VPN_ACTIVE ->
                "Forzar el cierre de tu VPN o filtro de red puede dejarte sin conexión o sin protección de red."
            BoostProtectionCategory.CALL_ALARM ->
                "Forzar el cierre de una app de llamadas o alarmas puede cortar una llamada en curso o impedir que suene una alarma."
            BoostProtectionCategory.BANKING ->
                "Forzar el cierre de una app bancaria puede cerrar tu sesión o interrumpir una operación."
            else -> entry.reasonBeginner
        }
        return "$roleImpact Advertencia: en algunos teléfonos (como MagicOS/Android) puede requerir reiniciar el teléfono para recuperar gestos o accesibilidad."
    }

    /**
     * Pure JVM helper to decide whether blind `am kill-all` is safe to execute.
     * On MagicOS/Android, `am kill-all` can kill bound accessibility services, launchers,
     * IMEs, VPNs, or active call helpers, leaving switches visibly ON while services are dead.
     */
    fun shouldSkipBlindKillAll(protectionSnapshot: BoostProtectionSnapshot): Boolean =
        protectionSnapshot.hasCriticalGestureOrAccessibility

    /**
     * Pure JVM-testable confirmation gate: NO Boost level closes any process without
     * explicit user confirmation (and MAXIMA additionally requires double confirmation).
     */
    fun evaluateBoostConfirmationGate(
        level: RamCleanLevel,
        userConfirmed: Boolean,
        doubleConfirmed: Boolean
    ): String? = when {
        level == RamCleanLevel.MAXIMA && (!userConfirmed || !doubleConfirmed) ->
            "El nivel Máxima intenta cerrar todas las apps de usuario y sistema cerrables (manteniendo protegidas las esenciales): requiere doble confirmación explícita."
        !userConfirmed ->
            "Confirmación explícita requerida: no se cerró ningún proceso."
        else -> null
    }

    /**
     * Pure JVM protection evaluation shared by pre-boost preview, confirmation dialogs, and execution.
     */
    fun evaluateProtectedEntry(
        packageName: String,
        label: String = packageName,
        selfPackageName: String = "com.atlascore.android",
        protectionSnapshot: BoostProtectionSnapshot = BoostProtectionSnapshot(),
        level: RamCleanLevel = RamCleanLevel.MAXIMA,
        explicitlyUnlockedProtectedPackages: Set<String> = emptySet()
    ): BoostProtectionEntry? {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return null
        val lower = pkg.lowercase()
        val isCoreLocked = lower == selfPackageName.lowercase() || lower in unoverridableCorePackages
        val isUnlockedByUser = !isCoreLocked && explicitlyUnlockedProtectedPackages.any { it.equals(pkg, ignoreCase = true) }
        if (isUnlockedByUser) return null

        return when {
            lower == selfPackageName.lowercase() || lower == "com.atlascore.android" || lower == "com.atlascore.android.debug" ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.ATLAS_SELF,
                    "Es la propia aplicación Atlas Core.",
                    "Proceso propio (nunca se autocierra).",
                    canOverrideIndividually = false
                )
            lower in coreKernelPackages || lower in setOf("com.android.systemui", "com.android.keychain") ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.SYSTEM_ESSENTIAL,
                    "Mantiene viva la pantalla y los controles del teléfono.",
                    "Núcleo / interfaz vital del sistema operativo.",
                    canOverrideIndividually = false
                )
            lower in setOf("com.android.phone", "com.android.server.telecom", "com.android.providers.telephony", "com.android.incallui") ||
                protectionSnapshot.activeCallOrAlarmPackages.any { it.equals(pkg, ignoreCase = true) } ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.CALL_ALARM,
                    when {
                        protectionSnapshot.ongoingCallActive ->
                            "Hay una llamada o audio de comunicación en curso; se protege el marcador/teléfono."
                        protectionSnapshot.callStateUnverified ->
                            "No se puede comprobar el estado de llamadas sin permiso telefónico; se mantiene protegido por seguridad."
                        else ->
                            "Cuida tus llamadas, marcador y alarmas detectados por rol del sistema."
                    },
                    "Rol Telecom / ACTION_DIAL / InCallService / AlarmClock.",
                    canOverrideIndividually = lower !in unoverridableCorePackages &&
                        !protectionSnapshot.ongoingCallActive &&
                        !protectionSnapshot.callStateUnverified
                )
            lower in KNOWN_SHIZUKU_PACKAGES ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.SHIZUKU_BRIDGE,
                    "Es el permiso que usa Atlas Core para aplicar y deshacer cambios.",
                    "Puente Shizuku/Dhizuku UID 2000 necesario para revertir.",
                    canOverrideIndividually = false
                )
            protectionSnapshot.defaultLauncherPackage?.equals(pkg, ignoreCase = true) == true ||
                protectionSnapshot.installedLauncherPackages.any { it.equals(pkg, ignoreCase = true) } ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.LAUNCHER,
                    "Es tu pantalla de inicio (o un launcher instalado): protege tus gestos y el doble toque para apagar.",
                    "Launcher detectado dinámicamente por intent CATEGORY_HOME.",
                    canOverrideIndividually = true
                )
            protectionSnapshot.enabledAccessibilityPackages.any { it.equals(pkg, ignoreCase = true) } ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.ACCESSIBILITY,
                    "Tiene un servicio de accesibilidad habilitado: cerrarlo puede dejar el interruptor encendido pero el servicio muerto.",
                    "Detectado dinámicamente en ENABLED_ACCESSIBILITY_SERVICES / AccessibilityManager.",
                    canOverrideIndividually = true
                )
            protectionSnapshot.activeDeviceAdminPackages.any { it.equals(pkg, ignoreCase = true) } ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.DEVICE_ADMIN,
                    "Es un administrador de dispositivo activo (permiso para bloquear pantalla o proteger el equipo).",
                    "Detectado dinámicamente en DevicePolicyManager.activeAdmins.",
                    canOverrideIndividually = true
                )
            protectionSnapshot.activeImePackages.any { it.equals(pkg, ignoreCase = true) } ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.IME_KEYBOARD,
                    "Es tu teclado activo para escribir.",
                    "Detectado dinámicamente en DEFAULT_INPUT_METHOD / InputMethodManager.",
                    canOverrideIndividually = true
                )
            protectionSnapshot.activeVpnPackages.any { it.equals(pkg, ignoreCase = true) } ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.VPN_ACTIVE,
                    "Mantiene tu conexión privada o filtro de red activo.",
                    "Servicio VPN activo detectado en red/dumpsys.",
                    canOverrideIndividually = true
                )
            protectionSnapshot.vpnCandidatePackages.any { it.equals(pkg, ignoreCase = true) } ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.VPN_ACTIVE,
                    "Hay una VPN activa y Android no identifica qué app la controla sin Shizuku; se protege por seguridad.",
                    "App con VpnService protegida mientras TRANSPORT_VPN está activo.",
                    canOverrideIndividually = true
                )
            protectionSnapshot.bankingPackages.any { it.equals(pkg, ignoreCase = true) } ||
                (lower in AllowlistExecutor.ESSENTIAL_PROTECTED_PACKAGES && bankingKeywordRegex.containsMatchIn(lower)) ||
                bankingKeywordRegex.containsMatchIn(lower) ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.BANKING,
                    "App de banco o pagos protegida para evitar perder sesiones.",
                    "Paquete financiero/bancario protegido en todos los niveles.",
                    canOverrideIndividually = true
                )
            level != RamCleanLevel.FUERTE && (
                protectionSnapshot.messagingPackages.any { it.equals(pkg, ignoreCase = true) } ||
                    messagingKeywordRegex.containsMatchIn(lower)
                ) ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.MESSAGING,
                    "Mensajería principal o SMS predeterminado protegido para no perder avisos.",
                    "SMS predeterminado / mensajería protegida dinámicamente.",
                    canOverrideIndividually = true
                )
            level == RamCleanLevel.SUAVE && pkg in AtlasRamCleanerGuard.PROTECTED_PACKAGES ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.SYSTEM_ESSENTIAL,
                    "App esencial omitida en nivel Suave.",
                    "Lista de protección básica de nivel Suave.",
                    canOverrideIndividually = true
                )
            else -> null
        }
    }

    /**
     * Pure target classification testable on JVM without Android framework.
     * Backward-compatible defaults preserve earlier callers/tests.
     */
    fun classifyBoostTarget(
        packageName: String,
        isSystem: Boolean,
        isPersistent: Boolean,
        isGame: Boolean,
        selfPackageName: String,
        level: RamCleanLevel,
        includeGamesInMaxima: Boolean = false,
        protectionSnapshot: BoostProtectionSnapshot = BoostProtectionSnapshot(),
        explicitlyUnlockedProtectedPackages: Set<String> = emptySet()
    ): BoostTargetDecision {
        val pkg = packageName.trim()
        if (pkg.isEmpty() || pkg == selfPackageName || pkg == "com.atlascore.android" || pkg == "com.atlascore.android.debug") {
            return BoostTargetDecision(false, "Es la propia aplicación Atlas Core", BoostProtectionCategory.ATLAS_SELF, false)
        }
        if (pkg in coreKernelPackages) {
            return BoostTargetDecision(false, "Núcleo del sistema operativo (no cerrable)", BoostProtectionCategory.SYSTEM_ESSENTIAL, false)
        }
        if (!isSafePackageName(pkg)) {
            return BoostTargetDecision(false, "Nombre de paquete inválido", BoostProtectionCategory.SYSTEM_ESSENTIAL, false)
        }

        // Always protect critical apps across ALL levels (INCLUDING MAXIMA) unless explicitly unlocked per-app.
        val protectedEntry = evaluateProtectedEntry(
            packageName = pkg,
            label = pkg,
            selfPackageName = selfPackageName,
            protectionSnapshot = protectionSnapshot,
            level = level,
            explicitlyUnlockedProtectedPackages = explicitlyUnlockedProtectedPackages
        )
        if (protectedEntry != null) {
            return BoostTargetDecision(
                shouldAttemptStop = false,
                skipReason = "Protegida (${protectedEntry.category.labelBeginner}): ${protectedEntry.reasonBeginner}",
                protectionCategory = protectedEntry.category,
                canOverrideIndividually = protectedEntry.canOverrideIndividually
            )
        }

        if (isGame && !(level == RamCleanLevel.MAXIMA && includeGamesInMaxima)) {
            return BoostTargetDecision(
                false,
                "Juego excluido (nunca se inyecta ni se cierra por defecto)",
                BoostProtectionCategory.GAME,
                canOverrideIndividually = true
            )
        }
        if (isPersistent && level != RamCleanLevel.MAXIMA) {
            return BoostTargetDecision(false, "Proceso persistente del sistema", BoostProtectionCategory.SYSTEM_ESSENTIAL, false)
        }
        if (isSystem && level != RamCleanLevel.MAXIMA) {
            return BoostTargetDecision(
                false,
                "App del sistema (solo se intenta en nivel Máxima)"
            )
        }
        if (level == RamCleanLevel.SUAVE && pkg in AtlasRamCleanerGuard.PROTECTED_PACKAGES) {
            return BoostTargetDecision(false, "App esencial omitida en nivel Suave", BoostProtectionCategory.SYSTEM_ESSENTIAL, true)
        }
        return BoostTargetDecision(true, null)
    }

    /**
     * Pure JVM builder for post-boost honest read-back summary.
     * Distinguishes between the accessibility switch being ON in Settings vs the actual process/service being ALIVE.
     */
    fun buildReadBackStatus(
        defaultLauncherPackage: String?,
        defaultLauncherAlive: Boolean?,
        accessibilityBefore: Set<String>,
        accessibilityAfter: Set<String>,
        accessibilityAliveByPackage: Map<String, Boolean?> = emptyMap()
    ): BoostReadBackStatus {
        val missing = accessibilityBefore.filter { it !in accessibilityAfter }.toSet()
        val deadWhileEnabled = accessibilityBefore.filter { pkg ->
            pkg in accessibilityAfter && accessibilityAliveByPackage[pkg] == false
        }.toSet()
        val verifiedAliveCount = accessibilityBefore.count { pkg ->
            pkg in accessibilityAfter && accessibilityAliveByPackage[pkg] == true
        }
        val unreadableCount = accessibilityBefore.count { pkg ->
            pkg in accessibilityAfter && accessibilityAliveByPackage[pkg] == null
        }

        val parts = mutableListOf<String>()
        if (defaultLauncherPackage != null) {
            val lState = when (defaultLauncherAlive) {
                true -> "activo"
                false -> "no detectado en ejecución (ábrelo o reinicia el teléfono si fallan gestos)"
                null -> "sin lectura de proceso"
            }
            parts += "Launcher ($defaultLauncherPackage): $lState"
        }
        if (accessibilityBefore.isNotEmpty()) {
            when {
                missing.isNotEmpty() || deadWhileEnabled.isNotEmpty() -> {
                    if (missing.isNotEmpty()) {
                        parts += "Alerta de accesibilidad: faltan ${missing.joinToString(", ")}"
                    }
                    if (deadWhileEnabled.isNotEmpty()) {
                        parts += "Alerta: servicio detenido aunque el interruptor siga encendido (${deadWhileEnabled.joinToString(", ")}); puede requerir reiniciar el teléfono"
                    }
                }
                accessibilityAliveByPackage.isEmpty() -> {
                    parts += "Accesibilidad: ${accessibilityAfter.size}/${accessibilityBefore.size} interruptor(es) habilitados (sin lectura de proceso vivo)"
                }
                unreadableCount > 0 && verifiedAliveCount == 0 -> {
                    parts += "Accesibilidad: ${accessibilityAfter.size}/${accessibilityBefore.size} habilitados (sin lectura de proceso vivo; conecta Shizuku para verificar)"
                }
                else -> {
                    val tail = if (unreadableCount > 0) " · $unreadableCount sin lectura" else ""
                    parts += "Accesibilidad: $verifiedAliveCount/${accessibilityBefore.size} servicio(s) verificados vivos$tail"
                }
            }
        } else {
            parts += "Accesibilidad: sin servicios habilitados previos"
        }
        return BoostReadBackStatus(
            defaultLauncherPackage = defaultLauncherPackage,
            defaultLauncherAlive = defaultLauncherAlive,
            accessibilityServicesBefore = accessibilityBefore,
            accessibilityServicesAfter = accessibilityAfter,
            missingAccessibilityServices = missing,
            honestSummary = parts.joinToString(" · "),
            accessibilityAliveByPackage = accessibilityAliveByPackage,
            deadAccessibilityPackages = deadWhileEnabled
        )
    }

    /**
     * Collects real dynamic protections from the Android OS by role, intent, permission, and live state.
     * NEVER relies on a fixed list of third-party launcher, accessibility, IME, VPN, or clock package names.
     */
    suspend fun collectProtectionSnapshot(
        context: Context,
        shizukuAvailable: Boolean = false,
        execShizukuOutput: (suspend (List<String>) -> String?)? = null
    ): BoostProtectionSnapshot {
        val pm = context.packageManager

        // 1. Default launcher & all installed HOME launchers
        val defaultLauncher = runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(homeIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            resolved?.activityInfo?.packageName?.takeIf { it != "android" }
        }.getOrNull()

        val installedLaunchers = runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(homeIntent, 0)
            }
            list.mapNotNull { it.activityInfo?.packageName }.filter { it != "android" }.toSet()
        }.getOrDefault(emptySet())

        // 2. Enabled accessibility services (ALL apps, regardless of vendor or package name)
        val enabledAccessibility = buildSet {
            runCatching {
                val raw = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                addAll(parseEnabledAccessibilityPackages(raw))
            }
            runCatching {
                val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
                val list = am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).orEmpty()
                list.mapNotNullTo(this) { it.resolveInfo?.serviceInfo?.packageName }
            }
        }

        // 3. Active Device Admins
        val activeDeviceAdmins = runCatching {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            dpm?.activeAdmins?.mapNotNull { it.packageName }?.toSet().orEmpty()
        }.getOrDefault(emptySet())

        // 4. Default & enabled IME keyboards
        val activeImes = buildSet {
            runCatching {
                val raw = Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                parseImePackage(raw)?.let { add(it) }
            }
            runCatching {
                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.enabledInputMethodList?.mapNotNullTo(this) { it.packageName }
            }
        }

        // 5. Active VPN & dynamic VpnService candidates when VPN transport is active
        val hasActiveVpn = runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
                ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }.getOrDefault(false)

        val activeVpns = mutableSetOf<String>()
        val vpnCandidates = mutableSetOf<String>()
        if (hasActiveVpn) {
            if (shizukuAvailable && execShizukuOutput != null) {
                val connDump = runCatching { execShizukuOutput(listOf("dumpsys", "connectivity")) }.getOrNull()
                activeVpns += parseActiveVpnPackagesFromDumpsys(connDump)
            }
            val declaredVpnServices = runCatching {
                val vpnIntent = Intent(VpnService.SERVICE_INTERFACE)
                val services = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentServices(vpnIntent, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentServices(vpnIntent, 0)
                }
                services.mapNotNull { it.serviceInfo?.packageName }.filter { it != "android" }.toSet()
            }.getOrDefault(emptySet())
            if (activeVpns.isEmpty()) {
                // Without Shizuku owner identification, protect all VpnService apps honestly while VPN is active.
                vpnCandidates += declaredVpnServices
                activeVpns += context.packageName
            }
        }

        // 6. Dynamic calls, telecom, ongoing call, and alarm apps (explicit permission + SecurityException guard)
        val hasPhoneStatePermission =
            context.checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        val audioCallActive = try {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val audioMode = audio?.mode ?: AudioManager.MODE_NORMAL
            audioMode == AudioManager.MODE_IN_CALL ||
                audioMode == AudioManager.MODE_IN_COMMUNICATION ||
                audioMode == AudioManager.MODE_RINGTONE
        } catch (_: SecurityException) {
            true
        } catch (_: Throwable) {
            false
        }
        val telecomInCall: Boolean? = if (hasPhoneStatePermission) {
            try {
                val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                tm?.isInCall == true
            } catch (_: SecurityException) {
                null
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
        val callProtection = resolveCallProtectionStatus(
            audioCallActive = audioCallActive,
            telecomInCall = telecomInCall
        )

        val callAndAlarmPackages = buildSet {
            try {
                val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                tm?.defaultDialerPackage?.takeIf { it.isNotBlank() }?.let { add(it) }
            } catch (_: SecurityException) {
                // Conservative: ACTION_DIAL / InCallService package queries still populate call packages below.
            } catch (_: Throwable) {
            }
            listOf(Intent.ACTION_DIAL, AlarmClock.ACTION_SET_ALARM, AlarmClock.ACTION_SHOW_ALARMS, AlarmClock.ACTION_DISMISS_ALARM).forEach { action ->
                runCatching {
                    val intent = Intent(action)
                    val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.queryIntentActivities(intent, 0)
                    }
                    list.mapNotNullTo(this) { it.activityInfo?.packageName }.filter { it != "android" }
                }
            }
            runCatching {
                val inCallIntent = Intent("android.telecom.InCallService")
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentServices(inCallIntent, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentServices(inCallIntent, 0)
                }
                list.mapNotNullTo(this) { it.serviceInfo?.packageName }.filter { it != "android" }
            }
        }

        // 7. Dynamic default SMS app (no hardcoded third-party messaging package list)
        val messagingPackages = buildSet {
            runCatching {
                Telephony.Sms.getDefaultSmsPackage(context)?.takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }

        return BoostProtectionSnapshot(
            defaultLauncherPackage = defaultLauncher,
            installedLauncherPackages = installedLaunchers,
            enabledAccessibilityPackages = enabledAccessibility,
            activeDeviceAdminPackages = activeDeviceAdmins,
            activeImePackages = activeImes,
            activeVpnPackages = activeVpns,
            vpnCandidatePackages = vpnCandidates,
            activeCallOrAlarmPackages = callAndAlarmPackages,
            ongoingCallActive = callProtection.ongoingCallActive,
            callStateUnverified = callProtection.callStateUnverified,
            bankingPackages = AllowlistExecutor.ESSENTIAL_PROTECTED_PACKAGES
                .filter { bankingKeywordRegex.containsMatchIn(it) }
                .toSet(),
            messagingPackages = messagingPackages
        )
    }

    private fun readActiveAccessibilityPackages(context: Context): Set<String> = buildSet {
        runCatching {
            val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            val list = am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).orEmpty()
            list.mapNotNullTo(this) { it.resolveInfo?.serviceInfo?.packageName }
        }
        if (isEmpty()) {
            runCatching {
                val raw = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                addAll(parseEnabledAccessibilityPackages(raw))
            }
        }
    }

    private suspend fun isPackageAliveReadBack(
        context: Context,
        pkg: String?,
        shizukuAvailable: Boolean,
        execShizukuOutput: (suspend (List<String>) -> String?)?,
        liveServicePackages: Set<String>? = null
    ): Boolean? {
        if (pkg.isNullOrBlank()) return null
        if (liveServicePackages != null && pkg in liveServicePackages) {
            return true
        }
        if (shizukuAvailable && execShizukuOutput != null) {
            val pidOut = runCatching { execShizukuOutput(listOf("pidof", pkg)) }.getOrNull()
            if (pidOut != null) {
                return pidOut.trim().isNotEmpty()
            }
        }
        return runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return@runCatching null
            val procs = am.runningAppProcesses ?: return@runCatching null
            if (procs.isEmpty()) return@runCatching null
            if (procs.any { it.processName == pkg || it.pkgList?.contains(pkg) == true }) true else null
        }.getOrNull()
    }

    fun readMemoryInfo(context: Context): Triple<Long, Long, Long> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return Triple(0L, 0L, 0L)
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return Triple(info.availMem.coerceAtLeast(0L), info.totalMem.coerceAtLeast(0L), info.threshold)
    }

    private fun isAppGame(appInfo: ApplicationInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo.category == ApplicationInfo.CATEGORY_GAME) {
            return true
        }
        @Suppress("DEPRECATION")
        return (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
    }

    suspend fun executeRealBoost(
        context: Context,
        level: RamCleanLevel,
        doubleConfirmed: Boolean,
        tempCelsius: Float,
        batteryPct: Int,
        charging: Boolean,
        shizukuAvailable: Boolean,
        includeGamesInMaxima: Boolean = false,
        userConfirmed: Boolean = doubleConfirmed,
        explicitlyUnlockedProtectedPackages: Set<String> = emptySet(),
        execShizukuOutput: (suspend (List<String>) -> String?)? = null,
        execShizuku: suspend (List<String>) -> Boolean
    ): RamBoostReport {
        val (beforeAvail, totalMem, _) = readMemoryInfo(context)
        val nowIso = Instant.now().toString()

        val confirmationBlock = evaluateBoostConfirmationGate(level, userConfirmed, doubleConfirmed)
        if (confirmationBlock != null) {
            return RamBoostReport(
                level = level,
                beforeAvailBytes = beforeAvail,
                afterAvailBytes = beforeAvail,
                totalBytes = totalMem,
                reclaimedBytes = 0L,
                closedApps = emptyList(),
                nonClosableApps = emptyList(),
                cacheTrimResult = "No ejecutado",
                bridgeUsed = if (shizukuAvailable) BoostBridgeUsed.SHIZUKU_UID2000 else BoostBridgeUsed.ACTIVITY_MANAGER_ONLY,
                timestampIso = nowIso,
                blockedByGuardReason = confirmationBlock,
                doubleConfirmed = doubleConfirmed
            )
        }

        // In SUAVE/FUERTE respect thermal/battery guards. In MAXIMA the user explicitly decides after double confirmation.
        if (level != RamCleanLevel.MAXIMA) {
            val guard = AtlasRamCleanerGuard.evaluatePlan(
                level = level,
                tempCelsius = tempCelsius,
                batteryPct = batteryPct,
                charging = charging,
                doubleConfirmed = true
            )
            if (!guard.allowed) {
                return RamBoostReport(
                    level = level,
                    beforeAvailBytes = beforeAvail,
                    afterAvailBytes = beforeAvail,
                    totalBytes = totalMem,
                    reclaimedBytes = 0L,
                    closedApps = emptyList(),
                    nonClosableApps = emptyList(),
                    cacheTrimResult = "Omitido por guarda de seguridad",
                    bridgeUsed = if (shizukuAvailable) BoostBridgeUsed.SHIZUKU_UID2000 else BoostBridgeUsed.ACTIVITY_MANAGER_ONLY,
                    timestampIso = nowIso,
                    blockedByGuardReason = guard.blockedReason,
                    doubleConfirmed = doubleConfirmed
                )
            }
        }

        val pm = context.packageManager
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val selfPkg = context.packageName
        val bridge = if (shizukuAvailable) BoostBridgeUsed.SHIZUKU_UID2000 else BoostBridgeUsed.ACTIVITY_MANAGER_ONLY
        val protectionSnapshot = collectProtectionSnapshot(context, shizukuAvailable, execShizukuOutput)
        val accessibilityBefore = readActiveAccessibilityPackages(context)

        val installed = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
        }.getOrDefault(emptyList())

        val closed = mutableListOf<BoostAppEntry>()
        val protectedList = mutableListOf<BoostAppEntry>()
        val nonClosable = mutableListOf<BoostAppEntry>()

        // Limit iteration cleanly so UI never hangs even with 400+ system packages.
        val orderedApps = installed
            .sortedWith(compareBy<ApplicationInfo> { (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0 }.thenBy { it.packageName })
            .take(350)

        for (app in orderedApps) {
            currentCoroutineContext().ensureActive()
            val pkg = app.packageName
            val label = runCatching { pm.getApplicationLabel(app).toString() }.getOrDefault(pkg)
            val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isPersistent = (app.flags and ApplicationInfo.FLAG_PERSISTENT) != 0
            val isGame = isAppGame(app)

            val decision = classifyBoostTarget(
                packageName = pkg,
                isSystem = isSystem,
                isPersistent = isPersistent,
                isGame = isGame,
                selfPackageName = selfPkg,
                level = level,
                includeGamesInMaxima = includeGamesInMaxima,
                protectionSnapshot = protectionSnapshot,
                explicitlyUnlockedProtectedPackages = explicitlyUnlockedProtectedPackages
            )

            if (!decision.shouldAttemptStop) {
                val entry = BoostAppEntry(
                    packageName = pkg,
                    label = label,
                    isSystem = isSystem,
                    closed = false,
                    reason = decision.skipReason ?: "Omitida",
                    protectionCategory = decision.protectionCategory
                )
                if (decision.protectionCategory != null) {
                    protectedList += entry
                } else {
                    nonClosable += entry
                }
                continue
            }

            if (shizukuAvailable && (level == RamCleanLevel.FUERTE || level == RamCleanLevel.MAXIMA)) {
                val forceStopped = runCatching { execShizuku(listOf("am", "force-stop", pkg)) }.getOrDefault(false)
                if (forceStopped) {
                    val note = if (isPersistent) {
                        "Señal de cierre enviada (proceso persistente: Android puede reiniciarlo solo)"
                    } else if (isSystem) {
                        "Cerrada vía Shizuku (app de sistema)"
                    } else {
                        "Cerrada vía Shizuku (force-stop)"
                    }
                    closed += BoostAppEntry(pkg, label, isSystem, closed = true, reason = note)
                } else {
                    nonClosable += BoostAppEntry(
                        pkg,
                        label,
                        isSystem,
                        closed = false,
                        reason = "force-stop rechazado o sin permiso en Shizuku (no se aplicó otro método silencioso)"
                    )
                }
            } else {
                val hasPerm = hasKillBackgroundPermission(context)
                val bgOk = tryKillBackgroundProcess(context, am, pkg)
                if (bgOk && !isSystem) {
                    closed += BoostAppEntry(
                        pkg,
                        label,
                        isSystem,
                        closed = true,
                        reason = "Cierre en segundo plano solicitado (API estándar Android; el kernel decide)"
                    )
                } else {
                    nonClosable += BoostAppEntry(
                        pkg,
                        label,
                        isSystem,
                        closed = false,
                        reason = if (isSystem) {
                            "Sin Shizuku: Android impide cerrar apps de sistema"
                        } else if (!hasPerm) {
                            "Sin permiso KILL_BACKGROUND_PROCESSES en el sistema"
                        } else {
                            "Android/OEM no permitió cerrar esta app (SecurityException o restricción del sistema)"
                        }
                    )
                }
            }
        }

        // System-wide cache trim — NEVER run blind `am kill-all` when critical services (launcher/accessibility/VPN/admin) exist.
        val skipKillAll = shouldSkipBlindKillAll(protectionSnapshot)
        val cacheTrimResult = when {
            shizukuAvailable && level == RamCleanLevel.MAXIMA -> {
                val killAllNote = if (skipKillAll) {
                    "am kill-all omitido (protege launcher y accesibilidad)"
                } else {
                    val killAllOk = runCatching { execShizuku(listOf("am", "kill-all")) }.getOrDefault(false)
                    "am kill-all: ${if (killAllOk) "OK" else "rechazado"}"
                }
                val trimOk = runCatching { execShizuku(listOf("pm", "trim-caches", "512M", "internal")) }.getOrDefault(false)
                "$killAllNote · trim-caches 512M: ${if (trimOk) "OK" else "rechazado"}"
            }
            shizukuAvailable && level == RamCleanLevel.FUERTE -> {
                val killAllNote = if (skipKillAll) {
                    "am kill-all omitido (protege launcher y accesibilidad)"
                } else {
                    val killAllOk = runCatching { execShizuku(listOf("am", "kill-all")) }.getOrDefault(false)
                    "am kill-all: ${if (killAllOk) "OK" else "rechazado"}"
                }
                val trimOk = runCatching { execShizuku(listOf("pm", "trim-caches", "256M", "internal")) }.getOrDefault(false)
                "$killAllNote · trim-caches 256M: ${if (trimOk) "OK" else "rechazado"}"
            }
            shizukuAvailable -> {
                val trimOk = runCatching { execShizuku(listOf("pm", "trim-caches", "128M", "internal")) }.getOrDefault(false)
                "trim-caches 128M: ${if (trimOk) "OK" else "rechazado"}"
            }
            else -> "Sin Shizuku: solo cierre de segundo plano y recolección de memoria propia (cachés ajenas intactas)."
        }

        runCatching { System.gc() }
        delay(600L)
        val (afterAvail, _, _) = readMemoryInfo(context)
        val reclaimed = computeRamDeltaBytes(beforeAvail, afterAvail)

        // Real post-boost read-back: verify live processes/services (not just Settings toggles being ON).
        val accessibilityAfter = readActiveAccessibilityPackages(context)
        val liveServicesDump = if (shizukuAvailable && execShizukuOutput != null) {
            runCatching { execShizukuOutput(listOf("dumpsys", "activity", "services")) }.getOrNull()
        } else null
        val liveServicePackages = liveServicesDump?.let { parseLiveServicePackagesFromDumpsys(it) }

        val launcherAlive = isPackageAliveReadBack(
            context = context,
            pkg = protectionSnapshot.defaultLauncherPackage,
            shizukuAvailable = shizukuAvailable,
            execShizukuOutput = execShizukuOutput,
            liveServicePackages = liveServicePackages
        )
        val accessibilityAliveMap = accessibilityBefore.associateWith { pkg ->
            isPackageAliveReadBack(
                context = context,
                pkg = pkg,
                shizukuAvailable = shizukuAvailable,
                execShizukuOutput = execShizukuOutput,
                liveServicePackages = liveServicePackages
            )
        }
        val readBack = buildReadBackStatus(
            defaultLauncherPackage = protectionSnapshot.defaultLauncherPackage,
            defaultLauncherAlive = launcherAlive,
            accessibilityBefore = accessibilityBefore,
            accessibilityAfter = accessibilityAfter,
            accessibilityAliveByPackage = accessibilityAliveMap
        )
        val recoveryHint = if (readBack.hasServiceLossAlert) {
            "Se detectó una pantalla de inicio o servicio de accesibilidad detenido tras el Boost. Abre Ajustes → Accesibilidad, apaga y vuelve a encender la app afectada; si sigue sin responder, reinicia el teléfono."
        } else null

        return RamBoostReport(
            level = level,
            beforeAvailBytes = beforeAvail,
            afterAvailBytes = afterAvail,
            totalBytes = totalMem,
            reclaimedBytes = reclaimed,
            closedApps = closed,
            nonClosableApps = nonClosable,
            cacheTrimResult = cacheTrimResult,
            bridgeUsed = bridge,
            timestampIso = nowIso,
            doubleConfirmed = doubleConfirmed,
            protectedApps = protectedList,
            readBack = readBack,
            recoveryHint = recoveryHint
        )
    }

    /**
     * Convenience helper for opening Accessibility settings when recovering a launcher gesture service.
     */
    fun openAccessibilitySettings(context: Context): Boolean = runCatching {
        context.startActivity(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    }.getOrDefault(false)

    /**
     * Used by UI to preview which installed apps are currently protected and why BEFORE executing Boost.
     */
    suspend fun previewProtectedApps(
        context: Context,
        level: RamCleanLevel,
        shizukuAvailable: Boolean = false,
        execShizukuOutput: (suspend (List<String>) -> String?)? = null
    ): List<BoostProtectionEntry> {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val snapshot = collectProtectionSnapshot(context, shizukuAvailable, execShizukuOutput)
        val installed = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
        }.getOrDefault(emptyList())

        return installed.mapNotNull { app ->
            val label = runCatching { pm.getApplicationLabel(app).toString() }.getOrDefault(app.packageName)
            evaluateProtectedEntry(
                packageName = app.packageName,
                label = label,
                selfPackageName = selfPkg,
                protectionSnapshot = snapshot,
                level = level,
                explicitlyUnlockedProtectedPackages = emptySet()
            )
        }.sortedWith(compareBy<BoostProtectionEntry> { it.category.ordinal }.thenBy { it.label.lowercase() })
    }
}
