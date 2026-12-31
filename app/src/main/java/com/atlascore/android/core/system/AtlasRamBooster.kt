package com.atlascore.android.core.system

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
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
    LAUNCHER("Pantalla de inicio y gestos", "Launcher predeterminado / alternativo"),
    ACCESSIBILITY("Accesibilidad (ej. doble toque para apagar)", "Servicios de accesibilidad activos"),
    DEVICE_ADMIN("Administración de pantalla (bloqueo/gestos)", "Device Admin activo"),
    IME_KEYBOARD("Teclado", "Teclado IME activo"),
    SHIZUKU_BRIDGE("Permisos de Atlas (Shizuku/Dhizuku)", "Puente Shizuku / Dhizuku"),
    VPN_ACTIVE("Conexión privada / cortafuegos activo", "VPN / filtro de red activo"),
    BANKING("Bancos y pagos", "Banca y finanzas"),
    CALL_ALARM("Llamadas, reloj y alarmas", "Telecomunicaciones / alarmas"),
    MESSAGING("Mensajería principal", "Mensajería protegida"),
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
    val activeCallOrAlarmPackages: Set<String> = emptySet(),
    val bankingPackages: Set<String> = emptySet(),
    val messagingPackages: Set<String> = emptySet()
) {
    val hasCriticalGestureOrAccessibility: Boolean
        get() = defaultLauncherPackage != null ||
            installedLauncherPackages.isNotEmpty() ||
            enabledAccessibilityPackages.isNotEmpty() ||
            activeDeviceAdminPackages.isNotEmpty() ||
            activeVpnPackages.isNotEmpty()
}

