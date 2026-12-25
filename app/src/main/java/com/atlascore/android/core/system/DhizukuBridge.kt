package com.atlascore.android.core.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.rosan.dhizuku.api.Dhizuku
import com.rosan.dhizuku.api.DhizukuRequestPermissionListener

enum class DhizukuStateKind(val beginnerLabel: String, val advancedLabel: String) {
    NOT_INSTALLED("No instalado", "No instalado (com.rosan.dhizuku)"),
    INSTALLED_INACTIVE("Instalado pero inactivo", "Instalado, servicio IPC inactivo"),
    ACTIVE_NO_PERMISSION("Falta autorizar", "Servicio activo, permiso pendiente"),
    ACTIVE_READY("Listo", "Activo y autorizado (DeviceOwner IPC)"),
    ERROR("Error al comprobar", "Error consultando API Dhizuku")
}

data class DhizukuStatus(
    val kind: DhizukuStateKind = DhizukuStateKind.NOT_INSTALLED,
    val installed: Boolean = false,
    val binderAlive: Boolean = false,
    val permissionGranted: Boolean = false,
    val versionName: String? = null,
    val detail: String = "Aún no se ha comprobado Dhizuku en este dispositivo."
)

/**
 * Module H — Real Dhizuku detection and IPC probe using official `io.github.iamr0s:Dhizuku-API`.
 * Queries installation, `Dhizuku.init(context)` binder state, `Dhizuku.isPermissionGranted()`,
 * and provides `requestPermission()` to launch the real consent sheet. Never fakes active states.
 */
object DhizukuBridge {
    const val DHIZUKU_PACKAGE = "com.rosan.dhizuku"
    const val DHIZUKU_PERMISSION = "com.rosan.dhizuku.permission.API"

    /**
     * Pure state classifier tested directly on JVM without Android framework.
     */
    fun evaluateDhizukuState(
        installed: Boolean,
        binderAlive: Boolean,
        permissionGranted: Boolean,
        versionName: String? = null,
        errorMessage: String? = null
    ): DhizukuStatus {
        if (!errorMessage.isNullOrBlank()) {
            return DhizukuStatus(
                kind = DhizukuStateKind.ERROR,
                installed = installed,
                binderAlive = binderAlive,
                permissionGranted = false,
                versionName = versionName,
                detail = "No se pudo consultar Dhizuku ($errorMessage)."
            )
        }
        if (!installed) {
            return DhizukuStatus(
                kind = DhizukuStateKind.NOT_INSTALLED,
                installed = false,
                binderAlive = false,
                permissionGranted = false,
                detail = "Dhizuku no está instalado. Es opcional; puedes seguir usando Shizuku o modo solo lectura."
            )
        }
        if (!binderAlive) {
            return DhizukuStatus(
                kind = DhizukuStateKind.INSTALLED_INACTIVE,
                installed = true,
                binderAlive = false,
                permissionGranted = false,
                detail = "Dhizuku está instalado, pero su servicio aún no está activo. Ábrelo y actívalo primero."
            )
        }
        return if (permissionGranted) {
            DhizukuStatus(
                kind = DhizukuStateKind.ACTIVE_READY,
                installed = true,
                binderAlive = true,
                permissionGranted = true,
                versionName = versionName,
                detail = "Dhizuku activo y autorizado como vía independiente."
            )
        } else {
            DhizukuStatus(
                kind = DhizukuStateKind.ACTIVE_NO_PERMISSION,
                installed = true,
                binderAlive = true,
                permissionGranted = false,
                versionName = versionName,
                detail = "Dhizuku está activo, pero falta pulsar «Solicitar permiso» para autorizar a Atlas Core."
            )
        }
    }

    fun queryStatus(context: Context): DhizukuStatus {
        val installed = runCatching {
            context.packageManager.getPackageInfo(DHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)

        if (!installed) {
            return evaluateDhizukuState(installed = false, binderAlive = false, permissionGranted = false)
        }

        val initOk = runCatching { Dhizuku.init(context.applicationContext) }.getOrElse { err ->
            val msg = err.message ?: err.javaClass.simpleName
            return evaluateDhizukuState(
                installed = true,
                binderAlive = false,
                permissionGranted = false,
                errorMessage = if (msg.contains("Security", ignoreCase = true)) msg else null
            )
        }

        if (!initOk) {
            return evaluateDhizukuState(installed = true, binderAlive = false, permissionGranted = false)
        }

        val versionLabel = runCatching { Dhizuku.getVersionName() }.getOrNull()
        val granted = runCatching { Dhizuku.isPermissionGranted() }.getOrDefault(false)

        return evaluateDhizukuState(
            installed = true,
            binderAlive = true,
            permissionGranted = granted,
            versionName = versionLabel
        )
    }

    /**
     * Triggers official Dhizuku permission dialog via IPC when service is active.
     * Calls [onResult] with true when granted, false if denied or unavailable.
     */
    fun requestPermission(context: Context, onResult: (Boolean) -> Unit) {
        val initOk = runCatching { Dhizuku.init(context.applicationContext) }.getOrDefault(false)
        if (!initOk) {
            onResult(false)
            return
        }
        if (runCatching { Dhizuku.isPermissionGranted() }.getOrDefault(false)) {
            onResult(true)
            return
        }
        runCatching {
            Dhizuku.requestPermission(object : DhizukuRequestPermissionListener() {
                override fun onRequestPermission(grantResult: Int) {
                    onResult(grantResult == PackageManager.PERMISSION_GRANTED)
                }
            })
        }.onFailure {
            onResult(false)
        }
    }

    fun openDhizukuApp(context: Context): Boolean {
        val launch: Intent? = context.packageManager.getLaunchIntentForPackage(DHIZUKU_PACKAGE)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching { context.startActivity(launch); true }.getOrDefault(false)
        }
        return false
    }

    fun explainActiveBridge(
        shizukuActive: Boolean,
        dhizukuReady: Boolean,
        isBeginner: Boolean
    ): String = when {
        shizukuActive && dhizukuReady -> if (isBeginner) {
            "Tienes dos asistentes listos. Atlas Core usa el principal para ajustes y deja el segundo como apoyo."
        } else {
            "Shizuku (UID 2000) y Dhizuku (DeviceOwner IPC) activos; Shizuku es la vía primaria."
        }
        shizukuActive -> if (isBeginner) {
            "Vía activa: Asistente principal (Shizuku)."
        } else {
            "Vía activa: Shizuku (UID 2000). Dhizuku permanece separado."
        }
        dhizukuReady -> if (isBeginner) {
            "Vía activa: Asistente secundario (Dhizuku)."
        } else {
            "Vía activa: Dhizuku (DeviceOwner IPC). Shizuku no está activo."
        }
        else -> if (isBeginner) {
            "Ningún asistente conectado. Atlas Core funciona en modo seguro de solo lectura."
        } else {
            "Sin vía privilegiada activa (solo lectura)."
        }
    }
}
