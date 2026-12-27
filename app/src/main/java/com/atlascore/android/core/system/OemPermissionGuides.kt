package com.atlascore.android.core.system

import android.Manifest
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import java.util.Locale

enum class CriticalPermissionId {
    BATTERY,
    AUTOSTART,
    OVERLAY,
    ACCESSIBILITY,
    ALL_FILES,
    NOTIFICATIONS,
    USAGE_STATS,
    DND_POLICY
}

enum class RealPermissionState(val beginnerLabel: String, val advancedLabel: String) {
    GRANTED("Permitido", "Concedido (sonda real)"),
    DENIED("Pendiente", "DENIED — No concedido (sonda real)"),
    NOT_VERIFIABLE("No verificable", "UNKNOWN — No verificable por API")
}

data class OfficialBridgeSpec(
    val id: String,
    val name: String,
    val requiredFor: String,
    val plainExplanation: String,
    val playStoreUrl: String?,
    val officialGitHubUrl: String,
    val steps: List<String>
)

data class OemPermissionCheckResult(
    val id: CriticalPermissionId,
    val titleBeginner: String,
    val titleAdvanced: String,
    val plainReason: String,
    val state: RealPermissionState,
    val manualFallback: String,
    val techHint: String,
    val whenRequested: String = "Solo bajo acción del usuario"
)

data class OemPermissionSummary(
    val totalCount: Int,
    val verifiableCount: Int,
    val grantedCount: Int,
    val deniedCount: Int,
    val unknownCount: Int,
    val allVerifiableGranted: Boolean,
    val valueText: String,
    val plainSummary: String,
    val techSummary: String
)

/**
 * Real OEM detection, honest permission probes, safe actionable Intents,
 * and official Shizuku / Dhizuku references (zero unofficial mirrors).
 */
object OemPermissionGuides {

    val OFFICIAL_BRIDGES: List<OfficialBridgeSpec> = listOf(
        OfficialBridgeSpec(
            id = "shizuku",
            name = "Shizuku",
            requiredFor = "Escalas sin reiniciar, Hz, ahorro/rendimiento sistema, compilación AOT, Developer Options y limpieza de cachés",
            plainExplanation = "Permite ejecutar ajustes avanzados mediante el servicio Shell oficial de Android (UID 2000) sin root.",
            playStoreUrl = "https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api",
            officialGitHubUrl = "https://github.com/RikkaApps/Shizuku/releases",
            steps = listOf(
                "1. Instala Shizuku desde Google Play o su GitHub oficial.",
                "2. Abre Shizuku → «Iniciar por depuración inalámbrica» (Android 11+) o vía ADB por cable.",
                "3. Regresa a Atlas Core → Sistema → toca «Conectar Shizuku» y acepta el diálogo."
            )
        ),
        OfficialBridgeSpec(
            id = "dhizuku",
            name = "Dhizuku",
            requiredFor = "Suspensión o reactivación delegada de aplicaciones sin usar ADB en cada reinicio",
            plainExplanation = "Puente opcional Device Owner delegado únicamente para suspender o descongelar apps si lo autorizas.",
            playStoreUrl = null,
            officialGitHubUrl = "https://github.com/iamr0s/Dhizuku/releases",
            steps = listOf(
                "1. Descarga el APK oficial desde el repositorio GitHub de iamr0s/Dhizuku (no tiene ficha oficial en Play Store).",
                "2. Activa Dhizuku como administrador delegado según las instrucciones de su app.",
                "3. Regresa a Atlas Core → Sistema → toca «Autorizar Dhizuku»."
            )
        )
    )

