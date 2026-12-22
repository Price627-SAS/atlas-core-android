package com.atlascore.android.core.engine

import com.atlascore.android.core.model.AllowlistRule
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.BlacklistEntry
import com.atlascore.android.core.model.JournalEntry
import com.atlascore.android.core.model.JournalStatus
import com.atlascore.android.core.model.JournalStepTrace
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.security.Sha256ChainVerifier
import com.atlascore.android.core.security.ThermalGuard
import java.time.Instant
import java.util.UUID

data class PsevjRequest(
    val action: String,
    val moduleId: String,
    val command: String,
    val risk: RiskLevel,
    val keyPath: String? = null,
    val beforeValue: String? = null,
    val afterValue: String? = null,
    val requiresUid2000: Boolean = false,
    val requiresFstrimGuards: Boolean = false,
    val reversible: Boolean = true,
    val riskOverrideConfirmed: Boolean = false
)

data class PsevjResult(
    val ok: Boolean,
    val status: JournalStatus,
    val message: String,
    val entry: JournalEntry
)

/**
 * Pure Kotlin transactional P-S-E-V-J engine:
 * Pre-check -> Snapshot -> Execute -> Verify -> Journal.
 * Automatically rolls back and emits FAILED_VERIFICATION if verification fails.
 */
class PsevjEngine(
    private val allowlistExecutor: AllowlistExecutor = AllowlistExecutor(),
    private val nowProvider: () -> String = { Instant.now().toString() }
) {
    fun run(
        request: PsevjRequest,
        privilegeMode: PrivilegeMode,
        tempCelsius: Float,
        batteryPct: Int,
        charging: Boolean,
        allowlist: List<AllowlistRule>,
        blacklist: List<BlacklistEntry>,
        previousEntry: JournalEntry?,
        execute: () -> Boolean,
        verify: () -> Boolean,
        rollback: () -> Unit
    ): PsevjResult {
        val id = "tx_${UUID.randomUUID().toString().take(8)}"
        val seq = (previousEntry?.seq ?: 0L) + 1L
        val prevHash = previousEntry?.hash ?: AtlasDefaults.GENESIS_HASH
        val steps = mutableListOf<JournalStepTrace>()

        fun buildEntry(status: JournalStatus, reversible: Boolean, rolledBack: Boolean): JournalEntry {
            val ts = nowProvider()
            val hash = Sha256ChainVerifier.computeEntryHash(
                prevHash = prevHash,
                id = id,
                timestampIso = ts,
                command = request.command,
                status = status.name,
                ciphertextBase64 = ""
            )
            return JournalEntry(
                id = id,
                seq = seq,
                timestampIso = ts,
                action = request.action,
                moduleId = request.moduleId,
                command = request.command,
                risk = request.risk,
                status = status,
                reversible = reversible,
                rolledBack = rolledBack,
                keyPath = request.keyPath,
                beforeValue = request.beforeValue,
                afterValue = request.afterValue,
                steps = steps.toList(),
                prevHash = prevHash,
                hash = hash
            )
        }

        // 1. Pre-check: privileges, thermal guards, fstrim energy, allowlist
        if (request.requiresUid2000 && privilegeMode == PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
            steps += JournalStepTrace("Pre-check", "blocked", "Modo sin Shizuku: requiere UID 2000 o WRITE_SECURE_SETTINGS.", nowProvider())
            steps += JournalStepTrace("Journal", "ok", "Bloqueo auditado.", nowProvider())
            return PsevjResult(false, JournalStatus.BLOCKED_PRIVILEGE, "Solo lectura sin Shizuku.", buildEntry(JournalStatus.BLOCKED_PRIVILEGE, false, false))
        }

        val thermalDecision = if (request.requiresFstrimGuards) {
            ThermalGuard.checkFstrimAllowed(tempCelsius, batteryPct, charging)
        } else {
            ThermalGuard.checkWriteAllowed(tempCelsius, request.riskOverrideConfirmed)
        }
        if (!thermalDecision.allowed) {
            steps += JournalStepTrace("Pre-check", "blocked", thermalDecision.reason, nowProvider())
            steps += JournalStepTrace("Journal", "ok", "Bloqueo térmico auditado.", nowProvider())
            return PsevjResult(false, JournalStatus.BLOCKED_THERMAL, thermalDecision.reason, buildEntry(JournalStatus.BLOCKED_THERMAL, false, false))
        }

        val validation = allowlistExecutor.validate(request.command, allowlist, blacklist)
        if (!validation.allowed && !request.riskOverrideConfirmed) {
            steps += JournalStepTrace("Pre-check", "blocked", validation.reason, nowProvider())
            steps += JournalStepTrace("Journal", "ok", "Rechazo de Allowlist auditado.", nowProvider())
            return PsevjResult(false, JournalStatus.BLOCKED_ALLOWLIST, validation.reason, buildEntry(JournalStatus.BLOCKED_ALLOWLIST, false, false))
        }
        steps += JournalStepTrace("Pre-check", "ok", if (request.riskOverrideConfirmed) "Confirmación explícita de Riesgo." else validation.reason, nowProvider())

        // 2. Snapshot
        steps += JournalStepTrace("Snapshot", "ok", "Instantánea: ${request.keyPath ?: request.moduleId} = ${request.beforeValue ?: "prev"}", nowProvider())

        // 3. Execute
        val executedOk = execute()
        if (!executedOk) {
            steps += JournalStepTrace("Execute", "fail", "La ejecución no aplicó cambios. Rollback preventivo.", nowProvider())
            rollback()
            steps += JournalStepTrace("Journal", "ok", "Fallo registrado.", nowProvider())
            return PsevjResult(false, JournalStatus.ROLLED_BACK, "No se pudo aplicar el cambio.", buildEntry(JournalStatus.ROLLED_BACK, false, true))
        }
        steps += JournalStepTrace("Execute", "ok", "Ejecutado: ${request.command}", nowProvider())

        // 4. Verify
        val verified = verify()
        if (!verified) {
            rollback()
            steps += JournalStepTrace("Verify", "fail", "Verificación fallida; rollback automático ejecutado.", nowProvider())
            steps += JournalStepTrace("Journal", "ok", "Marcado FAILED_VERIFICATION.", nowProvider())
            return PsevjResult(
                ok = false,
                status = JournalStatus.FAILED_VERIFICATION,
                message = "FAILED_VERIFICATION: cambio revertido automáticamente.",
                entry = buildEntry(JournalStatus.FAILED_VERIFICATION, false, true)
            )
        }
        steps += JournalStepTrace("Verify", "ok", "Estado posterior verificado.", nowProvider())

        // 5. Journal
        val finalStatus = if (request.riskOverrideConfirmed) JournalStatus.RISK_OVERRIDE else JournalStatus.OK
        steps += JournalStepTrace("Journal", "ok", "Listo para sellado cifrado AES-256-GCM.", nowProvider())
        return PsevjResult(true, finalStatus, "Aplicado y verificado.", buildEntry(finalStatus, request.reversible, false))
    }
}
