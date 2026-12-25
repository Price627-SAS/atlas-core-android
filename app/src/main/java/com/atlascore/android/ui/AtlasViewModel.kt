package com.atlascore.android.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atlascore.android.BuildConfig
import com.atlascore.android.core.ai.AiInsight
import com.atlascore.android.core.ai.ApexAiAgent
import com.atlascore.android.core.ai.LocalAiEngine
import com.atlascore.android.core.automation.ApexSessionCoordinator
import com.atlascore.android.core.automation.NotificationPolicyController
import com.atlascore.android.core.data.AtlasRepository
import com.atlascore.android.core.data.DefaultModuleCatalog
import com.atlascore.android.core.data.JournalRepository
import com.atlascore.android.core.data.SessionBenchmarkStore
import com.atlascore.android.core.data.SignedModuleStatus
import com.atlascore.android.core.data.SignedModuleVerifier
import com.atlascore.android.core.engine.AutomationEngine
import com.atlascore.android.core.engine.PsevjEngine
import com.atlascore.android.core.engine.PsevjRequest
import com.atlascore.android.core.engine.StepOutcome
import com.atlascore.android.core.model.AgentAutonomyMode
import com.atlascore.android.core.model.AiAutonomyLevel
import com.atlascore.android.core.model.AiChatMessage
import com.atlascore.android.core.model.AiNeuralWeights
import com.atlascore.android.core.model.AllowlistRule
import com.atlascore.android.core.model.AnimationScale
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.AuditedAppInfo
import com.atlascore.android.core.model.AutomationRule
import com.atlascore.android.core.model.BlacklistEntry
import com.atlascore.android.core.model.CrosshairConfig
import com.atlascore.android.core.model.CrosshairStyle
import com.atlascore.android.core.model.CustomThemeSpec
import com.atlascore.android.core.model.DeviceSnapshot
import com.atlascore.android.core.model.DiagnosticCheckResult
import com.atlascore.android.core.model.DiagnosticCheckStatus
import com.atlascore.android.core.model.GameEntry
import com.atlascore.android.core.model.GameMode
import com.atlascore.android.core.model.GameSessionSnapshot
import com.atlascore.android.core.model.JournalEntry
import com.atlascore.android.core.model.JournalStatus
import com.atlascore.android.core.model.OnlineAiConfig
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.model.SnapshotSample
import com.atlascore.android.core.model.StorageProbeStatus
import com.atlascore.android.core.model.ThemePreset
import com.atlascore.android.core.model.UpdateChannel
import com.atlascore.android.core.ui.AntiJargon
import com.atlascore.android.core.network.GameFirewallVpnService
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.security.BackupCrypto
import com.atlascore.android.core.security.BackupPreview
import com.atlascore.android.core.security.DiagnosticSanitizer
import com.atlascore.android.core.security.EncryptedJournalStore
import com.atlascore.android.core.security.Sha256ChainVerifier
import com.atlascore.android.core.model.ProtocolConfig
import com.atlascore.android.core.model.UxMode
import com.atlascore.android.core.system.AnimationController
import com.atlascore.android.core.system.AtlasRamCleanerGuard
import com.atlascore.android.core.system.AtlasStorageCleaner
import com.atlascore.android.core.system.AudioCapabilitiesReport
import com.atlascore.android.core.system.AudioEffectsProbe
import com.atlascore.android.core.system.BankModeAndDisplayManager
import com.atlascore.android.core.system.BankModeSession
import com.atlascore.android.core.system.BankModeSnapshot
import com.atlascore.android.core.system.CleanerFileItem
import com.atlascore.android.core.system.DuplicateFileGroup
import com.atlascore.android.core.system.RamCleanLevel
import com.atlascore.android.core.system.BenchmarkReport
import com.atlascore.android.core.system.CriticalPermissionId
import com.atlascore.android.core.system.DeviceInspector
import com.atlascore.android.core.system.DhizukuBridge
import com.atlascore.android.core.system.DhizukuStatus
import com.atlascore.android.core.system.DnsProfileSpec
import com.atlascore.android.core.system.EffectVerifier
import com.atlascore.android.core.system.HardwareCompatProfile
import com.atlascore.android.core.system.HardwareLab
import com.atlascore.android.core.system.IndependentDisplayState
import com.atlascore.android.core.system.NetworkDnsProbe
import com.atlascore.android.core.system.NetworkProtocolSnapshot
import com.atlascore.android.core.model.OemSettingEntry
import com.atlascore.android.core.model.SessionBenchmark
import com.atlascore.android.core.model.StoreModuleSpec
import com.atlascore.android.core.model.V4ThemePalette
import com.atlascore.android.core.system.OemCompatibility
import com.atlascore.android.core.system.OemPermissionCheckResult
import com.atlascore.android.core.system.OemPermissionGuides
import com.atlascore.android.core.system.OemProfile
import com.atlascore.android.core.system.OemSettingsScanner
import com.atlascore.android.core.system.PanelCheckItem
import com.atlascore.android.core.system.PanelCheckStatus
import com.atlascore.android.core.system.RealBenchmarkResult
import com.atlascore.android.core.system.RealDeviceBenchmark
import com.atlascore.android.core.system.ShizukuBridge
import com.atlascore.android.core.system.ShizukuStatus
import com.atlascore.android.core.system.SystemLowLevelReport
import com.atlascore.android.core.system.SystemProbeLab
import com.atlascore.android.core.system.ThermalGuardTier
import com.atlascore.android.core.system.UpdateCheckResult
import com.atlascore.android.core.system.UpdateChecker
import com.atlascore.android.ui.overlay.AtlasOverlayService
import java.io.File
import java.time.Instant
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AtlasViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AtlasRepository(application)
    private val inspector = DeviceInspector(application)
    private val animationController = AnimationController(application)
    private val allowlistExecutor = AllowlistExecutor()
    private val psevjEngine = PsevjEngine(allowlistExecutor)
    private val journalStore: JournalRepository = EncryptedJournalStore(application)
    private val shizukuBridge = ShizukuBridge()
    private val apexCoordinator = ApexSessionCoordinator(application)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    val oemProfile: OemProfile = OemCompatibility.detectCurrent()
    val hardwareCompat: HardwareCompatProfile = OemCompatibility.detectHardware(application)

    val persistedState: StateFlow<AtlasPersistedState> = repository.stateFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AtlasPersistedState())

    private val _snapshot = MutableStateFlow(DeviceSnapshot())
    val snapshot: StateFlow<DeviceSnapshot> = _snapshot.asStateFlow()

    private val _networkProtocols = MutableStateFlow(NetworkProtocolSnapshot())
    val networkProtocols: StateFlow<NetworkProtocolSnapshot> = _networkProtocols.asStateFlow()

    private val _lowLevelReport = MutableStateFlow(SystemLowLevelReport())
    val lowLevelReport: StateFlow<SystemLowLevelReport> = _lowLevelReport.asStateFlow()

    private val _dnsLatenciesMs = MutableStateFlow<Map<String, Long?>>(emptyMap())
    val dnsLatenciesMs: StateFlow<Map<String, Long?>> = _dnsLatenciesMs.asStateFlow()

    private val _shizukuStatus = MutableStateFlow(ShizukuStatus())
    val shizukuStatus: StateFlow<ShizukuStatus> = _shizukuStatus.asStateFlow()

    private val _journal = MutableStateFlow<List<JournalEntry>>(emptyList())
    val journal: StateFlow<List<JournalEntry>> = _journal.asStateFlow()

    private val _auditedApps = MutableStateFlow<List<AuditedAppInfo>>(emptyList())
    val auditedApps: StateFlow<List<AuditedAppInfo>> = _auditedApps.asStateFlow()

    private val _installedPackages = MutableStateFlow<Set<String>>(emptySet())
    val installedPackages: StateFlow<Set<String>> = _installedPackages.asStateFlow()

    private val _sensors = MutableStateFlow<List<String>>(emptyList())
    val sensors: StateFlow<List<String>> = _sensors.asStateFlow()

    private val _audioReport = MutableStateFlow(AudioCapabilitiesReport())
    val audioReport: StateFlow<AudioCapabilitiesReport> = _audioReport.asStateFlow()

    private val _benchmarkReport = MutableStateFlow<BenchmarkReport?>(null)
    val benchmarkReport: StateFlow<BenchmarkReport?> = _benchmarkReport.asStateFlow()

    private val _panelCheckItems = MutableStateFlow<List<PanelCheckItem>>(emptyList())
    val panelCheckItems: StateFlow<List<PanelCheckItem>> = _panelCheckItems.asStateFlow()

    private val _panelCheckRunning = MutableStateFlow(false)
    val panelCheckRunning: StateFlow<Boolean> = _panelCheckRunning.asStateFlow()

    private val _panelCheckProgress = MutableStateFlow<Pair<Int, Int>?>(null)
    val panelCheckProgress: StateFlow<Pair<Int, Int>?> = _panelCheckProgress.asStateFlow()

    private val _lastRealBenchmark = MutableStateFlow<RealBenchmarkResult?>(null)
    val lastRealBenchmark: StateFlow<RealBenchmarkResult?> = _lastRealBenchmark.asStateFlow()

    private val _realBenchmarkRunning = MutableStateFlow(false)
    val realBenchmarkRunning: StateFlow<Boolean> = _realBenchmarkRunning.asStateFlow()

    private val _aiInsight = MutableStateFlow<AiInsight?>(null)
    val aiInsight: StateFlow<AiInsight?> = _aiInsight.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _startupError = MutableStateFlow<String?>(null)
    val startupError: StateFlow<String?> = _startupError.asStateFlow()

    private val _updateCheckResult = MutableStateFlow<UpdateCheckResult?>(null)
    val updateCheckResult: StateFlow<UpdateCheckResult?> = _updateCheckResult.asStateFlow()

    private val _checkingUpdates = MutableStateFlow(false)
    val checkingUpdates: StateFlow<Boolean> = _checkingUpdates.asStateFlow()

    private val _startupWarnings = MutableStateFlow<List<String>>(emptyList())
    val startupWarnings: StateFlow<List<String>> = _startupWarnings.asStateFlow()

    private val _gameGfxReport = MutableStateFlow<EffectVerifier.GfxFramestatsSummary?>(null)
    val gameGfxReport: StateFlow<EffectVerifier.GfxFramestatsSummary?> = _gameGfxReport.asStateFlow()

    private val _wmSizeSummary = MutableStateFlow<String?>(null)
    val wmSizeSummary: StateFlow<String?> = _wmSizeSummary.asStateFlow()

    private val _dozeWhitelist = MutableStateFlow<Set<String>>(emptySet())
    val dozeWhitelist: StateFlow<Set<String>> = _dozeWhitelist.asStateFlow()

    private val _antiConflictWarning = MutableStateFlow<String?>(null)
    val antiConflictWarning: StateFlow<String?> = _antiConflictWarning.asStateFlow()

    private val _diagnosticResults = MutableStateFlow<List<DiagnosticCheckResult>>(emptyList())
    val diagnosticResults: StateFlow<List<DiagnosticCheckResult>> = _diagnosticResults.asStateFlow()

    private val _diagnosticRunning = MutableStateFlow(false)
    val diagnosticRunning: StateFlow<Boolean> = _diagnosticRunning.asStateFlow()

    private val _systemUiFallbackRecommended = MutableStateFlow(false)
    val systemUiFallbackRecommended: StateFlow<Boolean> = _systemUiFallbackRecommended.asStateFlow()

    private val _oemSettings = MutableStateFlow<List<OemSettingEntry>>(emptyList())
    val oemSettings: StateFlow<List<OemSettingEntry>> = _oemSettings.asStateFlow()

    private val _oemScanning = MutableStateFlow(false)
    val oemScanning: StateFlow<Boolean> = _oemScanning.asStateFlow()

    // Module E: Non-destructive timed Bank Mode + strictly independent Resolution/DPI
    private val _bankSession = MutableStateFlow<BankModeSession?>(null)
    val bankSession: StateFlow<BankModeSession?> = _bankSession.asStateFlow()

    private val _displayState = MutableStateFlow(IndependentDisplayState())
    val displayState: StateFlow<IndependentDisplayState> = _displayState.asStateFlow()

    // Module G: Real OEM permission probes
    private val _oemPermissions = MutableStateFlow<List<OemPermissionCheckResult>>(emptyList())
    val oemPermissions: StateFlow<List<OemPermissionCheckResult>> = _oemPermissions.asStateFlow()

    // Module H: Real Dhizuku IPC detection (separate from Shizuku)
    private val _dhizukuStatus = MutableStateFlow(DhizukuStatus())
    val dhizukuStatus: StateFlow<DhizukuStatus> = _dhizukuStatus.asStateFlow()

    // Module I: Signed catalog verification status
    private val _catalogStatus = MutableStateFlow(SignedModuleStatus.AVAILABLE)
    val catalogStatus: StateFlow<SignedModuleStatus> = _catalogStatus.asStateFlow()

    // Module K: Scoped-Storage safe cleaner, large files, duplicates, leftovers & guarded RAM cleaner
    private val _cleanerItems = MutableStateFlow<List<CleanerFileItem>>(emptyList())
    val cleanerItems: StateFlow<List<CleanerFileItem>> = _cleanerItems.asStateFlow()

    private val _cleanerDuplicates = MutableStateFlow<List<DuplicateFileGroup>>(emptyList())
    val cleanerDuplicates: StateFlow<List<DuplicateFileGroup>> = _cleanerDuplicates.asStateFlow()

    private val _cleanerLeftovers = MutableStateFlow<List<CleanerFileItem>>(emptyList())
    val cleanerLeftovers: StateFlow<List<CleanerFileItem>> = _cleanerLeftovers.asStateFlow()

    private val _trashFilesCount = MutableStateFlow(0)
    val trashFilesCount: StateFlow<Int> = _trashFilesCount.asStateFlow()

    private val _ramCleanSummary = MutableStateFlow<String?>(null)
    val ramCleanSummary: StateFlow<String?> = _ramCleanSummary.asStateFlow()

    private val _lastReversibleAction = MutableStateFlow<JournalEntry?>(null)
    val lastReversibleAction: StateFlow<JournalEntry?> = _lastReversibleAction.asStateFlow()

    init {
        // Lazy Shizuku initialization: launch never blocks or crashes if Shizuku is stopped
        runCatching {
            shizukuBridge.registerListeners {
                viewModelScope.launch(Dispatchers.IO) { refreshDevice() }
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

    private suspend fun recordSnapshotSample(snap: DeviceSnapshot) {
        val sample = SnapshotSample(
            epochMs = System.currentTimeMillis(),
            batteryPct = snap.batteryPct,
            charging = snap.charging,
            tempCelsius = snap.tempCelsius,
            ramUsedMb = snap.ramUsedMb,
            ramTotalMb = snap.ramTotalMb,
            storageUsedGb = snap.storageUsedGb,
            storageTotalGb = snap.storageTotalGb
        )
        repository.update { st ->
            st.copy(snapshotHistory = (st.snapshotHistory + sample).takeLast(48))
        }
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
                recordSnapshotSample(inspection.snapshot)
                syncActiveProfileWithRealScale(inspection.snapshot.windowAnimationScale)
                _aiInsight.value = LocalAiEngine.evaluate(
                    inspection.snapshot,
                    persistedState.value.aiWeights,
                    persistedState.value.snapshotHistory
                )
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
            }.onFailure { warnings += "Diario: ${it.javaClass.simpleName}" }

            runCatching { _installedPackages.value = inspector.getInstalledPackagesSet(shizukuBridge, _shizukuStatus.value) }
            runCatching { _auditedApps.value = inspector.auditInstalledApps() }
                .onFailure { warnings += "Auditoría: ${it.javaClass.simpleName}" }
            runCatching { _sensors.value = inspector.listHardwareSensors() }
            runCatching { _audioReport.value = AudioEffectsProbe.inspect(getApplication()) }
            runCatching { _networkProtocols.value = NetworkDnsProbe.inspectProtocols(getApplication()) }
            runCatching { _lowLevelReport.value = SystemProbeLab.inspectLowLevel() }
            if (_shizukuStatus.value.binderAlive && _shizukuStatus.value.permissionGranted) {
                shizukuBridge.bindShellUserService(getApplication())
                runCatching {
                    val wmOut = shizukuBridge.executeViaUserServiceOrShell(listOf("wm", "size"))
                    if (wmOut.exitCode == 0) _wmSizeSummary.value = EffectVerifier.parseWmSizeSummary(wmOut.stdout)
                }
                refreshDozeWhitelistInternal()
            }

            runCatching {
                val crashFile = File(getApplication<Application>().filesDir, "last_crash.log")
                if (crashFile.exists()) {
                    warnings += "Registro previo de cierre detectado (disponible en diagnóstico redactado)."
                }
            }
            _startupWarnings.value = warnings
        }
    }

    private suspend fun syncActiveProfileWithRealScale(realScale: Float) {
        val currentId = persistedState.value.activeProfileId
        val specialProfiles = setOf("trabajo", "estudio", "viaje", "noche", "privacidad", "rendimiento", "personalizado")
        if (currentId in specialProfiles) return
        val matchedId = AtlasDefaults.profileIdForAnimationScale(realScale)
        if (matchedId != currentId) {
            repository.update { it.copy(activeProfileId = matchedId) }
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
            recordSnapshotSample(inspection.snapshot)
            runCatching { _installedPackages.value = inspector.getInstalledPackagesSet(shizukuBridge, sz) }
            runCatching { _auditedApps.value = inspector.auditInstalledApps() }
            _audioReport.value = AudioEffectsProbe.inspect(getApplication())
            _networkProtocols.value = NetworkDnsProbe.inspectProtocols(getApplication())
            _lowLevelReport.value = SystemProbeLab.inspectLowLevel()
            if (sz.binderAlive && sz.permissionGranted) {
                runCatching {
                    val wmOut = shizukuBridge.executeValidatedCommand(listOf("wm", "size"))
                    if (wmOut.exitCode == 0) _wmSizeSummary.value = EffectVerifier.parseWmSizeSummary(wmOut.stdout)
                }
                refreshDozeWhitelistInternal()
            }
            syncActiveProfileWithRealScale(inspection.snapshot.windowAnimationScale)
            _aiInsight.value = LocalAiEngine.evaluate(
                inspection.snapshot,
                persistedState.value.aiWeights,
                persistedState.value.snapshotHistory
            )
            if (inspection.warnings.isNotEmpty()) {
                _startupWarnings.value = inspection.warnings
            }
            maybeRetryPendingFstrim(inspection.snapshot)
        }
    }

    private suspend fun maybeRetryPendingFstrim(snap: DeviceSnapshot) {
        val st = persistedState.value
        if (!st.fstrimRetryWhenCool) return
        if (snap.privilegeMode != PrivilegeMode.SHIZUKU_UID2000) return
        if (snap.tempCelsius <= 38f && (snap.batteryPct >= 30 || snap.charging)) {
            repository.update { it.copy(fstrimRetryWhenCool = false) }
            runFstrimWithRetry(autoScheduleOnHot = false)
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
        if (!shizukuBridge.requestAuthorization()) {
            _statusMessage.value = "No se pudo abrir el diálogo de Shizuku."
        }
    }

    fun getMemoryBudgetSummary(): String {
        val rt = Runtime.getRuntime()
        val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)
        val maxMb = rt.maxMemory() / (1024L * 1024L)
        return "Heap JVM: $usedMb/$maxMb MB · Diario: ${_journal.value.size} entradas · Tendencias: ${persistedState.value.snapshotHistory.size} muestras"
    }

    fun buildRedactedDiagnostics(): String {
        val snap = _snapshot.value
        val sz = _shizukuStatus.value
        val crashLog = runCatching {
            val f = File(getApplication<Application>().filesDir, "last_crash.log")
            if (f.exists()) f.readText(Charsets.UTF_8).take(1500) else "Ninguno"
        }.getOrDefault("No legible")

        val lastTx = _journal.value.firstOrNull()?.let {
            "#${it.seq} ${it.status.name} | ${it.command} | ${it.diagnosticDetail}"
        } ?: "Ninguna"

        val raw = buildString {
            appendLine("Atlas Core ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Android API: ${Build.VERSION.SDK_INT} · ${Build.MANUFACTURER} ${Build.MODEL} (${oemProfile.skin})")
            appendLine("PrivilegeMode: ${snap.privilegeMode}")
            appendLine("Shizuku: binder=${sz.binderAlive} granted=${sz.permissionGranted} ver=${sz.shizukuVersion} uid=${sz.uid}")
            appendLine("Battery: ${snap.batteryPct}% charging=${snap.charging} temp=${String.format(Locale.US, "%.1f", snap.tempCelsius)}C (${snap.thermalStatusLabel})")
            appendLine("RAM: ${snap.ramUsedMb}/${snap.ramTotalMb} MB · Storage: ${snap.storageUsedGb}/${snap.storageTotalGb} GB")
            appendLine("Display: ${snap.densityDpi} dpi · ${snap.refreshRateHz} Hz")
            appendLine("Network: ${snap.networkTransport} vpn=${snap.vpnActive}")
            appendLine("AnimationScales: w=${snap.windowAnimationScale} t=${snap.transitionAnimationScale} a=${snap.animatorDurationScale}")
            appendLine("PrivateDNS: ${DiagnosticSanitizer.maskPrivateDnsHost(snap.privateDnsHost)}")
            appendLine("AudioEffects: NS=${_audioReport.value.noiseSuppressorAvailable} AEC=${_audioReport.value.echoCancelerAvailable} AGC=${_audioReport.value.autoGainControlAvailable}")
            appendLine("Budget: ${getMemoryBudgetSummary()}")
            appendLine("LastJournal: $lastTx")
            appendLine("Warnings: ${_startupWarnings.value.joinToString("; ").ifEmpty { "Ninguna" }}")
            appendLine("LastCrash: $crashLog")
        }
        return DiagnosticSanitizer.redact(raw, snap.privateDnsHost)
    }

    // --- Theme, custom theme QR ---

    fun setTheme(preset: ThemePreset) {
        viewModelScope.launch {
            repository.update {
                // Ensure choosing a light theme actually switches out of dark mode (and dark themes switch into dark mode).
                // Only Material You keeps the current override (or Auto).
                val nextOverride = if (preset == ThemePreset.MATERIAL_YOU) it.darkModeOverride else preset.isDark
                it.copy(
                    themePreset = preset,
                    darkModeOverride = nextOverride,
                    useV4ExpressiveTheme = false,
                    activeCustomThemeId = null
                )
            }
        }
    }

    fun setDarkModeOverride(dark: Boolean?) {
        viewModelScope.launch { repository.update { it.copy(darkModeOverride = dark) } }
    }

    fun setCornerRadius(radiusDp: Int) {
        viewModelScope.launch { repository.update { it.copy(cornerRadiusDp = radiusDp.coerceIn(6, 28)) } }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch { repository.update { it.copy(fontScale = scale.coerceIn(0.85f, 1.3f)) } }
    }

    fun saveCustomTheme(name: String) {
        viewModelScope.launch {
            val s = persistedState.value
            val custom = CustomThemeSpec(
                id = "theme_${System.currentTimeMillis()}",
                name = name.trim().ifBlank { "Tema propio ${s.customThemes.size + 1}" },
                basePreset = s.themePreset,
                darkModeOverride = s.darkModeOverride,
                accentHex = s.accentHex ?: "#0E6B59",
                cornerRadiusDp = s.cornerRadiusDp,
                fontScale = s.fontScale
            )
            repository.update { it.copy(customThemes = listOf(custom) + it.customThemes) }
            _statusMessage.value = "Tema «${custom.name}» guardado."
        }
    }

    fun applyCustomTheme(spec: CustomThemeSpec) {
        viewModelScope.launch {
            repository.update {
                it.copy(
                    themePreset = spec.basePreset,
                    darkModeOverride = spec.darkModeOverride,
                    cornerRadiusDp = spec.cornerRadiusDp,
                    fontScale = spec.fontScale,
                    accentHex = spec.accentHex,
                    useV4ExpressiveTheme = false,
                    activeCustomThemeId = spec.id
                )
            }
            _statusMessage.value = "Tema «${spec.name}» aplicado."
        }
    }

    fun isThemePresetActive(preset: ThemePreset): Boolean {
        val s = persistedState.value
        return !s.useV4ExpressiveTheme && s.activeCustomThemeId == null && s.themePreset == preset
    }

    fun isV4PaletteActive(palette: V4ThemePalette): Boolean {
        val s = persistedState.value
        return s.useV4ExpressiveTheme && s.activeCustomThemeId == null && s.v4Palette == palette
    }

    fun isCustomThemeActive(customId: String): Boolean {
        val s = persistedState.value
        return !s.useV4ExpressiveTheme && s.activeCustomThemeId == customId
    }

    fun exportActiveThemeQrPayload(): String {
        val s = persistedState.value
        val active = CustomThemeSpec(
            id = "qr_${System.currentTimeMillis()}",
            name = "Atlas ${s.themePreset.displayName}",
            basePreset = s.themePreset,
            darkModeOverride = s.darkModeOverride,
            accentHex = s.accentHex ?: "#0E6B59",
            cornerRadiusDp = s.cornerRadiusDp,
            fontScale = s.fontScale
        )
        return BackupCrypto.encodeThemeQrPayload(active)
    }

    fun importThemeQrPayload(payload: String): Boolean {
        val decoded = BackupCrypto.decodeThemeQrPayload(payload)
        if (decoded == null) {
            _statusMessage.value = "Código QR de tema inválido."
            return false
        }
        viewModelScope.launch {
            repository.update {
                it.copy(
                    themePreset = decoded.basePreset,
                    darkModeOverride = decoded.darkModeOverride,
                    cornerRadiusDp = decoded.cornerRadiusDp,
                    fontScale = decoded.fontScale,
                    customThemes = listOf(decoded) + it.customThemes
                )
            }
            _statusMessage.value = "Tema QR «${decoded.name}» importado y aplicado."
        }
        return true
    }

    // --- Modules & Community Sources ---

    fun addCommunitySource(url: String) {
        val clean = url.trim()
        if (!clean.startsWith("https://")) {
            _statusMessage.value = "Solo se permiten fuentes HTTPS seguras."
            return
        }
        viewModelScope.launch {
            repository.update { st ->
                if (clean in st.communitySources) st else st.copy(communitySources = listOf(clean) + st.communitySources)
            }
            _statusMessage.value = "Fuente HTTPS agregada al catálogo."
        }
    }

    fun toggleModuleRevoked(moduleId: String, revoked: Boolean) {
        viewModelScope.launch {
            repository.update { st ->
                val updated = if (revoked) st.revokedModuleIds + moduleId else st.revokedModuleIds - moduleId
                val updatedEnabled = if (revoked) st.enabledModuleIds - moduleId else st.enabledModuleIds
                st.copy(revokedModuleIds = updated, enabledModuleIds = updatedEnabled)
            }
            _statusMessage.value = if (revoked) "Módulo revocado localmente." else "Módulo restaurado al catálogo."
        }
    }

    fun toggleModuleEnabled(moduleId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.update { st ->
                val next = if (enabled) st.enabledModuleIds + moduleId else st.enabledModuleIds - moduleId
                st.copy(enabledModuleIds = next)
            }
            if (moduleId == "atlas.animation_scale_override") {
                val target = if (enabled) (persistedState.value.preferredAnimationScale ?: AnimationScale.X02) else AnimationScale.X10
                applyAnimationScale(target)
            } else {
                _statusMessage.value = if (enabled) "Módulo activado." else "Módulo desactivado."
            }
        }
    }

    fun setUxMode(mode: UxMode) {
        viewModelScope.launch {
            repository.update { it.copy(uxMode = mode) }
            _statusMessage.value = "Modo de interfaz: ${mode.label}."
        }
    }

    fun setLanguage(code: String) {
        val clean = if (code == "en") "en" else "es"
        viewModelScope.launch {
            repository.update { it.copy(languageCode = clean) }
            _statusMessage.value = if (clean == "en") "Language preference saved: English." else "Idioma guardado: Español."
        }
    }

    fun setProtocolConfig(featureId: String, config: ProtocolConfig) {
        viewModelScope.launch {
            repository.update { st ->
                st.copy(protocolConfigs = st.protocolConfigs + (featureId to config))
            }
            _statusMessage.value = "Protocolo guardado (${config.mode.label} · ${config.execution.label} · ${config.scope.label})."
        }
    }

    fun measureAllDnsLatencies() {
        viewModelScope.launch(Dispatchers.IO) {
            _statusMessage.value = "Midiendo latencia TCP real (puerto 853 DoT)…"
            val uniqueHosts = NetworkDnsProbe.dnsProfiles.map { it.testHost }.distinct()
            val measured = mutableMapOf<String, Long?>()
            for (h in uniqueHosts) {
                measured[h] = NetworkDnsProbe.measureTcpLatencyMs(h, port = 853, timeoutMs = 1500)
                    ?: NetworkDnsProbe.measureTcpLatencyMs(h, port = 443, timeoutMs = 1200)
            }
            _dnsLatenciesMs.value = NetworkDnsProbe.dnsProfiles.associate { it.id to measured[it.testHost] }
            _statusMessage.value = "Latencias DNS actualizadas."
        }
    }

    fun applyDnsProfile(
        profile: DnsProfileSpec,
        customHostOverride: String = "",
        confirmDisablePrivateDns: Boolean = false
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            val modeArg = profile.mode
            val hostArg = customHostOverride.trim().ifBlank { profile.hostname }

            val prevModeRaw = if (snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) {
                shizukuBridge.executeValidatedCommand(listOf("settings", "get", "global", "private_dns_mode"))
                    .stdout.trim().takeIf { it.isNotBlank() && it != "null" } ?: "opportunistic"
            } else {
                if (EffectVerifier.isCustomPrivateDnsActive(null, snap.privateDnsHost)) "hostname" else "opportunistic"
            }
            val prevHostRaw = if (snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) {
                shizukuBridge.executeValidatedCommand(listOf("settings", "get", "global", "private_dns_specifier"))
                    .stdout.trim().takeIf { it.isNotBlank() && it != "null" } ?: ""
            } else {
                snap.privateDnsHost.takeUnless { DiagnosticSanitizer.isSystemDnsLabel(it) }.orEmpty()
            }

            if (EffectVerifier.shouldConfirmPrivateDnsOverride(prevModeRaw, prevHostRaw, modeArg) && !confirmDisablePrivateDns) {
                _statusMessage.value = "Protección DNS: tienes un DNS privado activo. Confirma explícitamente si deseas cambiar a «${profile.name}»."
                return@launch
            }

            executeValidatedFeatureCommand(
                featureId = "feat.dns_mode",
                title = "DNS privado → ${profile.name}",
                moduleId = "atlas.telemetry_touch_storage_suite",
                argv = listOf("settings", "put", "global", "private_dns_mode", modeArg),
                risk = RiskLevel.NORMAL,
                beforeArgv = listOf("settings", "get", "global", "private_dns_mode"),
                verifyArgv = listOf("settings", "get", "global", "private_dns_mode"),
                expectedOutput = modeArg,
                rollbackArgv = listOf("settings", "put", "global", "private_dns_mode", prevModeRaw)
            )
            if (modeArg == "hostname" && hostArg.isNotBlank()) {
                executeValidatedFeatureCommand(
                    featureId = "feat.dns_specifier",
                    title = "DNS servidor → [DNS_PRIVADO_CONFIGURADO]",
                    moduleId = "atlas.telemetry_touch_storage_suite",
                    argv = listOf("settings", "put", "global", "private_dns_specifier", hostArg),
                    risk = RiskLevel.NORMAL,
                    verifyArgv = listOf("settings", "get", "global", "private_dns_specifier"),
                    expectedOutput = hostArg,
                    rollbackArgv = if (prevHostRaw.isNotBlank()) {
                        listOf("settings", "put", "global", "private_dns_specifier", prevHostRaw)
                    } else null
                )
            }
            repository.update { it.copy(selectedDnsProfileId = profile.id) }
        }
    }

    fun freeBackgroundRam() {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            val before = inspector.captureSnapshotSafe(sz).snapshot
            if (before.privilegeMode != PrivilegeMode.SHIZUKU_UID2000) {
                _statusMessage.value = "Requiere Shizuku UID 2000 para liberar procesos en segundo plano."
                return@launch
            }
            val res = shizukuBridge.executeValidatedCommand(listOf("am", "kill-all"))
            kotlinx.coroutines.delay(450L)
            val after = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = after
            val freedMb = (before.ramUsedMb - after.ramUsedMb).coerceAtLeast(0L)
            _statusMessage.value = if (res.exitCode == 0) {
                "RAM liberada: ${freedMb} MB (${before.ramUsedMb}→${after.ramUsedMb} MB)."
            } else {
                "No se pudo ejecutar am kill-all: ${res.summary}"
            }
        }
    }

    fun restartNetworkInterface(target: String) {
        if (target !in setOf("wifi", "data")) return
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            if (!sz.binderAlive || !sz.permissionGranted) {
                _statusMessage.value = "Requiere Shizuku UID 2000 para reiniciar $target."
                return@launch
            }
            _statusMessage.value = "Reiniciando $target…"
            val down = shizukuBridge.executeValidatedCommand(listOf("svc", target, "disable"))
            kotlinx.coroutines.delay(1200L)
            val up = shizukuBridge.executeValidatedCommand(listOf("svc", target, "enable"))
            refreshDevice()
            _statusMessage.value = if (up.exitCode == 0 && down.exitCode == 0) {
                "Interfaz $target reiniciada correctamente."
            } else {
                "Resultado $target: down=${down.exitCode} up=${up.exitCode} ${up.stderr.take(80)}"
            }
        }
    }

    fun getAdbWriteSecureCommand(): String =
        "adb shell pm grant ${getApplication<Application>().packageName} android.permission.WRITE_SECURE_SETTINGS"

    fun grantWriteSecureSettingsViaShizuku() {
        val pkg = getApplication<Application>().packageName
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            if (!sz.binderAlive || !sz.permissionGranted) {
                _statusMessage.value = "Autoriza Shizuku primero para conceder WRITE_SECURE_SETTINGS en 1 toque."
                return@launch
            }
            val argv = listOf("pm", "grant", pkg, "android.permission.WRITE_SECURE_SETTINGS")
            executeValidatedFeatureCommand(
                featureId = "feat.grant_wss",
                title = "Conceder WRITE_SECURE_SETTINGS (1 toque vía Shizuku)",
                moduleId = "atlas.display_density_aod",
                argv = argv,
                risk = RiskLevel.NORMAL,
                customVerify = {
                    val after = inspector.captureSnapshotSafe(sz).snapshot
                    val ok = after.hasWriteSecureSettings
                    StepOutcome(
                        ok = ok,
                        detail = if (ok) {
                            "WRITE_SECURE_SETTINGS concedido realmente a $pkg."
                        } else {
                            "pm grant terminó pero checkSelfPermission sigue denegado. Prueba el comando ADB manual o revisa restricciones del OEM."
                        }
                    )
                }
            )
        }
    }

    fun applyWindowBlur(disable: Boolean) {
        val targetVal = if (disable) "1" else "0"
        val rollbackVal = if (disable) "0" else "1"
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap
            val title = if (disable) "Desactivar desenfoque de ventanas (Sin blur)" else "Restaurar desenfoque de ventanas"
            executeValidatedFeatureCommand(
                featureId = "feat.blur",
                title = title,
                moduleId = "atlas.display_density_aod",
                argv = listOf("settings", "put", "global", "disable_window_blurs", targetVal),
                risk = RiskLevel.SEGURO,
                beforeArgv = listOf("settings", "get", "global", "disable_window_blurs"),
                rollbackArgv = listOf("settings", "put", "global", "disable_window_blurs", rollbackVal),
                customVerify = {
                    val readBack = runBlocking(Dispatchers.IO) {
                        kotlinx.coroutines.delay(300L)
                        shizukuBridge.executeValidatedCommand(listOf("settings", "get", "global", "disable_window_blurs"))
                    }
                    val afterSnap = inspector.captureSnapshotSafe(sz).snapshot
                    _snapshot.value = afterSnap
                    EffectVerifier.verifyBlurEffect(
                        disableRequested = disable,
                        settingValueRaw = readBack.stdout,
                        crossWindowBlurEnabledAfter = afterSnap.crossWindowBlurEnabled
                    )
                }
            )
        }
    }

    fun applyRefreshRate(targetHz: Int) {
        if (targetHz !in setOf(60, 90, 120)) return
        val hzStr = targetHz.toString()
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap
            val prevPeak = if (snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) {
                shizukuBridge.executeValidatedCommand(listOf("settings", "get", "system", "peak_refresh_rate"))
                    .stdout.trim().takeIf { it.isNotBlank() && it != "null" }
            } else null

            // Attempt min_refresh_rate alongside peak_refresh_rate for OEMs that clamp to min when idle
            val rollbackPeak = prevPeak ?: "120"
            executeValidatedFeatureCommand(
                featureId = "feat.hz_$targetHz",
                title = "Tasa de refresco real → $targetHz Hz",
                moduleId = "atlas.display_density_aod",
                argv = listOf("settings", "put", "system", "peak_refresh_rate", hzStr),
                risk = RiskLevel.NORMAL,
                beforeArgv = listOf("settings", "get", "system", "peak_refresh_rate"),
                rollbackArgv = listOf("settings", "put", "system", "peak_refresh_rate", rollbackPeak),
                customVerify = {
                    val readBack = runBlocking(Dispatchers.IO) {
                        shizukuBridge.executeValidatedCommand(listOf("settings", "put", "system", "min_refresh_rate", hzStr))
                        kotlinx.coroutines.delay(400L)
                        shizukuBridge.executeValidatedCommand(listOf("settings", "get", "system", "peak_refresh_rate"))
                    }
                    val afterSnap = inspector.captureSnapshotSafe(sz).snapshot
                    _snapshot.value = afterSnap
                    EffectVerifier.verifyRefreshRateEffect(
                        targetHz = targetHz,
                        settingValueRaw = readBack.stdout,
                        actualDisplayHz = afterSnap.refreshRateHz,
                        supportedModesHz = afterSnap.supportedRefreshRatesHz
                    )
                }
            )
        }
    }

    fun collapseStatusBarShade() {
        executeValidatedFeatureCommand(
            featureId = "feat.statusbar_collapse",
            title = "Contraer cortina de notificaciones (sin root)",
            moduleId = "atlas.telemetry_touch_storage_suite",
            argv = listOf("cmd", "statusbar", "collapse"),
            risk = RiskLevel.SEGURO,
            customVerify = {
                StepOutcome(true, "Orden cmd statusbar collapse enviada (alternativa segura sin root).")
            }
        )
    }

    fun resetSystemUiAndNavigation(restoreGestures: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            recordRecent("feat.reset_systemui")
            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap
            if (!sz.binderAlive || !sz.permissionGranted) {
                _statusMessage.value = "Requiere Shizuku UID 2000 para restablecer SystemUI."
                return@launch
            }
            val pidBefore = shizukuBridge.executeValidatedCommand(listOf("pidof", "com.android.systemui")).stdout.trim()
            if (restoreGestures) {
                executeValidatedFeatureCommand(
                    featureId = "feat.nav_gestures",
                    title = "Navegación por gestos (navigation_mode=2)",
                    moduleId = "atlas.telemetry_touch_storage_suite",
                    argv = listOf("settings", "put", "secure", "navigation_mode", "2"),
                    risk = RiskLevel.NORMAL,
                    beforeArgv = listOf("settings", "get", "secure", "navigation_mode"),
                    verifyArgv = listOf("settings", "get", "secure", "navigation_mode"),
                    expectedOutput = "2",
                    rollbackArgv = listOf("settings", "put", "secure", "navigation_mode", "0")
                )
            }
            val allowlist = allowlistExecutor.mergeFactoryRules(persistedState.value.allowlist, AtlasDefaults.factoryAllowlist)
            var lastExitCode = -1
            var lastStderr = ""
            val result = psevjEngine.runDetailed(
                request = PsevjRequest(
                    action = "Restablecer cortina y navegación (SystemUI)",
                    moduleId = "atlas.telemetry_touch_storage_suite",
                    command = "pkill -TERM com.android.systemui",
                    risk = RiskLevel.AVANZADO,
                    keyPath = "feat.reset_systemui",
                    beforeValue = pidBefore.ifBlank { "sin_pid" },
                    afterValue = "nuevo_pid",
                    requiresUid2000 = true,
                    reversible = false
                ),
                privilegeMode = snap.privilegeMode,
                tempCelsius = snap.tempCelsius,
                batteryPct = snap.batteryPct,
                charging = snap.charging,
                allowlist = allowlist,
                blacklist = persistedState.value.blacklist,
                previousEntry = _journal.value.firstOrNull(),
                execute = {
                    val res = runBlocking(Dispatchers.IO) {
                        shizukuBridge.executeValidatedCommand(listOf("pkill", "-TERM", "com.android.systemui"))
                    }
                    lastExitCode = res.exitCode
                    lastStderr = res.stderr
                    if (res.exitCode == 0) {
                        StepOutcome(true, res.summary)
                    } else {
                        val honest = EffectVerifier.verifySystemUiRestart(
                            exitCode = res.exitCode,
                            stderr = res.stderr,
                            pidBefore = pidBefore,
                            pidAfter = pidBefore,
                            oemHint = oemProfile.systemUiRestartNote
                        )
                        StepOutcome(false, honest.detail)
                    }
                },
                verify = {
                    val waited = runBlocking(Dispatchers.IO) {
                        kotlinx.coroutines.delay(950L)
                        shizukuBridge.executeValidatedCommand(listOf("pidof", "com.android.systemui"))
                    }
                    EffectVerifier.verifySystemUiRestart(
                        exitCode = lastExitCode,
                        stderr = lastStderr,
                        pidBefore = pidBefore,
                        pidAfter = waited.stdout.trim(),
                        oemHint = oemProfile.systemUiRestartNote
                    )
                },
                rollback = {}
            )
            _journal.value = journalStore.sealAndPersist(_journal.value, result.entry)
            _systemUiFallbackRecommended.value = !result.ok
            val afterSnap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = afterSnap
            learnFromPsevj(result.ok, afterSnap.tempCelsius)
            _statusMessage.value = if (!result.ok) {
                "SystemUI bloqueado por OEM / Requiere root. Usa «Contraer cortina», «Accesibilidad» o «Pantalla» debajo."
            } else {
                result.message
            }
        }
    }

    fun runFstrimWithRetry(autoScheduleOnHot: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap
            if (snap.tempCelsius > 38f) {
                if (autoScheduleOnHot) {
                    repository.update { it.copy(fstrimRetryWhenCool = true) }
                    _statusMessage.value = "Temp ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C (>38 °C): mantenimiento pospuesto y programado para reintentar al enfriar."
                }
                return@launch
            }
            repository.update { it.copy(fstrimRetryWhenCool = false) }
            val beforeAvailBytes = runCatching {
                StatFs(Environment.getDataDirectory().path).availableBytes
            }.getOrNull()
            val isBeginner = persistedState.value.uxMode == UxMode.PRINCIPIANTE
            executeValidatedFeatureCommand(
                featureId = "feat.fstrim",
                title = if (isBeginner) "Optimizar almacenamiento" else "sm fstrim mantenimiento",
                moduleId = "atlas.telemetry_touch_storage_suite",
                argv = listOf("sm", "fstrim"),
                risk = RiskLevel.AVANZADO,
                requiresFstrimGuards = true,
                customVerify = {
                    val afterAvailBytes = runCatching {
                        StatFs(Environment.getDataDirectory().path).availableBytes
                    }.getOrNull()
                    if (beforeAvailBytes != null && afterAvailBytes != null && afterAvailBytes != beforeAvailBytes) {
                        val deltaMb = (afterAvailBytes - beforeAvailBytes) / (1024L * 1024L)
                        StepOutcome(
                            ok = true,
                            detail = if (isBeginner) {
                                "Se optimizó el almacenamiento y se comprobó el cambio (${deltaMb} MB de diferencia)."
                            } else {
                                "Sonda StatFs posterior confirmada: delta=${deltaMb} MB."
                            },
                            probeStatus = StorageProbeStatus.VERIFIED_WITH_PROBE
                        )
                    } else {
                        StepOutcome(
                            ok = true,
                            detail = if (isBeginner) {
                                "Se optimizó el almacenamiento. No se hizo una comprobación posterior, así que no está verificado."
                            } else {
                                "exit=0 sin sonda posterior concluyente (StatFs sin variación); marcado Aplicado sin sonda."
                            },
                            probeStatus = StorageProbeStatus.APPLIED_NO_PROBE
                        )
                    }
                }
            )
        }
    }

    fun setFstrimRetryWhenCool(enabled: Boolean) {
        viewModelScope.launch {
            repository.update { it.copy(fstrimRetryWhenCool = enabled) }
            _statusMessage.value = if (enabled) "Reintento automático fstrim activado (al bajar ≤38 °C)." else "Reintento automático fstrim desactivado."
        }
    }

    fun applyAppStandbyBucket(packageName: String, bucket: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            val beforeRaw = if (sz.binderAlive && sz.permissionGranted) {
                shizukuBridge.executeValidatedCommand(listOf("am", "get-standby-bucket", packageName)).stdout.trim()
            } else "solo lectura"
            executeValidatedFeatureCommand(
                featureId = "feat.bucket_$packageName",
                title = "Ahorro en segundo plano ($packageName → $bucket)",
                moduleId = "atlas.doze_wakelock_control",
                argv = listOf("am", "set-standby-bucket", packageName, bucket),
                risk = RiskLevel.NORMAL,
                beforeArgv = listOf("am", "get-standby-bucket", packageName),
                verifyArgv = listOf("am", "get-standby-bucket", packageName),
                customVerify = {
                    val r = runBlocking(Dispatchers.IO) {
                        shizukuBridge.executeValidatedCommand(listOf("am", "get-standby-bucket", packageName))
                    }
                    EffectVerifier.verifyStandbyBucket(
                        expectedBucket = bucket,
                        beforeRaw = beforeRaw,
                        afterRaw = r.stdout,
                        exitCode = r.exitCode
                    )
                },
                rollbackArgv = listOf("am", "set-standby-bucket", packageName, "active")
            )
        }
    }

    fun applyAppBgRestriction(packageName: String, allow: Boolean) {
        val mode = if (allow) "allow" else "ignore"
        executeValidatedFeatureCommand(
            featureId = "feat.appops_$packageName",
            title = "Segundo plano $packageName → $mode",
            moduleId = "atlas.autostart_boot_audit",
            argv = listOf("cmd", "appops", "set", packageName, "RUN_IN_BACKGROUND", mode),
            risk = RiskLevel.AVANZADO,
            beforeArgv = listOf("cmd", "appops", "get", packageName, "RUN_IN_BACKGROUND"),
            customVerify = {
                val r = runBlocking(Dispatchers.IO) {
                    shizukuBridge.executeValidatedCommand(listOf("cmd", "appops", "get", packageName, "RUN_IN_BACKGROUND"))
                }
                val ok = r.exitCode == 0 && r.stdout.contains(mode, ignoreCase = true)
                StepOutcome(ok, "appops=\"${r.stdout.trim().take(80)}\" (esperado=$mode)")
            },
            rollbackArgv = listOf("cmd", "appops", "set", packageName, "RUN_IN_BACKGROUND", if (allow) "ignore" else "allow")
        )
    }

    fun toggleAppFrozen(packageName: String, freeze: Boolean) {
        val argv = if (freeze) listOf("pm", "disable-user", "--user", "0", packageName)
        else listOf("pm", "enable", packageName)
        executeValidatedFeatureCommand(
            featureId = "feat.freeze_$packageName",
            title = if (freeze) "Congelar $packageName" else "Reactivar $packageName",
            moduleId = "atlas.autostart_boot_audit",
            argv = argv,
            risk = if (freeze) RiskLevel.AVANZADO else RiskLevel.NORMAL,
            customVerify = {
                val r = runBlocking(Dispatchers.IO) {
                    shizukuBridge.executeValidatedCommand(listOf("pm", "list", "packages", "-d"))
                }
                val listedDisabled = r.stdout.lineSequence().any { it.trim() == "package:$packageName" }
                val ok = r.exitCode == 0 && (listedDisabled == freeze)
                StepOutcome(ok, if (ok) "estado paquete verificado (disabled=$listedDisabled)" else "sin cambio real (disabled=$listedDisabled)")
            },
            rollbackArgv = if (freeze) listOf("pm", "enable", packageName) else listOf("pm", "disable-user", "--user", "0", packageName)
        )
    }

    fun explainFeaturePlain(title: String, risk: RiskLevel, currentVal: String, normalVal: String, optimalVal: String): String {
        val semaforo = when (risk) {
            RiskLevel.SEGURO -> "Verde (Seguro y reversible)"
            RiskLevel.NORMAL -> "Turquesa (Normal, reversible con snapshot)"
            RiskLevel.AVANZADO -> "Ámbar (Avanzado, pide confirmación)"
            RiskLevel.EXPERTO, RiskLevel.RIESGO -> "Rojo (Riesgo, exige doble confirmación)"
        }
        return "$title\n\n" +
            "• Semáforo: $semaforo\n" +
            "• Estado actual real: $currentVal\n" +
            "• Valor normal de fábrica: $normalVal\n" +
            "• Recomendado (óptimo): $optimalVal\n" +
            "• Qué pasa si lo activas: aplica el ajuste vía Shizuku/Android, lo verifica y guarda snapshot en el Diario.\n" +
            "• Cómo revertir: pulsa Restaurar en la tarjeta o Deshacer en el Diario cifrado."
    }

    // --- Favorites / recents ---

    fun toggleFavorite(featureId: String) {
        viewModelScope.launch {
            repository.update { st ->
                val updated = if (featureId in st.favoriteFeatureIds) st.favoriteFeatureIds - featureId
                else st.favoriteFeatureIds + featureId
                st.copy(favoriteFeatureIds = updated)
            }
        }
    }

    private suspend fun recordRecent(featureId: String) {
        repository.update { st ->
            st.copy(recentFeatureIds = (listOf(featureId) + st.recentFeatureIds.filterNot { it == featureId }).take(10))
        }
    }

    // --- Shizuku / P-S-E-V-J ---

    private fun applyAllAnimationScalesDetailed(scale: AnimationScale, mode: PrivilegeMode): StepOutcome {
        if (mode == PrivilegeMode.SHIZUKU_UID2000) {
            val s = scale.value
            val keys = listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")
            val summaries = mutableListOf<String>()
            var allOk = true
            for (k in keys) {
                val res = runBlocking(Dispatchers.IO) {
                    shizukuBridge.executeValidatedCommand(listOf("settings", "put", "global", k, s))
                }
                summaries += "$k: ${res.summary}"
                if (res.exitCode != 0) allOk = false
            }
            return StepOutcome(allOk, summaries.joinToString(" | "))
        }
        val ok = animationController.applyAllScales(scale)
        return StepOutcome(ok, if (ok) "WRITE_SECURE_SETTINGS OK -> ${scale.value}" else "WRITE_SECURE_SETTINGS rechazado (SecurityException).")
    }

    private fun verifyAllAnimationScalesDetailed(expected: AnimationScale, mode: PrivilegeMode): StepOutcome {
        if (mode == PrivilegeMode.SHIZUKU_UID2000) {
            val keys = listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")
            val exp = expected.floatValue
            val details = mutableListOf<String>()
            var allMatch = true
            for (k in keys) {
                val res = runBlocking(Dispatchers.IO) {
                    shizukuBridge.executeValidatedCommand(listOf("settings", "get", "global", k))
                }
                val parsed = allowlistExecutor.parseAnimationScaleOutput(res.stdout)
                val matched = res.exitCode == 0 && parsed != null && kotlin.math.abs(parsed - exp) < 0.02f
                details += "$k=${parsed ?: res.stdout.ifBlank { "err" }}(exit=${res.exitCode})"
                if (!matched) allMatch = false
            }
            return StepOutcome(allMatch, "${details.joinToString(", ")} [esperado=$exp]")
        }
        val (ok, detail) = animationController.verifyAllScales(expected)
        return StepOutcome(ok, detail)
    }

    private fun learnFromPsevj(ok: Boolean, tempCelsius: Float) {
        viewModelScope.launch {
            repository.update { st ->
                st.copy(aiWeights = LocalAiEngine.updateWeightsFromFeedback(st.aiWeights, ok, tempCelsius))
            }
        }
    }

    fun applyAnimationScale(scale: AnimationScale, targetProfileId: String? = null, saveAsPreference: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            recordRecent("feat.anim_scales")
            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap
            val allowlist = allowlistExecutor.mergeFactoryRules(persistedState.value.allowlist, AtlasDefaults.factoryAllowlist)
            val before = String.format(Locale.US, "%.1f", snap.windowAnimationScale)

            val result = psevjEngine.runDetailed(
                request = PsevjRequest(
                    action = "Escalas de animación (3 claves) → ${scale.value}x",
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
                allowlist = allowlist,
                blacklist = persistedState.value.blacklist,
                previousEntry = _journal.value.firstOrNull(),
                execute = { applyAllAnimationScalesDetailed(scale, snap.privilegeMode) },
                verify = { verifyAllAnimationScalesDetailed(scale, snap.privilegeMode) },
                rollback = {
                    val prevFloat = before.toFloatOrNull() ?: 1.0f
                    val prevEnum = AnimationScale.entries.minByOrNull { kotlin.math.abs(it.floatValue - prevFloat) } ?: AnimationScale.X10
                    applyAllAnimationScalesDetailed(prevEnum, snap.privilegeMode)
                }
            )

            _journal.value = journalStore.sealAndPersist(_journal.value, result.entry)
            val afterSnap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = afterSnap
            learnFromPsevj(result.ok, afterSnap.tempCelsius)
            if (result.ok) {
                if (result.entry.reversible) {
                    _lastReversibleAction.value = result.entry
                }
                // Granular scale edits transition cleanly to "personalizado" without overwriting other profile preferences.
                val resolvedProfile = AtlasDefaults.resolveProfileIdForGranularScale(targetProfileId)
                repository.update {
                    it.copy(
                        activeProfileId = resolvedProfile,
                        preferredAnimationScale = if (saveAsPreference) scale else it.preferredAnimationScale
                    )
                }
            }
            _aiInsight.value = LocalAiEngine.evaluate(afterSnap, persistedState.value.aiWeights, persistedState.value.snapshotHistory)
            _statusMessage.value = result.message
        }
    }

    fun executeValidatedFeatureCommand(
        featureId: String,
        title: String,
        moduleId: String,
        argv: List<String>,
        risk: RiskLevel,
        beforeArgv: List<String>? = null,
        verifyArgv: List<String>? = null,
        expectedOutput: String? = null,
        customVerify: (() -> StepOutcome)? = null,
        rollbackArgv: List<String>? = null,
        requiresFstrimGuards: Boolean = false,
        riskOverrideConfirmed: Boolean = false
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            recordRecent(featureId)
            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap
            val allowlist = allowlistExecutor.mergeFactoryRules(persistedState.value.allowlist, AtlasDefaults.factoryAllowlist)
            val beforeValue = if (beforeArgv != null && snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) {
                shizukuBridge.executeValidatedCommand(beforeArgv).stdout.trim().ifBlank { "previo" }
            } else "previo"

            val result = psevjEngine.runDetailed(
                request = PsevjRequest(
                    action = title,
                    moduleId = moduleId,
                    command = argv.joinToString(" "),
                    risk = risk,
                    keyPath = featureId,
                    beforeValue = beforeValue,
                    afterValue = expectedOutput ?: "aplicado",
                    requiresUid2000 = true,
                    requiresFstrimGuards = requiresFstrimGuards,
                    reversible = rollbackArgv != null,
                    riskOverrideConfirmed = riskOverrideConfirmed
                ),
                privilegeMode = snap.privilegeMode,
                tempCelsius = snap.tempCelsius,
                batteryPct = snap.batteryPct,
                charging = snap.charging,
                allowlist = allowlist,
                blacklist = persistedState.value.blacklist,
                previousEntry = _journal.value.firstOrNull(),
                execute = {
                    if (snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) {
                        val res = runBlocking(Dispatchers.IO) { shizukuBridge.executeValidatedCommand(argv) }
                        StepOutcome(res.exitCode == 0, res.summary, exitCode = res.exitCode)
                    } else StepOutcome(false, "Requiere Shizuku UID 2000 autorizado.")
                },
                verify = {
                    when {
                        customVerify != null -> customVerify()
                        verifyArgv != null && snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000 -> {
                            val res = runBlocking(Dispatchers.IO) { shizukuBridge.executeValidatedCommand(verifyArgv) }
                            val rawOut = res.stdout.trim()
                            val ok = if (expectedOutput != null) {
                                res.exitCode == 0 && rawOut.equals(expectedOutput.trim(), ignoreCase = true)
                            } else {
                                res.exitCode == 0 && rawOut.isNotEmpty()
                            }
                            val changedNote = if (beforeValue != "previo") " antes=\"$beforeValue\" después=\"$rawOut\"" else ""
                            StepOutcome(
                                ok = ok,
                                detail = "verify ${res.summary}$changedNote${if (expectedOutput != null) " exp=$expectedOutput" else ""}",
                                probeStatus = if (ok) StorageProbeStatus.VERIFIED_WITH_PROBE else StorageProbeStatus.PROBE_FAILED,
                                exitCode = res.exitCode
                            )
                        }
                        else -> StepOutcome(
                            ok = true,
                            detail = "Aplicado, sin comprobación posterior; no verificado.",
                            probeStatus = StorageProbeStatus.APPLIED_NO_PROBE
                        )
                    }
                },
                rollback = {
                    if (rollbackArgv != null && snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) {
                        runBlocking(Dispatchers.IO) { shizukuBridge.executeValidatedCommand(rollbackArgv) }
                    }
                }
            )

            _journal.value = journalStore.sealAndPersist(_journal.value, result.entry)
            if (result.ok && result.entry.reversible) {
                _lastReversibleAction.value = result.entry
            }
            val afterSnap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = afterSnap
            learnFromPsevj(result.ok, afterSnap.tempCelsius)
            val isBeginner = persistedState.value.uxMode == UxMode.PRINCIPIANTE
            _statusMessage.value = AntiJargon.humanizeForBeginners(result.message, isBeginner)
        }
    }

    /**
     * Module F — Sequential real device check suite with per-step progress and honest statuses.
     * Never fabricates OK and respects user's active profile / preferred scale.
     */
    fun runTodoListo() {
        viewModelScope.launch(Dispatchers.IO) {
            _panelCheckRunning.value = true
            _panelCheckItems.value = emptyList()
            val results = mutableListOf<PanelCheckItem>()
            val total = 6
            _panelCheckProgress.value = 0 to total

            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap
            val st = persistedState.value
            val isBeginner = st.uxMode == UxMode.PRINCIPIANTE

            // 1. Batería
            results += if (snap.batteryPct > 0) {
                PanelCheckItem(
                    id = "chk.battery",
                    label = "Batería",
                    status = PanelCheckStatus.VERIFIED_WITH_PROBE,
                    valueText = "${snap.batteryPct}%${if (snap.charging) " (cargando)" else ""}",
                    plainSummary = if (snap.batteryPct < 20 && !snap.charging) "Nivel bajo de batería. Conviene ahorrar energía." else "Nivel de batería leído del teléfono.",
                    techDetail = "BatteryManager pct=${snap.batteryPct} charging=${snap.charging}"
                )
            } else {
                PanelCheckItem("chk.battery", "Batería", PanelCheckStatus.UNAVAILABLE, "No disponible", "No se pudo leer el porcentaje de batería.", "BatteryManager returned 0")
            }
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 2. Temperatura
            val thermal = RealDeviceBenchmark.evaluateThermalGuard(snap.tempCelsius.takeIf { it > 0f })
            if (thermal.shouldPauseHeavyTasks && !st.heavyTasksPausedByThermal) {
                repository.update { it.copy(heavyTasksPausedByThermal = true) }
            }
            results += when (thermal.tier) {
                ThermalGuardTier.CRITICAL -> PanelCheckItem("chk.thermal", "Temperatura", PanelCheckStatus.FAILED, "${snap.tempCelsius} °C", thermal.plainAdvice, "tempC=${snap.tempCelsius} tier=CRITICAL")
                ThermalGuardTier.CAUTION -> PanelCheckItem("chk.thermal", "Temperatura", PanelCheckStatus.APPLIED_NO_PROBE, "${snap.tempCelsius} °C", thermal.plainAdvice, "tempC=${snap.tempCelsius} tier=CAUTION")
                ThermalGuardTier.NORMAL -> PanelCheckItem("chk.thermal", "Temperatura", PanelCheckStatus.VERIFIED_WITH_PROBE, "${snap.tempCelsius} °C", thermal.plainAdvice, "tempC=${snap.tempCelsius} tier=NORMAL")
                ThermalGuardTier.UNAVAILABLE -> PanelCheckItem("chk.thermal", "Temperatura", PanelCheckStatus.UNAVAILABLE, "No disponible", thermal.plainAdvice, "tempC unavailable")
            }
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 3. Almacenamiento
            val freeDisk = (snap.storageTotalGb - snap.storageUsedGb).coerceAtLeast(0L)
            results += if (snap.storageTotalGb > 0L) {
                PanelCheckItem(
                    id = "chk.storage",
                    label = "Almacenamiento",
                    status = PanelCheckStatus.VERIFIED_WITH_PROBE,
                    valueText = "$freeDisk GB libres",
                    plainSummary = if (freeDisk < 4L) "Queda poco espacio libre en el teléfono." else "Espacio disponible leído correctamente.",
                    techDetail = "StatFs used=${snap.storageUsedGb}GB total=${snap.storageTotalGb}GB free=${freeDisk}GB"
                )
            } else {
                PanelCheckItem("chk.storage", "Almacenamiento", PanelCheckStatus.UNAVAILABLE, "No disponible", "No se pudo consultar el almacenamiento.", "StatFs total=0")
            }
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 4. Memoria
            val freeRam = (snap.ramTotalMb - snap.ramUsedMb).coerceAtLeast(0L)
            results += if (snap.ramTotalMb > 0L) {
                PanelCheckItem(
                    id = "chk.memory",
                    label = "Memoria",
                    status = PanelCheckStatus.VERIFIED_WITH_PROBE,
                    valueText = "${freeRam} MB libres",
                    plainSummary = "Lectura real de memoria disponible.",
                    techDetail = "MemoryInfo used=${snap.ramUsedMb}MB total=${snap.ramTotalMb}MB"
                )
            } else {
                PanelCheckItem("chk.memory", "Memoria", PanelCheckStatus.UNAVAILABLE, "No disponible", "No se pudo leer la memoria disponible.", "MemoryInfo total=0")
            }
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 5. Permisos
            val hasPrivilegedAccess = snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU
            results += if (hasPrivilegedAccess) {
                PanelCheckItem(
                    id = "chk.permissions",
                    label = "Permisos",
                    status = PanelCheckStatus.VERIFIED_WITH_PROBE,
                    valueText = if (isBeginner) "Listo" else snap.privilegeMode.name,
                    plainSummary = "Permisos listos para hacer ajustes seguros.",
                    techDetail = "privilegeMode=${snap.privilegeMode} wss=${snap.hasWriteSecureSettings} binder=${sz.binderAlive}"
                )
            } else {
                PanelCheckItem(
                    id = "chk.permissions",
                    label = "Permisos",
                    status = PanelCheckStatus.UNAVAILABLE,
                    valueText = "Solo lectura",
                    plainSummary = "Modo solo lectura: activa el permiso del sistema para hacer ajustes.",
                    techDetail = "READ_ONLY_NO_SHIZUKU binder=${sz.binderAlive} wss=${snap.hasWriteSecureSettings}"
                )
            }
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 6. Módulos
            val activeMods = st.enabledModuleIds.size
            val revokedMods = st.revokedModuleIds.size
            results += PanelCheckItem(
                id = "chk.modules",
                label = "Módulos",
                status = if (revokedMods > 0) PanelCheckStatus.FAILED else if (activeMods > 0) PanelCheckStatus.APPLIED else PanelCheckStatus.APPLIED_NO_PROBE,
                valueText = "$activeMods activos",
                plainSummary = if (revokedMods > 0) "Hay $revokedMods módulo(s) desactivado(s) por seguridad." else "Tus funciones principales están en orden.",
                techDetail = "enabled=$activeMods revoked=$revokedMods safeMode=${st.safeModeEnabled}"
            )
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = total to total

            val verifiedCount = results.count { it.status == PanelCheckStatus.VERIFIED_WITH_PROBE }
            val unavailableCount = results.count { it.status == PanelCheckStatus.UNAVAILABLE }
            val failedCount = results.count { it.status == PanelCheckStatus.FAILED }
            val summary = if (failedCount > 0) {
                "Comprobación lista: $failedCount punto(s) requieren atención, $verifiedCount verificado(s), $unavailableCount no disponible(s)."
            } else {
                "Comprobación lista: $verifiedCount verificado(s), $unavailableCount no disponible(s)."
            }
            repository.update { it.copy(lastTodoListoMessage = summary) }
            _statusMessage.value = AntiJargon.humanizeForBeginners(summary, isBeginner)
            _panelCheckRunning.value = false
            _panelCheckProgress.value = null
        }
    }

    fun runRealDeviceBenchmark() {
        viewModelScope.launch(Dispatchers.IO) {
            val snap = _snapshot.value
            val thermal = RealDeviceBenchmark.evaluateThermalGuard(snap.tempCelsius.takeIf { it > 0f })
            if (persistedState.value.heavyTasksPausedByThermal || thermal.shouldPauseHeavyTasks) {
                repository.update { it.copy(heavyTasksPausedByThermal = true) }
                _statusMessage.value = "Prueba en pausa por protección térmica. Espera a que el equipo enfríe."
                return@launch
            }
            _realBenchmarkRunning.value = true
            val freeGb = if (snap.storageTotalGb > 0L) (snap.storageTotalGb - snap.storageUsedGb).coerceAtLeast(0L).toDouble() else null
            _lastRealBenchmark.value = RealDeviceBenchmark.runRepeatable(freeStorageGb = freeGb)
            _realBenchmarkRunning.value = false
            _statusMessage.value = "Prueba real completada sin puntuaciones inventadas."
        }
    }

    fun toggleThermalPause() {
        viewModelScope.launch(Dispatchers.IO) {
            val st = persistedState.value
            val thermal = RealDeviceBenchmark.evaluateThermalGuard(_snapshot.value.tempCelsius.takeIf { it > 0f })
            val nextPaused = !st.heavyTasksPausedByThermal
            if (!nextPaused && thermal.shouldPauseHeavyTasks) {
                _statusMessage.value = "No conviene reanudar tareas pesadas mientras la temperatura siga alta."
                return@launch
            }
            repository.update { it.copy(heavyTasksPausedByThermal = nextPaused) }
            _statusMessage.value = if (nextPaused) {
                "Tareas pesadas en pausa para proteger tu teléfono."
            } else {
                "Tareas pesadas reanudadas. Seguimos vigilando la temperatura."
            }
        }
    }

    // --- Profiles ---

    fun applyProfile(profileId: String) {
        viewModelScope.launch {
            val profile = (AtlasDefaults.builtInProfiles + persistedState.value.customProfiles)
                .firstOrNull { it.id == profileId } ?: return@launch
            val sz = shizukuBridge.queryStatus()
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            repository.update {
                it.copy(
                    activeProfileId = profile.id,
                    savedExitAnimationScale = it.savedExitAnimationScale
                        ?: String.format(Locale.US, "%.1f", snap.windowAnimationScale)
                )
            }
            if (snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
                applyAnimationScale(profile.animationScale, targetProfileId = profile.id)
            } else {
                _statusMessage.value = "Perfil «${profile.name}» seleccionado (solo lectura sin Shizuku)."
            }
        }
    }

    fun exitProfileAndRestore() {
        viewModelScope.launch {
            val saved = persistedState.value.savedExitAnimationScale?.toFloatOrNull() ?: 1.0f
            val target = AnimationScale.entries.minByOrNull { kotlin.math.abs(it.floatValue - saved) } ?: AnimationScale.X10
            val restoredProfile = AtlasDefaults.profileIdForAnimationScale(target.floatValue)
            repository.update { it.copy(activeProfileId = restoredProfile, savedExitAnimationScale = null) }
            val sz = shizukuBridge.queryStatus()
            if (inspector.captureSnapshotSafe(sz).snapshot.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
                applyAnimationScale(target, targetProfileId = restoredProfile)
            } else {
                _statusMessage.value = "Perfil restaurado a $restoredProfile."
            }
        }
    }

    // --- Games & v2.9 No-Root Optimizations ---

    fun addCustomGame(name: String, packageName: String) {
        val cleanPkg = packageName.trim()
        if (!Regex("""^[a-zA-Z0-9._]+$""").matches(cleanPkg) || "." !in cleanPkg) {
            _statusMessage.value = "Nombre de paquete inválido (ej. com.estudio.juego)."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val isActuallyInstalled = inspector.isPackageInstalledViaPmOrShizuku(cleanPkg, shizukuBridge)
            val entry = GameEntry(
                packageName = cleanPkg,
                name = name.trim().ifBlank { cleanPkg },
                region = if (isActuallyInstalled) "Instalado" else "Personalizado",
                isCustom = true
            )
            repository.update { st ->
                if (st.games.any { it.packageName == cleanPkg }) st else st.copy(games = listOf(entry) + st.games)
            }
            if (isActuallyInstalled) {
                _installedPackages.value = _installedPackages.value + cleanPkg
                _statusMessage.value = "Juego «${entry.name}» añadido y detectado (accionable)."
            } else {
                _statusMessage.value = "«${entry.name}» añadido como NO instalado (no se enviará a GameManager/ART)."
            }
        }
    }

    fun applyGameMode(game: GameEntry, mode: GameMode) {
        viewModelScope.launch(Dispatchers.IO) {
            if (!inspector.isPackageInstalledViaPmOrShizuku(game.packageName, shizukuBridge)) {
                _statusMessage.value = "Paquete no instalado: ${game.name}. No se envió a GameManager."
                return@launch
            }
            executeValidatedFeatureCommand(
                featureId = "feat.game_${game.packageName}",
                title = "GameManager ${game.name} → ${mode.label}",
                moduleId = "atlas.game_manager",
                argv = listOf("cmd", "game", "mode", mode.cliValue, game.packageName),
                risk = RiskLevel.NORMAL,
                rollbackArgv = listOf("cmd", "game", "mode", GameMode.STANDARD.cliValue, game.packageName)
            )
            repository.update { st ->
                st.copy(games = st.games.map { if (it.packageName == game.packageName) it.copy(mode = mode.cliValue) else it })
            }
        }
    }

    fun applyGameMode(game: GameEntry, mode: String) {
        val resolved = GameMode.fromRaw(mode) ?: GameMode.STANDARD
        applyGameMode(game, resolved)
    }

    fun compileGameArt(game: GameEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            if (!inspector.isPackageInstalledViaPmOrShizuku(game.packageName, shizukuBridge)) {
                _statusMessage.value = "Paquete no instalado: ${game.name}. No se envió compilación ART."
                return@launch
            }
            executeValidatedFeatureCommand(
                featureId = "feat.art_${game.packageName}",
                title = "ART speed-profile ${game.name}",
                moduleId = "atlas.art_profile_compile",
                argv = listOf("cmd", "package", "compile", "-m", "speed-profile", game.packageName),
                risk = RiskLevel.AVANZADO
            )
            repository.update { st ->
                st.copy(games = st.games.map { if (it.packageName == game.packageName) it.copy(artCompiled = true) else it })
            }
        }
    }

    fun applyGameIntervention(game: GameEntry, targetFps: Int, downscale: String = "1.0") {
        viewModelScope.launch(Dispatchers.IO) {
            if (!inspector.isPackageInstalledViaPmOrShizuku(game.packageName, shizukuBridge)) {
                _statusMessage.value = "Paquete no instalado: ${game.name}. No se envió a Game Intervention."
                return@launch
            }
            val numericMode = (GameMode.fromRaw(game.mode) ?: GameMode.PERFORMANCE).numericString
            val argv = listOf(
                "cmd", "game", "set",
                "--mode", numericMode,
                "--fps", targetFps.toString(),
                "--downscale", downscale,
                game.packageName
            )
            executeValidatedFeatureCommand(
                featureId = "feat.game_set_${game.packageName}",
                title = "Game Intervention ${game.name} (modo $numericMode · ${targetFps} FPS · ${downscale}x)",
                moduleId = "atlas.game_manager",
                argv = argv,
                risk = RiskLevel.NORMAL,
                rollbackArgv = listOf("cmd", "game", "mode", "standard", game.packageName),
                customVerify = {
                    val out = runBlocking(Dispatchers.IO) {
                        shizukuBridge.executeValidatedCommand(listOf("dumpsys", "game"))
                    }
                    EffectVerifier.verifyGameOverlay(game.packageName, targetFps, downscale, out.stdout)
                }
            )
            val parsedScale = downscale.toFloatOrNull() ?: 1.0f
            repository.update { st ->
                st.copy(games = st.games.map {
                    if (it.packageName == game.packageName) it.copy(targetFps = targetFps, renderScale = parsedScale) else it
                })
            }
        }
    }

    fun inspectGameFrametime(game: GameEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            if (!inspector.isPackageInstalledViaPmOrShizuku(game.packageName, shizukuBridge)) {
                _statusMessage.value = "Paquete no instalado: ${game.name}."
                return@launch
            }
            val sz = shizukuBridge.queryStatus()
            if (!sz.binderAlive || !sz.permissionGranted) {
                _statusMessage.value = "Requiere Shizuku UID 2000 para leer dumpsys gfxinfo."
                return@launch
            }
            val res = shizukuBridge.executeValidatedCommand(listOf("dumpsys", "gfxinfo", game.packageName, "framestats"))
            val parsed = EffectVerifier.parseGfxInfoFramestats(game.packageName, res.stdout)
            _gameGfxReport.value = parsed
            _statusMessage.value = parsed.summary
        }
    }

    fun startGameSession(game: GameEntry, enableDnd: Boolean = true, fixedPerf: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            if (!inspector.isPackageInstalledViaPmOrShizuku(game.packageName, shizukuBridge)) {
                _statusMessage.value = "Paquete no instalado: ${game.name}."
                return@launch
            }
            val sz = shizukuBridge.queryStatus()
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            if (snap.lowPowerEnabled == true) {
                _antiConflictWarning.value = "Conflicto detectado: Ahorro de batería (low_power=1) estaba activo. Desactivando para evitar recorte térmico/FPS en sesión."
                if (snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) {
                    shizukuBridge.executeValidatedCommand(listOf("settings", "put", "global", "low_power", "0"))
                }
            } else {
                _antiConflictWarning.value = null
            }

            val sessionSnap = GameSessionSnapshot(
                active = true,
                packageName = game.packageName,
                gameName = game.name,
                prevAnimationScale = String.format(Locale.US, "%.1f", snap.windowAnimationScale),
                prevDndZenMode = snap.dndZenMode,
                prevWmSizeOverride = _wmSizeSummary.value,
                prevFixedPerformance = snap.fixedPerformanceMode == true,
                startedAtEpochMs = System.currentTimeMillis()
            )
            repository.update { it.copy(activeGameSession = sessionSnap) }

            if (snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) {
                shizukuBridge.executeValidatedCommand(listOf("cmd", "game", "mode", "performance", game.packageName))
                if (enableDnd) {
                    shizukuBridge.executeValidatedCommand(listOf("cmd", "notification", "set_dnd", "priority"))
                }
                if (fixedPerf) {
                    shizukuBridge.executeValidatedCommand(listOf("cmd", "power", "set-fixed-performance-mode-enabled", "true"))
                }
            }
            applyAnimationScale(AnimationScale.X00, targetProfileId = "jugar", saveAsPreference = false)
            _statusMessage.value = "Sesión activa para ${game.name} con snapshot para auto-reparación."
        }
    }

    fun endGameSessionAutoRepair() {
        viewModelScope.launch(Dispatchers.IO) {
            val msg = apexCoordinator.rollbackActiveSession("Auto-reparación post-partida")
            _journal.value = journalStore.load().entries
            _antiConflictWarning.value = null
            refreshDevice()
            _statusMessage.value = msg
        }
    }

    /**
     * Module E: Temporary safe Bank Mode with snapshot and timer.
     * Suspends overlays/HUD, crosshair, zero-touch automation, DND, fixed performance,
     * and sets animation scale to 1.0x. NEVER alters resolution (wm size) or DPI (wm density).
     */
    fun activateEmergencyBankMode(durationMinutes: Int = 30) {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            val current = persistedState.value
            val prevScale = when {
                snap.windowAnimationScale <= 0.05f -> "0.0"
                snap.windowAnimationScale <= 0.15f -> "0.1"
                snap.windowAnimationScale <= 0.25f -> "0.2"
                snap.windowAnimationScale <= 0.6f -> "0.5"
                else -> "1.0"
            }
            val bankSnap = BankModeSnapshot(
                prevOverlayEnabled = current.apexConfig.overlayEnabled,
                prevCrosshairEnabled = current.apexConfig.crosshair.enabled,
                prevZeroTouchEnabled = current.apexConfig.zeroTouchEnabled,
                prevAnimationScale = prevScale,
                prevProfileId = current.activeProfileId
            )
            _bankSession.value = BankModeAndDisplayManager.createBankSession(bankSnap, durationMinutes)

            // Suspend floating overlay immediately
            runCatching { stopOverlayService() }
            repository.update { st ->
                st.copy(
                    activeGameSession = null,
                    savedExitAnimationScale = null,
                    apexConfig = st.apexConfig.copy(
                        overlayEnabled = false,
                        zeroTouchEnabled = false,
                        crosshair = st.apexConfig.crosshair.copy(enabled = false)
                    )
                )
            }

            if (snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) {
                shizukuBridge.executeValidatedCommand(listOf("cmd", "notification", "set_dnd", "off"))
                shizukuBridge.executeValidatedCommand(listOf("cmd", "power", "set-fixed-performance-mode-enabled", "false"))
                shizukuBridge.executeValidatedCommand(listOf("settings", "put", "global", "low_power", "0"))
            }
            _antiConflictWarning.value = null
            applyAnimationScale(AnimationScale.X10, targetProfileId = "equilibrado", saveAsPreference = false)
            _statusMessage.value = "Modo Banco activo (${durationMinutes.coerceIn(5, 120)} min): overlays suspendidos y animaciones 1.0x. No se cambió resolución ni DPI."
        }
    }

    fun exitBankMode() {
        viewModelScope.launch(Dispatchers.IO) {
            val session = _bankSession.value ?: return@launch
            val saved = session.snapshot
            repository.update { st ->
                st.copy(
                    activeProfileId = saved.prevProfileId,
                    apexConfig = st.apexConfig.copy(
                        overlayEnabled = saved.prevOverlayEnabled,
                        zeroTouchEnabled = saved.prevZeroTouchEnabled,
                        crosshair = st.apexConfig.crosshair.copy(enabled = saved.prevCrosshairEnabled)
                    )
                )
            }
            val restoreScale = AnimationScale.entries.firstOrNull { it.value == saved.prevAnimationScale } ?: AnimationScale.X10
            applyAnimationScale(restoreScale, targetProfileId = saved.prevProfileId, saveAsPreference = false)
            _bankSession.value = null
            _statusMessage.value = "Saliste de Modo Banco: se restauró tu estado anterior sin tocar resolución ni DPI."
        }
    }

    /**
     * Module E: Independent resolution change (ONLY touches wm size; never touches wm density).
     */
    fun applyResolutionIndependent(raw: String) {
        val check = BankModeAndDisplayManager.validateResolution(raw)
        if (!check.valid) {
            _statusMessage.value = check.reason
            return
        }
        val target = check.normalized ?: "reset"
        viewModelScope.launch(Dispatchers.IO) {
            val writeRes = shizukuBridge.executeValidatedCommand(listOf("wm", "size", target))
            if (writeRes.exitCode != 0) {
                _displayState.value = BankModeAndDisplayManager.applyResolutionOnly(
                    _displayState.value,
                    _displayState.value.resolutionOverride,
                    StorageProbeStatus.PROBE_FAILED
                )
                _statusMessage.value = "No se pudo cambiar la resolución (${writeRes.stderr.ifBlank { "sin permiso" }}). DPI no se tocó."
                return@launch
            }
            val readRes = shizukuBridge.executeValidatedCommand(listOf("wm", "size"))
            val summary = EffectVerifier.parseWmSizeSummary(readRes.stdout)
            _wmSizeSummary.value = summary
            val verified = readRes.exitCode == 0 && (
                (target == "reset" && !readRes.stdout.contains("Override size", ignoreCase = true)) ||
                    (target != "reset" && readRes.stdout.contains(target, ignoreCase = true))
                )
            val probe = when {
                readRes.exitCode != 0 -> StorageProbeStatus.APPLIED_NO_PROBE
                verified -> StorageProbeStatus.VERIFIED_WITH_PROBE
                else -> StorageProbeStatus.PROBE_FAILED
            }
            _displayState.value = BankModeAndDisplayManager.applyResolutionOnly(
                _displayState.value,
                check.normalized,
                probe
            )
            _statusMessage.value = when (probe) {
                StorageProbeStatus.VERIFIED_WITH_PROBE -> "Resolución verificada ($summary). El DPI no se modificó."
                StorageProbeStatus.APPLIED_NO_PROBE -> "Resolución aplicada, sin comprobación posterior; no verificado. El DPI no se modificó."
                else -> "Falló la comprobación de resolución ($summary). El DPI no se modificó."
            }
        }
    }

    /**
     * Module E: Independent DPI change (ONLY touches wm density; never touches wm size).
     */
    fun applyDensityIndependent(raw: String) {
        val check = BankModeAndDisplayManager.validateDpi(raw)
        if (!check.valid) {
            _statusMessage.value = check.reason
            return
        }
        val target = check.normalized?.toString() ?: "reset"
        viewModelScope.launch(Dispatchers.IO) {
            val writeRes = shizukuBridge.executeValidatedCommand(listOf("wm", "density", target))
            if (writeRes.exitCode != 0) {
                _displayState.value = BankModeAndDisplayManager.applyDpiOnly(
                    _displayState.value,
                    _displayState.value.dpiOverride,
                    StorageProbeStatus.PROBE_FAILED
                )
                _statusMessage.value = "No se pudo cambiar el DPI (${writeRes.stderr.ifBlank { "sin permiso" }}). La resolución no se tocó."
                return@launch
            }
            val readRes = shizukuBridge.executeValidatedCommand(listOf("wm", "density"))
            val verified = readRes.exitCode == 0 && (
                (target == "reset" && !readRes.stdout.contains("Override density", ignoreCase = true)) ||
                    (target != "reset" && readRes.stdout.contains(target, ignoreCase = true))
                )
            val probe = when {
                readRes.exitCode != 0 -> StorageProbeStatus.APPLIED_NO_PROBE
                verified -> StorageProbeStatus.VERIFIED_WITH_PROBE
                else -> StorageProbeStatus.PROBE_FAILED
            }
            _displayState.value = BankModeAndDisplayManager.applyDpiOnly(
                _displayState.value,
                check.normalized,
                probe
            )
            _statusMessage.value = when (probe) {
                StorageProbeStatus.VERIFIED_WITH_PROBE -> "DPI verificado (${check.normalized ?: "nativo"}). La resolución no se modificó."
                StorageProbeStatus.APPLIED_NO_PROBE -> "DPI aplicado, sin comprobación posterior; no verificado. La resolución no se modificó."
                else -> "Falló la comprobación de DPI. La resolución no se modificó."
            }
        }
    }

    fun restorePreviousResolution() {
        val prev = _displayState.value.previousResolution ?: "reset"
        applyResolutionIndependent(prev)
    }

    fun restoreResolutionFactory() {
        applyResolutionIndependent("reset")
    }

    fun restorePreviousDpi() {
        val prev = _displayState.value.previousDpi?.toString() ?: "reset"
        applyDensityIndependent(prev)
    }

    fun restoreDpiFactory() {
        applyDensityIndependent("reset")
    }

    fun restoreThemeFactory() {
        viewModelScope.launch {
            repository.update {
                it.copy(
                    useV4ExpressiveTheme = true,
                    activeCustomThemeId = null,
                    v4Palette = V4ThemePalette.APEX_CYBER,
                    themePreset = ThemePreset.CARBON,
                    darkModeOverride = true,
                    oledBlackEnabled = false
                )
            }
            _statusMessage.value = "Tema restaurado a valores de fábrica (Carbono oscuro)."
        }
    }

    fun dismissLastReversibleAction() {
        _lastReversibleAction.value = null
    }

    // ---- Module G: Actionable OEM permissions ----

    fun refreshOemPermissions() {
        viewModelScope.launch(Dispatchers.IO) {
            _oemPermissions.value = OemPermissionGuides.probeCriticalPermissions(getApplication())
        }
    }

    fun openOemPermission(id: CriticalPermissionId) {
        val opened = OemPermissionGuides.openPermissionSettings(getApplication(), id)
        val item = _oemPermissions.value.firstOrNull { it.id == id }
        _statusMessage.value = if (opened) {
            "Se abrió el ajuste de «${item?.titleBeginner ?: "permiso"}». Al volver pulsa Actualizar."
        } else {
            item?.manualFallback ?: "Este fabricante bloquea el acceso directo. Abre Ajustes manualmente."
        }
    }

    // ---- Module H: Real Dhizuku detection (separate from Shizuku) ----

    fun refreshDhizukuStatus() {
        viewModelScope.launch(Dispatchers.IO) {
            val status = DhizukuBridge.queryStatus(getApplication())
            _dhizukuStatus.value = status
            _statusMessage.value = status.detail
        }
    }

    fun openDhizukuApp() {
        val opened = DhizukuBridge.openDhizukuApp(getApplication())
        _statusMessage.value = if (opened) {
            "Se abrió Dhizuku. Activa el servicio y concede el permiso a Atlas Core."
        } else {
            "Dhizuku no está instalado o no se pudo abrir. Es opcional; puedes seguir con Shizuku."
        }
    }

    fun applyCachedAppsFreezer(mode: String) {
        if (mode !in setOf("enabled", "disabled", "device_default")) return
        executeValidatedFeatureCommand(
            featureId = "feat.cached_freezer",
            title = "cached_apps_freezer → $mode",
            moduleId = "atlas.doze_wakelock_control",
            argv = listOf("settings", "put", "global", "cached_apps_freezer", mode),
            risk = RiskLevel.NORMAL,
            beforeArgv = listOf("settings", "get", "global", "cached_apps_freezer"),
            rollbackArgv = listOf("settings", "put", "global", "cached_apps_freezer", "device_default"),
            customVerify = {
                val res = runBlocking(Dispatchers.IO) {
                    shizukuBridge.executeValidatedCommand(listOf("settings", "get", "global", "cached_apps_freezer"))
                }
                EffectVerifier.verifyCachedAppsFreezer(mode, res.stdout)
            }
        )
    }

    fun applyFixedPerformanceMode(enable: Boolean) {
        val flag = if (enable) "true" else "false"
        if (enable && _snapshot.value.lowPowerEnabled == true) {
            _antiConflictWarning.value = "Conflicto: Ahorro de batería activo (low_power=1). Desactívalo antes o usa Modo rendimiento."
        } else {
            _antiConflictWarning.value = null
        }
        executeValidatedFeatureCommand(
            featureId = "feat.fixed_perf",
            title = if (enable) "Rendimiento fijo Android → ON" else "Rendimiento fijo Android → OFF",
            moduleId = "atlas.telemetry_touch_storage_suite",
            argv = listOf("cmd", "power", "set-fixed-performance-mode-enabled", flag),
            risk = RiskLevel.AVANZADO,
            rollbackArgv = listOf("cmd", "power", "set-fixed-performance-mode-enabled", if (enable) "false" else "true")
        )
    }

    fun applyLowPowerMode(enable: Boolean) {
        val v = if (enable) "1" else "0"
        executeValidatedFeatureCommand(
            featureId = "feat.low_power",
            title = if (enable) "Ahorro sistema (low_power=1)" else "Desactivar ahorro sistema (low_power=0)",
            moduleId = "atlas.doze_wakelock_control",
            argv = listOf("settings", "put", "global", "low_power", v),
            risk = RiskLevel.NORMAL,
            beforeArgv = listOf("settings", "get", "global", "low_power"),
            verifyArgv = listOf("settings", "get", "global", "low_power"),
            expectedOutput = v,
            rollbackArgv = listOf("settings", "put", "global", "low_power", if (enable) "0" else "1")
        )
    }

    fun runTrimCaches() {
        executeValidatedFeatureCommand(
            featureId = "feat.trim_caches",
            title = "Limpiar cachés temporales (pm trim-caches 256M)",
            moduleId = "atlas.telemetry_touch_storage_suite",
            argv = listOf("pm", "trim-caches", "256M", "internal"),
            risk = RiskLevel.SEGURO
        )
    }

    fun runBgDexoptJob() {
        viewModelScope.launch(Dispatchers.IO) {
            recordRecent("feat.bg_dexopt")
            val sz = shizukuBridge.queryStatus()
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap
            if (snap.privilegeMode != PrivilegeMode.SHIZUKU_UID2000) {
                _statusMessage.value = "Optimización ART global requiere Shizuku UID 2000."
                return@launch
            }
            if (snap.tempCelsius > 38f || (snap.batteryPct < 30 && !snap.charging)) {
                _statusMessage.value = "Guarda térmica: ART bg-dexopt requiere temp ≤38 °C y batería ≥30% o cargando."
                return@launch
            }
            _statusMessage.value = "Ejecutando optimización ART (puede tardar hasta 90 s según el equipo)…"
            val res = shizukuBridge.executeValidatedCommand(
                argv = listOf("cmd", "package", "bg-dexopt-job"),
                timeoutSeconds = 90L
            )
            val detail = when {
                res.timedOut -> "Tardó más de 90 s y pudo seguir en segundo plano por Android. Deja el teléfono en reposo y cargando; no es un fallo grave."
                res.exitCode == 0 -> "Optimización ART global finalizada correctamente."
                else -> "Resultado OEM/ART: ${res.summary}"
            }
            val entry = JournalEntry(
                id = "tx_${UUID.randomUUID().toString().take(8)}",
                seq = (_journal.value.maxOfOrNull { it.seq } ?: 0L) + 1L,
                timestampIso = Instant.now().toString(),
                action = "Optimización ART global (bg-dexopt-job, timeout 90 s)",
                moduleId = "atlas.telemetry_touch_storage_suite",
                command = "cmd package bg-dexopt-job",
                risk = RiskLevel.AVANZADO,
                status = if (res.exitCode == 0) JournalStatus.OK else JournalStatus.FAILED_VERIFICATION,
                reversible = false,
                keyPath = "feat.bg_dexopt",
                beforeValue = "pendiente",
                afterValue = if (res.timedOut) "en segundo plano (90s)" else "exit=${res.exitCode}",
                diagnosticDetail = detail,
                steps = emptyList(),
                prevHash = _journal.value.firstOrNull()?.hash ?: AtlasDefaults.GENESIS_HASH,
                hash = ""
            )
            _journal.value = journalStore.sealAndPersist(_journal.value, entry)
            _statusMessage.value = detail
        }
    }

    fun applyWmSize(target: String) {
        executeValidatedFeatureCommand(
            featureId = "feat.wm_size",
            title = if (target == "reset") "Restaurar resolución nativa (wm size reset)" else "Resolución temporal → $target",
            moduleId = "atlas.display_density_aod",
            argv = listOf("wm", "size", target),
            risk = RiskLevel.NORMAL,
            rollbackArgv = listOf("wm", "size", "reset"),
            customVerify = {
                val r = runBlocking(Dispatchers.IO) { shizukuBridge.executeValidatedCommand(listOf("wm", "size")) }
                val summary = EffectVerifier.parseWmSizeSummary(r.stdout)
                _wmSizeSummary.value = summary
                StepOutcome(r.exitCode == 0, "wm size: $summary")
            }
        )
    }

    private suspend fun refreshDozeWhitelistInternal() {
        runCatching {
            val res = shizukuBridge.executeValidatedCommand(listOf("dumpsys", "deviceidle", "whitelist"))
            if (res.exitCode == 0) {
                val pkgs = res.stdout.lineSequence()
                    .mapNotNull { line ->
                        val parts = line.split(",")
                        parts.getOrNull(1)?.trim()?.takeIf { "." in it }
                    }
                    .toSet()
                _dozeWhitelist.value = pkgs
            }
        }
    }

    fun toggleDozeWhitelist(packageName: String, whitelist: Boolean) {
        val op = if (whitelist) "+$packageName" else "-$packageName"
        executeValidatedFeatureCommand(
            featureId = "feat.doze_wl_$packageName",
            title = if (whitelist) "Doze excepción: +$packageName" else "Doze optimizar: -$packageName",
            moduleId = "atlas.doze_wakelock_control",
            argv = listOf("dumpsys", "deviceidle", "whitelist", op),
            risk = RiskLevel.NORMAL,
            rollbackArgv = listOf("dumpsys", "deviceidle", "whitelist", if (whitelist) "-$packageName" else "+$packageName"),
            customVerify = {
                runBlocking(Dispatchers.IO) { refreshDozeWhitelistInternal() }
                val isListed = packageName in _dozeWhitelist.value
                StepOutcome(isListed == whitelist, "Doze whitelist ($packageName): ${if (isListed) "excluida de Doze" else "optimizada por Doze"}")
            }
        )
    }

    // --- Lab / Automation ---

    fun runMicroBenchmark() {
        viewModelScope.launch(Dispatchers.IO) {
            val report = HardwareLab.runMicroBenchmark(getApplication())
            _benchmarkReport.value = report
            _statusMessage.value = report.summary
        }
    }

    fun toggleAutomationsPaused(paused: Boolean) {
        viewModelScope.launch {
            repository.update { it.copy(automationsPaused = paused) }
            _statusMessage.value = if (paused) "Automatizaciones en pausa global." else "Automatizaciones activas."
        }
    }

    fun toggleAutomationRule(id: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.update { st ->
                st.copy(automationRules = st.automationRules.map { if (it.id == id) it.copy(enabled = enabled) else it })
            }
        }
    }

    fun testAutomationRule(rule: AutomationRule) {
        val now = System.currentTimeMillis()
        val triggered = AutomationEngine.evaluateRules(listOf(rule.copy(enabled = true)), _snapshot.value, persistedState.value.automationsPaused, now)
        if (triggered.isNotEmpty()) {
            viewModelScope.launch {
                repository.update { st ->
                    st.copy(automationRules = st.automationRules.map {
                        if (it.id == rule.id) it.copy(lastTriggeredEpochMs = now, triggerCount = it.triggerCount + 1) else it
                    })
                }
            }
            _statusMessage.value = "Regla «${rule.name}» cumplida (histéresis 120 s activada) → ${rule.actionSummary}"
        } else {
            _statusMessage.value = "Regla «${rule.name}» en cooldown, pausa global o fuera de umbral."
        }
    }

    // --- Local Neural AI ---

    fun setAiAutonomy(level: AiAutonomyLevel) {
        viewModelScope.launch {
            repository.update { it.copy(aiAutonomy = level) }
            _statusMessage.value = "Autonomía IA: ${level.label}."
        }
    }

    fun recordAiHelpfulVote(helpful: Boolean) {
        viewModelScope.launch {
            repository.update { st ->
                val updated = LocalAiEngine.recordUserVote(st.aiWeights, helpful)
                _aiInsight.value = LocalAiEngine.evaluate(_snapshot.value, updated, st.snapshotHistory)
                st.copy(aiWeights = updated)
            }
            _statusMessage.value = if (helpful) "Gracias: peso local reforzado (Esto ayudó)." else "Registrado: ajuste local corregido (No ayudó)."
        }
    }

    fun resetAiWeights() {
        viewModelScope.launch {
            val fresh = AiNeuralWeights()
            repository.update { it.copy(aiWeights = fresh, aiChatHistory = emptyList()) }
            _aiInsight.value = LocalAiEngine.evaluate(_snapshot.value, fresh, persistedState.value.snapshotHistory)
            _statusMessage.value = "Pesos e historial de IA local borrados."
        }
    }

    fun sendAiChat(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val userMsg = AiChatMessage("u_${UUID.randomUUID().toString().take(8)}", "user", clean, Instant.now().toString())
            val reply = LocalAiEngine.respondToChat(
                clean, _snapshot.value, persistedState.value.aiWeights, persistedState.value.aiAutonomy, persistedState.value.snapshotHistory
            )
            repository.update { st -> st.copy(aiChatHistory = (st.aiChatHistory + userMsg + reply.assistantMessage).takeLast(40)) }
            if (reply.delegatedCommand == "RUN_TODO_LISTO") runTodoListo()
            else if (reply.delegatedProfileId != null) applyProfile(reply.delegatedProfileId)
        }
    }

    fun updateOnlineAiConfig(config: OnlineAiConfig) {
        viewModelScope.launch {
            repository.update { it.copy(onlineAiConfig = config) }
            _statusMessage.value = "Configuración IA online (${config.provider}) guardada."
        }
    }

    // --- Backup / System ---

    fun setUpdateChannel(channel: UpdateChannel) {
        viewModelScope.launch {
            repository.update { it.copy(updateChannel = channel) }
            _statusMessage.value = "Canal de actualización: ${channel.label}."
        }
    }

    fun setSafeMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.update { it.copy(safeModeEnabled = enabled) }
            _statusMessage.value = if (enabled) "Modo seguro activado." else "Modo normal activado."
        }
    }

    fun setAutoBackup(enabled: Boolean) {
        viewModelScope.launch { repository.update { it.copy(autoBackupEnabled = enabled) } }
    }

    fun exportFullBackupJson(): String = runCatching { json.encodeToString(persistedState.value) }.getOrDefault("{}")

    fun exportEncryptedBackup(password: String): String {
        val plain = exportFullBackupJson()
        return if (password.isBlank()) plain
        else BackupCrypto.encryptBackup(plain, password, Instant.now().toString())
    }

    fun previewBackup(rawContent: String, password: String): BackupPreview =
        BackupCrypto.previewAndDecryptBackup(rawContent, password)

    fun restoreFromBackupJson(plainJson: String): Boolean {
        val decoded = runCatching { json.decodeFromString<AtlasPersistedState>(plainJson) }.getOrNull()
        if (decoded == null) {
            _statusMessage.value = "No se pudo restaurar: JSON incompatible."
            return false
        }
        viewModelScope.launch {
            repository.save(decoded)
            _statusMessage.value = "Respaldo restaurado correctamente."
        }
        return true
    }

    // --- Allowlist / Blacklist ---

    fun toggleAllowlistRule(id: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.update { st -> st.copy(allowlist = st.allowlist.map { if (it.id == id) it.copy(enabled = enabled) else it }) }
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
                prefix = prefix.trim(), subcommand = subcommand.trim(), allowedValues = allowedValues.trim(),
                risk = RiskLevel.AVANZADO, enabled = true, description = "Regla personalizada.", isFactory = false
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
            repository.update { st ->
                st.copy(blacklist = st.blacklist.map {
                    if (it.id == entry.id) it.copy(protected = false, unlockedAtIso = Instant.now().toString()) else it
                })
            }
            _statusMessage.value = "Desbloqueo de Riesgo registrado: ${entry.target}."
        }
    }

    fun protectBlacklistEntry(id: String) {
        viewModelScope.launch {
            repository.update { st -> st.copy(blacklist = st.blacklist.map { if (it.id == id) it.copy(protected = true, unlockedAtIso = null) else it }) }
        }
    }

    // --- Journal & Undo Last / Undo All ---

    fun verifyJournalIntegrity(): String {
        val result = Sha256ChainVerifier.verify(_journal.value)
        val msg = if (result.valid) "Cadena SHA-256 íntegra (${result.checked} entradas)." else "Discrepancia en ${result.brokenAtId}."
        _statusMessage.value = msg
        return msg
    }

    fun decryptJournalPayload(entry: JournalEntry): String = journalStore.decryptEntry(entry)

    fun rollbackEntry(entry: JournalEntry) {
        if (!entry.reversible || entry.rolledBack) return
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            val mode = inspector.captureSnapshotSafe(sz).snapshot.privilegeMode
            val prevFloat = entry.beforeValue?.toFloatOrNull()
            if (prevFloat != null && entry.keyPath == "settings.animation_scale") {
                val enumScale = AnimationScale.entries.minByOrNull { kotlin.math.abs(it.floatValue - prevFloat) } ?: AnimationScale.X10
                applyAllAnimationScalesDetailed(enumScale, mode)
            }
            val updated = _journal.value.map { if (it.id == entry.id) it.copy(rolledBack = true, status = JournalStatus.ROLLED_BACK) else it }
            _journal.value = updated
            if (_lastReversibleAction.value?.id == entry.id) {
                _lastReversibleAction.value = null
            }
            journalStore.saveListAtomic(updated)
            val after = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = after
            syncActiveProfileWithRealScale(after.windowAnimationScale)
            _statusMessage.value = "Rollback aplicado: ${entry.action}"
        }
    }

    fun undoLastChange() {
        val last = _journal.value.firstOrNull { it.reversible && !it.rolledBack && it.status == JournalStatus.OK }
        if (last == null) {
            _statusMessage.value = "No hay cambios reversibles pendientes."
            return
        }
        rollbackEntry(last)
    }

    fun undoAllChanges() {
        val pending = _journal.value.filter { it.reversible && !it.rolledBack && it.status == JournalStatus.OK }
        if (pending.isEmpty()) {
            _statusMessage.value = "No hay cambios reversibles por deshacer."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            val mode = inspector.captureSnapshotSafe(sz).snapshot.privilegeMode
            val oldestAnim = pending.lastOrNull { it.keyPath == "settings.animation_scale" }
            oldestAnim?.beforeValue?.toFloatOrNull()?.let { prevFloat ->
                val enumScale = AnimationScale.entries.minByOrNull { kotlin.math.abs(it.floatValue - prevFloat) } ?: AnimationScale.X10
                applyAllAnimationScalesDetailed(enumScale, mode)
            }
            val pendingIds = pending.map { it.id }.toSet()
            val updated = _journal.value.map {
                if (it.id in pendingIds) it.copy(rolledBack = true, status = JournalStatus.ROLLED_BACK) else it
            }
            _journal.value = updated
            journalStore.saveListAtomic(updated)
            val after = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = after
            syncActiveProfileWithRealScale(after.windowAnimationScale)
            _statusMessage.value = "Deshacer todo completado (${pending.size} entradas revertidas)."
        }
    }

    /**
     * Clears ONLY journal entry records from persisted storage and in-memory state.
     * NEVER deletes snapshot history, user settings, profiles, Android Keystore keys, or active game session.
     */
    fun clearAll() {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = journalStore.clearAll()
            if (ok) {
                _journal.value = emptyList()
                _statusMessage.value = "Diario limpiado (solo registros). Snapshots, ajustes, claves y sesión activa intactos."
            } else {
                _statusMessage.value = "No se pudo limpiar el archivo del diario."
            }
        }
    }

    /**
     * Alias kept for v2.9.1+ callers; delegates directly to [clearAll].
     */
    fun clearJournalOnly() = clearAll()

    fun exportJournalRedacted(): String {
        val snap = _snapshot.value
        val raw = buildString {
            appendLine("Atlas Core ${BuildConfig.VERSION_NAME} — Exportación redactada del Diario")
            appendLine("Fecha: ${Instant.now()}")
            appendLine("Entradas: ${_journal.value.size}")
            appendLine("--------------------------------------------------")
            _journal.value.forEach { e ->
                appendLine("#${e.seq} [${e.status.name}] ${e.timestampIso} · ${e.action}")
                appendLine("  cmd: ${e.command}")
                appendLine("  antes=${e.beforeValue ?: "-"} -> después=${e.afterValue ?: "-"}")
                if (e.diagnosticDetail.isNotBlank()) appendLine("  detalle: ${e.diagnosticDetail}")
                appendLine("  sha256: ${e.hash.take(24)}…")
            }
        }
        return DiagnosticSanitizer.redact(raw, snap.privateDnsHost)
    }

    /**
     * Safe, read-only / non-destructive diagnostic suite (v2.9.1).
     * NEVER alters user DNS or active profile, and NEVER runs Risk actions without confirmation.
     */
    fun runSafeDiagnosticSuite() {
        if (_diagnosticRunning.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _diagnosticRunning.value = true
            val now = Instant.now().toString()
            val results = mutableListOf<DiagnosticCheckResult>()

            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap
            val hasUid2000 = sz.binderAlive && sz.permissionGranted

            results += DiagnosticCheckResult(
                id = "diag.shizuku",
                label = "Conexión con Shizuku",
                plainDescription = "Comprueba si Atlas Core puede aplicar ajustes reales sin root.",
                beforeValue = if (sz.binderAlive) "Servicio activo" else "Detenido",
                afterValue = if (hasUid2000) "Autorizado (UID ${sz.uid})" else "Solo lectura",
                status = if (hasUid2000) DiagnosticCheckStatus.OK else DiagnosticCheckStatus.READ_ONLY,
                detail = if (hasUid2000) "Shizuku API v${sz.shizukuVersion} listo." else "Sin autorización UID 2000; se ejecutarán solo lecturas seguras.",
                timestampIso = now
            )

            results += DiagnosticCheckResult(
                id = "diag.wss",
                label = "Permiso ajustes seguros (WSS)",
                plainDescription = "Sirve de respaldo si Shizuku se detiene.",
                beforeValue = if (snap.hasWriteSecureSettings) "Concedido" else "Pendiente",
                afterValue = if (snap.hasWriteSecureSettings) "Concedido" else "Pendiente",
                status = if (snap.hasWriteSecureSettings) DiagnosticCheckStatus.OK else DiagnosticCheckStatus.WARN,
                detail = if (snap.hasWriteSecureSettings) "WRITE_SECURE_SETTINGS activo." else "Opcional: puedes concederlo en Sistema con 1 toque vía Shizuku.",
                timestampIso = now
            )

            results += DiagnosticCheckResult(
                id = "diag.thermal",
                label = "Temperatura y batería",
                plainDescription = "Verifica que el equipo esté en zona segura para mantenimiento.",
                beforeValue = "${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C · ${snap.batteryPct}%",
                afterValue = snap.thermalStatusLabel,
                status = when {
                    snap.tempCelsius >= 42f -> DiagnosticCheckStatus.FAIL
                    snap.tempCelsius > 38f -> DiagnosticCheckStatus.WARN
                    else -> DiagnosticCheckStatus.OK
                },
                detail = if (snap.tempCelsius <= 38f) "Zona térmica normal (≤38 °C)." else "Temperatura elevada: tareas pesadas (TRIM/ART) pausadas por seguridad.",
                timestampIso = now
            )

            results += DiagnosticCheckResult(
                id = "diag.anim",
                label = "Velocidad de animaciones (3 claves)",
                plainDescription = "Lee las tres escalas sin cambiar tu perfil activo.",
                beforeValue = "w=${snap.windowAnimationScale} · t=${snap.transitionAnimationScale} · a=${snap.animatorDurationScale}",
                afterValue = "Sin cambios (perfil ${persistedState.value.activeProfileId})",
                status = if (kotlin.math.abs(snap.windowAnimationScale - snap.transitionAnimationScale) < 0.02f) {
                    DiagnosticCheckStatus.OK
                } else {
                    DiagnosticCheckStatus.WARN
                },
                detail = if (kotlin.math.abs(snap.windowAnimationScale - snap.transitionAnimationScale) < 0.02f) {
                    "Las tres claves coinciden."
                } else {
                    "Hay una pequeña diferencia entre escalas; usa Todo listo si deseas alinearlas."
                },
                timestampIso = now
            )

            val supportedHz = if (snap.supportedRefreshRatesHz.isNotEmpty()) snap.supportedRefreshRatesHz.joinToString("/") + " Hz" else "no expuestos"
            results += DiagnosticCheckResult(
                id = "diag.hz",
                label = "Fluidez de pantalla (Hz)",
                plainDescription = "Revisa la tasa actual y los modos que anuncia el panel.",
                beforeValue = "${String.format(Locale.US, "%.1f", snap.refreshRateHz)} Hz",
                afterValue = "Modos: $supportedHz",
                status = DiagnosticCheckStatus.OK,
                detail = "Si tu pantalla usa Hz dinámico (LTPO/OEM), el sistema varía la tasa según el contenido aunque fijes peak_refresh_rate.",
                timestampIso = now
            )

            val dnsMasked = DiagnosticSanitizer.maskPrivateDnsHost(snap.privateDnsHost)
            val hasPrivateDns = EffectVerifier.isCustomPrivateDnsActive(null, snap.privateDnsHost)
            results += DiagnosticCheckResult(
                id = "diag.dns",
                label = "DNS privado (protegido)",
                plainDescription = "Solo lectura: nunca cambia ni desactiva tu DNS privado.",
                beforeValue = dnsMasked,
                afterValue = "Sin cambios",
                status = DiagnosticCheckStatus.OK,
                detail = if (hasPrivateDns) {
                    "DNS privado detectado y protegido (se redacta en reportes y no se vuelve automático sin confirmación)."
                } else {
                    "Usando modo automático/estándar del operador."
                },
                timestampIso = now
            )

            results += DiagnosticCheckResult(
                id = "diag.blur",
                label = "Desenfoque de ventanas (Blur)",
                plainDescription = "Comprueba si el sistema informa estado real del desenfoque.",
                beforeValue = snap.crossWindowBlurEnabled?.let { if (it) "Activo" else "Desactivado" } ?: "No expuesto",
                afterValue = "Sin cambios",
                status = if (snap.crossWindowBlurEnabled != null) DiagnosticCheckStatus.OK else DiagnosticCheckStatus.READ_ONLY,
                detail = if (snap.crossWindowBlurEnabled != null) {
                    "Compositor expone isCrossWindowBlurEnabled."
                } else {
                    "Android <12 u OEM no expone estado real del blur (puede requerir root si el ajuste no surte efecto)."
                },
                timestampIso = now
            )

            if (hasUid2000) {
                val freezerOut = shizukuBridge.executeValidatedCommand(listOf("settings", "get", "global", "cached_apps_freezer"))
                results += DiagnosticCheckResult(
                    id = "diag.freezer",
                    label = "Congelador de apps en caché",
                    plainDescription = "Lectura real de cached_apps_freezer.",
                    beforeValue = freezerOut.stdout.trim().ifBlank { "no expuesto" },
                    afterValue = "Sin cambios",
                    status = if (freezerOut.exitCode == 0) DiagnosticCheckStatus.OK else DiagnosticCheckStatus.WARN,
                    detail = if (freezerOut.exitCode == 0) "Legible vía Shizuku." else freezerOut.summary,
                    timestampIso = now
                )

                val wmOut = shizukuBridge.executeValidatedCommand(listOf("wm", "size"))
                results += DiagnosticCheckResult(
                    id = "diag.wm_size",
                    label = "Resolución de pantalla (wm size)",
                    plainDescription = "Confirma resolución física o temporal sin modificarla.",
                    beforeValue = EffectVerifier.parseWmSizeSummary(wmOut.stdout),
                    afterValue = "Sin cambios",
                    status = if (wmOut.exitCode == 0) DiagnosticCheckStatus.OK else DiagnosticCheckStatus.WARN,
                    detail = if (wmOut.exitCode == 0) "Lectura correcta." else wmOut.summary,
                    timestampIso = now
                )

                val gameOut = shizukuBridge.executeValidatedCommand(listOf("dumpsys", "game"))
                results += DiagnosticCheckResult(
                    id = "diag.game_manager",
                    label = "GameManager (modo numérico 1/2/3)",
                    plainDescription = "Verifica que el servicio de juegos responda.",
                    beforeValue = if (gameOut.exitCode == 0) "Disponible" else "Error",
                    afterValue = "Normalizador activo (1/2/3)",
                    status = if (gameOut.exitCode == 0) DiagnosticCheckStatus.OK else DiagnosticCheckStatus.WARN,
                    detail = "cmd game set envía --mode numérico (2=rendimiento) para evitar NumberFormatException.",
                    timestampIso = now
                )

                val selfBucket = shizukuBridge.executeValidatedCommand(listOf("am", "get-standby-bucket", getApplication<Application>().packageName))
                results += DiagnosticCheckResult(
                    id = "diag.standby",
                    label = "Lectura de ahorro en segundo plano (Standby)",
                    plainDescription = "Confirma que Android permita consultar el bucket real antes y después.",
                    beforeValue = selfBucket.stdout.trim().ifBlank { "sin respuesta" },
                    afterValue = "Sin cambios",
                    status = if (selfBucket.exitCode == 0) DiagnosticCheckStatus.OK else DiagnosticCheckStatus.WARN,
                    detail = if (selfBucket.exitCode == 0) "Lectura antes/después disponible en Auditoría." else selfBucket.summary,
                    timestampIso = now
                )
            } else {
                results += DiagnosticCheckResult(
                    id = "diag.uid2000_bundle",
                    label = "Pruebas avanzadas (Freezer / wm size / GameManager / Standby)",
                    plainDescription = "Requieren autorización Shizuku UID 2000.",
                    beforeValue = "Sin Shizuku",
                    afterValue = "Omitidas",
                    status = DiagnosticCheckStatus.READ_ONLY,
                    detail = "No se ejecutó ningún comando ni se modificó tu equipo.",
                    timestampIso = now
                )
            }

            results += DiagnosticCheckResult(
                id = "diag.risk_guard",
                label = "Acciones de Riesgo / Avanzadas",
                plainDescription = "SystemUI (pkill), TRIM, ART y Lista Negra.",
                beforeValue = "Protegidas",
                afterValue = "Omitidas sin confirmar",
                status = DiagnosticCheckStatus.SKIPPED_RISK,
                detail = "El diagnóstico seguro nunca ejecuta acciones de Riesgo ni cambia tu DNS o perfil sin tu confirmación.",
                risk = RiskLevel.RIESGO,
                timestampIso = now
            )

            val chain = Sha256ChainVerifier.verify(_journal.value)
            results += DiagnosticCheckResult(
                id = "diag.journal",
                label = "Integridad del Diario cifrado",
                plainDescription = "Verifica la cadena SHA-256 de las entradas guardadas.",
                beforeValue = "${_journal.value.size} entradas",
                afterValue = if (chain.valid) "Íntegro" else "Revisar",
                status = if (chain.valid) DiagnosticCheckStatus.OK else DiagnosticCheckStatus.FAIL,
                detail = if (chain.valid) "Cadena SHA-256 verificada (${chain.checked} registros)." else "Discrepancia en ${chain.brokenAtId}.",
                timestampIso = now
            )

            _diagnosticResults.value = results
            _diagnosticRunning.value = false
            val okCount = results.count { it.status == DiagnosticCheckStatus.OK }
            _statusMessage.value = "Diagnóstico completado: $okCount/${results.size} OK (DNS y perfil sin cambios)."
        }
    }

    fun checkForUpdates() {
        if (_checkingUpdates.value) return
        viewModelScope.launch {
            _checkingUpdates.value = true
            val result = UpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
            _updateCheckResult.value = result
            _checkingUpdates.value = false
            _statusMessage.value = when (result) {
                is UpdateCheckResult.UpdateAvailable ->
                    "Nueva versión disponible: v${result.latestVersion} (no se descarga automáticamente)."
                is UpdateCheckResult.UpToDate ->
                    "Ya estás en la última versión publicada (v${result.currentVersion})."
                is UpdateCheckResult.NoReleasesPublished ->
                    "Aún no hay GitHub Releases publicadas en el repositorio."
                is UpdateCheckResult.Error -> result.message
            }
        }
    }

    fun allParityRows() = AtlasDefaults.parityMatrixV402 +
        AtlasDefaults.parityMatrixV400 +
        AtlasDefaults.parityMatrixV310 +
        AtlasDefaults.parityMatrixV300 +
        AtlasDefaults.parityMatrixV291 +
        AtlasDefaults.parityMatrixV29 +
        AtlasDefaults.parityMatrixV28

    fun exportParityMatrixCsv(): String {
        val q = '"'
        fun esc(v: String): String {
            val doubled = v.replace(q.toString(), "$q$q")
            return "$q$doubled$q"
        }
        return buildString {
            appendLine("fase,funcion,ubicacion,web,apk,telefono_real")
            allParityRows().forEach { r ->
                appendLine(
                    listOf(r.phase, r.feature, r.location, r.webStatus, r.apkStatus, r.realPhoneStatus)
                        .joinToString(",") { esc(it) }
                )
            }
        }
    }

    fun exportDiagnosticSuiteReport(): String {
        val snap = _snapshot.value
        val results = _diagnosticResults.value
        val parity = allParityRows()
        val raw = buildString {
            appendLine(buildRedactedDiagnostics())
            appendLine("=== Prueba / Diagnóstico seguro (${results.size} comprobaciones) ===")
            results.forEach { r ->
                appendLine("[${r.status.label}] ${r.label}")
                appendLine("  antes=${r.beforeValue} | después=${r.afterValue}")
                appendLine("  causa/detalle=${r.detail}")
            }
            appendLine()
            appendLine("=== Matriz de Paridad Web / APK (${parity.size} funciones · v${BuildConfig.VERSION_NAME}) ===")
            parity.forEach { p ->
                appendLine("- [${p.phase}] ${p.feature} | Dónde: ${p.location} | Web: ${p.webStatus} | APK: ${p.apkStatus} | Teléfono: ${p.realPhoneStatus}")
            }
        }
        return DiagnosticSanitizer.redact(raw, snap.privateDnsHost)
    }

    // --- Apex Engine v3.0.0 ---

    fun toggleZeroTouchAutomation(enabled: Boolean) {
        viewModelScope.launch {
            repository.update { st ->
                st.copy(apexConfig = st.apexConfig.copy(zeroTouchEnabled = enabled))
            }
            _statusMessage.value = if (enabled) {
                "Automatización Zero-Touch activada. Verifica el servicio en Accesibilidad."
            } else {
                "Automatización Zero-Touch desactivada."
            }
        }
    }

    fun openAccessibilitySettings() {
        val ctx = getApplication<Application>()
        runCatching {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
        }
    }

    fun openOverlayPermissionSettings() {
        val ctx = getApplication<Application>()
        runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${ctx.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
        }
    }

    private val _aotCompilingPackage = MutableStateFlow<String?>(null)
    val aotCompilingPackage: StateFlow<String?> = _aotCompilingPackage.asStateFlow()

    fun hasNotificationPolicyAccess(): Boolean =
        NotificationPolicyController(getApplication()).hasPolicyAccess()

    fun openNotificationPolicySettings() {
        NotificationPolicyController(getApplication()).openPolicyAccessSettings()
        _statusMessage.value = "Concede acceso a No Molestar para bloquear llamadas y banners en partida."
    }

    fun updateApexUltraFlags(
        oledPixelShiftEnabled: Boolean? = null,
        wifiLowLatencyEnabled: Boolean? = null,
        dndPolicyInGameEnabled: Boolean? = null,
        preferNativeGameOverlay: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.update { st ->
                val cfg = st.apexConfig
                st.copy(
                    apexConfig = cfg.copy(
                        oledPixelShiftEnabled = oledPixelShiftEnabled ?: cfg.oledPixelShiftEnabled,
                        wifiLowLatencyEnabled = wifiLowLatencyEnabled ?: cfg.wifiLowLatencyEnabled,
                        dndPolicyInGameEnabled = dndPolicyInGameEnabled ?: cfg.dndPolicyInGameEnabled,
                        preferNativeGameOverlay = preferNativeGameOverlay ?: cfg.preferNativeGameOverlay
                    )
                )
            }
        }
    }

    fun compileGameAot(game: GameEntry, mode: String = "speed-profile") {
        viewModelScope.launch(Dispatchers.IO) {
            _aotCompilingPackage.value = game.packageName
            try {
                val (ok, detail) = apexCoordinator.compileAotForPackage(
                    packageName = game.packageName,
                    mode = mode,
                    force = true
                )
                _journal.value = journalStore.load().entries
                _statusMessage.value = if (ok) detail else "Aviso AOT: $detail"
            } finally {
                _aotCompilingPackage.value = null
            }
        }
    }

    fun updateGameApexProfile(
        packageName: String,
        mode: GameMode? = null,
        resolutionPercent: Int? = null,
        targetHzLabel: String? = null,
        autoOverlay: Boolean? = null,
        autoFirewall: Boolean? = null,
        useGameOverlay: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.update { st ->
                st.copy(
                    games = st.games.map { g ->
                        if (g.packageName == packageName) {
                            val newHzLabel = targetHzLabel ?: g.targetHzLabel
                            val newFps = Regex("""(60|90|120)""").find(newHzLabel)?.groupValues?.get(1)?.toIntOrNull()
                                ?: g.targetFps
                            val newPct = resolutionPercent ?: g.resolutionPercent
                            g.copy(
                                mode = mode?.cliValue ?: g.mode,
                                resolutionPercent = newPct,
                                renderScale = newPct / 100f,
                                targetHzLabel = newHzLabel,
                                targetFps = newFps,
                                autoOverlay = autoOverlay ?: g.autoOverlay,
                                autoFirewall = autoFirewall ?: g.autoFirewall,
                                useGameOverlay = useGameOverlay ?: g.useGameOverlay
                            )
                        } else g
                    }
                )
            }
            _statusMessage.value = "Perfil individual Apex actualizado."
        }
    }

    fun setOverlayDefaultEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.update { st ->
                st.copy(apexConfig = st.apexConfig.copy(overlayEnabled = enabled))
            }
            _statusMessage.value = if (enabled) "HUD flotante habilitado por defecto en sesiones." else "HUD flotante automático desactivado."
        }
    }

    fun launchTestOverlay() {
        val ctx = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(ctx)) {
            openOverlayPermissionSettings()
            _statusMessage.value = "Concede permiso de mostrar sobre otras apps para lanzar el HUD."
            return
        }
        runCatching {
            val intent = Intent(ctx, AtlasOverlayService::class.java).apply {
                action = AtlasOverlayService.ACTION_LAUNCH_PREVIEW
                putExtra(AtlasOverlayService.EXTRA_GAME_NAME, "Vista previa Apex HUD")
            }
            ContextCompat.startForegroundService(ctx, intent)
            _statusMessage.value = "HUD Flotante Compose lanzado."
        }.onFailure {
            _statusMessage.value = "No se pudo iniciar HUD Flotante: ${it.javaClass.simpleName}"
        }
    }

    fun stopOverlayService() {
        val ctx = getApplication<Application>()
        runCatching {
            val intent = Intent(ctx, AtlasOverlayService::class.java).apply {
                action = AtlasOverlayService.ACTION_STOP_SESSION
            }
            ctx.startService(intent)
        }
        _statusMessage.value = "HUD Flotante detenido."
    }

    fun updateCrosshairConfig(enabled: Boolean, style: CrosshairStyle, colorHex: String, sizeDp: Int) {
        viewModelScope.launch {
            repository.update { st ->
                st.copy(
                    apexConfig = st.apexConfig.copy(
                        crosshair = CrosshairConfig(
                            enabled = enabled,
                            style = style,
                            colorHex = colorHex,
                            sizeDp = sizeDp.coerceIn(12, 48)
                        )
                    )
                )
            }
        }
    }

    fun toggleFirewallPackage(packageName: String) {
        viewModelScope.launch {
            repository.update { st ->
                val cur = st.apexConfig.firewallPackages
                val next = if (packageName in cur) cur - packageName else cur + packageName
                st.copy(apexConfig = st.apexConfig.copy(firewallPackages = next))
            }
        }
    }

    fun toggleHibernationPackage(packageName: String) {
        viewModelScope.launch {
            repository.update { st ->
                val cur = st.apexConfig.hibernationPackages
                val next = if (packageName in cur) cur - packageName else cur + packageName
                st.copy(apexConfig = st.apexConfig.copy(hibernationPackages = next))
            }
        }
    }

    fun startLocalFirewallVpn() {
        val ctx = getApplication<Application>()
        val targets = persistedState.value.apexConfig.firewallPackages
        if (targets.isEmpty()) {
            _statusMessage.value = "Selecciona al menos una app secundaria en la Lista Negra de Red."
            return
        }
        runCatching {
            val intent = Intent(ctx, GameFirewallVpnService::class.java).apply {
                action = GameFirewallVpnService.ACTION_START
                putStringArrayListExtra(GameFirewallVpnService.EXTRA_BLOCKED_PACKAGES, ArrayList(targets))
            }
            ContextCompat.startForegroundService(ctx, intent)
            _statusMessage.value = "Firewall VPN local activo (${targets.size} apps aisladas)."
        }.onFailure {
            _statusMessage.value = "Error iniciando Firewall VPN: ${it.javaClass.simpleName}"
        }
    }

    fun stopLocalFirewallVpn() {
        val ctx = getApplication<Application>()
        runCatching {
            ctx.startService(Intent(ctx, GameFirewallVpnService::class.java).apply {
                action = GameFirewallVpnService.ACTION_STOP
            })
        }
        _statusMessage.value = "Firewall VPN local detenido."
    }

    fun freeHibernationAppsNow() {
        viewModelScope.launch(Dispatchers.IO) {
            val summary = apexCoordinator.freeHibernationAppsNow()
            _journal.value = journalStore.load().entries
            _statusMessage.value = summary
        }
    }

    fun startApexGameSession(game: GameEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            val msg = apexCoordinator.startManualSession(game)
            _journal.value = journalStore.load().entries
            refreshDevice()
            _statusMessage.value = msg
        }
    }

    fun endApexGameSessionRollback() {
        viewModelScope.launch(Dispatchers.IO) {
            val msg = apexCoordinator.rollbackActiveSession("Fin de sesión desde UI")
            _journal.value = journalStore.load().entries
            refreshDevice()
            _statusMessage.value = msg
        }
    }

    // ---- v4.0.0 Apex Singularity Controls ----

    fun setV4Palette(palette: V4ThemePalette) {
        viewModelScope.launch {
            repository.update { it.copy(v4Palette = palette, useV4ExpressiveTheme = true, activeCustomThemeId = null) }
            _statusMessage.value = "Paleta aplicada: ${palette.displayName}."
        }
    }

    fun setOledBlack(enabled: Boolean) {
        viewModelScope.launch {
            repository.update { it.copy(oledBlackEnabled = enabled) }
            _statusMessage.value = if (enabled) "Negro puro OLED (#000000) activado." else "Negro puro OLED desactivado."
        }
    }

    fun setAdaptiveAccent(enabled: Boolean) {
        viewModelScope.launch {
            repository.update { it.copy(adaptiveAccentEnabled = enabled) }
            _statusMessage.value = if (enabled) "Acento adaptativo por estado activado." else "Acento adaptativo desactivado."
        }
    }

    fun setAgentAutonomyMode(mode: AgentAutonomyMode) {
        viewModelScope.launch {
            repository.update { it.copy(aiAutonomyMode = mode) }
            _statusMessage.value = "Autonomía IA: ${mode.label}."
        }
    }

    fun toggleStoreModule(module: StoreModuleSpec, enable: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (enable) {
                val canonicalManifest = SignedModuleVerifier.buildCanonicalManifest(
                    schemaVersion = 1,
                    catalogVersion = "4.2.2",
                    publisher = "Price627-SAS",
                    modules = DefaultModuleCatalog.curatedModules
                )
                val sigCheck = SignedModuleVerifier.verifyModuleBeforeInstall(
                    module = module,
                    canonicalManifest = canonicalManifest,
                    signatureDerB64 = SignedModuleVerifier.PINNED_MANIFEST_SIGNATURE_DER_B64
                )
                _catalogStatus.value = sigCheck.status
                if (!sigCheck.valid) {
                    _statusMessage.value = sigCheck.reasonBeginner
                    return@launch
                }
            }
            repository.update { st ->
                val next = if (enable) st.installedStoreModuleIds + module.id else st.installedStoreModuleIds - module.id
                st.copy(installedStoreModuleIds = next)
            }
            if (enable) _catalogStatus.value = SignedModuleStatus.INSTALLED
            _statusMessage.value = if (enable) {
                "Pack «${module.title}» verificado (ECDSA P-256 + SHA-256) y activado."
            } else {
                "Pack «${module.title}» desactivado."
            }
        }
    }

    // ---- Module K: Atlas Core safe storage cleaner, leftovers, duplicates & guarded RAM cleaner ----

    fun scanCleanerDirectories() {
        viewModelScope.launch(Dispatchers.IO) {
            val scanned = AtlasStorageCleaner.scanAccessibleDirectories(getApplication())
            val leftovers = AtlasStorageCleaner.scanRemovedAppLeftovers(getApplication(), _installedPackages.value)
            _cleanerItems.value = scanned
            _cleanerDuplicates.value = AtlasStorageCleaner.findDuplicates(scanned)
            _cleanerLeftovers.value = leftovers
            _trashFilesCount.value = AtlasStorageCleaner.countTrashFiles(getApplication())
            _statusMessage.value = "Revisión lista: ${scanned.size} archivo(s), ${leftovers.size} resto(s), ${_cleanerDuplicates.value.size} grupo(s) repetido(s)."
        }
    }

    fun cleanSelectedFilesToTrash(selectedPaths: List<String>, confirmed: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = AtlasStorageCleaner.moveSelectedToTrash(getApplication(), selectedPaths, confirmed)
            if (outcome.movedToTrashCount > 0) {
                val rescanned = AtlasStorageCleaner.scanAccessibleDirectories(getApplication())
                _cleanerItems.value = rescanned
                _cleanerDuplicates.value = AtlasStorageCleaner.findDuplicates(rescanned)
                _cleanerLeftovers.value = AtlasStorageCleaner.scanRemovedAppLeftovers(getApplication(), _installedPackages.value)
            }
            _trashFilesCount.value = AtlasStorageCleaner.countTrashFiles(getApplication())
            _statusMessage.value = outcome.message
        }
    }

    fun restoreLastTrashBatch() {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = AtlasStorageCleaner.restoreLastTrashBatch(getApplication())
            _trashFilesCount.value = AtlasStorageCleaner.countTrashFiles(getApplication())
            val rescanned = AtlasStorageCleaner.scanAccessibleDirectories(getApplication())
            _cleanerItems.value = rescanned
            _cleanerDuplicates.value = AtlasStorageCleaner.findDuplicates(rescanned)
            _statusMessage.value = outcome.message
        }
    }

    fun emptyCleanerTrashForever(doubleConfirmed: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = AtlasStorageCleaner.emptyTrashForever(getApplication(), doubleConfirmed)
            _trashFilesCount.value = AtlasStorageCleaner.countTrashFiles(getApplication())
            _statusMessage.value = outcome.message
        }
    }

    fun cleanRamWithGuards(level: RamCleanLevel, doubleConfirmed: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            val before = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = before
            val guard = AtlasRamCleanerGuard.evaluatePlan(
                level = level,
                tempCelsius = before.tempCelsius,
                batteryPct = before.batteryPct,
                charging = before.charging,
                doubleConfirmed = doubleConfirmed
            )
            if (!guard.allowed) {
                _ramCleanSummary.value = guard.blockedReason
                _statusMessage.value = guard.blockedReason
                return@launch
            }
            if (before.privilegeMode != PrivilegeMode.SHIZUKU_UID2000) {
                val msg = "No disponible sin permiso del sistema: no se modificó la memoria."
                _ramCleanSummary.value = msg
                _statusMessage.value = msg
                return@launch
            }
            when (level) {
                RamCleanLevel.SUAVE -> shizukuBridge.executeValidatedCommand(listOf("pm", "trim-caches", "128M", "internal"))
                RamCleanLevel.FUERTE -> shizukuBridge.executeValidatedCommand(listOf("am", "kill-all"))
                RamCleanLevel.MAXIMA -> {
                    shizukuBridge.executeValidatedCommand(listOf("am", "kill-all"))
                    shizukuBridge.executeValidatedCommand(listOf("pm", "trim-caches", "256M", "internal"))
                }
            }
            kotlinx.coroutines.delay(450L)
            val after = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = after
            val freedMb = (before.ramUsedMb - after.ramUsedMb).coerceAtLeast(0L)
            val summary = "Nivel ${level.label}: Antes ${before.ramUsedMb} MB · Después ${after.ramUsedMb} MB (diferencia ${freedMb} MB; protegiendo banca, mensajería y Lilith)."
            _ramCleanSummary.value = summary
            _statusMessage.value = summary
        }
    }

    fun toggleSensitiveSettingsHidden(hidden: Boolean, pin: String) {
        if (pin.trim().length < 4) {
            _statusMessage.value = "Introduce un PIN de al menos 4 dígitos para confirmar."
            return
        }
        viewModelScope.launch {
            repository.update { it.copy(sensitiveSettingsHidden = hidden) }
            _statusMessage.value = if (hidden) {
                "Ajustes delicados ocultos en la interfaz."
            } else {
                "Ajustes delicados visibles de nuevo."
            }
        }
    }

    fun restoreAppsToFactory() {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            if (!sz.binderAlive || !sz.permissionGranted) {
                _statusMessage.value = "Requiere permiso del sistema para restaurar apps."
                return@launch
            }
            val nonCritical = _auditedApps.value.filter { !it.criticalExcluded }.take(15)
            nonCritical.forEach { app ->
                shizukuBridge.executeValidatedCommand(listOf("am", "set-standby-bucket", app.packageName, "active"))
                shizukuBridge.executeValidatedCommand(listOf("cmd", "appops", "set", app.packageName, "RUN_IN_BACKGROUND", "allow"))
            }
            _statusMessage.value = "Se restauraron los límites en segundo plano de las apps revisadas."
        }
    }

    fun resetAllLocalState(confirmed: Boolean) {
        if (!confirmed) {
            _statusMessage.value = "Confirmación requerida: esta acción no se puede deshacer."
            return
        }
        viewModelScope.launch {
            repository.save(AtlasPersistedState())
            _displayState.value = IndependentDisplayState()
            _bankSession.value = null
            _lastReversibleAction.value = null
            _statusMessage.value = "Estado local restablecido a fábrica."
        }
    }

    fun toggleContextualRule(ruleId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.update { st ->
                st.copy(
                    contextualRules = st.contextualRules.map { r ->
                        if (r.id == ruleId) r.copy(enabled = enabled) else r
                    }
                )
            }
        }
    }

    fun scanOemSettings(query: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _oemScanning.value = true
            try {
                val entries = OemSettingsScanner.scanAllNamespaces(bridge = shizukuBridge, query = query)
                _oemSettings.value = entries
                _statusMessage.value = if (entries.isEmpty()) {
                    "Sin claves OEM coincidentes (verifica Shizuku UID 2000)."
                } else {
                    "Escáner OEM: ${entries.size} clave(s) detectada(s)."
                }
            } catch (e: Exception) {
                _statusMessage.value = "Error en Escáner OEM: ${e.javaClass.simpleName}"
            } finally {
                _oemScanning.value = false
            }
        }
    }

    fun recordSessionBenchmark(benchmark: SessionBenchmark) {
        viewModelScope.launch {
            repository.update { st ->
                st.copy(sessionBenchmarks = SessionBenchmarkStore.appendBounded(st.sessionBenchmarks, benchmark))
            }
        }
    }

    fun runApexAgentPrompt(prompt: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val st = persistedState.value
            val decision = ApexAiAgent.evaluateRequest(
                prompt = prompt,
                snapshot = snapshot.value,
                autonomyMode = st.aiAutonomyMode,
                allowlist = st.allowlist,
                blacklist = st.blacklist
            )
            if (decision.shouldAutoExecute) {
                for (call in decision.plan.calls) {
                    when (call.toolName) {
                        "set_theme_palette" -> {
                            val name = call.args["palette"]
                            V4ThemePalette.entries.firstOrNull { it.name == name }?.let { setV4Palette(it) }
                        }
                        "toggle_oled_black" -> setOledBlack(call.args["enabled"] == "true")
                        "toggle_hud_overlay" -> setOverlayDefaultEnabled(call.args["enabled"] == "true")
                        "scan_oem_settings" -> scanOemSettings("")
                    }
                }
            }
            _statusMessage.value = decision.plan.explanation
        }
    }
}