    fun detectManufacturerLabel(): String {
        val m = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        return listOf(m, model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Android" }
    }

    fun probeCriticalPermissions(context: Context): List<OemPermissionCheckResult> {
        val pkg = context.packageName

        val batteryState = runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (pm?.isIgnoringBatteryOptimizations(pkg) == true) RealPermissionState.GRANTED else RealPermissionState.DENIED
        }.getOrDefault(RealPermissionState.NOT_VERIFIABLE)

        val overlayState = runCatching {
            if (Settings.canDrawOverlays(context)) RealPermissionState.GRANTED else RealPermissionState.DENIED
        }.getOrDefault(RealPermissionState.NOT_VERIFIABLE)

        val accessibilityState = runCatching {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            if (enabled.contains(pkg, ignoreCase = true)) RealPermissionState.GRANTED else RealPermissionState.DENIED
        }.getOrDefault(RealPermissionState.NOT_VERIFIABLE)

        val allFilesState = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                if (Environment.isExternalStorageManager()) RealPermissionState.GRANTED else RealPermissionState.DENIED
            } else {
                val read = context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
                val write = context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
                if (read && write) RealPermissionState.GRANTED else RealPermissionState.DENIED
            }
        }.getOrDefault(RealPermissionState.NOT_VERIFIABLE)

        val notifState = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                    RealPermissionState.GRANTED
                } else {
                    RealPermissionState.DENIED
                }
            } else {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                if (nm?.areNotificationsEnabled() != false) RealPermissionState.GRANTED else RealPermissionState.DENIED
            }
        }.getOrDefault(RealPermissionState.NOT_VERIFIABLE)

        val usageStatsState = runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                appOps?.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), pkg)
            } else {
                @Suppress("DEPRECATION")
                appOps?.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), pkg)
            }
            if (mode == AppOpsManager.MODE_ALLOWED) RealPermissionState.GRANTED else RealPermissionState.DENIED
        }.getOrDefault(RealPermissionState.NOT_VERIFIABLE)

        val dndState = runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (nm?.isNotificationPolicyAccessGranted == true) RealPermissionState.GRANTED else RealPermissionState.DENIED
        }.getOrDefault(RealPermissionState.NOT_VERIFIABLE)

        val oem = OemCompatibility.detectCurrent()
        val autostartHint = when {
            oem.vendor.contains("Honor", ignoreCase = true) -> "MagicOS: Gestor del sistema → Inicio de aplicaciones"
            oem.vendor.contains("Xiaomi", ignoreCase = true) -> "HyperOS: Ajustes → Aplicaciones → Inicio automático"
            oem.vendor.contains("Samsung", ignoreCase = true) -> "One UI: Cuidado del dispositivo → Apps que nunca se suspenden"
            else -> "Ajustes → Aplicaciones → Batería / Inicio automático"
        }

        return listOf(
            OemPermissionCheckResult(
                id = CriticalPermissionId.BATTERY,
                titleBeginner = "Batería sin restricciones",
                titleAdvanced = "Exclusión Doze / Batería",
                plainReason = "Evita que el sistema cierre sesiones activas de juego o reversión pendiente; toca para abrir el ajuste de esta app.",
                state = batteryState,
                manualFallback = "Ajustes → Aplicaciones → Atlas Core → Batería → Sin restricciones.",
                techHint = "PowerManager.isIgnoringBatteryOptimizations · ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
                whenRequested = "Solo al pulsar «Sin restricciones» en Sistema"
            ),
            OemPermissionCheckResult(
                id = CriticalPermissionId.ALL_FILES,
                titleBeginner = "Acceso a archivos (solo Limpiar)",
                titleAdvanced = "MANAGE_EXTERNAL_STORAGE / Archivos compartidos",
                plainReason = "Necesario únicamente si quieres que Limpiar revise descargas antiguas, instaladores APK y restos fuera de Atlas Core.",
                state = allFilesState,
                manualFallback = "Ajustes → Aplicaciones → Acceso especial → Acceso a todos los archivos.",
                techHint = "Environment.isExternalStorageManager() · ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION",
                whenRequested = "Solo al abrir el botón de permiso dentro de Limpiar"
            ),
            OemPermissionCheckResult(
                id = CriticalPermissionId.OVERLAY,
                titleBeginner = "Permitir ventana flotante",
                titleAdvanced = "SYSTEM_ALERT_WINDOW (HUD flotante)",
                plainReason = "Necesario solo si activas el indicador flotante o la mira sobre tus juegos.",
                state = overlayState,
                manualFallback = "Ajustes → Aplicaciones → Acceso especial → Mostrar sobre otras apps.",
                techHint = "Settings.canDrawOverlays() · ACTION_MANAGE_OVERLAY_PERMISSION",
                whenRequested = "Solo al activar el HUD flotante en Herramientas/Juegos"
            ),
            OemPermissionCheckResult(
                id = CriticalPermissionId.ACCESSIBILITY,
                titleBeginner = "Detectar juegos al abrirlos",
                titleAdvanced = "Accesibilidad (canRetrieveWindowContent=false)",
                plainReason = "Opcional: reconoce qué juego abres sin leer mensajes, contraseñas ni contenido de tu pantalla.",
                state = accessibilityState,
                manualFallback = "Ajustes → Accesibilidad → Atlas Core.",
                techHint = "Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES",
                whenRequested = "Solo si habilitas automatización al abrir juegos"
            ),
            OemPermissionCheckResult(
                id = CriticalPermissionId.NOTIFICATIONS,
                titleBeginner = "Notificaciones de control",
                titleAdvanced = "POST_NOTIFICATIONS (Servicio HUD / VPN)",
                plainReason = "Muestra el aviso silencioso para pausar o revertir rápido cuando el HUD o el Firewall local están activos.",
                state = notifState,
                manualFallback = "Ajustes → Aplicaciones → Atlas Core → Notificaciones.",
                techHint = "Manifest.permission.POST_NOTIFICATIONS",
                whenRequested = "Solo al iniciar el HUD o el Firewall local"
            ),
            OemPermissionCheckResult(
                id = CriticalPermissionId.USAGE_STATS,
                titleBeginner = "Acceso de uso (alternativa)",
                titleAdvanced = "PACKAGE_USAGE_STATS",
                plainReason = "Opcional: respaldo para saber qué app está al frente cuando no deseas usar Accesibilidad.",
                state = usageStatsState,
                manualFallback = "Ajustes → Acceso especial → Acceso de uso → Atlas Core.",
                techHint = "Settings.ACTION_USAGE_ACCESS_SETTINGS",
                whenRequested = "Opcional bajo solicitud explícita en Sistema"
            ),
            OemPermissionCheckResult(
                id = CriticalPermissionId.DND_POLICY,
                titleBeginner = "Modo No Molestar en partidas",
                titleAdvanced = "ACCESS_NOTIFICATION_POLICY (DND)",
                plainReason = "Opcional: silencia avisos mientras juegas o estudias y los restaura al salir.",
                state = dndState,
                manualFallback = "Ajustes → Acceso especial → Acceso a No molestar → Atlas Core.",
                techHint = "Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS",
                whenRequested = "Solo al activar perfiles con No Molestar"
            ),
            OemPermissionCheckResult(
                id = CriticalPermissionId.AUTOSTART,
                titleBeginner = "Permitir inicio automático",
                titleAdvanced = "Inicio automático OEM (${oem.skin})",
                plainReason = "Ayuda a mantener las reglas y reversión segura tras reiniciar el teléfono.",
                state = RealPermissionState.NOT_VERIFIABLE,
                manualFallback = "$autostartHint (Android no permite comprobarlo automáticamente).",
                techHint = "No public API to probe autostart on ${oem.vendor}",
                whenRequested = "Revisión manual en ajustes del fabricante"
            )
        )
    }

    /**
     * Honest permission summary separating verifiable states (GRANTED / DENIED)
     * from non-verifiable states (NOT_VERIFIABLE / UNKNOWN such as OEM autostart).
     * Never counts UNKNOWN as denied.
     */
    fun summarizePermissions(perms: List<OemPermissionCheckResult>): OemPermissionSummary {
        val granted = perms.count { it.state == RealPermissionState.GRANTED }
        val denied = perms.count { it.state == RealPermissionState.DENIED }
        val unknown = perms.count { it.state == RealPermissionState.NOT_VERIFIABLE }
        val verifiable = granted + denied
        val allVerifiableGranted = verifiable > 0 && denied == 0

        val valueText = when {
            verifiable == 0 && unknown > 0 -> "$unknown no verificable(s)"
            unknown > 0 -> "$granted/$verifiable verificables · $unknown manual"
            else -> "$granted/$verifiable verificables"
        }

        val plainSummary = when {
            denied == 0 && unknown > 0 ->
                "Los $verifiable permisos verificables están permitidos. $unknown permiso(s) (como inicio automático) no se puede comprobar automáticamente en Android y puedes revisarlo manualmente."
            denied == 0 ->
                "Todos los permisos verificables ($granted/$verifiable) están concedidos."
            unknown > 0 ->
                "$granted/$verifiable permisos verificables concedidos · $denied pendiente(s). Además, $unknown no se puede verificar por API (revísalo manualmente en ajustes del fabricante)."
            else ->
                "$granted/$verifiable permisos verificables concedidos · $denied pendiente(s)."
        }

        val techSummary = "granted=$granted denied=$denied unknown=$unknown verifiable=$verifiable total=${perms.size} | " +
            perms.joinToString { "${it.id}:${if (it.state == RealPermissionState.NOT_VERIFIABLE) "UNKNOWN" else it.state.name}" }

        return OemPermissionSummary(
            totalCount = perms.size,
            verifiableCount = verifiable,
            grantedCount = granted,
            deniedCount = denied,
            unknownCount = unknown,
            allVerifiableGranted = allVerifiableGranted,
            valueText = valueText,
            plainSummary = plainSummary,
            techSummary = techSummary
        )
    }

    data class RedirectResult(
        val opened: Boolean,
        val routeLabel: String,
        val explanation: String
    )

    private fun tryLaunchCandidates(
        context: Context,
        candidates: List<Triple<Intent, String, String>>,
        unavailableMessage: String
    ): RedirectResult {
        val pm = context.packageManager
        for ((intent, routeLabel, explanation) in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = runCatching { intent.resolveActivity(pm) }.getOrNull()
            if (resolved != null) {
                val started = runCatching { context.startActivity(intent); true }.getOrDefault(false)
                if (started) {
                    return RedirectResult(opened = true, routeLabel = routeLabel, explanation = explanation)
                }
            }
        }
        return RedirectResult(opened = false, routeLabel = "No disponible", explanation = unavailableMessage)
    }

    /**
     * Attempts to open the exact OEM/Android settings screen safely and returns honest details.
     */
    fun openPermissionSettingsWithDetail(context: Context, permissionId: CriticalPermissionId): RedirectResult {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val candidates: List<Triple<Intent, String, String>> = when (permissionId) {
            CriticalPermissionId.BATTERY -> listOf(
                Triple(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri),
                    "Batería sin restricciones",
                    "Se abrió la confirmación directa de batería sin restricciones para Atlas Core."
                ),
                Triple(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                    "Lista de optimización de batería",
                    "Se abrió la lista del sistema: busca Atlas Core y elige «Sin restricciones»."
                ),
                Triple(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
                    "Información de Atlas Core",
                    "Tu fabricante ocultó el acceso directo. Entra en Batería → Sin restricciones."
                )
            )
            CriticalPermissionId.ALL_FILES -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                listOf(
                    Triple(
                        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkgUri),
                        "Acceso a todos los archivos (Atlas Core)",
                        "Se abrió el permiso de acceso a archivos para Atlas Core."
                    ),
                    Triple(
                        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
                        "Acceso a todos los archivos",
                        "Se abrió la lista general: selecciona Atlas Core y activa el permiso."
                    ),
                    Triple(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
                        "Información de Atlas Core",
                        "Entra en Permisos → Archivos y contenido multimedia."
                    )
                )
            } else {
                listOf(
                    Triple(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
                        "Información de Atlas Core",
                        "Activa Almacenamiento dentro de Permisos."
                    )
                )
            }
            CriticalPermissionId.AUTOSTART -> buildAutostartCandidates(OemCompatibility.detectCurrent().vendor).map {
                Triple(
                    it,
                    "Inicio automático del fabricante",
                    "Se abrió el gestor de inicio automático. Busca Atlas Core y actívalo."
                )
            } + listOf(
                Triple(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
                    "Información de Atlas Core",
                    "No se expuso el menú directo de inicio automático. Revisa Batería o Inicio de apps."
                )
            )
            CriticalPermissionId.OVERLAY -> listOf(
                Triple(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkgUri),
                    "Mostrar sobre otras apps",
                    "Se abrió el permiso de superposición para el HUD flotante."
                ),
                Triple(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
                    "Información de Atlas Core",
                    "Activa «Mostrar sobre otras apps» dentro de Acceso especial."
                )
            )
            CriticalPermissionId.ACCESSIBILITY -> listOf(
                Triple(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                    "Accesibilidad",
                    "Se abrió Accesibilidad. Es opcional y solo se usa si activas atajos de pantalla."
                ),
                Triple(
                    Intent(Settings.ACTION_SETTINGS),
                    "Ajustes del sistema",
                    "Ve a Accesibilidad → Apps instaladas → Atlas Core."
                )
            )
            CriticalPermissionId.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                listOf(
                    Triple(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                        "Notificaciones de Atlas Core",
                        "Se abrió la configuración de notificaciones de Atlas Core."
                    ),
                    Triple(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
                        "Información de Atlas Core",
                        "Entra en Notificaciones para permitir los avisos de sesión."
                    )
                )
            } else {
                listOf(
                    Triple(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
                        "Información de Atlas Core",
                        "Entra en Notificaciones para permitir los avisos."
                    )
                )
            }
            CriticalPermissionId.USAGE_STATS -> listOf(
                Triple(
                    Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
                    "Acceso a uso",
                    "Se abrió Acceso a uso. Selecciona Atlas Core si usas reglas por app."
                ),
                Triple(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
                    "Información de Atlas Core",
                    "Ve a Acceso especial → Acceso a uso → Atlas Core."
                )
            )
            CriticalPermissionId.DND_POLICY -> listOf(
                Triple(
                    Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
                    "Acceso a No molestar",
                    "Se abrió el acceso a No molestar para perfiles de juego o estudio."
                ),
                Triple(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
                    "Información de Atlas Core",
                    "Ve a Acceso especial → Acceso a No molestar → Atlas Core."
                )
            )
        }
        return tryLaunchCandidates(
            context,
            candidates,
            "No se pudo abrir esta pantalla en tu dispositivo. Ábrela manualmente desde Ajustes."
        )
    }

    fun openPermissionSettings(context: Context, permissionId: CriticalPermissionId): Boolean =
        openPermissionSettingsWithDetail(context, permissionId).opened

    /**
     * Opens Android's Running Services inspector supporting AOSP/MagicOS SubSettings fragments
     * and honest fallback explanations (never a silent toast without opening a screen).
     */
    fun openRunningServicesWithDetail(context: Context): RedirectResult {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val candidates = listOf(
            Triple(
                Intent().apply {
                    component = ComponentName("com.android.settings", "com.android.settings.SubSettings")
                    putExtra(":settings:show_fragment", "com.android.settings.applications.RunningServices")
                },
                "Servicios en ejecución",
                "Se abrió la lista real de Servicios en ejecución del sistema."
            ),
            Triple(
                Intent().apply {
                    component = ComponentName("com.android.settings", "com.android.settings.Settings\$RunningServicesActivity")
                },
                "Servicios en ejecución",
                "Se abrió Servicios en ejecución."
            ),
            Triple(
                Intent().apply {
                    component = ComponentName("com.android.settings", "com.android.settings.applications.RunningServicesActivity")
                },
                "Servicios en ejecución",
                "Se abrió Servicios en ejecución."
            ),
            Triple(
                Intent().apply {
                    component = ComponentName("com.android.settings", "com.android.settings.RunningServices")
                },
                "Servicios en ejecución",
                "Se abrió Servicios en ejecución."
            ),
            Triple(
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
                "Opciones de desarrollador",
                "Este fabricante restringe el acceso directo a Servicios en ejecución. Dentro de Opciones de desarrollador toca «Servicios en ejecución»."
            ),
            Triple(
                Intent().apply {
                    component = ComponentName("com.android.settings", "com.android.settings.Settings\$DevelopmentSettingsDashboardActivity")
                },
                "Opciones de desarrollador",
                "Se abrió Opciones de desarrollador. Entra en «Servicios en ejecución»."
            ),
            Triple(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
                "Información de la aplicación",
                "Se abrió Información de Atlas Core como alternativa porque Servicios en ejecución está oculto en este equipo."
            ),
            Triple(
                Intent(Settings.ACTION_SETTINGS),
                "Ajustes del sistema",
                "Se abrió Ajustes. Ve a Sistema → Opciones de desarrollador → Servicios en ejecución."
            )
        )
        return tryLaunchCandidates(
            context,
            candidates,
            "No se encontró Servicios en ejecución. Activa Opciones de desarrollador en Ajustes → Acerca del teléfono."
        )
    }

    fun openRunningServices(context: Context): Boolean = openRunningServicesWithDetail(context).opened

    fun openDeveloperSettingsWithDetail(context: Context): RedirectResult {
        val candidates = listOf(
            Triple(
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
                "Opciones de desarrollador",
                "Se abrió Opciones de desarrollador."
            ),
            Triple(
                Intent().apply {
                    component = ComponentName("com.android.settings", "com.android.settings.Settings\$DevelopmentSettingsDashboardActivity")
                },
                "Opciones de desarrollador",
                "Se abrió Opciones de desarrollador."
            ),
            Triple(
                Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
                "Acerca del teléfono",
                "Opciones de desarrollador aún está oculto. Toca «Número de compilación» 7 veces en esta pantalla para activarlo."
            ),
            Triple(
                Intent(Settings.ACTION_SETTINGS),
                "Ajustes del sistema",
                "Se abrió Ajustes. Ve a Acerca del teléfono → Número de compilación (7 toques)."
            )
        )
        return tryLaunchCandidates(
            context,
            candidates,
            "Abre Ajustes → Sistema → Opciones de desarrollador."
        )
    }

    fun openDeveloperSettings(context: Context): Boolean = openDeveloperSettingsWithDetail(context).opened

    fun openExternalOfficialUrl(context: Context, url: String): Boolean {
        val allowedPrefixes = listOf(
            "https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api",
            "https://github.com/RikkaApps/Shizuku",
            "https://github.com/iamr0s/Dhizuku",
            "https://github.com/Price627-SAS/atlas-core-android"
        )
        if (allowedPrefixes.none { url.startsWith(it) }) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun buildAutostartCandidates(vendor: String): List<Intent> {
        val v = vendor.lowercase(Locale.ROOT)
        val components: List<Pair<String, String>> = when {
            "honor" in v -> listOf(
                "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                "com.hihonor.systemmanager" to "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
            )
            "xiaomi" in v || "redmi" in v || "poco" in v -> listOf(
                "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity"
            )
            "oppo" in v || "realme" in v || "oneplus" in v -> listOf(
                "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity"
            )
            "vivo" in v || "iqoo" in v -> listOf(
                "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"
            )
            else -> emptyList()
        }
        return components.map { (pkg, cls) ->
            Intent().apply { component = ComponentName(pkg, cls) }
        }
    }
}
