package com.atlascore.android.core.automation

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings

data class DndApplyResult(
    val applied: Boolean,
    val prevFilter: Int?,
    val activeFilter: Int?,
    val needsPolicyAccess: Boolean = false,
    val detail: String
)

/**
 * Manages native NotificationManager interruption filters cleanly without root.
 * Captures the user's previous filter on game start and restores it verbatim on exit.
 */
class NotificationPolicyController(context: Context) {

    private val appContext = context.applicationContext

    fun hasPolicyAccess(): Boolean {
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return runCatching { nm.isNotificationPolicyAccessGranted }.getOrDefault(false)
    }

    fun openPolicyAccessSettings(): Boolean {
        return runCatching {
            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun applyInGameDnd(alarmsOnly: Boolean = false): DndApplyResult {
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return DndApplyResult(
                applied = false,
                prevFilter = null,
                activeFilter = null,
                detail = "NotificationManager no disponible."
            )
        val granted = runCatching { nm.isNotificationPolicyAccessGranted }.getOrDefault(false)
        if (!granted) {
            return DndApplyResult(
                applied = false,
                prevFilter = null,
                activeFilter = null,
                needsPolicyAccess = true,
                detail = "Permiso de acceso a No Molestar pendiente."
            )
        }
        val prev = runCatching { nm.currentInterruptionFilter }.getOrNull()
        val target = if (alarmsOnly) {
            NotificationManager.INTERRUPTION_FILTER_ALARMS
        } else {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        }
        return runCatching {
            nm.setInterruptionFilter(target)
            DndApplyResult(
                applied = true,
                prevFilter = prev,
                activeFilter = target,
                detail = "Filtro DND aplicado (prev=${filterLabel(prev)} → ${filterLabel(target)})."
            )
        }.getOrElse { err ->
            DndApplyResult(
                applied = false,
                prevFilter = prev,
                activeFilter = prev,
                detail = "Error aplicando filtro DND: ${err.message ?: err.javaClass.simpleName}"
            )
        }
    }

    fun restoreInterruptionFilter(savedPrevFilter: Int?): Boolean {
        if (savedPrevFilter == null) return false
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        val granted = runCatching { nm.isNotificationPolicyAccessGranted }.getOrDefault(false)
        if (!granted) return false
        val safeTarget = if (savedPrevFilter in VALID_FILTERS) {
            savedPrevFilter
        } else {
            NotificationManager.INTERRUPTION_FILTER_ALL
        }
        return runCatching {
            nm.setInterruptionFilter(safeTarget)
            true
        }.getOrDefault(false)
    }

    companion object {
        private val VALID_FILTERS = setOf(
            NotificationManager.INTERRUPTION_FILTER_ALL,
            NotificationManager.INTERRUPTION_FILTER_PRIORITY,
            NotificationManager.INTERRUPTION_FILTER_NONE,
            NotificationManager.INTERRUPTION_FILTER_ALARMS
        )

        fun filterLabel(filter: Int?): String = when (filter) {
            NotificationManager.INTERRUPTION_FILTER_ALL -> "NORMAL"
            NotificationManager.INTERRUPTION_FILTER_PRIORITY -> "PRIORITY"
            NotificationManager.INTERRUPTION_FILTER_NONE -> "NONE"
            NotificationManager.INTERRUPTION_FILTER_ALARMS -> "ALARMS"
            else -> "UNKNOWN"
        }

        /**
         * Pure transition helper for unit testing NotificationManager state restoration.
         */
        fun computeApplyTransition(
            policyGranted: Boolean,
            currentFilter: Int,
            alarmsOnly: Boolean = false
        ): DndApplyResult {
            if (!policyGranted) {
                return DndApplyResult(
                    applied = false,
                    prevFilter = null,
                    activeFilter = currentFilter,
                    needsPolicyAccess = true,
                    detail = "Requiere permiso ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS."
                )
            }
            val target = if (alarmsOnly) {
                NotificationManager.INTERRUPTION_FILTER_ALARMS
            } else {
                NotificationManager.INTERRUPTION_FILTER_PRIORITY
            }
            return DndApplyResult(
                applied = true,
                prevFilter = currentFilter,
                activeFilter = target,
                needsPolicyAccess = false,
                detail = "DND activado."
            )
        }

        fun computeRestoreFilter(
            policyGranted: Boolean,
            savedPrevFilter: Int?
        ): Int? {
            if (!policyGranted || savedPrevFilter == null) return null
            return if (savedPrevFilter in VALID_FILTERS) {
                savedPrevFilter
            } else {
                NotificationManager.INTERRUPTION_FILTER_ALL
            }
        }
    }
}
