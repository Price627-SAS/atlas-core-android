package com.atlascore.android.core.security

import com.atlascore.android.core.model.AllowlistRule
import com.atlascore.android.core.model.BlacklistEntry
import com.atlascore.android.core.system.ProcessRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ValidationOutcome(
    val allowed: Boolean,
    val reason: String,
    val matchedRule: AllowlistRule? = null,
    val normalizedCommand: String = ""
)

data class CommandExecutionResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val timedOut: Boolean = false,
    val usedPath: String = "",
    val commandLine: String = ""
) {
    val summary: String
        get() = buildString {
            append("exit=$exitCode")
            if (usedPath.isNotEmpty()) append(" bin=$usedPath")
            if (timedOut) append(" [TIMEOUT]")
            if (stdout.isNotEmpty()) append(" out=\"${stdout.take(140)}\"")
            if (stderr.isNotEmpty()) append(" err=\"${stderr.take(160)}\"")
        }
}

class AllowlistExecutor(
    private val timeoutSeconds: Long = 15L
) {
    private val injectionRegex = Regex("""[;&|`$<>\\!\n\r]""")
    private val whitespaceRegex = Regex("""\s+""")

    private val allowedAnimValues = setOf("0.0", "0", "0.1", "0.2", "0.5", "1.0")
    private val allowedBinaryValues = setOf("0", "1")
    private val allowedRefreshRates = setOf("60", "90", "120", "60.0", "90.0", "120.0")
    private val allowedBuckets = setOf("active", "working_set", "frequent", "rare", "restricted")
    private val allowedGameModes = setOf("standard", "performance", "battery", "1", "2", "3")
    private val allowedDnsModes = setOf("off", "opportunistic", "hostname")
    private val allowedNavModes = setOf("0", "1", "2")
    private val allowedSvcTargets = setOf("wifi", "data")
    private val allowedSvcActions = setOf("enable", "disable")
    private val dnsHostnameRegex = Regex("""^[a-zA-Z0-9.-]{3,120}$""")
    private val allowedReadProps = setOf(
        "debug.hwui.renderer",
        "ro.hardware.egl",
        "ro.hardware.vulkan",
        "ro.board.platform",
        "ro.soc.manufacturer",
        "ro.soc.model",
        "ro.hardware",
        "ro.chipname",
        "ro.product.cpu.abilist",
        "ro.config.zram"
    )
    private val allowedAnimKeys = setOf(
        "window_animation_scale",
        "transition_animation_scale",
        "animator_duration_scale"
    )
    private val allowedReadGlobalKeys = allowedAnimKeys + setOf(
        "wifi_scan_throttle_enabled",
        "private_dns_mode",
        "private_dns_specifier",
        "disable_window_blurs",
        "development_settings_enabled",
        "adb_enabled",
        "stay_on_while_plugged_in",
        "debug.force_rtl",
        "zen_mode",
        "low_power",
        "adaptive_battery_management_enabled",
        "cached_apps_freezer"
    )
    private val allowedReadSystemKeys = setOf(
        "screen_brightness",
        "screen_brightness_mode",
        "screen_off_timeout",
        "font_scale",
        "accelerometer_rotation",
        "show_touches",
        "pointer_location",
        "haptic_feedback_enabled",
        "peak_refresh_rate",
        "min_refresh_rate"
    )
    private val allowedReadSecureKeys = setOf(
        "doze_always_on",
        "night_display_activated",
        "navigation_mode"
    )
    private val allowedHwuiRenderers = setOf("skiagl", "skiavk", "angle")
    private val allowedStayOnValues = setOf("0", "3", "7")
    private val packageNameRegex = Regex("""^[a-zA-Z0-9._]+$""")
    private val coreAnimRuleIds = setOf("wl.anim_window", "wl.anim_transition", "wl.anim_animator")
    private val protectedSystemPackages = ESSENTIAL_PROTECTED_PACKAGES

    companion object {
        val ESSENTIAL_PROTECTED_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.android.server.telecom",
            "com.android.phone",
            "com.android.settings",
            "com.android.vending",
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.google.android.marvin.talkback",
            "moe.shizuku.privileged.api",
            "com.rosan.dhizuku",
            "com.hihonor.systemmanager",
            "com.huawei.systemmanager",
            "com.atlascore.android",
            "com.atlascore.android.debug",
            // Mensajería esencial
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
            "jp.naver.line.android",
            // Banca y pagos comunes
            "com.nu.production",
            "com.bbva.bbvacontigo",
            "com.bancomer.mbanking",
            "es.bancosantander.apps",
            "mx.bancosantander.supermovil",
            "es.lacaixa.mobile.android.newwapicon",
            "com.citibanamex.banamexmobile",
            "com.banorte.movil",
            "com.hsbc.hsbcmexico",
            "com.scotiabank.mexico",
            "com.mercadopago.wallet",
            "com.paypal.android.p2pmobile",
            "com.revolut.revolut",
            "com.transferwise.android",
            "com.klar.app",
            "com.stori.app",
            "com.albo.app",
            "com.bancoazteca.bazdigitalmovil"
        )

        private val bankingKeywordRegex = Regex(
            """(bank|banco|bbva|santander|caixabank|banamex|banorte|hsbc|scotiabank|mercadopago|paypal|wallet|bizum|revolut|azteca|inbursa|banregio|bancoppel|nubank|binance|coinbase|stori|klar)""",
            RegexOption.IGNORE_CASE
        )

        private val messagingKeywordRegex = Regex(
            """(whatsapp|telegram|signal|messenger|messages|mms|telecom|dialer)""",
            RegexOption.IGNORE_CASE
        )

        fun criticalProtectionReason(packageName: String, appLabel: String = ""): String? {
            val pkg = packageName.trim().lowercase()
            if (pkg in ESSENTIAL_PROTECTED_PACKAGES) {
                return when {
                    pkg.startsWith("com.atlascore.android") -> "Es la propia aplicación Atlas Core"
                    pkg in setOf("moe.shizuku.privileged.api", "com.rosan.dhizuku") -> "Puente de permisos necesario para revertir cambios"
                    messagingKeywordRegex.containsMatchIn(pkg) -> "Aplicación de mensajería protegida"
                    bankingKeywordRegex.containsMatchIn(pkg) -> "Aplicación bancaria o de pagos protegida"
                    else -> "Aplicación crítica del sistema o accesibilidad"
                }
            }
            if (pkg.startsWith("com.android.") && pkg in setOf(
                    "com.android.systemui",
                    "com.android.settings",
                    "com.android.phone",
                    "com.android.server.telecom",
                    "com.android.providers.telephony",
                    "com.android.mms",
                    "com.android.incallui",
                    "com.android.keychain"
                )
            ) {
                return "Aplicación crítica del sistema"
            }
            if (bankingKeywordRegex.containsMatchIn(pkg) || (appLabel.isNotBlank() && bankingKeywordRegex.containsMatchIn(appLabel))) {
                return "Aplicación bancaria o de pagos protegida"
            }
            if (messagingKeywordRegex.containsMatchIn(pkg)) {
                return "Aplicación de mensajería protegida"
            }
            return null
        }

        fun isCriticalProtectedPackage(packageName: String, appLabel: String = ""): Boolean =
            criticalProtectionReason(packageName, appLabel) != null
    }

    fun hasInjectionCharacters(raw: String): Boolean = injectionRegex.containsMatchIn(raw)

    fun normalizeCommand(raw: String): String =
        raw.trim().replace(whitespaceRegex, " ")

    /**
     * Parses `settings get global <key>` output in a locale-safe way.
     * Android returns "null" when a key was never written yet (default is 1.0f).
     */
    fun parseAnimationScaleOutput(raw: String): Float? {
        val cleaned = raw.trim().lowercase()
        if (cleaned.isEmpty()) return null
        if (cleaned == "null") return 1.0f
        return cleaned.replace(',', '.').toFloatOrNull()
    }

    /**
     * Ensures stale DataStore allowlists always retain newly shipped factory rules
     * and never accidentally lock out core animation scale rules.
     */
    fun mergeFactoryRules(
        existing: List<AllowlistRule>,
        factory: List<AllowlistRule>
    ): List<AllowlistRule> {
        val existingById = existing.associateBy { it.id }.toMutableMap()
        val merged = mutableListOf<AllowlistRule>()
        val factoryIds = factory.map { it.id }.toSet()

        for (f in factory) {
            val prev = existingById.remove(f.id)
            if (prev == null) {
                merged += f
            } else if (f.id in coreAnimRuleIds) {
                merged += f.copy(enabled = true)
            } else {
                merged += prev.copy(
                    prefix = f.prefix,
                    subcommand = f.subcommand,
                    allowedValues = f.allowedValues,
                    description = f.description,
                    isFactory = true
                )
            }
        }
        existing.filter { it.id !in factoryIds }.forEach { merged += it }
        return merged
    }

    fun validate(
        command: String,
        allowlist: List<AllowlistRule>,
        blacklist: List<BlacklistEntry>
    ): ValidationOutcome {
        val rawTrimmed = command.trim()
        if (rawTrimmed.isEmpty()) {
            return ValidationOutcome(false, "Comando vacío.")
        }
        if (hasInjectionCharacters(rawTrimmed)) {
            return ValidationOutcome(
                false,
                "Rechazado por AllowlistExecutor: metacaracteres de inyección detectados."
            )
        }
        val clean = normalizeCommand(rawTrimmed)

        val lower = clean.lowercase()
        val blocked = blacklist.firstOrNull { entry ->
            entry.protected && lower.contains(entry.target.lowercase())
        }
        if (blocked != null) {
            // Allow safe restart or PID read of SystemUI ONLY via dedicated allowlisted rules.
            if (clean == "pkill -TERM com.android.systemui") {
                val sysuiRule = allowlist.firstOrNull { it.id == "wl.restart_systemui" && it.enabled }
                if (sysuiRule != null) {
                    return ValidationOutcome(true, "Autorizado por wl.restart_systemui (Avanzado, con confirmación).", sysuiRule, clean)
                }
            }
            if (clean == "pidof com.android.systemui") {
                val pidRule = allowlist.firstOrNull { it.id == "wl.pidof_systemui" && it.enabled }
                if (pidRule != null) {
                    return ValidationOutcome(true, "Autorizado por wl.pidof_systemui (solo lectura).", pidRule, clean)
                }
            }
            if (clean == "pm grant com.atlascore.android android.permission.WRITE_SECURE_SETTINGS" ||
                clean == "pm grant com.atlascore.android.debug android.permission.WRITE_SECURE_SETTINGS"
            ) {
                val wssRule = allowlist.firstOrNull { it.id == "wl.pm_grant_wss" && it.enabled }
                if (wssRule != null) {
                    return ValidationOutcome(true, "Autorizado por wl.pm_grant_wss (solo Atlas Core).", wssRule, clean)
                }
            }
            return ValidationOutcome(
                false,
                "Protegido por Lista Negra: ${blocked.target} (${blocked.reason}).",
                normalizedCommand = clean
            )
        }

        val rule = allowlist.firstOrNull { r ->
            if (!r.enabled) return@firstOrNull false
            val fullPrefix = normalizeCommand("${r.prefix} ${r.subcommand}")
            clean == fullPrefix || clean.startsWith("$fullPrefix ")
        } ?: return ValidationOutcome(
            false,
            "Comando fuera de la Lista Blanca activa o regla desactivada: \"$clean\".",
            normalizedCommand = clean
        )

        val paramCheck = validateParameters(rule, clean)
        if (!paramCheck.first) {
            return ValidationOutcome(false, paramCheck.second, matchedRule = rule, normalizedCommand = clean)
        }

        return ValidationOutcome(
            allowed = true,
            reason = "Autorizado por ${rule.id} (${rule.risk}).",
            matchedRule = rule,
            normalizedCommand = clean
        )
    }

    private fun validateParameters(rule: AllowlistRule, clean: String): Pair<Boolean, String> {
        val prefix = normalizeCommand("${rule.prefix} ${rule.subcommand}")
        val rest = clean.removePrefix(prefix).trim()
        return when (rule.id) {
            "wl.anim_window", "wl.anim_transition", "wl.anim_animator" -> {
                if (rest in allowedAnimValues) true to ""
                else false to "Valor de animación inválido: \"$rest\" (permitidos: 0.0, 0.1, 0.2, 0.5, 1.0)."
            }
            "wl.pidof_systemui", "wl.pm_list_disabled", "wl.dumpsys_game", "wl.bg_dexopt" -> {
                if (rest.isEmpty()) true to "" else false to "Este comando no acepta argumentos adicionales."
            }
            "wl.pm_list_all" -> {
                if (rest.isEmpty() || rest == "-3") true to "" else false to "Solo se permite listar paquetes (vacío o -3)."
            }
            "wl.get_standby_bucket" -> {
                if (packageNameRegex.matches(rest)) true to ""
                else false to "Nombre de paquete inválido: \"$rest\"."
            }
            "wl.appops_get" -> {
                val parts = rest.split(whitespaceRegex)
                if (parts.size == 2 && packageNameRegex.matches(parts[0]) && parts[1] in setOf("RUN_IN_BACKGROUND", "RUN_ANY_IN_BACKGROUND")) true to ""
                else false to "Parámetros de lectura App Ops inválidos: \"$rest\"."
            }
            "wl.anim_get_global" -> {
                if (rest in allowedReadGlobalKeys) true to ""
                else false to "Clave global de lectura no permitida: \"$rest\"."
            }
            "wl.settings_get_system" -> {
                if (rest in allowedReadSystemKeys) true to ""
                else false to "Clave system de lectura no permitida: \"$rest\"."
            }
            "wl.settings_get_secure" -> {
                if (rest in allowedReadSecureKeys) true to ""
                else false to "Clave secure de lectura no permitida: \"$rest\"."
            }
            "wl.settings_list" -> {
                if (rest in setOf("system", "secure", "global")) true to ""
                else false to "Tabla settings list inválida: \"$rest\" (permitidas: system | secure | global)."
            }
            "wl.getprop_safe" -> {
                if (rest in allowedReadProps) true to ""
                else false to "Propiedad getprop no permitida: \"$rest\"."
            }
            "wl.wifi_throttle", "wl.show_touches", "wl.pointer_location", "wl.force_rtl", "wl.doze_aod", "wl.night_display", "wl.window_blur", "wl.accel_rotation",
            "wl.low_power", "wl.adaptive_bat" -> {
                if (rest in allowedBinaryValues) true to ""
                else false to "Valor binario inválido: \"$rest\" (permitidos: 0, 1)."
            }
            "wl.stay_on_plugged" -> {
                if (rest in allowedStayOnValues) true to ""
                else false to "Valor inválido para stay_on_while_plugged_in: \"$rest\" (permitidos: 0, 3, 7)."
            }
            "wl.hwui_renderer" -> {
                if (rest in allowedHwuiRenderers) true to ""
                else false to "Renderizador HWUI no permitido: \"$rest\" (permitidos: skiagl, skiavk, angle)."
            }
            "wl.cached_freezer" -> {
                if (rest in setOf("enabled", "disabled", "device_default")) true to ""
                else false to "Valor inválido para cached_apps_freezer: \"$rest\"."
            }
            "wl.cmd_power_fixed" -> {
                if (rest in setOf("true", "false")) true to ""
                else false to "Valor inválido para fixed-performance: \"$rest\" (true | false)."
            }
            "wl.dnd_zen" -> {
                if (rest in setOf("on", "off", "priority")) true to ""
                else false to "Modo set_dnd inválido: \"$rest\" (on | off | priority)."
            }
            "wl.pm_trim_caches" -> {
                val parts = rest.split(whitespaceRegex)
                if (parts.size == 2 && parts[0] in setOf("128M", "256M", "512M") && parts[1] == "internal") true to ""
                else false to "Parámetros trim-caches inválidos: \"$rest\" (permitido: 128M|256M|512M internal)."
            }
            "wl.refresh_rate", "wl.min_refresh_rate" -> {
                if (rest in allowedRefreshRates) true to ""
                else false to "Frecuencia Hz inválida: \"$rest\" (permitidos: 60, 90, 120)."
            }
            "wl.statusbar_collapse" -> {
                if (rest.isEmpty()) true to "" else false to "cmd statusbar collapse no acepta argumentos."
            }
            "wl.pm_grant_wss" -> {
                val allowedGrantTargets = setOf(
                    "com.atlascore.android android.permission.WRITE_SECURE_SETTINGS",
                    "com.atlascore.android.debug android.permission.WRITE_SECURE_SETTINGS"
                )
                if (rest in allowedGrantTargets) true to ""
                else false to "Solo se permite conceder WRITE_SECURE_SETTINGS al paquete de Atlas Core."
            }
            "wl.private_dns_mode" -> {
                if (rest in allowedDnsModes) true to ""
                else false to "Modo DNS privado inválido: \"$rest\" (off | opportunistic | hostname)."
            }
            "wl.private_dns_specifier" -> {
                if (dnsHostnameRegex.matches(rest) && "." in rest) true to ""
                else false to "Hostname DNS TLS inválido: \"$rest\"."
            }
            "wl.nav_mode" -> {
                if (rest in allowedNavModes) true to ""
                else false to "Modo de navegación inválido: \"$rest\" (0=3 botones, 1=2 botones, 2=gestos)."
            }
            "wl.svc_toggle" -> {
                val parts = rest.split(whitespaceRegex)
                if (parts.size == 2 && parts[0] in allowedSvcTargets && parts[1] in allowedSvcActions) true to ""
                else false to "Acción svc inválida: \"$rest\" (wifi|data enable|disable)."
            }
            "wl.kill_all_bg", "wl.restart_systemui" -> {
                if (rest.isEmpty()) true to "" else false to "Este comando no acepta argumentos adicionales."
            }
            "wl.am_force_stop" -> {
                when {
                    !packageNameRegex.matches(rest) || "." !in rest ->
                        false to "Nombre de paquete inválido para force-stop: \"$rest\"."
                    rest in protectedSystemPackages ->
                        false to "Paquete protegido excluido de force-stop: \"$rest\"."
                    else -> true to ""
                }
            }
            "wl.brightness_mode" -> {
                if (rest in allowedBinaryValues) true to ""
                else false to "Modo de brillo inválido: \"$rest\" (0=manual, 1=adaptativo)."
            }
            "wl.brightness_level" -> {
                val n = rest.toIntOrNull()
                if (n != null && n in 1..255) true to ""
                else false to "Brillo fuera de rango seguro (1–255): \"$rest\"."
            }
            "wl.screen_timeout" -> {
                val n = rest.toLongOrNull()
                if (n != null && n in setOf(15000L, 30000L, 60000L, 120000L, 300000L, 600000L)) true to ""
                else false to "Tiempo de pantalla inválido: \"$rest\"."
            }
            "wl.standby_bucket" -> {
                val parts = rest.split(whitespaceRegex)
                if (parts.size == 2 && packageNameRegex.matches(parts[0]) && parts[1] in allowedBuckets) true to ""
                else false to "Standby bucket inválido: \"$rest\"."
            }
            "wl.game_mode" -> {
                val parts = rest.split(whitespaceRegex)
                if (parts.size == 2 && parts[0] in allowedGameModes && packageNameRegex.matches(parts[1])) true to ""
                else false to "Modo de juego inválido: \"$rest\"."
            }
            "wl.game_set" -> {
                val parts = rest.split(whitespaceRegex)
                val pkg = parts.lastOrNull().orEmpty()
                val validPkg = parts.size >= 3 && packageNameRegex.matches(pkg)
                val allowedFlags = setOf("--mode", "--fps", "--downscale")
                var idx = 0
                var flagsValid = validPkg
                var modeRejectReason = ""
                while (idx < parts.size - 1 && flagsValid) {
                    val flag = parts[idx]
                    val value = parts.getOrNull(idx + 1)
                    if (flag !in allowedFlags || value == null) {
                        flagsValid = false
                    } else {
                        flagsValid = when (flag) {
                            "--mode" -> {
                                val ok = value in setOf("1", "2", "3")
                                if (!ok) {
                                    modeRejectReason = " (Android exige --mode numérico: 1=estándar, 2=rendimiento, 3=batería; evita \"$value\")"
                                }
                                ok
                            }
                            "--fps" -> value in setOf("0", "30", "45", "60", "90", "120")
                            "--downscale" -> value in setOf("0.5", "0.65", "0.75", "0.85", "0.9", "1.0", "disable")
                            else -> false
                        }
                    }
                    idx += 2
                }
                if (flagsValid && idx == parts.size - 1) true to ""
                else false to "Parámetros de ajuste de juego inválidos: \"$rest\".$modeRejectReason"
            }
            "wl.dumpsys_gfxinfo" -> {
                val parts = rest.split(whitespaceRegex)
                if (parts.size == 2 && packageNameRegex.matches(parts[0]) && parts[1] == "framestats") true to ""
                else false to "Parámetros dumpsys gfxinfo inválidos: \"$rest\"."
            }
            "wl.surfaceflinger_timestats" -> {
                if (rest in setOf("-clear -enable", "-dump", "-disable")) true to ""
                else false to "Parámetros SurfaceFlinger --timestats inválidos: \"$rest\" (permitido: -clear -enable | -dump | -disable)."
            }
            "wl.device_config_game_overlay" -> {
                val parts = rest.split(whitespaceRegex)
                if (parts.size != 2 || !packageNameRegex.matches(parts[0]) || "." !in parts[0]) {
                    false to "Parámetros device_config game_overlay inválidos: \"$rest\"."
                } else {
                    validateGameOverlaySpec(parts[1])
                }
            }
            "wl.device_config_game_overlay_del" -> {
                if (packageNameRegex.matches(rest) && "." in rest) true to ""
                else false to "Paquete inválido para delete game_overlay: \"$rest\"."
            }
            "wl.wm_size" -> {
                if (rest == "reset") {
                    true to ""
                } else {
                    val match = Regex("""^(\d{3,4})x(\d{3,4})$""").matchEntire(rest)
                    val w = match?.groupValues?.get(1)?.toIntOrNull()
                    val h = match?.groupValues?.get(2)?.toIntOrNull()
                    if (w != null && h != null && w in 480..2560 && h in 800..4096) true to ""
                    else false to "Resolución wm size fuera de rango seguro (480..2560 x 800..4096 o reset): \"$rest\"."
                }
            }
            "wl.doze_whitelist" -> {
                if (rest.isEmpty()) {
                    true to ""
                } else if ((rest.startsWith("+") || rest.startsWith("-")) && packageNameRegex.matches(rest.drop(1))) {
                    true to ""
                } else {
                    false to "Parámetro Doze whitelist inválido: \"$rest\" (esperado +paquete o -paquete)."
                }
            }
            "wl.netpolicy_restrict" -> {
                val parts = rest.split(whitespaceRegex)
                when {
                    parts == listOf("list", "restrict-background-blacklist") -> true to ""
                    parts.size == 3 && parts[0] in setOf("add", "remove") && parts[1] == "restrict-background-blacklist" &&
                        (parts[2].toIntOrNull()?.let { it >= 10000 } == true) -> true to ""
                    else -> false to "Parámetros cmd netpolicy inválidos: \"$rest\"."
                }
            }
            "wl.art_compile" -> {
                val parts = rest.split(whitespaceRegex)
                val validTwo = parts.size == 2 && parts[0] in setOf("speed-profile", "everything") && packageNameRegex.matches(parts[1])
                val validForce = parts.size == 3 && parts[0] in setOf("speed-profile", "everything") && parts[1] == "-f" && packageNameRegex.matches(parts[2])
                if (validTwo || validForce) true to ""
                else false to "Compilación ART inválida: \"$rest\" (permitido: (speed-profile|everything) [-f] <paquete>)."
            }
            "wl.wm_density" -> {
                if (rest == "reset") {
                    true to ""
                } else {
                    val dpi = rest.toIntOrNull()
                    if (dpi != null && dpi in 160..640) true to ""
                    else false to "DPI fuera de rango seguro (160–640 o reset): \"$rest\"."
                }
            }
            "wl.freeze_pkg", "wl.suspend_pkg" -> {
                when {
                    !packageNameRegex.matches(rest) || "." !in rest ->
                        false to "Nombre de paquete inválido: \"$rest\"."
                    isCriticalProtectedPackage(rest) ->
                        false to "Paquete crítico protegido (sistema/banca/mensajería/Atlas): \"$rest\"."
                    else -> true to ""
                }
            }
            "wl.unfreeze_pkg", "wl.unsuspend_pkg", "wl.pm_path" -> {
                if (packageNameRegex.matches(rest) && "." in rest) true to ""
                else false to "Nombre de paquete inválido: \"$rest\"."
            }
            "wl.appops_bg" -> {
                val parts = rest.split(whitespaceRegex)
                if (parts.size == 3 &&
                    packageNameRegex.matches(parts[0]) &&
                    parts[1] in setOf("RUN_IN_BACKGROUND", "RUN_ANY_IN_BACKGROUND") &&
                    parts[2] in setOf("allow", "ignore")
                ) true to ""
                else false to "Parámetros App Ops inválidos: \"$rest\"."
            }
            "wl.fstrim" -> {
                if (rest.isEmpty()) true to "" else false to "sm fstrim no acepta argumentos."
            }
            else -> false to "Regla sin validador tipado: solo se ejecutan comandos de fábrica con parámetros validados."
        }
    }

    private fun validateGameOverlaySpec(spec: String): Pair<Boolean, String> {
        val segments = spec.split(":").filter { it.isNotBlank() }
        if (segments.isEmpty()) {
            return false to "Especificación game_overlay vacía."
        }
        val allowedDownscales = setOf("0.5", "0.65", "0.75", "0.85", "0.9", "1.0", "disable")
        val allowedFps = setOf("0", "30", "45", "60", "90", "120")
        for (segment in segments) {
            val kvs = segment.split(",")
            var hasMode = false
            for (kv in kvs) {
                val pair = kv.split("=")
                if (pair.size != 2) return false to "Par inválido en game_overlay: \"$kv\"."
                val key = pair[0].trim()
                val value = pair[1].trim()
                when (key) {
                    "mode" -> {
                        if (value !in setOf("1", "2", "3")) return false to "Modo numérico game_overlay inválido: \"$value\"."
                        hasMode = true
                    }
                    "downscaleFactor" -> {
                        if (value !in allowedDownscales) return false to "downscaleFactor inválido en game_overlay: \"$value\"."
                    }
                    "fps" -> {
                        if (value !in allowedFps) return false to "fps inválido en game_overlay: \"$value\"."
                    }
                    else -> return false to "Clave game_overlay no permitida: \"$key\"."
                }
            }
            if (!hasMode) return false to "Cada segmento de game_overlay requiere mode=1|2|3."
        }
        return true to ""
    }

    /**
     * Bounded-timeout runner delegating to ProcessRunner for concurrent stream draining
     * and safe exit code handling.
     */
    suspend fun runValidatedShell(argv: List<String>): CommandExecutionResult = withContext(Dispatchers.IO) {
        val process = ProcessBuilder(argv).start()
        ProcessRunner.executeProcess(
            process = process,
            timeoutMs = timeoutSeconds * 1_000L,
            usedPath = argv.firstOrNull().orEmpty(),
            commandLine = argv.joinToString(" ")
        )
    }
}
