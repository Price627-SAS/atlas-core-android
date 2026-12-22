package com.atlascore.android.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atlascore.android.core.data.AtlasRepository
import com.atlascore.android.core.engine.PsevjEngine
import com.atlascore.android.core.engine.PsevjRequest
import com.atlascore.android.core.model.AllowlistRule
import com.atlascore.android.core.model.AnimationScale
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.AuditedAppInfo
import com.atlascore.android.core.model.BlacklistEntry
import com.atlascore.android.core.model.DeviceSnapshot
import com.atlascore.android.core.model.JournalEntry
import com.atlascore.android.core.model.JournalStatus
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.model.ThemePreset
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.security.EncryptedJournalStore
import com.atlascore.android.core.security.Sha256ChainVerifier
import com.atlascore.android.core.system.AnimationController
import com.atlascore.android.core.system.DeviceInspector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AtlasViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AtlasRepository(application)
    private val inspector = DeviceInspector(application)
    private val animationController = AnimationController(application)
    private val allowlistExecutor = AllowlistExecutor()
    private val psevjEngine = PsevjEngine(allowlistExecutor)
    private val journalStore = EncryptedJournalStore(application)

    val persistedState: StateFlow<AtlasPersistedState> = repository.stateFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AtlasPersistedState())

    private val _snapshot = MutableStateFlow(DeviceSnapshot())
    val snapshot: StateFlow<DeviceSnapshot> = _snapshot.asStateFlow()

    private val _journal = MutableStateFlow<List<JournalEntry>>(emptyList())
    val journal: StateFlow<List<JournalEntry>> = _journal.asStateFlow()

    private val _auditedApps = MutableStateFlow<List<AuditedAppInfo>>(emptyList())
    val auditedApps: StateFlow<List<AuditedAppInfo>> = _auditedApps.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        refreshDevice()
        viewModelScope.launch {
            val loaded = journalStore.load()
            _journal.value = loaded.entries
            if (loaded.keyInvalidated) {
                repository.update { it.copy(keyInvalidationDetected = true) }
                _statusMessage.value = "Se detectó clave de diario invalidada; copia en cuarentena conservada."
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            _auditedApps.value = inspector.auditInstalledApps()
        }
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun refreshDevice() {
        _snapshot.value = inspector.captureSnapshot()
    }

    fun setTheme(preset: ThemePreset) {
        viewModelScope.launch {
            repository.update { it.copy(themePreset = preset) }
        }
    }

    fun applyAnimationScale(scale: AnimationScale) {
        viewModelScope.launch {
            val snap = inspector.captureSnapshot()
            _snapshot.value = snap
            val currentState = persistedState.value
            val before = snap.windowAnimationScale.toString()

            val result = psevjEngine.run(
                request = PsevjRequest(
                    action = "Escala de animación → ${scale.value}x",
                    moduleId = "atlas.animation_scale_override",
                    command = "settings put global window_animation_scale ${scale.value}",
                    risk = RiskLevel.SEGURO,
                    keyPath = "settings.animation_scale",
                    beforeValue = before,
                    afterValue = scale.value,
                    requiresUid2000 = true
                ),
                privilegeMode = snap.privilegeMode,
                tempCelsius = snap.tempCelsius,
                batteryPct = snap.batteryPct,
                charging = snap.charging,
                allowlist = currentState.allowlist,
                blacklist = currentState.blacklist,
                previousEntry = _journal.value.firstOrNull(),
                execute = { animationController.applyAllScales(scale) },
                verify = { animationController.verifyWindowScale(scale) },
                rollback = {
                    val prevFloat = before.toFloatOrNull() ?: 1.0f
                    val prevEnum = AnimationScale.entries.minByOrNull { kotlin.math.abs(it.floatValue - prevFloat) }
                        ?: AnimationScale.X10
                    animationController.applyAllScales(prevEnum)
                }
            )

            _journal.value = journalStore.sealAndPersist(_journal.value, result.entry)
            _snapshot.value = inspector.captureSnapshot()
            _statusMessage.value = result.message
        }
    }

    fun runTodoListo() {
        viewModelScope.launch {
            val snap = inspector.captureSnapshot()
            _snapshot.value = snap

            if (snap.privilegeMode == PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
                val msg = "Modo sin Shizuku: no hay cambios UID 2000 pendientes por aplicar."
                repository.update { it.copy(lastTodoListoMessage = msg) }
                _statusMessage.value = msg
                return@launch
            }

            if (kotlin.math.abs(snap.windowAnimationScale - 0.5f) < 0.02f) {
                val msg = "Ya está óptimo. No se tocó nada."
                repository.update { it.copy(lastTodoListoMessage = msg) }
                _statusMessage.value = msg
                return@launch
            }

            applyAnimationScale(AnimationScale.X05)
            repository.update { it.copy(lastTodoListoMessage = "Animaciones ajustadas a 0.5x (P-S-E-V-J verificado).") }
        }
    }

    fun applyProfile(profileId: String) {
        viewModelScope.launch {
            val current = persistedState.value
            val profile = (AtlasDefaults.builtInProfiles + current.customProfiles)
                .firstOrNull { it.id == profileId } ?: return@launch
            val snap = inspector.captureSnapshot()
            repository.update {
                it.copy(
                    activeProfileId = profile.id,
                    savedExitAnimationScale = it.savedExitAnimationScale ?: snap.windowAnimationScale.toString()
                )
            }
            if (snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
                applyAnimationScale(profile.animationScale)
            } else {
                _statusMessage.value = "Perfil «${profile.name}» guardado (solo lectura de animaciones sin Shizuku)."
            }
        }
    }

    fun exitProfileAndRestore() {
        viewModelScope.launch {
            val saved = persistedState.value.savedExitAnimationScale?.toFloatOrNull() ?: 1.0f
            val target = AnimationScale.entries.minByOrNull { kotlin.math.abs(it.floatValue - saved) }
                ?: AnimationScale.X10
            repository.update { it.copy(activeProfileId = "diario", savedExitAnimationScale = null) }
            if (inspector.captureSnapshot().privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
                applyAnimationScale(target)
            } else {
                _statusMessage.value = "Perfil restaurado a Diario."
            }
        }
    }

    fun toggleAllowlistRule(id: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.update { state ->
                state.copy(allowlist = state.allowlist.map { if (it.id == id) it.copy(enabled = enabled) else it })
            }
        }
    }

    fun addAllowlistRule(prefix: String, subcommand: String, allowedValues: String) {
        if (allowlistExecutor.hasInjectionCharacters(prefix) || allowlistExecutor.hasInjectionCharacters(subcommand)) {
            _statusMessage.value = "Rechazado: se detectaron metacaracteres de inyección."
            return
        }
        viewModelScope.launch {
            val rule = AllowlistRule(
                id = "wl.custom_${System.currentTimeMillis()}",
                prefix = prefix.trim(),
                subcommand = subcommand.trim(),
                allowedValues = allowedValues.trim(),
                risk = RiskLevel.AVANZADO,
                enabled = true,
                description = "Regla personalizada añadida por el usuario.",
                isFactory = false
            )
            repository.update { it.copy(allowlist = listOf(rule) + it.allowlist) }
            _statusMessage.value = "Regla añadida a la Lista Blanca."
        }
    }

    fun restoreFactoryAllowlist() {
        viewModelScope.launch {
            repository.update { it.copy(allowlist = AtlasDefaults.factoryAllowlist) }
            _statusMessage.value = "Lista Blanca restaurada a valores de fábrica."
        }
    }

    fun unlockBlacklistEntry(entry: BlacklistEntry) {
        viewModelScope.launch {
            repository.update { state ->
                state.copy(
                    blacklist = state.blacklist.map {
                        if (it.id == entry.id) it.copy(protected = false, unlockedAtIso = java.time.Instant.now().toString())
                        else it
                    }
                )
            }
            _statusMessage.value = "Desbloqueo de Riesgo registrado: ${entry.target}."
        }
    }

    fun protectBlacklistEntry(id: String) {
        viewModelScope.launch {
            repository.update { state ->
                state.copy(blacklist = state.blacklist.map { if (it.id == id) it.copy(protected = true, unlockedAtIso = null) else it })
            }
        }
    }

    fun verifyJournalIntegrity(): String {
        val result = Sha256ChainVerifier.verify(_journal.value)
        val msg = if (result.valid) {
            "Cadena SHA-256 íntegra (${result.checked} entradas)."
        } else {
            "Discrepancia detectada en ${result.brokenAtId}."
        }
        _statusMessage.value = msg
        return msg
    }

    fun decryptJournalPayload(entry: JournalEntry): String {
        return try {
            journalStore.decryptEntry(entry)
        } catch (_: Exception) {
            "No se pudo descifrar con la clave actual de Android Keystore."
        }
    }

    fun rollbackEntry(entry: JournalEntry) {
        if (!entry.reversible || entry.rolledBack) return
        viewModelScope.launch {
            val prevFloat = entry.beforeValue?.toString()?.toFloatOrNull()
            if (prevFloat != null && entry.keyPath == "settings.animation_scale") {
                val enumScale = AnimationScale.entries.minByOrNull { kotlin.math.abs(it.floatValue - prevFloat) }
                    ?: AnimationScale.X10
                animationController.applyAllScales(enumScale)
            }
            val updated = _journal.value.map {
                if (it.id == entry.id) it.copy(rolledBack = true, status = JournalStatus.ROLLED_BACK) else it
            }
            _journal.value = updated
            journalStore.saveListAtomic(updated)
            _snapshot.value = inspector.captureSnapshot()
            _statusMessage.value = "Rollback aplicado: ${entry.action}"
        }
    }
}
