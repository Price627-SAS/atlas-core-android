package com.atlascore.android.core.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import androidx.core.content.ContextCompat

enum class DhizukuStateKind(val beginnerLabel: String, val advancedLabel: String) {
    NOT_INSTALLED("No instalado", "No instalado (com.rosan.dhizuku)"),
    INSTALLED_INACTIVE("Instalado pero inactivo", "Instalado, servicio IPC inactivo"),
    ACTIVE_NO_PERMISSION("Activo sin permiso", "Binder vivo, falta permiso API"),
    ACTIVE_READY("Listo", "Activo y autorizado (DeviceOwner IPC)"),
    ERROR("Error al comprobar", "Error consultando proveedor IPC")
}

data class DhizukuStatus(
    val kind: DhizukuStateKind = DhizukuStateKind.NOT_INSTALLED,
    val installed: Boolean = false,
    val binderAlive: Boolean = false,
    val permissionGranted: Boolean = false,
    val detail: String = "Aún no se ha comprobado Dhizuku en este dispositivo."
)

/**
 * Module H — Real Dhizuku detection and IPC probe without fake connected states.
 * Queries the real package (`com.rosan.dhizuku`), ContentProvider binder, and API permission.
 */
object DhizukuBridge {
    const val DHIZUKU_PACKAGE = "com.rosan.dhizuku"
    const val DHIZUKU_PROVIDER_URI = "content://com.rosan.dhizuku.server.provider"
    const val DHIZUKU_PERMISSION = "com.rosan.dhizuku.permission.API"
    private const val METHOD_GET_BINDER = "GET_BINDER"
    private const val KEY_BINDER = "binder"

    fun queryStatus(context: Context): DhizukuStatus {
        val installed = runCatching {
            context.packageManager.getPackageInfo(DHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)

        if (!installed) {
            return DhizukuStatus(
                kind = DhizukuStateKind.NOT_INSTALLED,
                installed = false,
                binderAlive = false,
                permissionGranted = false,
                detail = "Dhizuku no está instalado. Es opcional; puedes seguir usando Shizuku o modo solo lectura."
            )
        }

        val binderAlive = runCatching {
            val reply: Bundle? = context.contentResolver.call(
                Uri.parse(DHIZUKU_PROVIDER_URI),
                METHOD_GET_BINDER,
                null,
                null
            )
            val binder: IBinder? = reply?.getBinder(KEY_BINDER)
            binder != null && binder.isBinderAlive
        }.getOrElse {
            return DhizukuStatus(
                kind = DhizukuStateKind.INSTALLED_INACTIVE,
                installed = true,
                binderAlive = false,
                permissionGranted = false,
                detail = "Dhizuku está instalado, pero su servicio no respondió (${it.javaClass.simpleName}). Ábrelo y actívalo primero."
            )
        }

        if (!binderAlive) {
            return DhizukuStatus(
                kind = DhizukuStateKind.INSTALLED_INACTIVE,
                installed = true,
                binderAlive = false,
                permissionGranted = false,
                detail = "Dhizuku está instalado pero inactivo. Ábrelo y activa el propietario de dispositivo."
            )
        }

        val granted = ContextCompat.checkSelfPermission(context, DHIZUKU_PERMISSION) ==
            PackageManager.PERMISSION_GRANTED

        return if (granted) {
            DhizukuStatus(
                kind = DhizukuStateKind.ACTIVE_READY,
                installed = true,
                binderAlive = true,
                permissionGranted = true,
                detail = "Dhizuku está activo y autorizado como vía separada de Shizuku."
            )
        } else {
            DhizukuStatus(
                kind = DhizukuStateKind.ACTIVE_NO_PERMISSION,
                installed = true,
                binderAlive = true,
                permissionGranted = false,
                detail = "Dhizuku está activo, pero aún falta conceder permiso a Atlas Core."
            )
        }
    }

    /**
     * Launches Dhizuku's app/permission screen honestly; returns false if unavailable.
     */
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
