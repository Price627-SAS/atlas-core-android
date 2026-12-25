package com.atlascore.android.core.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import java.util.Locale

enum class CriticalPermissionId {
    BATTERY,
    AUTOSTART,
    OVERLAY,
    ACCESSIBILITY
}

enum class RealPermissionState(val beginnerLabel: String, val advancedLabel: String) {
    GRANTED("Permitido", "Concedido (sonda real)"),
    DENIED("Pendiente", "DENIED — No concedido (sonda real)"),
    NOT_VERIFIABLE("No verificable", "UNKNOWN — No verificable por API")
}

data class OemPermissionCheckResult(
    val id: CriticalPermissionId,
    val titleBeginner: String,
    val titleAdvanced: String,
    val plainReason: String,
    val state: RealPermissionState,
    val manualFallback: String,
    val techHint: String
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
 * Module G — Real OEM detection, honest permission probes, and safe actionable Intents
 * with plain-language Principiante copy and manual fallbacks when OEM blocks direct screens.
 */
object OemPermissionGuides {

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
                plainReason = "Tu teléfono puede cerrar la app para ahorrar energía; toca aquí para permitirlo.",
                state = batteryState,
                manualFallback = "Ajustes → Aplicaciones → Atlas Core → Batería → Sin restricciones.",
                techHint = "PowerManager.isIgnoringBatteryOptimizations · ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"
            ),
            OemPermissionCheckResult(
                id = CriticalPermissionId.AUTOSTART,
                titleBeginner = "Permitir inicio automático",
                titleAdvanced = "Inicio automático OEM (${oem.skin})",
                plainReason = "Ayuda a mantener el cuidado del equipo después de reiniciar el teléfono.",
                state = RealPermissionState.NOT_VERIFIABLE,
                manualFallback = "$autostartHint (Android no permite comprobarlo automáticamente).",
                techHint = "No public API to probe autostart on ${oem.vendor}"
            ),
            OemPermissionCheckResult(
                id = CriticalPermissionId.OVERLAY,
                titleBeginner = "Permitir ventana flotante",
                titleAdvanced = "SYSTEM_ALERT_WINDOW (HUD flotante)",
                plainReason = "Necesario solo si quieres ver el panel flotante encima de tus juegos.",
                state = overlayState,
                manualFallback = "Ajustes → Aplicaciones → Acceso especial → Mostrar sobre otras apps.",
                techHint = "Settings.canDrawOverlays() · ACTION_MANAGE_OVERLAY_PERMISSION"
            ),
            OemPermissionCheckResult(
                id = CriticalPermissionId.ACCESSIBILITY,
                titleBeginner = "Detectar juegos al abrirlos",
                titleAdvanced = "Accesibilidad (canRetrieveWindowContent=false)",
                plainReason = "Opcional: reconoce qué juego abres sin leer mensajes ni contenido de tu pantalla.",
                state = accessibilityState,
                manualFallback = "Ajustes → Accesibilidad → Atlas Core.",
                techHint = "Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES"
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

    /**
     * Attempts to open the exact OEM/Android settings screen safely.
     * Returns false honestly when the device blocks or does not expose the Intent.
     */
    fun openPermissionSettings(context: Context, permissionId: CriticalPermissionId): Boolean {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val candidates: List<Intent> = when (permissionId) {
            CriticalPermissionId.BATTERY -> listOf(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)
            )
            CriticalPermissionId.AUTOSTART -> buildAutostartCandidates(OemCompatibility.detectCurrent().vendor) +
                listOf(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri))
            CriticalPermissionId.OVERLAY -> listOf(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkgUri),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)
            )
            CriticalPermissionId.ACCESSIBILITY -> listOf(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
        }
        val pm = context.packageManager
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = runCatching { intent.resolveActivity(pm) }.getOrNull()
            if (resolved != null) {
                val started = runCatching { context.startActivity(intent); true }.getOrDefault(false)
                if (started) return true
            }
        }
        return false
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
