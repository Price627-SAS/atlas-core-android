package com.atlascore.android.core.engine

import com.atlascore.android.core.model.AllowlistRule
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.BlacklistEntry
import com.atlascore.android.core.model.JournalActor
import com.atlascore.android.core.model.JournalEntry
import com.atlascore.android.core.model.JournalStatus
import com.atlascore.android.core.model.JournalStepTrace
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.model.StorageProbeStatus
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.security.Sha256ChainVerifier
import com.atlascore.android.core.security.ThermalGuard
import java.time.Instant
import java.util.UUID

data class StepOutcome(
    val ok: Boolean,
    val detail: String = "",
    val probeStatus: StorageProbeStatus = StorageProbeStatus.NOT_APPLICABLE,
    val exitCode: Int? = null
)

data class PsevjRequest(
    val action: String,
    val moduleId: String,
    val command: String,
    val risk: RiskLevel,
    val actor: JournalActor = JournalActor.USER,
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
 * Automatically rolls back and emits detailed exitCode/stdout/stderr diagnostics on failure.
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
    ): PsevjResult = runDetailed(
        request = request,
        privilegeMode = privilegeMode,
        tempCelsius = tempCelsius,
        batteryPct = batteryPct,
        charging = charging,
        allowlist = allowlist,
        blacklist = blacklist,
        previousEntry = previousEntry,
        execute = { StepOutcome(execute()) },
        verify = { StepOutcome(verify()) },
        rollback = rollback
    )

    fun runDetailed(
        request: PsevjRequest,
        privilegeMode: PrivilegeMode,
        tempCelsius: Float,
        batteryPct: Int,
        charging: Boolean,
        allowlist: List<AllowlistRule>,
        blacklist: List<BlacklistEntry>,
        previousEntry: JournalEntry?,
        execute: () -> StepOutcome,
        verify: () -> StepOutcome,
        rollback: () -> Unit
    ): PsevjResult {
        val id = "tx_${UUID.randomUUID().toString().take(8)}"
        val seq = (previousEntry?.seq ?: 0L) + 1L
        val prevHash = previousEntry?.hash ?: AtlasDefaults.GENESIS_HASH
        val steps = mutableListOf<JournalStepTrace>()

        fun buildEntry(
            status: JournalStatus,
            reversible: Boolean,
            rolledBack: Boolean,
            diagSummary: String = "",
            probeStatus: StorageProbeStatus = StorageProbeStatus.NOT_APPLICABLE,
            exitCode: Int? = null
        ): JournalEntry {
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
                probeStatus = probeStatus,
                exitCode = exitCode,
                reversible = reversible,
                rolledBack = rolledBack,
                keyPath = request.keyPath,
                beforeValue = request.beforeValue,
                afterValue = request.afterValue,
                diagnosticDetail = diagSummary,
                steps = steps.toList(),
                prevHash = prevHash,
                hash = hash,
                actor = request.actor
            )
        }

        // 1. Pre-check: privileges, thermal guards, fstrim energy, allowlist
        if (request.requiresUid2000 && privilegeMode == PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
            val reason = "Modo sin Shizuku: requiere UID 2000 o WRITE_SECURE_SETTINGS."
            steps += JournalStepTrace("Pre-check", "blocked", reason, nowProvider())
            steps += JournalStepTrace("Journal", "ok", "Bloqueo auditado.", nowProvider())
            return PsevjResult(false, JournalStatus.BLOCKED_PRIVILEGE, reason, buildEntry(JournalStatus.BLOCKED_PRIVILEGE, false, false, reason))
        }

        val thermalDecision = if (request.requiresFstrimGuards) {
            ThermalGuard.checkFstrimAllowed(tempCelsius, batteryPct, charging)
        } else {
            ThermalGuard.checkWriteAllowed(tempCelsius, request.riskOverrideConfirmed)
        }
        if (!thermalDecision.allowed) {
            steps += JournalStepTrace("Pre-check", "blocked", thermalDecision.reason, nowProvider())
            steps += JournalStepTrace("Journal", "ok", "Bloqueo térmico auditado.", nowProvider())
            return PsevjResult(false, JournalStatus.BLOCKED_THERMAL, thermalDecision.reason, buildEntry(JournalStatus.BLOCKED_THERMAL, false, false, thermalDecision.reason))
        }

        val validation = allowlistExecutor.validate(request.command, allowlist, blacklist)
        if (!validation.allowed && !request.riskOverrideConfirmed) {
            steps += JournalStepTrace("Pre-check", "blocked", validation.reason, nowProvider())
            steps += JournalStepTrace("Journal", "ok", "Rechazo de Allowlist auditado.", nowProvider())
            return PsevjResult(
                ok = false,
                status = JournalStatus.BLOCKED_ALLOWLIST,
                message = validation.reason,
                entry = buildEntry(JournalStatus.BLOCKED_ALLOWLIST, false, false, validation.reason)
            )
        }
        steps += JournalStepTrace(
            "Pre-check",
            "ok",
            if (request.riskOverrideConfirmed) "Confirmación explícita de Riesgo." else validation.reason,
            nowProvider()
        )

        // 2. Snapshot
        steps += JournalStepTrace("Snapshot", "ok", "Instantánea: ${request.keyPath ?: request.moduleId} = ${request.beforeValue ?: "prev"}", nowProvider())

        // 3. Execute
        val execOutcome = execute()
        if (!execOutcome.ok) {
            val failDetail = execOutcome.detail.ifBlank { "La ejecución no aplicó cambios." }
            steps += JournalStepTrace("Execute", "fail", "$failDetail Rollback preventivo.", nowProvider())
            runCatching { rollback() }
            steps += JournalStepTrace("Journal", "ok", "Fallo registrado: $failDetail", nowProvider())
            return PsevjResult(
                ok = false,
                status = JournalStatus.ROLLED_BACK,
                message = "ROLLED_BACK: $failDetail",
                entry = buildEntry(JournalStatus.ROLLED_BACK, false, true, failDetail)
            )
        }
        steps += JournalStepTrace(
            "Execute",
            "ok",
            execOutcome.detail.ifBlank { "Ejecutado: ${request.command}" },
            nowProvider()
        )

        // 4. Verify
        val verifyOutcome = verify()
        if (!verifyOutcome.ok) {
            runCatching { rollback() }
            val verifyDetail = verifyOutcome.detail.ifBlank { "Verificación posterior no coincidió." }
            steps += JournalStepTrace("Verify", "fail", "$verifyDetail Rollback automático ejecutado.", nowProvider())
            steps += JournalStepTrace("Journal", "ok", "Marcado FAILED_VERIFICATION: $verifyDetail", nowProvider())
            return PsevjResult(
                ok = false,
                status = JournalStatus.FAILED_VERIFICATION,
                message = "FAILED_VERIFICATION: $verifyDetail",
                entry = buildEntry(
                    status = JournalStatus.FAILED_VERIFICATION,
                    reversible = false,
                    rolledBack = true,
                    diagSummary = verifyDetail,
                    probeStatus = StorageProbeStatus.PROBE_FAILED,
                    exitCode = execOutcome.exitCode
                )
            )
        }
        val isNoProbe = verifyOutcome.probeStatus == StorageProbeStatus.APPLIED_NO_PROBE
        steps += JournalStepTrace(
            "Verify",
            if (isNoProbe) "blocked" else "ok",
            if (isNoProbe) {
                verifyOutcome.detail.ifBlank { "Aplicado, sin comprobación posterior; no verificado." }
            } else {
                verifyOutcome.detail.ifBlank { "Estado posterior verificado." }
            },
            nowProvider()
        )

        // 5. Journal
        val finalStatus = if (request.riskOverrideConfirmed) JournalStatus.RISK_OVERRIDE else JournalStatus.OK
        val okDetail = verifyOutcome.detail.ifBlank { execOutcome.detail }
        steps += JournalStepTrace(
            "Journal",
            "ok",
            if (isNoProbe) {
                "Guardado como Aplicado sin sonda (no verificado)."
            } else {
                "Listo para sellado cifrado AES-256-GCM."
            },
            nowProvider()
        )
        return PsevjResult(
            ok = true,
            status = finalStatus,
            message = if (isNoProbe) {
                "Aplicado, sin comprobación posterior; no verificado."
            } else {
                "Aplicado y verificado. ${if (okDetail.isNotBlank()) "($okDetail)" else ""}".trim()
            },
            entry = buildEntry(
                status = finalStatus,
                reversible = request.reversible,
                rolledBack = false,
                diagSummary = okDetail,
                probeStatus = verifyOutcome.probeStatus,
                exitCode = execOutcome.exitCode
            )
        )
    }
}
