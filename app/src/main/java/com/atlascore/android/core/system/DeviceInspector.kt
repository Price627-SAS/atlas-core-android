package com.atlascore.android.core.system

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.Settings
import android.view.Display
import android.view.WindowManager
import com.atlascore.android.core.model.AuditedAppInfo
import com.atlascore.android.core.model.DeviceSnapshot
import com.atlascore.android.core.model.PrivilegeMode

data class InspectionResult(
    val snapshot: DeviceSnapshot,
    val warnings: List<String> = emptyList()
)

/**
 * Honest, crash-hardened hardware/system inspector using standard Android APIs.
 * Every subsystem probe is isolated inside runCatching so SecurityException or OEM quirks
 * never crash app launch.
 */
class DeviceInspector(private val context: Context) {

    fun captureSnapshotSafe(shizukuStatus: ShizukuStatus = ShizukuStatus()): InspectionResult {
        val warnings = mutableListOf<String>()

        var batteryPct = 0
        var charging = false
        var tempC = 0f
        runCatching {
            val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
            val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
            tempC = tempTenths / 10f
        }.onFailure { warnings += "Batería: ${it.javaClass.simpleName}" }

        var thermalLabel = "No expuesto"
        var thermalStatusLevel: Int? = null
        runCatching {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            thermalStatusLevel = powerManager?.currentThermalStatus
            thermalLabel = when (thermalStatusLevel) {
                PowerManager.THERMAL_STATUS_NONE -> "Normal"
                PowerManager.THERMAL_STATUS_LIGHT -> "Ligera"
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderada"
                PowerManager.THERMAL_STATUS_SEVERE -> "Severa"
                PowerManager.THERMAL_STATUS_CRITICAL -> "Crítica"
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Emergencia"
                else -> "No expuesto"
            }
        }.onFailure { warnings += "Térmica: ${it.javaClass.simpleName}" }

        var ramTotalMb = 0L
        var ramUsedMb = 0L
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(memInfo)
            ramTotalMb = memInfo.totalMem / (1024L * 1024L)
            val ramAvailMb = memInfo.availMem / (1024L * 1024L)
            ramUsedMb = (ramTotalMb - ramAvailMb).coerceAtLeast(0L)
        }.onFailure { warnings += "RAM: ${it.javaClass.simpleName}" }

