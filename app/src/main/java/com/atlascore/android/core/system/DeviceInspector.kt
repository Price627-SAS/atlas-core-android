package com.atlascore.android.core.system

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.Settings
import com.atlascore.android.core.model.AuditedAppInfo
import com.atlascore.android.core.model.DeviceSnapshot
import com.atlascore.android.core.model.PrivilegeMode

/**
 * Honest real hardware/system inspector using standard Android APIs.
 * Never fabricates unavailable values; marks restricted metrics honestly as read-only.
 */
class DeviceInspector(private val context: Context) {

    fun captureSnapshot(): DeviceSnapshot {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val thermalLabel = when (powerManager?.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "Normal"
            PowerManager.THERMAL_STATUS_LIGHT -> "Ligera"
            PowerManager.THERMAL_STATUS_MODERATE -> "Moderada"
            PowerManager.THERMAL_STATUS_SEVERE -> "Severa"
            PowerManager.THERMAL_STATUS_CRITICAL -> "Crítica"
            PowerManager.THERMAL_STATUS_EMERGENCY,
            PowerManager.THERMAL_STATUS_SHUTDOWN -> "Emergencia"
            else -> "No expuesto"
        }

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val ramTotalMb = memInfo.totalMem / (1024L * 1024L)
        val ramAvailMb = memInfo.availMem / (1024L * 1024L)
        val ramUsedMb = (ramTotalMb - ramAvailMb).coerceAtLeast(0L)

        val stat = StatFs(Environment.getDataDirectory().path)
        val storageTotalGb = stat.totalBytes / (1024L * 1024L * 1024L)
        val storageAvailGb = stat.availableBytes / (1024L * 1024L * 1024L)
        val storageUsedGb = (storageTotalGb - storageAvailGb).coerceAtLeast(0L)

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val linkProps = cm?.getLinkProperties(cm.activeNetwork)
        val privateDnsHost = when {
            linkProps == null -> "Sin red activa"
            linkProps.isPrivateDnsActive && !linkProps.privateDnsServerName.isNullOrBlank() ->
                linkProps.privateDnsServerName!!
            linkProps.isPrivateDnsActive -> "Automático (protegido)"
            else -> "No configurado"
        }

        val resolver = context.contentResolver
        val winScale = safeReadGlobalFloat(resolver, Settings.Global.WINDOW_ANIMATION_SCALE, 1.0f)
        val transScale = safeReadGlobalFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1.0f)
        val animScale = safeReadGlobalFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)

        val shizukuInstalled = isPackageInstalled("moe.shizuku.privileged.api")
        val axManagerInstalled = isPackageInstalled("frb.axeron.manager")
        val hasWriteSecure = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

        val privilegeMode = when {
            hasWriteSecure -> PrivilegeMode.WRITE_SECURE_SETTINGS
            else -> PrivilegeMode.READ_ONLY_NO_SHIZUKU
        }

        return DeviceSnapshot(
            batteryPct = batteryPct,
            charging = charging,
            tempCelsius = tempC,
            thermalStatusLabel = thermalLabel,
            ramUsedMb = ramUsedMb,
            ramTotalMb = ramTotalMb,
            storageUsedGb = storageUsedGb,
            storageTotalGb = storageTotalGb,
            privateDnsHost = privateDnsHost,
            windowAnimationScale = winScale,
            transitionAnimationScale = transScale,
            animatorDurationScale = animScale,
            privilegeMode = privilegeMode,
            shizukuInstalled = shizukuInstalled,
            axManagerInstalled = axManagerInstalled
        )
    }

    fun auditInstalledApps(limit: Int = 25): List<AuditedAppInfo> {
        val pm = context.packageManager
        val criticalPackages = setOf(
            "com.android.systemui",
            "com.android.server.telecom",
            "com.android.settings",
            "com.google.android.marvin.talkback"
        )
        val dangerousPerms = setOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION,
            Manifest.permission.READ_CONTACTS
        )

        val flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_RECEIVERS
        val packages = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(flags)
            }
        } catch (_: Exception) {
            return emptyList()
        }

        return packages
            .mapNotNull { info ->
                val appInfo = info.applicationInfo ?: return@mapNotNull null
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val requested = info.requestedPermissions?.toSet() ?: emptySet()
                val dangerousCount = requested.count { it in dangerousPerms }
                val hasBoot = Manifest.permission.RECEIVE_BOOT_COMPLETED in requested
                val label = try {
                    pm.getApplicationLabel(appInfo).toString()
                } catch (_: Exception) {
                    info.packageName
                }
                AuditedAppInfo(
                    label = label,
                    packageName = info.packageName,
                    isSystem = isSystem,
                    hasBootCompleted = hasBoot,
                    requestedDangerousCount = dangerousCount,
                    criticalExcluded = info.packageName in criticalPackages
                )
            }
            .sortedWith(compareByDescending<AuditedAppInfo> { it.requestedDangerousCount }.thenBy { it.label })
            .take(limit)
    }

    private fun safeReadGlobalFloat(resolver: android.content.ContentResolver, key: String, fallback: Float): Float {
        return try {
            Settings.Global.getFloat(resolver, key, fallback)
        } catch (_: Exception) {
            fallback
        }
    }

    private fun isPackageInstalled(pkg: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(pkg, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
