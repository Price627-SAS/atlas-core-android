package com.atlascore.android.ui

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atlascore.android.BuildConfig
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
import com.atlascore.android.core.security.DiagnosticSanitizer
import com.atlascore.android.core.security.EncryptedJournalStore
import com.atlascore.android.core.security.Sha256ChainVerifier
import com.atlascore.android.core.system.AnimationController
import com.atlascore.android.core.system.DeviceInspector
import com.atlascore.android.core.system.ShizukuBridge
import com.atlascore.android.core.system.ShizukuStatus
import java.io.File
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class AtlasViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AtlasRepository(application)
    private val inspector = DeviceInspector(application)
    private val animationController = AnimationController(application)
    private val allowlistExecutor = AllowlistExecutor()
    private val psevjEngine = PsevjEngine(allowlistExecutor)
    private val journalStore = EncryptedJournalStore(application)
    private val shizukuBridge = ShizukuBridge()

    val persistedState: StateFlow<AtlasPersistedState> = repository.stateFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AtlasPersistedState())

    private val _snapshot = MutableStateFlow(DeviceSnapshot())
    val snapshot: StateFlow<DeviceSnapshot> = _snapshot.asStateFlow()

    private val _shizukuStatus = MutableStateFlow(ShizukuStatus())
    val shizukuStatus: StateFlow<ShizukuStatus> = _shizukuStatus.asStateFlow()

    private val _journal = MutableStateFlow<List<JournalEntry>>(emptyList())
    val journal: StateFlow<List<JournalEntry>> = _journal.asStateFlow()

    private val _auditedApps = MutableStateFlow<List<AuditedAppInfo>>(emptyList())
    val auditedApps: StateFlow<List<AuditedAppInfo>> = _auditedApps.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _startupError = MutableStateFlow<String?>(null)
    val startupError: StateFlow<String?> = _startupError.asStateFlow()

    private val _startupWarnings = MutableStateFlow<List<String>>(emptyList())
    val startupWarnings: StateFlow<List<String>> = _startupWarnings.asStateFlow()

    init {
        // Never perform heavy I/O or throw synchronously inside init
        runCatching {
            shizukuBridge.registerListeners {
                viewModelScope.launch(Dispatchers.IO) {
                    refreshDevice()
                }
            }
        }
        bootstrapAsync()
    }

    override fun onCleared() {
        shizukuBridge.unregisterListeners()
        super.onCleared()
    }

    fun retryStartup() {
        _startupError.value = null
        bootstrapAsync()
    }

    private fun bootstrapAsync() {
        viewModelScope.launch(Dispatchers.IO) {
            val warnings = mutableListOf<String>()
            try {
                val szStatus = shizukuBridge.queryStatus()
                _shizukuStatus.value = szStatus
                szStatus.error?.let { warnings += "Shizuku: $it" }

                val inspection = inspector.captureSnapshotSafe(szStatus)
                _snapshot.value = inspection.snapshot
                warnings += inspection.warnings
            } catch (t: Throwable) {
                _startupError.value = DiagnosticSanitizer.redact(
                    "${t.javaClass.simpleName}: ${t.message ?: "Error al inspeccionar el dispositivo."}"
                )
            }

            runCatching {
                val loaded = journalStore.load()
                _journal.value = loaded.entries
                if (loaded.keyInvalidated) {
                    repository.update { it.copy(keyInvalidationDetected = true) }
                    warnings += loaded.errorMessage ?: "Diario en cuarentena por clave invalidada."
                }
            }.onFailure {
                warnings += "Diario: ${it.javaClass.simpleName}"
            }

            runCatching {
                _auditedApps.value = inspector.auditInstalledApps()
            }.onFailure {
                warnings += "Auditoría: ${it.javaClass.simpleName}"
            }

            // Load last recorded crash trace if any (without crashing)
            runCatching {
                val crashFile = File(getApplication<Application>().filesDir, "last_crash.log")
                if (crashFile.exists()) {
                    warnings += "Registro previo de cierre detectado (disponible en diagnóstico redactado)."
                }
            }

            _startupWarnings.value = warnings
        }
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun refreshDevice() {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val inspection = inspector.captureSnapshotSafe(sz)
            _snapshot.value = inspection.snapshot
            if (inspection.warnings.isNotEmpty()) {
                _startupWarnings.value = inspection.warnings
            }
        }
    }

    fun requestShizukuAuthorization() {
        val sz = shizukuBridge.queryStatus()
        _shizukuStatus.value = sz
        if (!sz.binderAlive) {
            _statusMessage.value = "Inicia el servicio Shizuku primero (ADB inalámbrico o root)."
            return
        }
        if (sz.permissionGranted) {
            refreshDevice()
            _statusMessage.value = "Shizuku ya está autorizado (UID ${sz.uid})."
            return
        }
        val requested = shizukuBridge.requestAuthorization()
        if (!requested) {
            _statusMessage.value = "No se pudo abrir el diálogo de Shizuku."
        }
    }

    fun buildRedactedDiagnostics(): String {
        val snap = _snapshot.value
        val sz = _shizukuStatus.value
        val crashLog = runCatching {
            val f = File(getApplication<Application>().filesDir, "last_crash.log")
            if (f.exists()) f.readText(Charsets.UTF_8).take(1500) else "Ninguno"
        }.getOrDefault("No legible")

        val raw = buildString {
            appendLine("Atlas Core ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Android API: ${Build.VERSION.SDK_INT} · ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("PrivilegeMode: ${snap.privilegeMode}")
            appendLine("Shizuku: binder=${sz.binderAlive} granted=${sz.permissionGranted} ver=${sz.shizukuVersion} uid=${sz.uid}")
            appendLine("Battery: ${snap.batteryPct}% charging=${snap.charging} temp=${snap.tempCelsius}C (${snap.thermalStatusLabel})")
            appendLine("RAM: ${snap.ramUsedMb}/${snap.ramTotalMb} MB · Storage: ${snap.storageUsedGb}/${snap.storageTotalGb} GB")
            appendLine("AnimationScales: w=${snap.windowAnimationScale} t=${snap.transitionAnimationScale} a=${snap.animatorDurationScale}")
            appendLine("PrivateDNS: ${snap.privateDnsHost}")
            appendLine("Warnings: ${_startupWarnings.value.joinToString("; ").ifEmpty { "Ninguna" }}")
            appendLine("LastCrash: $crashLog")
        }
        return DiagnosticSanitizer.redact(raw, snap.privateDnsHost)
    }

    fun setTheme(preset: ThemePreset) {
        viewModelScope.launch {
            repository.update { it.copy(themePreset = preset) }
        }
    }

    private fun applyScaleWithPrivilege(scale: AnimationScale, mode: PrivilegeMode): Boolean {
        if (mode == PrivilegeMode.SHIZUKU_UID2000) {
            val s = scale.value
            val r1 = runBlocking(Dispatchers.IO) {
                shizukuBridge.executeValidatedCommand(listOf("settings", "put", "global", "window_animation_scale", s))
            }
            val r2 = runBlocking(Dispatchers.IO) {
                shizukuBridge.executeValidatedCommand(listOf("settings", "put", "global", "transition_animation_scale", s))
            }
            val r3 = runBlocking(Dispatchers.IO) {
                shizukuBridge.executeValidatedCommand(listOf("settings", "put", "global", "animator_duration_scale", s))
            }
            return r1.exitCode == 0 && r2.exitCode == 0 && r3.exitCode == 0
        }
        return animationController.applyAllScales(scale)
    }

    fun applyAnimationScale(scale: AnimationScale) {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val snap = inspector.captureSnapshotSafe(sz).snapshot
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
                execute = { applyScaleWithPrivilege(scale, snap.privilegeMode) },
                verify = { animationController.verifyWindowScale(scale) },
                rollback = {
                    val prevFloat = before.toFloatOrNull() ?: 1.0f
                    val prevEnum = AnimationScale.entries.minByOrNull { kotlin.math.abs(it.floatValue - prevFloat) }
                        ?: AnimationScale.X10
                    applyScaleWithPrivilege(prevEnum, snap.privilegeMode)
                }
            )

            _journal.value = journalStore.sealAndPersist(_journal.value, result.entry)
            _snapshot.value = inspector.captureSnapshotSafe(sz).snapshot
            _statusMessage.value = result.message
        }
    }

    fun runTodoListo() {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap

            if (snap.privilegeMode == PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
                val msg = "Modo sin Shizuku: diagnóstico activo y solo lectura UID 2000."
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
            val sz = shizukuBridge.queryStatus()
            val snap = inspector.captureSnapshotSafe(sz).snapshot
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
            val sz = shizukuBridge.queryStatus()
            if (inspector.captureSnapshotSafe(sz).snapshot.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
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
                        if (it.id == entry.id) it.copy(protected = false, unlockedAtIso = Instant.now().toString())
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

    fun decryptJournalPayload(entry: JournalEntry): String = journalStore.decryptEntry(entry)

    fun rollbackEntry(entry: JournalEntry) {
        if (!entry.reversible || entry.rolledBack) return
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            val mode = inspector.captureSnapshotSafe(sz).snapshot.privilegeMode
            val prevFloat = entry.beforeValue?.toString()?.toFloatOrNull()
            if (prevFloat != null && entry.keyPath == "settings.animation_scale") {
                val enumScale = AnimationScale.entries.minByOrNull { kotlin.math.abs(it.floatValue - prevFloat) }
                    ?: AnimationScale.X10
                applyScaleWithPrivilege(enumScale, mode)
            }
            val updated = _journal.value.map {
                if (it.id == entry.id) it.copy(rolledBack = true, status = JournalStatus.ROLLED_BACK) else it
            }
            _journal.value = updated
            journalStore.saveListAtomic(updated)
            _snapshot.value = inspector.captureSnapshotSafe(sz).snapshot
            _statusMessage.value = "Rollback aplicado: ${entry.action}"
        }
    }
}