        var storageTotalGb = 0L
        var storageUsedGb = 0L
        runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            storageTotalGb = stat.totalBytes / (1024L * 1024L * 1024L)
            val storageAvailGb = stat.availableBytes / (1024L * 1024L * 1024L)
            storageUsedGb = (storageTotalGb - storageAvailGb).coerceAtLeast(0L)
        }.onFailure { warnings += "Almacenamiento: ${it.javaClass.simpleName}" }

        val resolver = context.contentResolver

        var privateDnsHost = "No expuesto / solo lectura"
        var networkTransport = "Sin red"
        var vpnActive = false
        runCatching {
            val hasNetPerm = context.checkSelfPermission(Manifest.permission.ACCESS_NETWORK_STATE) ==
                PackageManager.PERMISSION_GRANTED
            val cm = if (hasNetPerm) context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager else null
            val activeNet = cm?.activeNetwork
            val caps = if (cm != null && activeNet != null) cm.getNetworkCapabilities(activeNet) else null
            vpnActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            networkTransport = when {
                !hasNetPerm -> "Solo lectura (sin ACCESS_NETWORK_STATE)"
                caps == null -> "Sin red activa"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Datos móviles"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Otra red"
            }
            val linkProps = if (cm != null && activeNet != null) cm.getLinkProperties(activeNet) else null

            // DNS privado honesto: se reporta ACTIVO cuando hay hostname configurado (private_dns_specifier no vacío / modo hostname)
            // sin exigir condiciones de handshake que lo marquen inactivo teniendo hostname.
            // Estados honestos: off, opportunistic, hostname, sin permiso.
            var dnsSettingPermissionDenied = false
            var dnsModeSetting: String? = null
            var dnsSpecifierSetting: String? = null
            runCatching {
                dnsModeSetting = Settings.Global.getString(resolver, "private_dns_mode")?.trim()
                dnsSpecifierSetting = Settings.Global.getString(resolver, "private_dns_specifier")?.trim()
            }.onFailure { err ->
                if (err is SecurityException) dnsSettingPermissionDenied = true
            }

            privateDnsHost = when {
                dnsSettingPermissionDenied -> "Sin permiso"
                !dnsSpecifierSetting.isNullOrBlank() || dnsModeSetting.equals("hostname", ignoreCase = true) -> {
                    dnsSpecifierSetting?.takeIf { it.isNotBlank() }
                        ?: linkProps?.privateDnsServerName?.takeIf { it.isNotBlank() }
                        ?: "Hostname activo"
                }
                dnsModeSetting.equals("opportunistic", ignoreCase = true) -> {
                    if (linkProps?.isPrivateDnsActive == true) "Automático (DoT activo)" else "Automático (oportunista)"
                }
                dnsModeSetting.equals("off", ignoreCase = true) -> {
                    "Desactivado"
                }
                linkProps?.isPrivateDnsActive == true && !linkProps.privateDnsServerName.isNullOrBlank() -> {
                    linkProps.privateDnsServerName!!
                }
                linkProps?.isPrivateDnsActive == true -> {
                    "Automático (protegido)"
                }
                activeNet == null -> {
                    "Sin red activa"
                }
                else -> {
                    "Desactivado"
                }
            }
        }.onFailure {
            privateDnsHost = "No disponible (${it.javaClass.simpleName})"
            warnings += "Red/DNS: ${it.javaClass.simpleName}"
        }
        val winScale = safeReadGlobalFloat(resolver, Settings.Global.WINDOW_ANIMATION_SCALE, 1.0f)
        val transScale = safeReadGlobalFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1.0f)
        val animScale = safeReadGlobalFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)

        val wifiThrottle = runCatching {
            Settings.Global.getInt(resolver, "wifi_scan_throttle_enabled") == 1
        }.getOrNull()
        val showTouches = runCatching {
            Settings.System.getInt(resolver, "show_touches") == 1
        }.getOrNull()
        val aod = runCatching {
            Settings.Secure.getInt(resolver, "doze_always_on") == 1
        }.getOrNull()
        val nightDisplay = runCatching {
            Settings.Secure.getInt(resolver, "night_display_activated") == 1
        }.getOrNull()
        val brightness = runCatching {
            Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrNull()
        val brightnessAuto = runCatching {
            Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE) == 1
        }.getOrNull()
        val screenTimeout = runCatching {
            Settings.System.getLong(resolver, Settings.System.SCREEN_OFF_TIMEOUT)
        }.getOrNull()
        val cachedFreezer = runCatching {
            Settings.Global.getString(resolver, "cached_apps_freezer")
        }.getOrNull()
        val lowPower = runCatching {
            Settings.Global.getInt(resolver, "low_power") == 1
        }.getOrNull()
        val adaptiveBattery = runCatching {
            Settings.Global.getInt(resolver, "adaptive_battery_management_enabled") == 1
        }.getOrNull()
        val zenMode = runCatching {
            Settings.Global.getInt(resolver, "zen_mode")
        }.getOrNull()

        var densityDpi = 0
        var refreshRateHz = 60f
        var supportedModesHz: List<Int> = emptyList()
        var crossWindowBlurEnabled: Boolean? = null
        runCatching {
            densityDpi = context.resources.displayMetrics.densityDpi
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
            refreshRateHz = display?.refreshRate ?: 60f
            supportedModesHz = display?.supportedModes
                ?.map { kotlin.math.round(it.refreshRate).toInt() }
                ?.filter { it >= 30 }
                ?.distinct()
                ?.sorted()
                ?: emptyList()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            crossWindowBlurEnabled = runCatching {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                wm?.isCrossWindowBlurEnabled
            }.getOrNull()
        }

        val shizukuInstalled = isPackageInstalled("moe.shizuku.privileged.api")
        val axManagerInstalled = isPackageInstalled("frb.axeron.manager")
        val hasWriteSecure = runCatching {
            context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
                PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        val privilegeMode = when {
            shizukuStatus.binderAlive && shizukuStatus.permissionGranted -> PrivilegeMode.SHIZUKU_UID2000
            hasWriteSecure -> PrivilegeMode.WRITE_SECURE_SETTINGS
            else -> PrivilegeMode.READ_ONLY_NO_SHIZUKU
        }

        val snapshot = DeviceSnapshot(
            batteryPct = batteryPct,
            charging = charging,
            tempCelsius = tempC,
            thermalStatusLabel = thermalLabel,
            systemThermalStatus = thermalStatusLevel,
            ramUsedMb = ramUsedMb,
            ramTotalMb = ramTotalMb,
            storageUsedGb = storageUsedGb,
            storageTotalGb = storageTotalGb,
            privateDnsHost = privateDnsHost,
            windowAnimationScale = winScale,
            transitionAnimationScale = transScale,
            animatorDurationScale = animScale,
            wifiScanThrottleEnabled = wifiThrottle,
            showTouchesEnabled = showTouches,
            alwaysOnDisplayEnabled = aod,
            nightDisplayEnabled = nightDisplay,
            brightnessLevel = brightness,
            brightnessAuto = brightnessAuto,
            screenTimeoutMs = screenTimeout,
            densityDpi = densityDpi,
            refreshRateHz = refreshRateHz,
            supportedRefreshRatesHz = supportedModesHz,
            crossWindowBlurEnabled = crossWindowBlurEnabled,
            hasWriteSecureSettings = hasWriteSecure,
            networkTransport = networkTransport,
            vpnActive = vpnActive,
            privilegeMode = privilegeMode,
            shizukuInstalled = shizukuInstalled,
            axManagerInstalled = axManagerInstalled,
            cachedAppsFreezer = cachedFreezer,
            lowPowerEnabled = lowPower,
            adaptiveBatteryEnabled = adaptiveBattery,
            dndZenMode = zenMode
        )
        return InspectionResult(snapshot = snapshot, warnings = warnings)
    }

    fun captureSnapshot(): DeviceSnapshot = captureSnapshotSafe().snapshot

    fun listHardwareSensors(limit: Int = 64): List<String> {
        return runCatching {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return emptyList()
            sm.getSensorList(Sensor.TYPE_ALL)
                .take(limit)
                .map { "${sensorCategory(it.type)} · ${it.name} (${it.vendor})" }
                .sorted()
        }.getOrDefault(emptyList())
    }

    private fun sensorCategory(type: Int): String = when (type) {
        Sensor.TYPE_ACCELEROMETER,
        Sensor.TYPE_GRAVITY,
        Sensor.TYPE_GYROSCOPE,
        Sensor.TYPE_LINEAR_ACCELERATION,
        Sensor.TYPE_ROTATION_VECTOR,
        Sensor.TYPE_STEP_COUNTER,
        Sensor.TYPE_STEP_DETECTOR -> "Movimiento"
        Sensor.TYPE_MAGNETIC_FIELD,
        Sensor.TYPE_PROXIMITY -> "Posición"
        Sensor.TYPE_LIGHT,
        Sensor.TYPE_PRESSURE,
        Sensor.TYPE_RELATIVE_HUMIDITY,
        Sensor.TYPE_AMBIENT_TEMPERATURE -> "Ambiente"
        Sensor.TYPE_HEART_RATE -> "Salud"
        else -> "Otros"
    }

    fun auditInstalledApps(limit: Int = 35): List<AuditedAppInfo> {
        return runCatching {
            val pm = context.packageManager
            val criticalPackages = setOf(
                "com.android.systemui",
                "com.android.server.telecom",
                "com.android.settings",
                "com.google.android.marvin.talkback",
                "moe.shizuku.privileged.api"
            )
            val dangerousPerms = setOf(
                Manifest.permission.CAMERA,
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION,
                Manifest.permission.READ_CONTACTS
            )

            val flags = PackageManager.GET_PERMISSIONS
            val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(flags)
            }

            packages
                .mapNotNull { info ->
                    val appInfo = info.applicationInfo ?: return@mapNotNull null
                    val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    @Suppress("DEPRECATION")
                    val legacyGame = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                    val isGame = appInfo.category == ApplicationInfo.CATEGORY_GAME || legacyGame
                    val requested = info.requestedPermissions?.toSet() ?: emptySet()
                    val dangerousCount = requested.count { it in dangerousPerms }
                    val hasBoot = Manifest.permission.RECEIVE_BOOT_COMPLETED in requested
                    val label = runCatching { pm.getApplicationLabel(appInfo).toString() }
                        .getOrDefault(info.packageName)
                    AuditedAppInfo(
                        label = label,
                        packageName = info.packageName,
                        isSystem = isSystem,
                        hasBootCompleted = hasBoot,
                        requestedDangerousCount = dangerousCount,
                        criticalExcluded = info.packageName in criticalPackages,
                        isLikelyGame = isGame
                    )
                }
                .sortedWith(compareByDescending<AuditedAppInfo> { it.isLikelyGame }.thenByDescending { it.requestedDangerousCount }.thenBy { it.label })
                .take(limit)
        }.getOrDefault(emptyList())
    }

    private fun safeReadGlobalFloat(resolver: android.content.ContentResolver, key: String, fallback: Float): Float {
        return runCatching { Settings.Global.getFloat(resolver, key, fallback) }.getOrDefault(fallback)
    }

    suspend fun getInstalledPackagesSet(
        shizukuBridge: ShizukuBridge? = null,
        shizukuStatus: ShizukuStatus? = null
    ): Set<String> {
        val result = linkedSetOf<String>()
        runCatching {
            val pm = context.packageManager
            val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(0)
            }
            packages.forEach { result += it.packageName }

            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }
            activities.mapNotNull { it.activityInfo?.packageName }.forEach { result += it }
        }
        if (shizukuBridge != null && shizukuStatus?.binderAlive == true && shizukuStatus.permissionGranted) {
            runCatching {
                val res = shizukuBridge.executeValidatedCommand(listOf("pm", "list", "packages"))
                if (res.exitCode == 0) {
                    res.stdout.lineSequence()
                        .map { it.trim() }
                        .filter { it.startsWith("package:") }
                        .map { it.removePrefix("package:").trim() }
                        .filter { it.isNotEmpty() }
                        .forEach { result += it }
                }
            }
        }
        return result
    }

    fun isPackageInstalled(pkg: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(pkg, 0)
            }
            true
        }.getOrDefault(false)
    }

    suspend fun isPackageInstalledViaPmOrShizuku(pkg: String, shizukuBridge: ShizukuBridge? = null): Boolean {
        if (isPackageInstalled(pkg)) return true
        if (shizukuBridge != null) {
            val st = shizukuBridge.queryStatus()
            if (st.binderAlive && st.permissionGranted) {
                val res = shizukuBridge.executeValidatedCommand(listOf("pm", "list", "packages", "-3"))
                if (res.exitCode == 0 && res.stdout.lineSequence().any { it.trim() == "package:$pkg" }) {
                    return true
                }
            }
        }
        return false
    }
}