data class BoostReadBackStatus(
    val defaultLauncherPackage: String?,
    val defaultLauncherAlive: Boolean?,
    val accessibilityServicesBefore: Set<String>,
    val accessibilityServicesAfter: Set<String>,
    val missingAccessibilityServices: Set<String>,
    val honestSummary: String
)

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
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.providers.telephony",
        "com.android.incallui",
        "com.atlascore.android",
        "com.atlascore.android.debug"
    )

    val KNOWN_LAUNCHER_PACKAGES = setOf(
        "com.teslacoilsw.launcher",
        "com.teslacoilsw.launcherclientproxy",
        "ch.deletescape.lawnchair.plah",
        "app.lawnchair",
        "bitpit.launcher",
        "ginlemon.flowerfree",
        "ginlemon.flowerpro",
        "com.actionlauncher.playstore",
        "com.anddoes.launcher",
        "com.microsoft.launcher",
        "com.sec.android.app.launcher",
        "com.google.android.apps.nexuslauncher",
        "com.hihonor.android.launcher",
        "com.huawei.android.launcher",
        "com.miui.home",
        "com.oppo.launcher",
        "com.oneplus.launcher",
        "net.oneplus.launcher"
    )

    val KNOWN_CLOCK_AND_CALL_PACKAGES = setOf(
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.incallui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.hihonor.contacts",
        "com.huawei.contacts",
        "com.samsung.android.dialer",
        "com.android.deskclock",
        "com.google.android.deskclock",
        "com.hihonor.deskclock",
        "com.huawei.deskclock",
        "com.sec.android.app.clockpackage",
        "com.android.providers.telephony"
    )

    val KNOWN_SHIZUKU_PACKAGES = setOf(
        "moe.shizuku.privileged.api",
        "com.rosan.dhizuku"
    )

    val KNOWN_MESSAGING_PACKAGES = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "org.telegram.plus",
        "org.thoughtcrime.securesms",
        "com.facebook.orca",
        "com.discord",
        "com.slack",
        "com.microsoft.teams",
        "com.viber.voip",
        "jp.naver.line.android"
    )

    private val bankingKeywordRegex = Regex(
        """(bank|banco|bbva|santander|caixabank|banamex|banorte|hsbc|scotiabank|mercadopago|paypal|wallet|bizum|revolut|azteca|inbursa|banregio|bancoppel|nubank|binance|coinbase|stori|klar)""",
        RegexOption.IGNORE_CASE
    )

    private val messagingKeywordRegex = Regex(
        """(whatsapp|telegram|signal|messenger|messages|mms)""",
        RegexOption.IGNORE_CASE
    )

    val NOVA_RECOVERY_STEPS_BEGINNER: List<String> = listOf(
        "1. Abre Ajustes → Accesibilidad → Apps instaladas (o Servicios instalados) → Nova Launcher.",
        "2. Aunque ya aparezca encendido, apágalo y vuélvelo a encender para que MagicOS reinicie el servicio.",
        "3. Abre Nova Launcher para que vuelva a cargar tus gestos (como doble toque para apagar pantalla).",
        "4. Revisa Batería → Lanzamiento de apps → Nova Launcher en modo manual / «Sin restricciones».",
        "5. Si usas bloqueo por administrador de dispositivo, comprueba Seguridad → Administración del dispositivo."
    )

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
     * Pure JVM helper to decide whether blind `am kill-all` is safe to execute.
     * On MagicOS/Android, `am kill-all` can kill bound accessibility services (e.g. Nova double-tap-to-lock)
     * and launcher helpers, leaving the switch visibly ON while the service is dead.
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
            lower in KNOWN_CALL_AND_CALL_PACKAGES_LOWER || protectionSnapshot.activeCallOrAlarmPackages.any { it.equals(pkg, ignoreCase = true) } ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.CALL_ALARM,
                    "Cuida tus llamadas, reloj y alarmas.",
                    "Telecomunicaciones o reloj/alarma protegidos.",
                    canOverrideIndividually = lower !in unoverridableCorePackages
                )
            lower in KNOWN_SHIZUKU_PACKAGES ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.SHIZUKU_BRIDGE,
                    "Es el permiso que usa Atlas Core para aplicar y deshacer cambios.",
                    "Puente Shizuku/Dhizuku UID 2000 necesario para revertir.",
                    canOverrideIndividually = false
                )
            protectionSnapshot.defaultLauncherPackage?.equals(pkg, ignoreCase = true) == true ||
                protectionSnapshot.installedLauncherPackages.any { it.equals(pkg, ignoreCase = true) } ||
                lower in KNOWN_LAUNCHER_PACKAGES ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.LAUNCHER,
                    "Protege tu pantalla de inicio y gestos (como doble toque para apagar pantalla).",
                    "Launcher activo/instalado: cerrarlo rompe gestos y accesos en MagicOS.",
                    canOverrideIndividually = true
                )
            protectionSnapshot.enabledAccessibilityPackages.any { it.equals(pkg, ignoreCase = true) } ||
                lower == "com.google.android.marvin.talkback" ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.ACCESSIBILITY,
                    "Tiene un servicio de accesibilidad activo (por ejemplo, doble toque para bloquear o lectura de pantalla).",
                    "Servicio de accesibilidad habilitado: cerrarlo deja el interruptor activo pero el servicio muerto.",
                    canOverrideIndividually = true
                )
            protectionSnapshot.activeDeviceAdminPackages.any { it.equals(pkg, ignoreCase = true) } ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.DEVICE_ADMIN,
                    "Tiene permiso para bloquear pantalla o proteger el teléfono.",
                    "Administrador de dispositivo activo (DevicePolicyManager).",
                    canOverrideIndividually = true
                )
            protectionSnapshot.activeImePackages.any { it.equals(pkg, ignoreCase = true) } ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.IME_KEYBOARD,
                    "Es tu teclado activo para escribir.",
                    "Método de entrada IME predeterminado o activo.",
                    canOverrideIndividually = true
                )
            protectionSnapshot.activeVpnPackages.any { it.equals(pkg, ignoreCase = true) } ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.VPN_ACTIVE,
                    "Mantiene tu conexión privada o filtro de red activo.",
                    "Servicio VPN activo (cortafuegos o túnel).",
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
                    lower in KNOWN_MESSAGING_PACKAGES ||
                    messagingKeywordRegex.containsMatchIn(lower)
                ) ->
                BoostProtectionEntry(
                    pkg, label, BoostProtectionCategory.MESSAGING,
                    "Mensajería principal protegida para no perder avisos.",
                    "App de mensajería protegida por defecto.",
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

    private val KNOWN_CALL_AND_CALL_PACKAGES_LOWER = KNOWN_CLOCK_AND_CALL_PACKAGES.map { it.lowercase() }.toSet()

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
     */
    fun buildReadBackStatus(
        defaultLauncherPackage: String?,
        defaultLauncherAlive: Boolean?,
        accessibilityBefore: Set<String>,
        accessibilityAfter: Set<String>
    ): BoostReadBackStatus {
        val missing = accessibilityBefore.filter { it !in accessibilityAfter }.toSet()
        val parts = mutableListOf<String>()
        if (defaultLauncherPackage != null) {
            val lState = when (defaultLauncherAlive) {
                true -> "activo"
                false -> "no detectado en ejecución (ábrelo si fallan gestos)"
                null -> "sin lectura de proceso"
            }
            parts += "Launcher ($defaultLauncherPackage): $lState"
        }
        if (accessibilityBefore.isNotEmpty()) {
            if (missing.isEmpty()) {
                parts += "Accesibilidad: ${accessibilityAfter.size}/${accessibilityBefore.size} servicio(s) siguen activos"
            } else {
                parts += "Alerta de accesibilidad: faltan ${missing.joinToString(", ")}"
            }
        } else {
            parts += "Accesibilidad: sin servicios activos previos"
        }
        return BoostReadBackStatus(
            defaultLauncherPackage = defaultLauncherPackage,
            defaultLauncherAlive = defaultLauncherAlive,
            accessibilityServicesBefore = accessibilityBefore,
            accessibilityServicesAfter = accessibilityAfter,
            missingAccessibilityServices = missing,
            honestSummary = parts.joinToString(" · ")
        )
    }

    /**
     * Collects real dynamic protections from the Android device so Nova Launcher,
     * enabled accessibility services, Device Admins, IME, VPN, Shizuku, banks and alarms
     * are detected honestly without relying on static guesses alone.
     */
    fun collectProtectionSnapshot(context: Context): BoostProtectionSnapshot {
        val pm = context.packageManager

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
        }.getOrDefault(emptySet()) + KNOWN_LAUNCHER_PACKAGES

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

        val activeDeviceAdmins = runCatching {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            dpm?.activeAdmins?.mapNotNull { it.packageName }?.toSet().orEmpty()
        }.getOrDefault(emptySet())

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

        val activeVpns = buildSet {
            runCatching {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                val hasVpn = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
                    ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
                if (hasVpn) {
                    // Own firewall VPN service is always known; Android hides third-party VPN pkg without extra APIs.
                    add(context.packageName)
                }
            }
        }

        return BoostProtectionSnapshot(
            defaultLauncherPackage = defaultLauncher,
            installedLauncherPackages = installedLaunchers,
            enabledAccessibilityPackages = enabledAccessibility,
            activeDeviceAdminPackages = activeDeviceAdmins,
            activeImePackages = activeImes,
            activeVpnPackages = activeVpns,
            activeCallOrAlarmPackages = KNOWN_CLOCK_AND_CALL_PACKAGES,
            bankingPackages = AllowlistExecutor.ESSENTIAL_PROTECTED_PACKAGES
                .filter { bankingKeywordRegex.containsMatchIn(it) }
                .toSet(),
            messagingPackages = KNOWN_MESSAGING_PACKAGES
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
        execShizukuOutput: (suspend (List<String>) -> String?)?
    ): Boolean? {
        if (pkg.isNullOrBlank()) return null
        if (shizukuAvailable && execShizukuOutput != null) {
            val pidOut = runCatching { execShizukuOutput(listOf("pidof", pkg)) }.getOrNull()
            if (pidOut != null) {
                return pidOut.trim().isNotEmpty()
            }
        }
        return runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return@runCatching null
            am.runningAppProcesses?.any { it.processName == pkg || it.pkgList?.contains(pkg) == true }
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
        val protectionSnapshot = collectProtectionSnapshot(context)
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

        // Real post-boost read-back: confirm launcher & accessibility services are still alive.
        val accessibilityAfter = readActiveAccessibilityPackages(context)
        val launcherAlive = isPackageAliveReadBack(
            context = context,
            pkg = protectionSnapshot.defaultLauncherPackage,
            shizukuAvailable = shizukuAvailable,
            execShizukuOutput = execShizukuOutput
        )
        val readBack = buildReadBackStatus(
            defaultLauncherPackage = protectionSnapshot.defaultLauncherPackage,
            defaultLauncherAlive = launcherAlive,
            accessibilityBefore = accessibilityBefore,
            accessibilityAfter = accessibilityAfter
        )
        val recoveryHint = if (readBack.missingAccessibilityServices.isNotEmpty() || launcherAlive == false) {
            "Se detectó un servicio detenido tras el boost. Abre Ajustes → Accesibilidad, apaga y vuelve a encender tu launcher o servicio y ábrelo de nuevo."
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
    fun previewProtectedApps(
        context: Context,
        level: RamCleanLevel,
        explicitlyUnlockedProtectedPackages: Set<String> = emptySet()
    ): List<BoostProtectionEntry> {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val snapshot = collectProtectionSnapshot(context)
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
            )?.let { entry ->
                if (explicitlyUnlockedProtectedPackages.contains(entry.packageName) && entry.canOverrideIndividually) entry else entry
            }
        }.sortedWith(compareBy<BoostProtectionEntry> { it.category.ordinal }.thenBy { it.label.lowercase() })
    }
}
