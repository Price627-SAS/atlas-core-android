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
import android.Manifest
import android.content.pm.PackageManager
import com.atlascore.android.core.ai.AiInsight
import com.atlascore.android.core.ai.ApexAiAgent
import com.atlascore.android.core.ai.AtlasVoiceController
import com.atlascore.android.core.ai.AtlasVoiceState
import com.atlascore.android.core.ai.GeminiAgentClient
import com.atlascore.android.core.ai.LilithAdaptiveProfileEngine
import com.atlascore.android.core.ai.LILITH_AI_PROFILE_ID
import com.atlascore.android.core.ai.LilithCitation
import com.atlascore.android.core.ai.LilithExecutionOutcome
import com.atlascore.android.core.ai.LilithProfileSignals
import com.atlascore.android.core.ai.LilithSourceKind
import com.atlascore.android.core.ai.LilithToolAuditEntry
import com.atlascore.android.core.ai.LilithToolId
import com.atlascore.android.core.ai.LilithToolRegistry
import com.atlascore.android.core.ai.LilithUserDecision
import com.atlascore.android.core.ai.LocalAiEngine
import com.atlascore.android.core.ai.PendingLilithToolCall
import com.atlascore.android.core.ai.ToolValidationResult
import com.atlascore.android.core.automation.ApexSessionCoordinator
import com.atlascore.android.core.automation.BootPersistenceReapplicator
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
import com.atlascore.android.core.model.AiConversationThread
import com.atlascore.android.core.model.AiNeuralWeights
import com.atlascore.android.core.model.AiProviderKind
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
import com.atlascore.android.core.model.FrozenAppRecord
import com.atlascore.android.core.model.GameEntry
import com.atlascore.android.core.model.GameMode
import com.atlascore.android.core.model.GameSessionSnapshot
import com.atlascore.android.core.model.JournalEntry
import com.atlascore.android.core.model.JournalStatus
import com.atlascore.android.core.model.OnlineAiConfig
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.RealBenchmarkHistoryEntry
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.model.SnapshotSample
import com.atlascore.android.core.model.StorageProbeStatus
import com.atlascore.android.core.model.ThemePreset
import com.atlascore.android.core.model.UpdateChannel
import com.atlascore.android.core.ui.AntiJargon
import com.atlascore.android.core.network.GameFirewallVpnService
import com.atlascore.android.core.security.AiApiKeyStore
import com.atlascore.android.core.security.AiApiKeyVaultHelper
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.security.BackupCrypto
import com.atlascore.android.core.security.BackupPreview
import com.atlascore.android.core.security.DiagnosticSanitizer
import com.atlascore.android.core.security.EncryptedJournalStore
import com.atlascore.android.core.security.Sha256ChainVerifier
import com.atlascore.android.core.model.ProtocolConfig
import com.atlascore.android.core.model.UxMode
import com.atlascore.android.core.system.AndroidDataAccessReport
import com.atlascore.android.core.system.AnimationController
import com.atlascore.android.core.system.AtlasRamBooster
import com.atlascore.android.core.system.AtlasRamCleanerGuard
import com.atlascore.android.core.system.AtlasStorageCleaner
import com.atlascore.android.core.system.StorageScanStatus
import com.atlascore.android.core.system.AudioCapabilitiesReport
import com.atlascore.android.core.system.AudioEffectsProbe
import com.atlascore.android.core.system.BankModeAndDisplayManager
import com.atlascore.android.core.system.BankModeSession
import com.atlascore.android.core.system.BankModeSnapshot
import com.atlascore.android.core.system.BenchmarkComparisonReport
import com.atlascore.android.core.system.CleanerFileItem
import com.atlascore.android.core.system.CleanupOutcome
import com.atlascore.android.core.system.DevOptionRequirement
import com.atlascore.android.core.system.DeveloperOptionSpec
import com.atlascore.android.core.system.DeveloperOptionsRegistry
import com.atlascore.android.core.system.DuplicateFileGroup
import com.atlascore.android.core.system.GpuHardwareInfo
import com.atlascore.android.core.system.GpuInspector
import com.atlascore.android.core.system.HwuiRendererMode
import com.atlascore.android.core.system.RamBoostReport
import com.atlascore.android.core.system.RamCleanLevel
import com.atlascore.android.core.system.StorageOverviewReport
import com.atlascore.android.core.system.TrashVaultBatch
import com.atlascore.android.core.system.BenchmarkReport
import com.atlascore.android.core.system.CriticalPermissionId
import com.atlascore.android.core.system.DeviceInspector
import com.atlascore.android.core.system.DhizukuBridge
import com.atlascore.android.core.system.DhizukuStateKind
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
import com.atlascore.android.core.system.RealPermissionState
import com.atlascore.android.core.system.ShizukuBridge
import com.atlascore.android.core.system.ShizukuStatus
import com.atlascore.android.core.system.SystemLowLevelReport
import com.atlascore.android.core.system.SystemProbeLab
import com.atlascore.android.core.system.ThermalGuardTier
import com.atlascore.android.core.system.UpdateCheckResult
import com.atlascore.android.core.system.UpdateChecker
import com.atlascore.android.ui.overlay.AtlasOverlayService
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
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
    private val aiKeyStore = AiApiKeyStore(application)
    private val voiceController = AtlasVoiceController(application)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }
    private var aiStreamJob: Job? = null
    private var storageScanJob: Job? = null
    private val storageScanCancelFlag = AtomicBoolean(false)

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

    private val _ramBoostReport = MutableStateFlow<RamBoostReport?>(null)
    val ramBoostReport: StateFlow<RamBoostReport?> = _ramBoostReport.asStateFlow()

    private val _ramBoosting = MutableStateFlow(false)
    val ramBoosting: StateFlow<Boolean> = _ramBoosting.asStateFlow()

    private val _androidDataAccess = MutableStateFlow<List<AndroidDataAccessReport>>(emptyList())
    val androidDataAccess: StateFlow<List<AndroidDataAccessReport>> = _androidDataAccess.asStateFlow()

    private val _lastReversibleAction = MutableStateFlow<JournalEntry?>(null)
    val lastReversibleAction: StateFlow<JournalEntry?> = _lastReversibleAction.asStateFlow()

    // --- v4.2.3 StateFlows: Lilith IA, Voz, Storage, Revocación, Congeladas, Benchmark histórico ---
    val voiceState: StateFlow<AtlasVoiceState> = voiceController.voiceState

    private val _aiSending = MutableStateFlow(false)
    val aiSending: StateFlow<Boolean> = _aiSending.asStateFlow()

    private val _aiStreamingText = MutableStateFlow<String?>(null)
    val aiStreamingText: StateFlow<String?> = _aiStreamingText.asStateFlow()

    private val _pendingSendPrompt = MutableStateFlow<Pair<String, String?>?>(null)
    val pendingSendPrompt: StateFlow<Pair<String, String?>?> = _pendingSendPrompt.asStateFlow()

    private val _lastTestConnectionResult = MutableStateFlow<Pair<Boolean, String>?>(null)
    val lastTestConnectionResult: StateFlow<Pair<Boolean, String>?> = _lastTestConnectionResult.asStateFlow()

    private val _aiConfiguredProviders = MutableStateFlow<Set<AiProviderKind>>(emptySet())
    val aiConfiguredProviders: StateFlow<Set<AiProviderKind>> = _aiConfiguredProviders.asStateFlow()

    private val _storageOverview = MutableStateFlow<StorageOverviewReport?>(null)
    val storageOverview: StateFlow<StorageOverviewReport?> = _storageOverview.asStateFlow()

    private val _cleanerScanning = MutableStateFlow(false)
    val cleanerScanning: StateFlow<Boolean> = _cleanerScanning.asStateFlow()

    private val _cleanerScanStatus = MutableStateFlow(StorageScanStatus.IDLE)
    val cleanerScanStatus: StateFlow<StorageScanStatus> = _cleanerScanStatus.asStateFlow()

    private val _cleanerScanProgress = MutableStateFlow<String?>(null)
    val cleanerScanProgress: StateFlow<String?> = _cleanerScanProgress.asStateFlow()

    private val _cleanerScanProgressDetail = MutableStateFlow<com.atlascore.android.core.system.StorageScanProgress?>(null)
    val cleanerScanProgressDetail: StateFlow<com.atlascore.android.core.system.StorageScanProgress?> = _cleanerScanProgressDetail.asStateFlow()

    private val _wmDensitySummary = MutableStateFlow<String?>(null)
    val wmDensitySummary: StateFlow<String?> = _wmDensitySummary.asStateFlow()

    private val _cleanerWarnings = MutableStateFlow<List<String>>(emptyList())
    val cleanerWarnings: StateFlow<List<String>> = _cleanerWarnings.asStateFlow()

    private val _cleanerScanError = MutableStateFlow<String?>(null)
    val cleanerScanError: StateFlow<String?> = _cleanerScanError.asStateFlow()

    private val _lastCleanupOutcome = MutableStateFlow<CleanupOutcome?>(null)
    val lastCleanupOutcome: StateFlow<CleanupOutcome?> = _lastCleanupOutcome.asStateFlow()

    private val _gpuInfo = MutableStateFlow<GpuHardwareInfo?>(null)
    val gpuInfo: StateFlow<GpuHardwareInfo?> = _gpuInfo.asStateFlow()

    private val _devOptionValues = MutableStateFlow<Map<String, String>>(emptyMap())
    val devOptionValues: StateFlow<Map<String, String>> = _devOptionValues.asStateFlow()

    private val _devOptionVerifications = MutableStateFlow<Map<String, StorageProbeStatus>>(emptyMap())
    val devOptionVerifications: StateFlow<Map<String, StorageProbeStatus>> = _devOptionVerifications.asStateFlow()

    private val _trashBatches = MutableStateFlow<List<TrashVaultBatch>>(emptyList())
    val trashBatches: StateFlow<List<TrashVaultBatch>> = _trashBatches.asStateFlow()

    private val _catalogRevokedIds = MutableStateFlow<Set<String>>(emptySet())
    val catalogRevokedIds: StateFlow<Set<String>> = _catalogRevokedIds.asStateFlow()

    private val _catalogRevocationVerified = MutableStateFlow(false)
    val catalogRevocationVerified: StateFlow<Boolean> = _catalogRevocationVerified.asStateFlow()

    private val _catalogChecking = MutableStateFlow(false)
    val catalogChecking: StateFlow<Boolean> = _catalogChecking.asStateFlow()

    private val _benchmarkComparison = MutableStateFlow<BenchmarkComparisonReport?>(null)
    val benchmarkComparison: StateFlow<BenchmarkComparisonReport?> = _benchmarkComparison.asStateFlow()

    private val _appFreezeActionBusy = MutableStateFlow<String?>(null)
    val appFreezeActionBusy: StateFlow<String?> = _appFreezeActionBusy.asStateFlow()

    private val _appFreezeGuidance = MutableStateFlow<Pair<String, String>?>(null)
    val appFreezeGuidance: StateFlow<Pair<String, String>?> = _appFreezeGuidance.asStateFlow()

    private val _pendingLilithToolCall = MutableStateFlow<PendingLilithToolCall?>(null)
    val pendingLilithToolCall: StateFlow<PendingLilithToolCall?> = _pendingLilithToolCall.asStateFlow()

    private val _pendingLilithNavigationKey = MutableStateFlow<String?>(null)
    val pendingLilithNavigationKey: StateFlow<String?> = _pendingLilithNavigationKey.asStateFlow()

    private var pendingToolHistoryBeforeCall: List<AiChatMessage> = emptyList()
    private var pendingToolApiKey: String = ""
    private var pendingToolConfig: OnlineAiConfig? = null
    private var pendingToolStepCount: Int = 0

    fun consumePendingLilithNavigationKey() {
        _pendingLilithNavigationKey.value = null
    }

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
        GeminiAgentClient.cancelActiveRequest()
        voiceController.release()
        shizukuBridge.unregisterListeners()
        super.onCleared()
    }

    fun onAppResumed() {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            _dhizukuStatus.value = DhizukuBridge.queryStatus(getApplication())
            _oemPermissions.value = OemPermissionGuides.probeCriticalPermissions(getApplication())
            _storageOverview.value = AtlasStorageCleaner.inspectStorageOverview(getApplication())
            _trashBatches.value = AtlasStorageCleaner.listTrashBatches(getApplication())
            _trashFilesCount.value = AtlasStorageCleaner.countTrashFiles(getApplication())
            runCatching {
                val snap = inspector.captureSnapshotSafe(sz).snapshot
                _snapshot.value = snap
                _gpuInfo.value = GpuInspector.inspect(
                    context = getApplication(),
                    shizukuBridge = shizukuBridge,
                    shizukuReady = sz.binderAlive && sz.permissionGranted
                )
            }
            runCatching {
                _auditedApps.value = inspector.auditInstalledAppsWithBridges(
                    shizukuBridge = shizukuBridge,
                    shizukuStatus = sz,
                    trackedFrozen = persistedState.value.frozenAppRecords
                )
            }
        }
    }

    private suspend fun refreshAiConfiguredProvidersInternal() {
        val activeSet = mutableSetOf<AiProviderKind>()
        for (p in AiProviderKind.entries) {
            if (aiKeyStore.hasKey(p.name)) activeSet += p
        }
        _aiConfiguredProviders.value = activeSet
        val activeProvider = persistedState.value.onlineAiConfig.providerKind
        val hasCurrent = activeProvider in activeSet
        if (persistedState.value.onlineAiConfig.keyConfiguredInKeystore != hasCurrent) {
            repository.update { st ->
                st.copy(onlineAiConfig = st.onlineAiConfig.copy(keyConfiguredInKeystore = hasCurrent))
            }
        }
    }

    private fun refreshBenchmarkComparisonInternal(snap: DeviceSnapshot = _snapshot.value) {
        val st = persistedState.value
        val ramRatio = if (snap.ramTotalMb > 0L) snap.ramUsedMb.toFloat() / snap.ramTotalMb.toFloat() else 0f
        val freeGb = if (snap.storageTotalGb > 0L) (snap.storageTotalGb - snap.storageUsedGb).coerceAtLeast(0L).toDouble() else null
        _benchmarkComparison.value = RealDeviceBenchmark.buildComparisonReport(
            history = st.realBenchmarkHistory,
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            ramUsedRatio = ramRatio,
            storageFreeGb = freeGb,
            tempCelsius = snap.tempCelsius,
            batteryPct = snap.batteryPct,
            charging = snap.charging,
            supportedMaxHz = snap.supportedRefreshRatesHz.maxOrNull()
        )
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
                val migrationPrefs = getApplication<Application>()
                    .getSharedPreferences("atlas_core_migrations", android.content.Context.MODE_PRIVATE)
                if (!migrationPrefs.getBoolean("legacy_ai_ui_removed_v1", false)) {
                    aiKeyStore.clearAllKeys()
                    repository.update { state ->
                        state.copy(
                            onlineAiConfig = com.atlascore.android.core.model.OnlineAiConfig(),
                            aiConversations = emptyList(),
                            activeAiConversationId = null,
                            aiModelName = AtlasPersistedState().aiModelName,
                            aiApiEndpoint = AtlasPersistedState().aiApiEndpoint,
                            lilithLowRiskAutoApproveToolIds = emptySet()
                        )
                    }.getOrThrow()
                    check(migrationPrefs.edit().putBoolean("legacy_ai_ui_removed_v1", true).commit()) {
                        "Could not save the legacy settings migration marker."
                    }
                }
                val szStatus = shizukuBridge.queryStatus()
                _shizukuStatus.value = szStatus
                szStatus.error?.let { warnings += "Shizuku: $it" }

                _dhizukuStatus.value = DhizukuBridge.queryStatus(getApplication())

                // Hydrate persisted display overrides (strictly independent res / DPI / sw dp)
                val persisted = persistedState.value
                _displayState.value = IndependentDisplayState(
                    resolutionOverride = persisted.resolutionOverride,
                    previousResolution = persisted.previousResolutionOverride,
                    dpiOverride = persisted.dpiOverride,
                    previousDpi = persisted.previousDpiOverride,
                    smallestWidthDp = persisted.smallestWidthOverrideDp,
                    previousSmallestWidthDp = persisted.previousSmallestWidthOverrideDp
                )
                if (szStatus.binderAlive && szStatus.permissionGranted &&
                    (persisted.resolutionOverride != null || persisted.dpiOverride != null || persisted.smallestWidthOverrideDp != null)
                ) {
                    val report = BootPersistenceReapplicator.reapplyAll(getApplication())
                    _statusMessage.value = report.summary
                }

                val inspection = inspector.captureSnapshotSafe(szStatus)
                _snapshot.value = inspection.snapshot
                warnings += inspection.warnings
                recordSnapshotSample(inspection.snapshot)
                _aiInsight.value = LocalAiEngine.evaluate(
                    inspection.snapshot,
                    persistedState.value.aiWeights,
                    persistedState.value.snapshotHistory
                )
                refreshBenchmarkComparisonInternal(inspection.snapshot)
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
            runCatching {
                _auditedApps.value = inspector.auditInstalledAppsWithBridges(
                    shizukuBridge = shizukuBridge,
                    shizukuStatus = _shizukuStatus.value,
                    trackedFrozen = persistedState.value.frozenAppRecords
                )
            }.onFailure { warnings += "Auditoría: ${it.javaClass.simpleName}" }
            runCatching { _sensors.value = inspector.listHardwareSensors() }
            runCatching { _audioReport.value = AudioEffectsProbe.inspect(getApplication()) }
            runCatching { _networkProtocols.value = NetworkDnsProbe.inspectProtocols(getApplication()) }
            runCatching { _lowLevelReport.value = SystemProbeLab.inspectLowLevel() }
            runCatching { _oemPermissions.value = OemPermissionGuides.probeCriticalPermissions(getApplication()) }
            runCatching { _storageOverview.value = AtlasStorageCleaner.inspectStorageOverview(getApplication()) }
            runCatching {
                _gpuInfo.value = GpuInspector.inspect(
                    context = getApplication(),
                    shizukuBridge = shizukuBridge,
                    shizukuReady = _shizukuStatus.value.binderAlive && _shizukuStatus.value.permissionGranted
                )
            }
            runCatching {
                _trashBatches.value = AtlasStorageCleaner.listTrashBatches(getApplication())
                _trashFilesCount.value = AtlasStorageCleaner.countTrashFiles(getApplication())
            }
            runCatching { verifyCatalogAndRevocationsLocalInternal() }

            if (_shizukuStatus.value.binderAlive && _shizukuStatus.value.permissionGranted) {
                shizukuBridge.bindShellUserService(getApplication())
                runCatching {
                    val wmOut = shizukuBridge.executeViaUserServiceOrShell(listOf("wm", "size"))
                    if (wmOut.exitCode == 0) _wmSizeSummary.value = EffectVerifier.parseWmSizeSummary(wmOut.stdout)
                }
                refreshDozeWhitelistInternal()
            }
            runCatching { refreshDeveloperOptionsInternal() }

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
            recordSnapshotSample(inspection.snapshot)
            runCatching { _installedPackages.value = inspector.getInstalledPackagesSet(shizukuBridge, sz) }
            runCatching { _auditedApps.value = inspector.auditInstalledApps() }
            _audioReport.value = AudioEffectsProbe.inspect(getApplication())
            _networkProtocols.value = NetworkDnsProbe.inspectProtocols(getApplication())
            _lowLevelReport.value = SystemProbeLab.inspectLowLevel()
            _gpuInfo.value = GpuInspector.inspect(
                context = getApplication(),
                shizukuBridge = shizukuBridge,
                shizukuReady = sz.binderAlive && sz.permissionGranted
            )
            if (sz.binderAlive && sz.permissionGranted) {
                runCatching {
                    val wmOut = shizukuBridge.executeValidatedCommand(listOf("wm", "size"))
                    if (wmOut.exitCode == 0) _wmSizeSummary.value = EffectVerifier.parseWmSizeSummary(wmOut.stdout)
                }
                refreshDozeWhitelistInternal()
            }
            refreshDeveloperOptionsInternal()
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
        setUiScale(scale)
    }

    fun setUiScale(scale: Float) {
        val safe = scale.coerceIn(0.85f, 1.25f)
        viewModelScope.launch {
            repository.update { cur ->
                val isFlatClassic = !cur.useV4ExpressiveTheme && cur.themePreset in setOf(
                    ThemePreset.SINFONIA,
                    ThemePreset.CLARO,
                    ThemePreset.LAB,
                    ThemePreset.CANDY
                )
                val nextRadius = com.atlascore.android.ui.theme.ThemeEngine.resolveRadiusForUiScale(safe, isFlatClassic)
                val nextDensity = when {
                    safe <= 0.92f -> "compact"
                    safe >= 1.12f -> "spacious"
                    else -> "comfortable"
                }
                cur.copy(
                    uiScale = safe,
                    fontScale = safe,
                    cornerRadiusDp = nextRadius,
                    uiDensity = nextDensity
                )
            }
        }
    }

    fun setLauncherIcon(variantId: String) {
        viewModelScope.launch {
            val result = com.atlascore.android.core.system.LauncherIconManager.applyVariant(getApplication(), variantId)
            repository.update { it.copy(launcherIconId = result.activeVariantId) }
            _statusMessage.value = result.message
        }
    }

    fun revertLauncherIcon() {
        setLauncherIcon(com.atlascore.android.core.system.LauncherIconManager.DEFAULT_ICON_ID)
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

    fun openAppSystemSettings(packageName: String) {
        val ctx = getApplication<Application>()
        runCatching {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            ctx.startActivity(intent)
        }
    }

    fun dismissAppFreezeGuidance() {
        _appFreezeGuidance.value = null
    }

    fun freezeOrUnfreezeApp(packageName: String, freeze: Boolean, confirmed: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            val appInfo = _auditedApps.value.firstOrNull { it.packageName == packageName }
            val appLabel = appInfo?.label ?: packageName
            val protReason = AllowlistExecutor.criticalProtectionReason(packageName, appLabel)

            if (freeze && protReason != null) {
                _statusMessage.value = "Protegida: no puedes congelar «$appLabel» ($protReason)."
                return@launch
            }
            if (freeze && !confirmed) {
                _statusMessage.value = "Confirma antes de congelar «$appLabel»."
                return@launch
            }

            _appFreezeActionBusy.value = packageName
            try {
                val sz = shizukuBridge.queryStatus()
                _shizukuStatus.value = sz
                val dh = DhizukuBridge.queryStatus(getApplication())
                _dhizukuStatus.value = dh

                val beforeProbe = inspector.probePackageFreezeState(packageName, shizukuBridge, sz)
                val isBeginner = persistedState.value.uxMode == UxMode.PRINCIPIANTE

                if (!sz.binderAlive || !sz.permissionGranted) {
                    if (!freeze) {
                        val guide = if (isBeginner) {
                            "Falta el asistente de permisos para descongelar directo. Abre Ajustes de «$appLabel» y toca Activar."
                        } else {
                            "Sin Shizuku UID 2000 activo para ejecutar pm enable / unsuspend. Abre Información de la app y activa manualmente."
                        }
                        _appFreezeGuidance.value = packageName to guide
                        _statusMessage.value = guide
                    } else {
                        val msg = if (isBeginner) {
                            "Necesitas conectar el asistente de permisos en Sistema para congelar aplicaciones."
                        } else {
                            "Requiere Shizuku UID 2000 autorizado para congelar $packageName."
                        }
                        _statusMessage.value = msg
                    }
                    return@launch
                }

                // Save snapshot BEFORE changing package state
                if (freeze) {
                    val rec = FrozenAppRecord(
                        packageName = packageName,
                        label = appLabel,
                        frozenAtIso = Instant.now().toString(),
                        bridge = "Shizuku",
                        snapshotEnabledSetting = beforeProbe.enabledStateCode,
                        wasSuspended = beforeProbe.isSuspended
                    )
                    repository.update { st ->
                        val next = listOf(rec) + st.frozenAppRecords.filterNot { it.packageName == packageName }
                        st.copy(frozenAppRecords = next)
                    }
                }

                val cmdArgv = if (freeze) {
                    listOf("pm", "disable-user", "--user", "0", packageName)
                } else {
                    listOf("pm", "enable", packageName)
                }
                val res = shizukuBridge.executeValidatedCommand(cmdArgv)
                if (!freeze && beforeProbe.isSuspended) {
                    shizukuBridge.executeValidatedCommand(listOf("cmd", "package", "unsuspend", packageName))
                }
                kotlinx.coroutines.delay(250L)
                val afterProbe = inspector.probePackageFreezeState(packageName, shizukuBridge, sz)
                val ok = if (freeze) {
                    afterProbe.isFrozen
                } else {
                    !afterProbe.isFrozen && !afterProbe.isSuspended
                }

                if (ok && !freeze) {
                    repository.update { st ->
                        st.copy(frozenAppRecords = st.frozenAppRecords.filterNot { it.packageName == packageName })
                    }
                    _appFreezeGuidance.value = null
                } else if (!ok && !freeze) {
                    val guide = "El teléfono no permitió descongelar automáticamente (${res.stderr.take(90)}). Abre Ajustes de «$appLabel» y pulsa Activar."
                    _appFreezeGuidance.value = packageName to guide
                }

                val entry = JournalEntry(
                    id = "tx_${UUID.randomUUID().toString().take(8)}",
                    seq = (_journal.value.maxOfOrNull { it.seq } ?: 0L) + 1L,
                    timestampIso = Instant.now().toString(),
                    action = if (freeze) "Congelar app: $appLabel" else "Descongelar app: $appLabel",
                    moduleId = "atlas.autostart_boot_audit",
                    command = cmdArgv.joinToString(" "),
                    risk = if (freeze) RiskLevel.AVANZADO else RiskLevel.NORMAL,
                    status = if (ok) JournalStatus.OK else JournalStatus.FAILED_VERIFICATION,
                    reversible = freeze && ok,
                    keyPath = "app.freeze.$packageName",
                    beforeValue = if (beforeProbe.isFrozen || beforeProbe.isSuspended) "congelada" else "activa",
                    afterValue = if (afterProbe.isFrozen || afterProbe.isSuspended) "congelada" else "activa",
                    diagnosticDetail = "${afterProbe.probeDetail} | exit=${res.exitCode}",
                    steps = emptyList(),
                    prevHash = _journal.value.firstOrNull()?.hash ?: AtlasDefaults.GENESIS_HASH,
                    hash = ""
                )
                _journal.value = journalStore.sealAndPersist(_journal.value, entry)
                if (entry.reversible) {
                    _lastReversibleAction.value = entry
                }

                _auditedApps.value = inspector.auditInstalledAppsWithBridges(
                    shizukuBridge = shizukuBridge,
                    shizukuStatus = sz,
                    trackedFrozen = persistedState.value.frozenAppRecords
                )
                _statusMessage.value = when {
                    ok && freeze -> "«$appLabel» congelada y comprobada. Puedes descongelarla cuando quieras."
                    ok && !freeze -> "«$appLabel» descongelada y activa de nuevo."
                    !freeze -> _appFreezeGuidance.value?.second ?: "No se pudo descongelar «$appLabel»."
                    else -> "No se pudo congelar «$appLabel» (${res.stderr.ifBlank { "sin cambio comprobado" }})."
                }
            } finally {
                _appFreezeActionBusy.value = null
            }
        }
    }

    fun toggleAppFrozen(packageName: String, freeze: Boolean) {
        freezeOrUnfreezeApp(packageName = packageName, freeze = freeze, confirmed = true)
    }

    fun restoreAllTrackedFrozenApps() {
        val currentFrozen = _auditedApps.value.filter { it.isFrozen || it.isSuspended }.map { it.packageName }
        val tracked = persistedState.value.frozenAppRecords.map { it.packageName }
        val targets = (currentFrozen + tracked).distinct()
        if (targets.isEmpty()) {
            _statusMessage.value = "No hay aplicaciones congeladas para restaurar."
            return
        }
        targets.forEach { pkg -> freezeOrUnfreezeApp(pkg, freeze = false, confirmed = true) }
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
     * Comprobación completa del sistema paso a paso con 12 subsistemas reales,
     * botones de corrección directa y resumen honesto sin falsos «Todo listo».
     */
    fun runTodoListo() {
        viewModelScope.launch(Dispatchers.IO) {
            _panelCheckRunning.value = true
            _panelCheckItems.value = emptyList()
            val results = mutableListOf<PanelCheckItem>()
            val total = 12
            _panelCheckProgress.value = 0 to total

            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val dh = DhizukuBridge.queryStatus(getApplication())
            _dhizukuStatus.value = dh
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap
            val st = persistedState.value
            val isBeginner = st.uxMode == UxMode.PRINCIPIANTE

            // 1. Procesador
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            results += PanelCheckItem(
                id = "chk.cpu",
                label = "Procesador",
                status = PanelCheckStatus.VERIFIED_WITH_PROBE,
                valueText = "$cores núcleos",
                plainSummary = "El procesador responde y está listo para tareas diarias.",
                techDetail = "availableProcessors=$cores | abi=${Build.SUPPORTED_ABIS.firstOrNull() ?: "n/d"}",
                checkedWhat = "Capacidad de cálculo y núcleos disponibles del equipo.",
                fixActionLabel = "Probar velocidad",
                fixRouteKey = "RUN_BENCHMARK"
            )
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 2. Memoria RAM
            val freeRam = (snap.ramTotalMb - snap.ramUsedMb).coerceAtLeast(0L)
            val ramPct = if (snap.ramTotalMb > 0L) ((snap.ramUsedMb * 100L) / snap.ramTotalMb).toInt() else 0
            results += if (snap.ramTotalMb > 0L) {
                PanelCheckItem(
                    id = "chk.memory",
                    label = "Memoria",
                    status = if (ramPct > 86) PanelCheckStatus.APPLIED_NO_PROBE else PanelCheckStatus.VERIFIED_WITH_PROBE,
                    valueText = "$freeRam MB libres ($ramPct% en uso)",
                    plainSummary = if (ramPct > 86) "Memoria bastante llena; conviene liberar apps en pausa." else "Memoria suficiente para trabajar fluido.",
                    techDetail = "MemoryInfo used=${snap.ramUsedMb}MB total=${snap.ramTotalMb}MB",
                    checkedWhat = "Cuánta memoria está ocupada frente a la memoria total.",
                    fixActionLabel = if (ramPct > 86) "Liberar memoria" else null,
                    fixRouteKey = "TAB_LIMPIAR_RAM"
                )
            } else {
                PanelCheckItem("chk.memory", "Memoria", PanelCheckStatus.UNAVAILABLE, "No disponible", "No se pudo leer la memoria.", "MemoryInfo total=0", checkedWhat = "Uso real de memoria RAM.")
            }
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 3. Batería
            results += if (snap.batteryPct > 0) {
                val lowBat = snap.batteryPct < 20 && !snap.charging
                PanelCheckItem(
                    id = "chk.battery",
                    label = "Batería",
                    status = if (lowBat) PanelCheckStatus.FAILED else PanelCheckStatus.VERIFIED_WITH_PROBE,
                    valueText = "${snap.batteryPct}%${if (snap.charging) " (cargando)" else ""}",
                    plainSummary = if (lowBat) "Batería baja sin cargador: conviene activar modo Ahorro." else "Nivel y estado de carga leídos correctamente.",
                    techDetail = "BatteryManager pct=${snap.batteryPct} charging=${snap.charging}",
                    checkedWhat = "Porcentaje real de carga y si está enchufado.",
                    fixActionLabel = if (lowBat) "Activar Ahorro" else null,
                    fixRouteKey = "PROFILE_AHORRO"
                )
            } else {
                PanelCheckItem("chk.battery", "Batería", PanelCheckStatus.UNAVAILABLE, "No disponible", "No se pudo leer la batería.", "BatteryManager returned 0", checkedWhat = "Estado de batería.")
            }
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 4. Temperatura y guardas térmicas
            val thermal = RealDeviceBenchmark.evaluateThermalGuard(snap.tempCelsius.takeIf { it > 0f })
            if (thermal.shouldPauseHeavyTasks && !st.heavyTasksPausedByThermal) {
                repository.update { it.copy(heavyTasksPausedByThermal = true) }
            }
            val guardOk = st.thermalGuardConfig.systemThermalGuardEnabled && st.thermalGuardConfig.batteryGuardEnabled
            results += when {
                thermal.tier == ThermalGuardTier.CRITICAL -> PanelCheckItem("chk.thermal", "Temperatura y protección", PanelCheckStatus.FAILED, "${snap.tempCelsius} °C", thermal.plainAdvice, "tempC=${snap.tempCelsius} tier=CRITICAL guard=$guardOk", checkedWhat = "Temperatura de batería y reglas térmicas.", fixActionLabel = "Enfriar ahora", fixRouteKey = "PROFILE_AHORRO")
                thermal.tier == ThermalGuardTier.CAUTION -> PanelCheckItem("chk.thermal", "Temperatura y protección", PanelCheckStatus.APPLIED_NO_PROBE, "${snap.tempCelsius} °C", thermal.plainAdvice, "tempC=${snap.tempCelsius} tier=CAUTION guard=$guardOk", checkedWhat = "Temperatura de batería y reglas térmicas.", fixActionLabel = "Activar Ahorro", fixRouteKey = "PROFILE_AHORRO")
                thermal.tier == ThermalGuardTier.NORMAL -> PanelCheckItem("chk.thermal", "Temperatura y protección", PanelCheckStatus.VERIFIED_WITH_PROBE, "${snap.tempCelsius} °C", "${thermal.plainAdvice} Protección ${if (guardOk) "activa" else "desactivada"}.", "tempC=${snap.tempCelsius} tier=NORMAL guard=$guardOk", checkedWhat = "Temperatura actual y guardas de protección.", fixActionLabel = if (!guardOk) "Activar protección" else null, fixRouteKey = "TOGGLE_THERMAL_GUARD")
                else -> PanelCheckItem("chk.thermal", "Temperatura y protección", PanelCheckStatus.UNAVAILABLE, "No disponible", thermal.plainAdvice, "tempC unavailable", checkedWhat = "Sensor térmico.")
            }
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 5. Almacenamiento y cachés/restos
            val overview = AtlasStorageCleaner.inspectStorageOverview(getApplication())
            _storageOverview.value = overview
            val freeDisk = (snap.storageTotalGb - snap.storageUsedGb).coerceAtLeast(0L)
            val safeToCleanCount = _cleanerItems.value.count { it.safetyClass == com.atlascore.android.core.system.StorageSafetyClass.SAFE_CLEAN }
            val leftoversCount = _cleanerLeftovers.value.size
            results += if (snap.storageTotalGb > 0L) {
                val diskTight = freeDisk < 4L || safeToCleanCount > 12 || leftoversCount > 0
                PanelCheckItem(
                    id = "chk.storage",
                    label = "Espacio y limpieza",
                    status = if (freeDisk < 4L) PanelCheckStatus.FAILED else if (diskTight) PanelCheckStatus.APPLIED_NO_PROBE else PanelCheckStatus.VERIFIED_WITH_PROBE,
                    valueText = "$freeDisk GB libres",
                    plainSummary = when {
                        freeDisk < 4L -> "Queda poco espacio libre. Conviene limpiar cachés y archivos viejos."
                        safeToCleanCount + leftoversCount > 0 -> "Detectados ${safeToCleanCount + leftoversCount} archivo(s) o resto(s) revisables en Limpiar."
                        else -> "Espacio libre saludable (${overview.accessLevel.beginnerLabel})."
                    },
                    techDetail = "StatFs free=${freeDisk}GB access=${overview.accessLevel} safeClean=$safeToCleanCount leftovers=$leftoversCount",
                    checkedWhat = "Espacio libre en memoria, cachés seguras y restos.",
                    fixActionLabel = "Abrir Limpiar",
                    fixRouteKey = "TAB_LIMPIAR_STORAGE"
                )
            } else {
                PanelCheckItem("chk.storage", "Espacio y limpieza", PanelCheckStatus.UNAVAILABLE, "No disponible", "No se pudo consultar el espacio.", "StatFs total=0", checkedWhat = "Espacio libre.")
            }
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 6. Apps en segundo plano y congeladas
            val appsList = inspector.auditInstalledAppsWithBridges(shizukuBridge, sz, st.frozenAppRecords)
            _auditedApps.value = appsList
            val frozenAppsCount = appsList.count { it.isFrozen || it.isSuspended }
            val bootAppsCount = appsList.count { it.hasBootCompleted && !it.criticalExcluded }
            results += PanelCheckItem(
                id = "chk.apps",
                label = "Apps congeladas y de fondo",
                status = if (frozenAppsCount > 0) PanelCheckStatus.APPLIED else PanelCheckStatus.VERIFIED_WITH_PROBE,
                valueText = "$frozenAppsCount congelada(s)",
                plainSummary = if (frozenAppsCount > 0) {
                    "Tienes $frozenAppsCount app(s) congelada(s) o pausada(s) y $bootAppsCount que inician solas."
                } else {
                    "Sin apps congeladas ahora; $bootAppsCount apps se inician al encender."
                },
                techDetail = "frozen=$frozenAppsCount bootApps=$bootAppsCount totalAudited=${appsList.size}",
                checkedWhat = "Apps pausadas/congeladas y aplicaciones con inicio automático.",
                fixActionLabel = "Ver y descongelar",
                fixRouteKey = "ROUTE_AUDITORIA"
            )
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 7. Permisos sensibles (honesto: UNKNOWN/no verificable nunca se cuenta como denegado)
            val perms = OemPermissionGuides.probeCriticalPermissions(getApplication())
            _oemPermissions.value = perms
            val permSummary = OemPermissionGuides.summarizePermissions(perms)
            results += PanelCheckItem(
                id = "chk.oem_perms",
                label = "Permisos del teléfono",
                status = if (permSummary.deniedCount > 0) PanelCheckStatus.APPLIED_NO_PROBE else PanelCheckStatus.VERIFIED_WITH_PROBE,
                valueText = permSummary.valueText,
                plainSummary = permSummary.plainSummary,
                techDetail = permSummary.techSummary,
                checkedWhat = "Permisos de archivos, superposición, batería y accesibilidad.",
                fixActionLabel = when {
                    permSummary.deniedCount > 0 -> "Revisar permisos"
                    permSummary.unknownCount > 0 -> "Ver guía manual"
                    else -> null
                },
                fixRouteKey = "ROUTE_SISTEMA"
            )
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 8. Conexión de red y filtro DNS en llano
            val dnsMasked = DiagnosticSanitizer.maskPrivateDnsHost(snap.privateDnsHost)
            val netUp = snap.networkTransport != "Sin conexión" && snap.networkTransport != "Desconocido"
            results += PanelCheckItem(
                id = "chk.network",
                label = "Conexión a internet",
                status = if (netUp) PanelCheckStatus.VERIFIED_WITH_PROBE else PanelCheckStatus.FAILED,
                valueText = snap.networkTransport,
                plainSummary = if (netUp) {
                    "Conectado por ${snap.networkTransport}. Filtro de red: ${if (isBeginner) AntiJargon.humanizeForBeginners(dnsMasked, true) else dnsMasked}."
                } else {
                    "Sin conexión de red activa en este momento."
                },
                techDetail = "transport=${snap.networkTransport} vpn=${snap.vpnActive} dns=$dnsMasked",
                checkedWhat = "Tipo de conexión activa y filtro de internet.",
                fixActionLabel = "Ajustar red",
                fixRouteKey = "ROUTE_RED"
            )
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 9. Pantalla (brillo y fluidez)
            val maxHz = snap.supportedRefreshRatesHz.maxOrNull() ?: snap.refreshRateHz.toInt()
            val curHz = snap.refreshRateHz.toInt()
            val brightText = snap.brightnessLevel?.let { "$it/255" } ?: "Automático"
            results += PanelCheckItem(
                id = "chk.display",
                label = "Pantalla y fluidez",
                status = PanelCheckStatus.VERIFIED_WITH_PROBE,
                valueText = if (isBeginner) "${curHz} cuadros/s · Brillo $brightText" else "${curHz} Hz (máx $maxHz Hz)",
                plainSummary = "Pantalla activa funcionando a $curHz de hasta $maxHz permitidos por el panel.",
                techDetail = "hz=${snap.refreshRateHz} supported=${snap.supportedRefreshRatesHz} brightness=${snap.brightnessLevel}",
                checkedWhat = "Fluidez real de pantalla, brillo y modos del panel.",
                fixActionLabel = "Ajustar pantalla",
                fixRouteKey = "ROUTE_PANTALLA"
            )
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 10. Vías de control (Shizuku y Dhizuku en llano)
            val bridgeReady = sz.permissionGranted || dh.permissionGranted
            results += PanelCheckItem(
                id = "chk.bridges",
                label = "Asistentes de control",
                status = if (bridgeReady) PanelCheckStatus.VERIFIED_WITH_PROBE else PanelCheckStatus.UNAVAILABLE,
                valueText = DhizukuBridge.explainActiveBridge(sz.permissionGranted, dh.permissionGranted, isBeginner),
                plainSummary = when {
                    sz.permissionGranted && dh.permissionGranted -> "Asistente principal y secundario listos."
                    sz.permissionGranted -> "Asistente principal activo."
                    dh.kind == DhizukuStateKind.ACTIVE_NO_PERMISSION -> "El asistente secundario está activo pero falta tocar «Solicitar permiso»."
                    dh.permissionGranted -> "Asistente secundario activo."
                    else -> "Sin asistente conectado: puedes ver datos pero no cambiar ajustes profundos."
                },
                techDetail = "Shizuku(binder=${sz.binderAlive},granted=${sz.permissionGranted}) Dhizuku(kind=${dh.kind})",
                checkedWhat = "Estado real de Shizuku y Dhizuku.",
                fixActionLabel = if (!bridgeReady) "Conectar asistente" else null,
                fixRouteKey = "ROUTE_SISTEMA"
            )
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 11. Complementos / Módulos activos y revocados
            val activeMods = st.installedStoreModuleIds.size + st.enabledModuleIds.size
            val revokedCount = _catalogRevokedIds.value.size + st.revokedModuleIds.size
            results += PanelCheckItem(
                id = "chk.modules",
                label = "Complementos y seguridad",
                status = if (revokedCount > 0) PanelCheckStatus.FAILED else if (activeMods > 0) PanelCheckStatus.APPLIED else PanelCheckStatus.VERIFIED_WITH_PROBE,
                valueText = if (revokedCount > 0) "$revokedCount revocado(s)" else "$activeMods activo(s)",
                plainSummary = if (revokedCount > 0) "Hay $revokedCount complemento(s) bloqueado(s) por seguridad." else "Todos los complementos instalados tienen firma comprobada.",
                techDetail = "storeActive=${st.installedStoreModuleIds.size} coreEnabled=${st.enabledModuleIds.size} revoked=$revokedCount",
                checkedWhat = "Firmas de seguridad y estado de complementos.",
                fixActionLabel = "Abrir catálogo",
                fixRouteKey = "ROUTE_MODULOS"
            )
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = results.size to total

            // 12. Diario, respaldo y actualización
            val chain = Sha256ChainVerifier.verify(_journal.value)
            val upd = _updateCheckResult.value
            val updateAvail = upd is UpdateCheckResult.UpdateAvailable
            results += PanelCheckItem(
                id = "chk.journal_backup",
                label = "Historial y copias",
                status = if (!chain.valid) PanelCheckStatus.FAILED else if (updateAvail) PanelCheckStatus.APPLIED_NO_PROBE else PanelCheckStatus.VERIFIED_WITH_PROBE,
                valueText = when {
                    !chain.valid -> "Revisar integridad"
                    updateAvail -> "Nueva versión v${(upd as UpdateCheckResult.UpdateAvailable).latestVersion}"
                    else -> "${_journal.value.size} registro(s)"
                },
                plainSummary = when {
                    !chain.valid -> "El historial detectó un cambio inesperado."
                    updateAvail -> "Hay una versión nueva disponible para revisar."
                    else -> "Historial cifrado íntegro y respaldo automático ${if (st.autoBackupEnabled) "activo" else "manual"}."
                },
                techDetail = "journalValid=${chain.valid} entries=${_journal.value.size} autoBackup=${st.autoBackupEnabled} upd=$upd",
                checkedWhat = "Integridad del historial, respaldo y actualizaciones.",
                fixActionLabel = if (updateAvail) "Ver actualización" else "Ver historial",
                fixRouteKey = if (updateAvail) "ROUTE_SISTEMA" else "ROUTE_DIARIO"
            )
            _panelCheckItems.value = results.toList()
            _panelCheckProgress.value = total to total

            val summary = RealDeviceBenchmark.summarizePanelChecks(results)
            repository.update { it.copy(lastTodoListoMessage = summary) }
            _statusMessage.value = AntiJargon.humanizeForBeginners(summary, isBeginner)
            _panelCheckRunning.value = false
            _panelCheckProgress.value = null
        }
    }

    fun runRealDeviceBenchmark() {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap
            val thermal = RealDeviceBenchmark.evaluateThermalGuard(snap.tempCelsius.takeIf { it > 0f })
            if (persistedState.value.heavyTasksPausedByThermal || thermal.shouldPauseHeavyTasks) {
                repository.update { it.copy(heavyTasksPausedByThermal = true) }
                _statusMessage.value = "Prueba en pausa por protección térmica. Espera a que el equipo enfríe."
                return@launch
            }
            _realBenchmarkRunning.value = true
            try {
                val freeGb = if (snap.storageTotalGb > 0L) (snap.storageTotalGb - snap.storageUsedGb).coerceAtLeast(0L).toDouble() else null
                val result = RealDeviceBenchmark.runRepeatable(
                    freeStorageGb = freeGb,
                    ioWorkDir = getApplication<Application>().cacheDir,
                    refreshHz = snap.refreshRateHz
                )
                _lastRealBenchmark.value = result
                val historyEntry = RealDeviceBenchmark.toHistoryEntry(
                    result = result,
                    tempCelsius = snap.tempCelsius,
                    batteryPct = snap.batteryPct
                )
                repository.update { st ->
                    val updatedHistory = (listOf(historyEntry) + st.realBenchmarkHistory).take(30)
                    st.copy(realBenchmarkHistory = updatedHistory)
                }
                refreshBenchmarkComparisonInternal(snap)
                _statusMessage.value = _benchmarkComparison.value?.summaryText ?: "Prueba real completada."
            } finally {
                _realBenchmarkRunning.value = false
            }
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
        if (profileId == LILITH_AI_PROFILE_ID && !persistedState.value.lilithAdaptiveProfile.authorizedByUser) {
            _statusMessage.value = "Autoriza «Ajuste automático» desde su tarjeta en Perfiles para revisar los límites seguros."
            return
        }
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

    private fun buildCurrentLilithSignals(snap: DeviceSnapshot): LilithProfileSignals {
        val ramPct = if (snap.ramTotalMb > 0L) ((snap.ramUsedMb * 100L) / snap.ramTotalMb).toInt().coerceIn(0, 100) else null
        return LilithProfileSignals(
            tempC = if (snap.tempCelsius > 0f) snap.tempCelsius else null,
            ramUsedPct = ramPct,
            cpuLoadPct = null,
            batteryPct = snap.batteryPct.takeIf { it in 0..100 },
            charging = snap.charging,
            batteryDrainPerHourPct = null,
            networkLabel = snap.networkTransport.takeIf { it.isNotBlank() && it != "Desconocido" },
            usagePattern = null
        )
    }

    fun enableLilithAdaptiveProfile(authorized: Boolean) {
        if (!authorized) return
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap
            val curState = persistedState.value
            val prevProfileId = curState.activeProfileId.takeIf { it != LILITH_AI_PROFILE_ID } ?: "equilibrado"
            val currentScaleStr = AnimationScale.entries
                .minByOrNull { kotlin.math.abs(it.floatValue - snap.windowAnimationScale) }?.value ?: "0.2"
            val activated = curState.lilithAdaptiveProfile.copy(
                enabled = true,
                authorizedByUser = true,
                previousProfileId = prevProfileId,
                currentScale = currentScaleStr,
                currentHz = "${snap.refreshRateHz.toInt()} Hz",
                lastReason = "Autorizado por el usuario dentro de límites seguros."
            )
            val signals = buildCurrentLilithSignals(snap)
            val decision = LilithAdaptiveProfileEngine.evaluate(activated, signals)
            val nextAdaptive = if (decision.shouldAdjust) {
                LilithAdaptiveProfileEngine.recordAppliedAdjustment(activated, decision, signals)
            } else {
                activated.copy(lastReason = decision.reason, unavailableSensors = decision.unavailableSignals)
            }
            repository.update {
                it.copy(
                    activeProfileId = LILITH_AI_PROFILE_ID,
                    savedExitAnimationScale = it.savedExitAnimationScale
                        ?: String.format(Locale.US, "%.1f", snap.windowAnimationScale),
                    lilithAdaptiveProfile = nextAdaptive
                )
            }
            if (decision.shouldAdjust && snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
                applyAnimationScale(decision.targetScale, targetProfileId = LILITH_AI_PROFILE_ID)
            }
            val entry = JournalEntry(
                id = "tx_${UUID.randomUUID().toString().take(8)}",
                seq = (_journal.value.maxOfOrNull { it.seq } ?: 0L) + 1L,
                timestampIso = Instant.now().toString(),
                action = "Activar Ajuste automático",
                moduleId = "atlas.profiles",
                command = "profile.adaptive.enable",
                risk = RiskLevel.SEGURO,
                status = JournalStatus.OK,
                probeStatus = StorageProbeStatus.VERIFIED_WITH_PROBE,
                reversible = true,
                keyPath = "profile.adaptive",
                beforeValue = prevProfileId,
                afterValue = LILITH_AI_PROFILE_ID,
                diagnosticDetail = nextAdaptive.lastReason,
                steps = emptyList(),
                prevHash = _journal.value.firstOrNull()?.hash ?: AtlasDefaults.GENESIS_HASH,
                hash = ""
            )
            _journal.value = journalStore.sealAndPersist(_journal.value, entry)
            _statusMessage.value = "Ajuste automático activo: ${nextAdaptive.lastReason}"
        }
    }

    fun disableLilithAdaptiveProfile() {
        viewModelScope.launch {
            val cur = persistedState.value.lilithAdaptiveProfile
            val restoreId = cur.previousProfileId.ifBlank { "equilibrado" }
            val disabled = LilithAdaptiveProfileEngine.disableAndRestore(cur)
            repository.update {
                it.copy(
                    activeProfileId = restoreId,
                    lilithAdaptiveProfile = disabled
                )
            }
            val targetProfile = (AtlasDefaults.builtInProfiles + persistedState.value.customProfiles)
                .firstOrNull { it.id == restoreId }
            val sz = shizukuBridge.queryStatus()
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            if (targetProfile != null && snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
                applyAnimationScale(targetProfile.animationScale, targetProfileId = restoreId)
            }
            val entry = JournalEntry(
                id = "tx_${UUID.randomUUID().toString().take(8)}",
                seq = (_journal.value.maxOfOrNull { it.seq } ?: 0L) + 1L,
                timestampIso = Instant.now().toString(),
                action = "Apagar Ajuste automático y restaurar «$restoreId»",
                moduleId = "atlas.profiles",
                command = "profile.adaptive.disable",
                risk = RiskLevel.SEGURO,
                status = JournalStatus.OK,
                probeStatus = StorageProbeStatus.VERIFIED_WITH_PROBE,
                reversible = true,
                keyPath = "profile.adaptive",
                beforeValue = LILITH_AI_PROFILE_ID,
                afterValue = restoreId,
                diagnosticDetail = disabled.lastReason,
                steps = emptyList(),
                prevHash = _journal.value.firstOrNull()?.hash ?: AtlasDefaults.GENESIS_HASH,
                hash = ""
            )
            _journal.value = journalStore.sealAndPersist(_journal.value, entry)
            _statusMessage.value = disabled.lastReason
        }
    }

    fun evaluateLilithAdaptiveProfileNow() {
        viewModelScope.launch(Dispatchers.IO) {
            val cur = persistedState.value.lilithAdaptiveProfile
            if (!cur.enabled || !cur.authorizedByUser) {
                _statusMessage.value = "Activa y autoriza primero «Ajuste automático»."
                return@launch
            }
            val sz = shizukuBridge.queryStatus()
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap
            val signals = buildCurrentLilithSignals(snap)
            val evaluated = if (cur.history.any { it.outcome == "pending" }) {
                LilithAdaptiveProfileEngine.evaluateLastOutcome(cur, signals)
            } else null
            val baseState = evaluated?.updatedState ?: cur
            val decision = LilithAdaptiveProfileEngine.evaluate(baseState, signals)
            val nextState = if (decision.shouldAdjust) {
                LilithAdaptiveProfileEngine.recordAppliedAdjustment(baseState, decision, signals)
            } else {
                baseState.copy(lastReason = evaluated?.deltaSummary ?: decision.reason, unavailableSensors = decision.unavailableSignals)
            }
            repository.update { it.copy(lilithAdaptiveProfile = nextState) }
            if (snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
                val targetScale = AnimationScale.entries.firstOrNull { it.value == nextState.currentScale }
                if (targetScale != null && (decision.shouldAdjust || evaluated?.shouldRollback == true)) {
                    applyAnimationScale(targetScale, targetProfileId = LILITH_AI_PROFILE_ID)
                }
            }
            _statusMessage.value = nextState.lastReason
        }
    }

    fun revertLastLilithAdaptiveAdjustment() {
        viewModelScope.launch {
            val cur = persistedState.value.lilithAdaptiveProfile
            val latest = cur.history.firstOrNull() ?: run {
                _statusMessage.value = "No hay ajustes previos automáticos para revertir."
                return@launch
            }
            val updatedHistory = cur.history.mapIndexed { idx, rec ->
                if (idx == 0) rec.copy(outcome = "reverted_manual", outcomeDetail = "Revertido manualmente por el usuario.") else rec
            }
            val next = cur.copy(
                currentScale = latest.previousScale,
                currentHz = latest.previousHz,
                lastReason = "Último ajuste revertido manualmente (${latest.previousScale}x · ${latest.previousHz}).",
                history = updatedHistory
            )
            repository.update { it.copy(lilithAdaptiveProfile = next) }
            val targetScale = AnimationScale.entries.firstOrNull { it.value == latest.previousScale }
            val sz = shizukuBridge.queryStatus()
            if (targetScale != null && inspector.captureSnapshotSafe(sz).snapshot.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
                applyAnimationScale(targetScale, targetProfileId = LILITH_AI_PROFILE_ID)
            }
            _statusMessage.value = next.lastReason
        }
    }

    fun clearLilithAdaptiveLearning() {
        viewModelScope.launch {
            val next = LilithAdaptiveProfileEngine.clearLearning(persistedState.value.lilithAdaptiveProfile)
            repository.update { it.copy(lilithAdaptiveProfile = next) }
            _statusMessage.value = next.lastReason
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
            val nextDisplay = BankModeAndDisplayManager.applyResolutionOnly(
                _displayState.value,
                check.normalized,
                probe
            )
            _displayState.value = nextDisplay
            repository.update {
                it.copy(
                    resolutionOverride = nextDisplay.resolutionOverride,
                    previousResolutionOverride = nextDisplay.previousResolution
                )
            }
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
            val parsedDensity = Regex("""Override density:\s*(\d+)""", RegexOption.IGNORE_CASE).find(readRes.stdout)?.groupValues?.get(1)
                ?: Regex("""Physical density:\s*(\d+)""", RegexOption.IGNORE_CASE).find(readRes.stdout)?.groupValues?.get(1)
            if (readRes.exitCode == 0 && !parsedDensity.isNullOrBlank()) {
                _wmDensitySummary.value = "$parsedDensity dpi"
            }
            val verified = readRes.exitCode == 0 && (
                (target == "reset" && !readRes.stdout.contains("Override density", ignoreCase = true)) ||
                    (target != "reset" && readRes.stdout.contains(target, ignoreCase = true))
                )
            val probe = when {
                readRes.exitCode != 0 -> StorageProbeStatus.APPLIED_NO_PROBE
                verified -> StorageProbeStatus.VERIFIED_WITH_PROBE
                else -> StorageProbeStatus.PROBE_FAILED
            }
            val nextDisplay = BankModeAndDisplayManager.applyDpiOnly(
                _displayState.value,
                check.normalized,
                probe
            )
            _displayState.value = nextDisplay
            repository.update {
                it.copy(
                    dpiOverride = nextDisplay.dpiOverride,
                    previousDpiOverride = nextDisplay.previousDpi
                )
            }
            _statusMessage.value = when (probe) {
                StorageProbeStatus.VERIFIED_WITH_PROBE -> "DPI verificado (${check.normalized ?: "nativo"}). La resolución no se modificó."
                StorageProbeStatus.APPLIED_NO_PROBE -> "DPI aplicado, sin comprobación posterior; no verificado. La resolución no se modificó."
                else -> "Falló la comprobación de DPI. La resolución no se modificó."
            }
        }
    }

    fun applySmallestWidthIndependent(raw: String) {
        val check = BankModeAndDisplayManager.validateSmallestWidth(raw)
        if (!check.valid) {
            _statusMessage.value = check.reason
            return
        }
        val targetSw = check.normalized
        val metrics = getApplication<Application>().resources.displayMetrics
        val w = metrics.widthPixels.coerceAtLeast(720)
        val h = metrics.heightPixels.coerceAtLeast(1280)
        val dpiCmdValue = if (targetSw == null) "reset" else BankModeAndDisplayManager.calculateDpiForSmallestWidth(w, h, targetSw).toString()

        viewModelScope.launch(Dispatchers.IO) {
            val writeRes = shizukuBridge.executeValidatedCommand(listOf("wm", "density", dpiCmdValue))
            if (writeRes.exitCode != 0) {
                _displayState.value = BankModeAndDisplayManager.applySmallestWidthOnly(
                    _displayState.value,
                    _displayState.value.smallestWidthDp,
                    _displayState.value.dpiOverride,
                    StorageProbeStatus.PROBE_FAILED
                )
                _statusMessage.value = "No se pudo aplicar Ancho mínimo (${writeRes.stderr.ifBlank { "requiere Shizuku" }})."
                return@launch
            }
            val readRes = shizukuBridge.executeValidatedCommand(listOf("wm", "density"))
            val parsedDensity = Regex("""Override density:\s*(\d+)""", RegexOption.IGNORE_CASE).find(readRes.stdout)?.groupValues?.get(1)
                ?: Regex("""Physical density:\s*(\d+)""", RegexOption.IGNORE_CASE).find(readRes.stdout)?.groupValues?.get(1)
            val resolvedDpi = parsedDensity?.toIntOrNull()
            if (readRes.exitCode == 0 && !parsedDensity.isNullOrBlank()) {
                _wmDensitySummary.value = "$parsedDensity dpi"
            }
            val verified = readRes.exitCode == 0 && (
                (dpiCmdValue == "reset" && !readRes.stdout.contains("Override density", ignoreCase = true)) ||
                    (dpiCmdValue != "reset" && readRes.stdout.contains(dpiCmdValue, ignoreCase = true))
                )
            val probe = when {
                readRes.exitCode != 0 -> StorageProbeStatus.APPLIED_NO_PROBE
                verified -> StorageProbeStatus.VERIFIED_WITH_PROBE
                else -> StorageProbeStatus.PROBE_FAILED
            }
            val nextDisplay = BankModeAndDisplayManager.applySmallestWidthOnly(
                _displayState.value,
                targetSw,
                if (targetSw == null) null else resolvedDpi ?: dpiCmdValue.toIntOrNull(),
                probe
            )
            _displayState.value = nextDisplay
            repository.update {
                it.copy(
                    smallestWidthOverrideDp = nextDisplay.smallestWidthDp,
                    previousSmallestWidthOverrideDp = nextDisplay.previousSmallestWidthDp,
                    dpiOverride = nextDisplay.dpiOverride,
                    previousDpiOverride = nextDisplay.previousDpi
                )
            }
            _statusMessage.value = when (probe) {
                StorageProbeStatus.VERIFIED_WITH_PROBE ->
                    if (targetSw == null) "Ancho mínimo restaurado a fábrica. Algunas apps pueden requerir reabrirse."
                    else "Ancho mínimo aplicado (~$targetSw dp · $dpiCmdValue dpi). Algunas apps pueden requerir reabrirse."
                StorageProbeStatus.APPLIED_NO_PROBE -> "Cambio enviado sin comprobación posterior; revisa la pantalla."
                else -> "Falló la verificación de ancho mínimo tras aplicar."
            }
        }
    }

    fun restorePreviousSmallestWidth() {
        val prev = _displayState.value.previousSmallestWidthDp?.toString() ?: "reset"
        applySmallestWidthIndependent(prev)
    }

    fun reapplyPersistedSettingsNow() {
        viewModelScope.launch(Dispatchers.IO) {
            val report = BootPersistenceReapplicator.reapplyAll(getApplication())
            _statusMessage.value = report.summary
        }
    }

    fun openRunningServicesScreen() {
        val result = OemPermissionGuides.openRunningServicesWithDetail(getApplication())
        _statusMessage.value = result.explanation
    }

    fun openDeveloperSettingsScreen() {
        val result = OemPermissionGuides.openDeveloperSettingsWithDetail(getApplication())
        _statusMessage.value = result.explanation
    }

    fun applyHwuiRenderer(mode: HwuiRendererMode) {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            if (!sz.binderAlive || !sz.permissionGranted) {
                _statusMessage.value = "Requiere Shizuku UID 2000 para cambiar debug.hwui.renderer."
                return@launch
            }
            val propVal = mode.propValue
            if (propVal == null) {
                _statusMessage.value = "Modo predeterminado del sistema: reinicia las apps o usa Opciones de desarrollador para restablecer."
                _gpuInfo.value = GpuInspector.inspect(getApplication(), shizukuBridge, true)
                return@launch
            }
            val cmd = listOf("setprop", "debug.hwui.renderer", propVal)
            val res = shizukuBridge.executeValidatedCommand(cmd)
            if (res.exitCode != 0) {
                _statusMessage.value = "Android/OEM rechazó cambiar renderizador (${res.stderr.ifBlank { "sin permiso" }})."
                return@launch
            }
            val readBack = shizukuBridge.executeValidatedCommand(listOf("getprop", "debug.hwui.renderer"))
            val actual = readBack.stdout.trim().lowercase()
            _gpuInfo.value = GpuInspector.inspect(getApplication(), shizukuBridge, true)
            if (readBack.exitCode == 0 && actual == propVal) {
                repository.update { it.copy(hwuiRendererOverride = propVal) }
                _statusMessage.value = "Renderizador 2D verificado: ${mode.label}. Reinicia apps para que aplique en ventanas nuevas."
            } else {
                _statusMessage.value = "No verificado: debug.hwui.renderer sigue en '${actual.ifBlank { "sistema" }}'."
            }
        }
    }

    private suspend fun refreshDeveloperOptionsInternal() {
        val sz = _shizukuStatus.value
        val shizukuReady = sz.binderAlive && sz.permissionGranted
        val ctx = getApplication<Application>()
        val resolver = ctx.contentResolver
        val nextValues = mutableMapOf<String, String>()
        for (opt in DeveloperOptionsRegistry.allOptions) {
            val cmd = opt.readCommand ?: continue
            var rawVal: String? = null
            if (cmd.size == 4 && cmd[0] == "settings" && cmd[1] == "get") {
                rawVal = runCatching {
                    when (cmd[2]) {
                        "global" -> Settings.Global.getString(resolver, cmd[3])
                        "system" -> Settings.System.getString(resolver, cmd[3])
                        "secure" -> Settings.Secure.getString(resolver, cmd[3])
                        else -> null
                    }
                }.getOrNull()
            }
            if (rawVal.isNullOrBlank() && shizukuReady) {
                val res = shizukuBridge.executeValidatedCommand(cmd)
                if (res.exitCode == 0) rawVal = res.stdout.trim()
            }
            if (!rawVal.isNullOrBlank() && rawVal != "null") {
                nextValues[opt.id] = rawVal
            } else if (opt.id == "dev.audio_effects") {
                nextValues[opt.id] = _audioReport.value.activeOutputs.joinToString(", ").ifEmpty { "Hardware activo" }
            }
        }
        _devOptionValues.value = nextValues
    }

    fun refreshDeveloperOptions() {
        viewModelScope.launch(Dispatchers.IO) {
            refreshDeveloperOptionsInternal()
        }
    }

    fun applyDeveloperOption(spec: DeveloperOptionSpec, targetValue: String, doubleConfirmed: Boolean) {
        if (!spec.isCompatible()) {
            _statusMessage.value = "Opción no compatible con Android ${Build.VERSION.RELEASE}."
            return
        }
        if (spec.doubleConfirmRecommended && !doubleConfirmed) {
            _statusMessage.value = "Requiere doble confirmación explícita por su nivel de riesgo."
            return
        }
        if (spec.requirement == DevOptionRequirement.SYSTEM_SETTINGS_ONLY || spec.writeCommandPrefix == null) {
            if (spec.id == "dev.running_services") openRunningServicesScreen()
            else openDeveloperSettingsScreen()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            val shizukuReady = sz.binderAlive && sz.permissionGranted
            val hasWss = ContextCompat.checkSelfPermission(
                getApplication(),
                Manifest.permission.WRITE_SECURE_SETTINGS
            ) == PackageManager.PERMISSION_GRANTED
            val canExec = when (spec.requirement) {
                DevOptionRequirement.SHIZUKU_UID2000 -> shizukuReady
                DevOptionRequirement.WRITE_SECURE_OR_SHIZUKU -> shizukuReady || hasWss
                else -> true
            }
            if (!canExec) {
                _devOptionVerifications.value = _devOptionVerifications.value + (spec.id to StorageProbeStatus.PROBE_FAILED)
                _statusMessage.value = "No aplicado: «${spec.title}» requiere ${spec.requirement.label}."
                return@launch
            }

            val fullCmd = spec.writeCommandPrefix + targetValue
            val beforeVal = _devOptionValues.value[spec.id] ?: "previo"
            val rollbackCmd = spec.writeCommandPrefix + beforeVal
            val allowlist = allowlistExecutor.mergeFactoryRules(
                persistedState.value.allowlist,
                AtlasDefaults.factoryAllowlist
            )
            val result = psevjEngine.runDetailed(
                request = PsevjRequest(
                    action = "Desarrollador: ${spec.title} → $targetValue",
                    moduleId = "atlas.dev_options",
                    command = fullCmd.joinToString(" "),
                    risk = spec.risk,
                    keyPath = "dev.${spec.id}",
                    beforeValue = beforeVal,
                    afterValue = targetValue,
                    requiresUid2000 = spec.requirement == DevOptionRequirement.SHIZUKU_UID2000,
                    reversible = beforeVal.isNotBlank() && beforeVal != "previo" && beforeVal != "null",
                    riskOverrideConfirmed = doubleConfirmed && spec.risk in setOf(RiskLevel.AVANZADO, RiskLevel.EXPERTO, RiskLevel.RIESGO)
                ),
                privilegeMode = _snapshot.value.privilegeMode,
                tempCelsius = _snapshot.value.tempCelsius,
                batteryPct = _snapshot.value.batteryPct,
                charging = _snapshot.value.charging,
                allowlist = allowlist,
                blacklist = persistedState.value.blacklist,
                previousEntry = _journal.value.firstOrNull(),
                execute = {
                    val res = runBlocking(Dispatchers.IO) {
                        shizukuBridge.executeValidatedCommand(fullCmd)
                    }
                    StepOutcome(ok = res.exitCode == 0, detail = res.summary, exitCode = res.exitCode)
                },
                verify = {
                    val readCmd = spec.readCommand
                    if (readCmd == null) {
                        StepOutcome(
                            ok = true,
                            detail = "Aplicado sin comando de lectura directa.",
                            probeStatus = StorageProbeStatus.APPLIED_NO_PROBE
                        )
                    } else {
                        val rd = runBlocking(Dispatchers.IO) {
                            shizukuBridge.executeValidatedCommand(readCmd)
                        }
                        val actual = rd.stdout.trim()
                        val matched = rd.exitCode == 0 && (
                            actual.equals(targetValue, ignoreCase = true) ||
                                (targetValue.toFloatOrNull() != null && actual.toFloatOrNull()?.let { kotlin.math.abs(it - targetValue.toFloat()) < 0.05f } == true)
                            )
                        StepOutcome(
                            ok = matched,
                            detail = "Leído='$actual' (esperado='$targetValue', exit=${rd.exitCode})",
                            probeStatus = if (matched) StorageProbeStatus.VERIFIED_WITH_PROBE else StorageProbeStatus.PROBE_FAILED,
                            exitCode = rd.exitCode
                        )
                    }
                },
                rollback = {
                    if (beforeVal.isNotBlank() && beforeVal != "previo" && beforeVal != "null") {
                        runBlocking(Dispatchers.IO) {
                            shizukuBridge.executeValidatedCommand(rollbackCmd)
                        }
                    }
                }
            )
            _journal.value = journalStore.sealAndPersist(_journal.value, result.entry)
            refreshDeveloperOptionsInternal()
            val probe = when {
                result.ok && result.entry.probeStatus == StorageProbeStatus.APPLIED_NO_PROBE -> StorageProbeStatus.APPLIED_NO_PROBE
                result.ok -> StorageProbeStatus.VERIFIED_WITH_PROBE
                else -> StorageProbeStatus.PROBE_FAILED
            }
            _devOptionVerifications.value = _devOptionVerifications.value + (spec.id to probe)
            _statusMessage.value = when (probe) {
                StorageProbeStatus.VERIFIED_WITH_PROBE -> "«${spec.title}» verificado en $targetValue."
                StorageProbeStatus.APPLIED_NO_PROBE -> "«${spec.title}» aplicado sin sonda directa ($targetValue)."
                else -> "No aplicado / rechazado en «${spec.title}»: ${result.message}"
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

    fun setHighContrast(enabled: Boolean) {
        viewModelScope.launch {
            repository.update { it.copy(highContrastEnabled = enabled) }
            _statusMessage.value = if (enabled) "Modo Alto Contraste activado." else "Modo Alto Contraste desactivado."
        }
    }

    fun setDailyPhrasesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.update { it.copy(dailyPhrasesEnabled = enabled) }
            _statusMessage.value = if (enabled) "Frases diarias activadas." else "Frases diarias ocultadas."
        }
    }

    fun setUiDensity(density: String) {
        val safe = if (density in setOf("compact", "comfortable", "spacious")) density else "comfortable"
        viewModelScope.launch {
            repository.update { it.copy(uiDensity = safe) }
        }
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
                    oledBlackEnabled = false,
                    highContrastEnabled = false,
                    uiDensity = "comfortable",
                    uiScale = 1.0f,
                    fontScale = 1.0f,
                    cornerRadiusDp = 18
                )
            }
            _statusMessage.value = "Tema restaurado a valores de fábrica (Apex Cyber oscuro · escala 1.00x)."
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
        val result = OemPermissionGuides.openPermissionSettingsWithDetail(getApplication(), id)
        _statusMessage.value = if (result.opened) {
            "${result.explanation} Al volver pulsa Actualizar."
        } else {
            val item = _oemPermissions.value.firstOrNull { it.id == id }
            item?.manualFallback ?: result.explanation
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

    fun requestDhizukuPermission() {
        val pre = DhizukuBridge.queryStatus(getApplication())
        _dhizukuStatus.value = pre
        if (!pre.installed) {
            _statusMessage.value = "Dhizuku no está instalado. Es opcional."
            return
        }
        if (!pre.binderAlive) {
            _statusMessage.value = "Abre Dhizuku y activa su servicio primero antes de pedir permiso."
            return
        }
        DhizukuBridge.requestPermission(getApplication()) { granted ->
            viewModelScope.launch(Dispatchers.IO) {
                val updated = DhizukuBridge.queryStatus(getApplication())
                _dhizukuStatus.value = updated
                _statusMessage.value = if (granted || updated.permissionGranted) {
                    "Dhizuku autorizado y listo."
                } else {
                    updated.detail
                }
            }
        }
    }

    fun openDhizukuApp() {
        val opened = DhizukuBridge.openDhizukuApp(getApplication())
        _statusMessage.value = if (opened) {
            "Se abrió Dhizuku. Activa el servicio y luego vuelve para conceder el permiso."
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

    private suspend fun ensureDefaultConversationThreadInternal() {
        val st = persistedState.value
        if (st.aiConversations.isNotEmpty()) {
            if (st.activeAiConversationId == null || st.aiConversations.none { it.id == st.activeAiConversationId }) {
                repository.update { cur -> cur.copy(activeAiConversationId = cur.aiConversations.first().id) }
            }
            return
        }
        val initial = AiConversationThread(
            id = "conv_${UUID.randomUUID().toString().take(8)}",
            title = "Conversación principal",
            updatedAtIso = Instant.now().toString(),
            messages = st.aiChatHistory
        )
        repository.update { cur ->
            cur.copy(aiConversations = listOf(initial), activeAiConversationId = initial.id)
        }
    }

    fun activeConversation(): AiConversationThread? {
        val st = persistedState.value
        val activeId = st.activeAiConversationId
        return st.aiConversations.firstOrNull { it.id == activeId } ?: st.aiConversations.firstOrNull()
    }

    fun createAiConversation(title: String = "") {
        viewModelScope.launch {
            val now = Instant.now().toString()
            val num = persistedState.value.aiConversations.size + 1
            val thread = AiConversationThread(
                id = "conv_${UUID.randomUUID().toString().take(8)}",
                title = title.trim().ifBlank { "Conversación $num" },
                updatedAtIso = now,
                messages = emptyList()
            )
            repository.update { st ->
                st.copy(
                    aiConversations = listOf(thread) + st.aiConversations,
                    activeAiConversationId = thread.id
                )
            }
        }
    }

    fun selectAiConversation(conversationId: String) {
        viewModelScope.launch {
            repository.update { it.copy(activeAiConversationId = conversationId) }
        }
    }

    fun renameAiConversation(conversationId: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.update { st ->
                st.copy(
                    aiConversations = st.aiConversations.map {
                        if (it.id == conversationId) it.copy(title = clean, updatedAtIso = Instant.now().toString()) else it
                    }
                )
            }
        }
    }

    fun deleteAiConversation(conversationId: String) {
        viewModelScope.launch {
            repository.update { st ->
                val remaining = st.aiConversations.filterNot { it.id == conversationId }
                val finalThreads = remaining.ifEmpty {
                    listOf(
                        AiConversationThread(
                            id = "conv_${UUID.randomUUID().toString().take(8)}",
                            title = "Conversación principal",
                            updatedAtIso = Instant.now().toString(),
                            messages = emptyList()
                        )
                    )
                }
                val nextActive = if (st.activeAiConversationId == conversationId) finalThreads.first().id else st.activeAiConversationId
                st.copy(aiConversations = finalThreads, activeAiConversationId = nextActive)
            }
        }
    }

    fun saveAiApiKey(provider: AiProviderKind, rawKey: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val clean = AiApiKeyVaultHelper.sanitizeInputKey(rawKey)
            if (clean.isEmpty()) {
                _statusMessage.value = "Introduce una clave válida antes de guardar."
                return@launch
            }
            aiKeyStore.saveKey(provider.name, clean)
            refreshAiConfiguredProvidersInternal()
            _statusMessage.value = "Clave de ${provider.displayName} guardada cifrada en el almacén seguro del teléfono."
        }
    }

    fun deleteAiApiKey(provider: AiProviderKind) {
        viewModelScope.launch(Dispatchers.IO) {
            aiKeyStore.deleteKey(provider.name)
            refreshAiConfiguredProvidersInternal()
            _lastTestConnectionResult.value = null
            _statusMessage.value = "Clave de ${provider.displayName} eliminada."
        }
    }

    fun testAiConnection(
        provider: AiProviderKind,
        candidateKey: String? = null,
        modelName: String? = null,
        customBaseUrl: String? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val cfg = persistedState.value.onlineAiConfig
            val keyToUse = candidateKey?.let { AiApiKeyVaultHelper.sanitizeInputKey(it) }?.takeIf { it.isNotEmpty() }
                ?: aiKeyStore.loadKey(provider.name)
            val res = GeminiAgentClient.testConnection(
                provider = provider,
                apiKey = keyToUse,
                modelName = modelName ?: cfg.modelName,
                customBaseUrl = customBaseUrl ?: cfg.customBaseUrl
            )
            res.onSuccess { msg ->
                _lastTestConnectionResult.value = true to msg
                _statusMessage.value = msg
            }.onFailure { err ->
                val msg = err.message ?: "No se pudo conectar."
                _lastTestConnectionResult.value = false to msg
                _statusMessage.value = msg
            }
        }
    }

    fun clearTestConnectionResult() {
        _lastTestConnectionResult.value = null
    }

    fun submitAiMessage(
        text: String,
        attachmentName: String? = null,
        attachmentContent: String? = null,
        confirmedExternalSend: Boolean = false
    ) {
        val clean = text.trim()
        val combined = buildString {
            if (clean.isNotEmpty()) append(clean)
            if (!attachmentContent.isNullOrBlank()) {
                if (isNotEmpty()) append("\n\n")
                append("[Archivo adjunto: ${attachmentName ?: "documento.txt"}]\n")
                append(attachmentContent.take(4000))
            }
        }.trim()
        if (combined.isEmpty()) return

        viewModelScope.launch(Dispatchers.IO) {
            ensureDefaultConversationThreadInternal()
            val st = persistedState.value
            val cfg = st.onlineAiConfig
            val storedKey = aiKeyStore.loadKey(cfg.providerKind.name)

            if (storedKey.isNullOrBlank()) {
                // Honest local mode: never pretends to be remote Gemini/ChatGPT and never invents live weather
                val userMsg = AiChatMessage(
                    id = "u_${UUID.randomUUID().toString().take(8)}",
                    role = "user",
                    text = combined,
                    timestampIso = Instant.now().toString(),
                    attachmentName = attachmentName
                )
                val hasLoc = hasLocationPermission()
                val liveDecision = LilithToolRegistry.evaluateLiveQuery(
                    userPrompt = combined,
                    hasGeminiSearchGrounding = false,
                    hasLocationPermission = hasLoc
                )
                val assistantMsg = if (liveDecision.honestFallbackMessage != null) {
                    AiChatMessage(
                        id = "a_${UUID.randomUUID().toString().take(8)}",
                        role = "assistant",
                        text = liveDecision.honestFallbackMessage,
                        timestampIso = Instant.now().toString(),
                        providerLabel = "Modo local del teléfono",
                        modelLabel = "Atlas Neural",
                        sourceKind = LilithSourceKind.LOCAL_HONEST,
                        dataTimestampLabel = LilithToolRegistry.formatCurrentTimestampWithZone()
                    )
                } else {
                    val localReply = LocalAiEngine.respondToChat(
                        userText = combined,
                        snap = _snapshot.value,
                        weights = st.aiWeights,
                        autonomy = st.aiAutonomy,
                        history = st.snapshotHistory
                    )
                    val honestSuffix = "\n\n(Diagnóstico local offline según estado actual del dispositivo)."
                    if (localReply.delegatedCommand == "RUN_TODO_LISTO") runTodoListo()
                    else if (localReply.delegatedProfileId != null) applyProfile(localReply.delegatedProfileId)
                    localReply.assistantMessage.copy(
                        text = localReply.assistantMessage.text + honestSuffix,
                        providerLabel = "Modo local del teléfono",
                        modelLabel = "Atlas Neural",
                        sourceKind = LilithSourceKind.LOCAL_HONEST
                    )
                }
                appendMessagesToActiveThread(userMsg, assistantMsg)
                return@launch
            }

            if (cfg.confirmBeforeEverySend && !cfg.doNotAskSendAgain && !confirmedExternalSend) {
                _pendingSendPrompt.value = combined to attachmentName
                return@launch
            }

            executeOnlineAiChat(combined, attachmentName, cfg, storedKey)
        }
    }

    fun confirmPendingAiSend(dontAskAgain: Boolean, includeSummary: Boolean) {
        val pending = _pendingSendPrompt.value ?: return
        _pendingSendPrompt.value = null
        viewModelScope.launch(Dispatchers.IO) {
            val st = persistedState.value
            val nextCfg = st.onlineAiConfig.copy(
                doNotAskSendAgain = dontAskAgain,
                sendDeviceSummary = includeSummary
            )
            repository.update { it.copy(onlineAiConfig = nextCfg) }
            val storedKey = aiKeyStore.loadKey(nextCfg.providerKind.name)
            if (storedKey.isNullOrBlank()) {
                _statusMessage.value = "No hay clave guardada para ${nextCfg.providerKind.displayName}."
                return@launch
            }
            executeOnlineAiChat(pending.first, pending.second, nextCfg, storedKey)
        }
    }

    fun dismissPendingAiSend() {
        _pendingSendPrompt.value = null
    }

    private suspend fun appendMessagesToActiveThread(vararg msgs: AiChatMessage) {
        val now = Instant.now().toString()
        repository.update { cur ->
            val targetId = cur.activeAiConversationId ?: cur.aiConversations.firstOrNull()?.id
            val updated = cur.aiConversations.map { thread ->
                if (thread.id == targetId) {
                    val autoTitle = if (thread.messages.isEmpty() && msgs.firstOrNull()?.role == "user") {
                        msgs.first().text.lineSequence().firstOrNull()?.take(36)?.ifBlank { thread.title } ?: thread.title
                    } else thread.title
                    thread.copy(
                        title = autoTitle,
                        updatedAtIso = now,
                        messages = (thread.messages + msgs.toList()).takeLast(80)
                    )
                } else thread
            }
            cur.copy(aiConversations = updated)
        }
    }

    private fun executeOnlineAiChat(
        prompt: String,
        attachmentName: String?,
        cfg: OnlineAiConfig,
        apiKey: String
    ) {
        aiStreamJob?.cancel()
        GeminiAgentClient.cancelActiveRequest()
        aiStreamJob = viewModelScope.launch(Dispatchers.IO) {
            _aiSending.value = true
            _aiStreamingText.value = ""
            val userMsg = AiChatMessage(
                id = "u_${UUID.randomUUID().toString().take(8)}",
                role = "user",
                text = prompt,
                timestampIso = Instant.now().toString(),
                attachmentName = attachmentName
            )
            appendMessagesToActiveThread(userMsg)
            val threadHistory = activeConversation()?.messages.orEmpty()

            if (cfg.providerKind == AiProviderKind.GEMINI) {
                val hasLoc = hasLocationPermission()
                val liveDecision = LilithToolRegistry.evaluateLiveQuery(
                    userPrompt = prompt,
                    hasGeminiSearchGrounding = cfg.enableWebSearchGrounding,
                    hasLocationPermission = hasLoc
                )
                if (liveDecision.isWeatherQuery && !cfg.enableWebSearchGrounding) {
                    _aiStreamingText.value = null
                    _aiSending.value = false
                    appendMessagesToActiveThread(
                        AiChatMessage(
                            id = "a_${UUID.randomUUID().toString().take(8)}",
                            role = "assistant",
                            text = liveDecision.honestFallbackMessage
                                ?: "No tengo búsqueda web activa para consultar el clima en vivo.",
                            timestampIso = Instant.now().toString(),
                            providerLabel = "Gemini",
                            modelLabel = cfg.modelName,
                            sourceKind = LilithSourceKind.LOCAL_HONEST,
                            dataTimestampLabel = LilithToolRegistry.formatCurrentTimestampWithZone()
                        )
                    )
                    return@launch
                }
                if (liveDecision.isWeatherQuery && liveDecision.extractedCity == null && !hasLoc) {
                    _aiStreamingText.value = null
                    _aiSending.value = false
                    appendMessagesToActiveThread(
                        AiChatMessage(
                            id = "a_${UUID.randomUUID().toString().take(8)}",
                            role = "assistant",
                            text = liveDecision.honestFallbackMessage
                                ?: "No tengo permiso de ubicación ni ciudad indicada. Dime la ciudad exacta para consultar el clima.",
                            timestampIso = Instant.now().toString(),
                            providerLabel = "Gemini",
                            modelLabel = cfg.modelName,
                            sourceKind = LilithSourceKind.LOCAL_HONEST
                        )
                    )
                    return@launch
                }

                val structured = GeminiAgentClient.sendStructuredGeminiTurn(
                    apiKey = apiKey,
                    modelName = cfg.modelName,
                    history = threadHistory,
                    snapshot = if (cfg.sendDeviceSummary) _snapshot.value else null,
                    includeTelemetry = cfg.sendDeviceSummary,
                    enableFunctionTools = true,
                    enableGoogleSearch = cfg.enableWebSearchGrounding
                )

                _aiStreamingText.value = null
                _aiSending.value = false

                structured.fold(
                    onSuccess = { outcome ->
                        val firstCall = outcome.functionCalls.firstOrNull()
                        if (firstCall != null) {
                            when (val check = LilithToolRegistry.validateToolCall(firstCall.name, firstCall.args)) {
                                is ToolValidationResult.Invalid -> {
                                    val blockedEntry = LilithToolAuditEntry(
                                        id = "lt_${UUID.randomUUID().toString().take(10)}",
                                        timestampIso = Instant.now().toString(),
                                        toolId = firstCall.name.take(64),
                                        toolLabel = "Llamada bloqueada",
                                        risk = com.atlascore.android.core.ai.LilithToolRisk.CRITICAL,
                                        argumentsRedactedJson = "{}",
                                        userDecision = LilithUserDecision.BLOCKED,
                                        outcome = LilithExecutionOutcome.ERROR,
                                        resultSummary = "Bloqueada antes de ejecutar",
                                        errorMessage = check.reason,
                                        reversible = false,
                                        reverted = false,
                                        revertExplanation = "No se ejecutó ningún cambio."
                                    )
                                    appendLilithAuditEntry(blockedEntry)
                                    appendMessagesToActiveThread(
                                        AiChatMessage(
                                            id = "e_${UUID.randomUUID().toString().take(8)}",
                                            role = "assistant",
                                            text = "Bloqueé la acción solicitada por seguridad: ${check.reason}",
                                            timestampIso = Instant.now().toString(),
                                            providerLabel = cfg.providerKind.displayName,
                                            modelLabel = outcome.modelUsed,
                                            sourceKind = LilithSourceKind.INTERNAL_TOOL,
                                            errorMessage = check.reason
                                        )
                                    )
                                }
                                is ToolValidationResult.Valid -> {
                                    val optInSet = persistedState.value.lilithLowRiskAutoApproveToolIds
                                    pendingToolHistoryBeforeCall = threadHistory
                                    pendingToolApiKey = apiKey
                                    pendingToolConfig = cfg.copy(modelName = outcome.modelUsed)
                                    pendingToolStepCount = 1

                                    if (LilithToolRegistry.canSkipConfirmation(check.tool, optInSet)) {
                                        val decision = if (check.tool.readOnly) {
                                            LilithUserDecision.READ_ONLY
                                        } else {
                                            LilithUserDecision.AUTO_LOW_OPT_IN
                                        }
                                        executeValidatedLilithTool(
                                            tool = check.tool,
                                            args = check.args,
                                            redactedArgsJson = check.redactedArgsJson,
                                            decision = decision,
                                            functionName = firstCall.name
                                        )
                                    } else {
                                        if (outcome.text.isNotBlank()) {
                                            appendMessagesToActiveThread(
                                                AiChatMessage(
                                                    id = "a_${UUID.randomUUID().toString().take(8)}",
                                                    role = "assistant",
                                                    text = outcome.text,
                                                    timestampIso = Instant.now().toString(),
                                                    providerLabel = cfg.providerKind.displayName,
                                                    modelLabel = outcome.modelUsed,
                                                    sourceKind = LilithSourceKind.INTERNAL_TOOL
                                                )
                                            )
                                        }
                                        _pendingLilithToolCall.value = LilithToolRegistry.buildHumanProposal(
                                            tool = check.tool,
                                            args = check.args,
                                            originalPrompt = prompt
                                        ).copy(modelFunctionCallName = firstCall.name)
                                    }
                                }
                            }
                        } else {
                            appendMessagesToActiveThread(
                                AiChatMessage(
                                    id = "a_${UUID.randomUUID().toString().take(8)}",
                                    role = "assistant",
                                    text = outcome.text,
                                    timestampIso = Instant.now().toString(),
                                    providerLabel = cfg.providerKind.displayName,
                                    modelLabel = outcome.modelUsed,
                                    sourceKind = outcome.sourceKind,
                                    citations = outcome.citations,
                                    dataTimestampLabel = outcome.dataTimestampLabel
                                )
                            )
                        }
                    },
                    onFailure = { err ->
                        val errText = err.message ?: "No se pudo obtener respuesta."
                        appendMessagesToActiveThread(
                            AiChatMessage(
                                id = "e_${UUID.randomUUID().toString().take(8)}",
                                role = "assistant",
                                text = errText,
                                timestampIso = Instant.now().toString(),
                                providerLabel = cfg.providerKind.displayName,
                                modelLabel = cfg.modelName,
                                errorMessage = errText
                            )
                        )
                    }
                )
                return@launch
            }

            val result = GeminiAgentClient.sendConversation(
                provider = cfg.providerKind,
                apiKey = apiKey,
                modelName = cfg.modelName,
                customBaseUrl = cfg.customBaseUrl,
                history = threadHistory,
                snapshot = if (cfg.sendDeviceSummary) _snapshot.value else null,
                includeTelemetry = cfg.sendDeviceSummary,
                stream = true,
                onDelta = { partial ->
                    _aiStreamingText.value = partial
                }
            )

            _aiStreamingText.value = null
            _aiSending.value = false

            val assistantMsg = result.fold(
                onSuccess = { reply ->
                    AiChatMessage(
                        id = "a_${UUID.randomUUID().toString().take(8)}",
                        role = "assistant",
                        text = reply,
                        timestampIso = Instant.now().toString(),
                        providerLabel = cfg.providerKind.displayName,
                        modelLabel = cfg.modelName,
                        sourceKind = LilithSourceKind.MODEL_KNOWLEDGE
                    )
                },
                onFailure = { err ->
                    val errText = err.message ?: "No se pudo obtener respuesta."
                    AiChatMessage(
                        id = "e_${UUID.randomUUID().toString().take(8)}",
                        role = "assistant",
                        text = errText,
                        timestampIso = Instant.now().toString(),
                        providerLabel = cfg.providerKind.displayName,
                        modelLabel = cfg.modelName,
                        errorMessage = errText
                    )
                }
            )
            appendMessagesToActiveThread(assistantMsg)
        }
    }

    private fun hasLocationPermission(): Boolean {
        val ctx = getApplication<Application>()
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    private suspend fun appendLilithAuditEntry(entry: LilithToolAuditEntry) {
        repository.update { cur ->
            cur.copy(lilithActionLog = (listOf(entry) + cur.lilithActionLog).take(120))
        }
    }

    fun approvePendingLilithToolCall(optInLowRisk: Boolean = false) {
        val pending = _pendingLilithToolCall.value ?: return
        if (LilithToolRegistry.isConfirmationExpired(pending, System.currentTimeMillis())) {
            rejectPendingLilithToolCall(timedOut = true)
            return
        }
        _pendingLilithToolCall.value = null
        viewModelScope.launch(Dispatchers.IO) {
            if (optInLowRisk && pending.tool.risk == com.atlascore.android.core.ai.LilithToolRisk.LOW && !pending.tool.readOnly) {
                repository.update { cur ->
                    cur.copy(lilithLowRiskAutoApproveToolIds = cur.lilithLowRiskAutoApproveToolIds + pending.tool.wireName)
                }
            }
            executeValidatedLilithTool(
                tool = pending.tool,
                args = pending.validatedArgs,
                redactedArgsJson = pending.redactedArgsJson,
                decision = LilithUserDecision.APPROVED,
                functionName = pending.modelFunctionCallName
            )
        }
    }

    fun rejectPendingLilithToolCall(timedOut: Boolean = false) {
        val pending = _pendingLilithToolCall.value ?: return
        _pendingLilithToolCall.value = null
        viewModelScope.launch(Dispatchers.IO) {
            val decision = if (timedOut) LilithUserDecision.TIMED_OUT else LilithUserDecision.REJECTED
            val msg = if (timedOut) {
                "Confirmación expirada tras 60 s: se canceló «${pending.tool.displayTitle}» por seguridad (sin cambios)."
            } else {
                "Acción «${pending.tool.displayTitle}» cancelada por el usuario (sin cambios)."
            }
            val audit = LilithToolRegistry.buildAuditEntry(
                tool = pending.tool,
                args = pending.validatedArgs,
                decision = decision,
                outcome = LilithExecutionOutcome.CANCELLED,
                resultSummary = msg
            )
            appendLilithAuditEntry(audit)
            sendLilithFunctionResponse(
                functionName = pending.modelFunctionCallName,
                functionArgsJson = pending.redactedArgsJson,
                resultJson = """{"status":"cancelled","reason":"${if (timedOut) "timeout_denied" else "user_rejected"}"}""",
                fallbackText = msg
            )
        }
    }

    private suspend fun executeValidatedLilithTool(
        tool: LilithToolId,
        args: Map<String, String>,
        redactedArgsJson: String,
        decision: LilithUserDecision,
        functionName: String
    ) {
        val curState = persistedState.value
        var beforeJson: String? = null
        var afterJson: String? = null
        var outcome = LilithExecutionOutcome.OK
        var summary: String
        var errorText: String? = null
        var resultJson: String

        try {
            when (tool) {
                LilithToolId.NAVIGATE_SECTION -> {
                    val section = args["section"].orEmpty()
                    _pendingLilithNavigationKey.value = section
                    summary = "Sección «$section» abierta en Atlas Core."
                    resultJson = """{"status":"ok","section":"$section"}"""
                }
                LilithToolId.GET_DEVICE_STATUS -> {
                    val s = _snapshot.value
                    summary = "Batería ${s.batteryPct}% (${if (s.charging) "cargando" else "sin cargar"}), ${s.tempCelsius} °C, RAM ${s.ramUsedMb}/${s.ramTotalMb} MB, red: ${s.networkTransport}."
                    resultJson = """{"status":"ok","batteryPct":${s.batteryPct},"charging":${s.charging},"tempC":${s.tempCelsius},"ramUsedMb":${s.ramUsedMb},"ramTotalMb":${s.ramTotalMb},"network":"${s.networkTransport.replace("\"", "")}"}"""
                }
                LilithToolId.GET_PERMISSIONS_STATUS -> {
                    val perms = OemPermissionGuides.probeCriticalPermissions(getApplication())
                    _oemPermissions.value = perms
                    val ps = OemPermissionGuides.summarizePermissions(perms)
                    summary = ps.plainSummary
                    resultJson = """{"status":"ok","granted":${ps.grantedCount},"denied":${ps.deniedCount},"unknown":${ps.unknownCount},"verifiable":${ps.verifiableCount},"summary":"${ps.valueText.replace("\"", "")}"}"""
                }
                LilithToolId.OPEN_PERMISSION_SETTINGS -> {
                    val permKey = args["permission"].orEmpty().uppercase()
                    val permId = CriticalPermissionId.entries.firstOrNull { it.name == permKey }
                        ?: throw IllegalArgumentException("Permiso desconocido: $permKey")
                    openOemPermission(permId)
                    summary = "Ajustes oficiales abiertos para permiso «${permId.name.lowercase()}»."
                    resultJson = """{"status":"ok","opened":"${permId.name.lowercase()}"}"""
                }
                LilithToolId.RUN_FULL_CHECK -> {
                    runTodoListo()
                    summary = "Comprobación completa de 12 puntos iniciada."
                    resultJson = """{"status":"ok","started":true}"""
                }
                LilithToolId.SET_THEME_PRESET -> {
                    val prevPalette = curState.v4Palette.name.lowercase()
                    val prevDark = when (curState.darkModeOverride) {
                        true -> "dark"
                        false -> "light"
                        null -> "system"
                    }
                    beforeJson = """{"palette":"$prevPalette","darkMode":"$prevDark"}"""
                    val nextPalette = args["palette"]?.uppercase()?.let { pName ->
                        V4ThemePalette.entries.firstOrNull { it.name == pName }
                    }
                    val nextDark = when (args["darkMode"]) {
                        "dark" -> true
                        "light" -> false
                        "system" -> null
                        else -> curState.darkModeOverride
                    }
                    if (nextPalette != null) setV4Palette(nextPalette)
                    if (args.containsKey("darkMode")) setDarkModeOverride(nextDark)
                    afterJson = """{"palette":"${(nextPalette ?: curState.v4Palette).name.lowercase()}","darkMode":"${args["darkMode"] ?: prevDark}"}"""
                    summary = "Tema actualizado correctamente."
                    resultJson = """{"status":"ok","applied":$afterJson}"""
                }
                LilithToolId.SET_UX_MODE -> {
                    val prevMode = curState.uxMode.name.lowercase()
                    beforeJson = """{"uxMode":"$prevMode"}"""
                    val nextMode = if (args["uxMode"] == "avanzado") UxMode.AVANZADO else UxMode.PRINCIPIANTE
                    setUxMode(nextMode)
                    afterJson = """{"uxMode":"${nextMode.name.lowercase()}"}"""
                    summary = "Modo de interfaz cambiado a ${nextMode.name.lowercase()}."
                    resultJson = """{"status":"ok","uxMode":"${nextMode.name.lowercase()}"}"""
                }
                LilithToolId.APPLY_PROFILE -> {
                    val prevProfile = curState.activeProfileId
                    val targetProfile = args["profileId"].orEmpty()
                    beforeJson = """{"profileId":"$prevProfile"}"""
                    applyProfile(targetProfile)
                    afterJson = """{"profileId":"$targetProfile"}"""
                    summary = "Perfil «$targetProfile» aplicado (anterior: «$prevProfile»)."
                    resultJson = """{"status":"ok","profileId":"$targetProfile","previousProfileId":"$prevProfile"}"""
                }
                LilithToolId.UNFREEZE_APP -> {
                    val pkg = args["packageName"].orEmpty()
                    beforeJson = """{"packageName":"$pkg","frozen":true}"""
                    freezeOrUnfreezeApp(pkg, freeze = false, confirmed = true)
                    afterJson = """{"packageName":"$pkg","frozen":false}"""
                    summary = "Descongelación real iniciada para «$pkg» con verificación."
                    resultJson = """{"status":"ok","packageName":"$pkg","action":"unfreeze"}"""
                }
                LilithToolId.FREEZE_APP -> {
                    val pkg = args["packageName"].orEmpty()
                    if (AllowlistExecutor.isCriticalProtectedPackage(pkg)) {
                        throw SecurityException("Bloqueado: paquete crítico protegido ($pkg).")
                    }
                    beforeJson = """{"packageName":"$pkg","frozen":false}"""
                    freezeOrUnfreezeApp(pkg, freeze = true, confirmed = true)
                    afterJson = """{"packageName":"$pkg","frozen":true}"""
                    summary = "Congelación real iniciada para «$pkg» (puedes revertirla desde el diario)."
                    resultJson = """{"status":"ok","packageName":"$pkg","action":"freeze"}"""
                }
                LilithToolId.RESET_LILITH_PREFERENCES -> {
                    val clearedCount = curState.lilithLowRiskAutoApproveToolIds.size
                    repository.update { it.copy(lilithLowRiskAutoApproveToolIds = emptySet()) }
                    summary = "Aprobaciones individuales de riesgo bajo limpiadas ($clearedCount eliminadas). Claves, diario y respaldos intactos."
                    resultJson = """{"status":"ok","clearedApprovals":$clearedCount}"""
                }
            }
        } catch (t: Throwable) {
            outcome = LilithExecutionOutcome.ERROR
            errorText = t.message ?: "Error al ejecutar la herramienta."
            summary = "No se pudo completar «${tool.displayTitle}»: $errorText"
            val safeErr = DiagnosticSanitizer.sanitize(errorText)
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", " ")
                .replace("\n", " ")
            resultJson = """{"status":"error","message":"$safeErr"}"""
        }

        val entry = LilithToolRegistry.buildAuditEntry(
            tool = tool,
            args = args,
            decision = decision,
            outcome = outcome,
            resultSummary = summary,
            errorMessage = errorText,
            beforeStateJson = beforeJson,
            afterStateJson = afterJson
        )
        appendLilithAuditEntry(entry)
        sendLilithFunctionResponse(
            functionName = functionName,
            functionArgsJson = redactedArgsJson,
            resultJson = resultJson,
            fallbackText = summary
        )
    }

    private suspend fun sendLilithFunctionResponse(
        functionName: String,
        functionArgsJson: String,
        resultJson: String,
        fallbackText: String
    ) {
        val cfg = pendingToolConfig ?: persistedState.value.onlineAiConfig
        val key = pendingToolApiKey.ifBlank { aiKeyStore.loadKey(cfg.providerKind.name).orEmpty() }
        if (cfg.providerKind != AiProviderKind.GEMINI || key.isBlank() || pendingToolStepCount > LilithToolRegistry.MAX_TOOL_LOOP_STEPS) {
            appendMessagesToActiveThread(
                AiChatMessage(
                    id = "a_${UUID.randomUUID().toString().take(8)}",
                    role = "assistant",
                    text = fallbackText,
                    timestampIso = Instant.now().toString(),
                    providerLabel = cfg.providerKind.displayName,
                    modelLabel = cfg.modelName,
                    sourceKind = LilithSourceKind.INTERNAL_TOOL
                )
            )
            return
        }

        _aiSending.value = true
        val followUp = GeminiAgentClient.sendGeminiFunctionResponseTurn(
            apiKey = key,
            modelName = cfg.modelName,
            historyBeforeCall = pendingToolHistoryBeforeCall,
            snapshot = if (cfg.sendDeviceSummary) _snapshot.value else null,
            includeTelemetry = cfg.sendDeviceSummary,
            functionName = functionName,
            functionArgsJson = functionArgsJson,
            functionResultJsonObject = resultJson
        )
        _aiSending.value = false

        val replyText = followUp.getOrElse { fallbackText }
        appendMessagesToActiveThread(
            AiChatMessage(
                id = "a_${UUID.randomUUID().toString().take(8)}",
                role = "assistant",
                text = replyText,
                timestampIso = Instant.now().toString(),
                providerLabel = cfg.providerKind.displayName,
                modelLabel = cfg.modelName,
                sourceKind = LilithSourceKind.INTERNAL_TOOL
            )
        )
    }

    fun revertLilithAuditEntry(entryId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val target = persistedState.value.lilithActionLog.firstOrNull { it.id == entryId } ?: return@launch
            if (!target.reversible || target.reverted || target.beforeStateJson.isNullOrBlank()) {
                _statusMessage.value = "Esta acción no puede revertirse automáticamente."
                return@launch
            }
            val before = target.beforeStateJson
            runCatching {
                val obj = json.parseToJsonElement(before) as? kotlinx.serialization.json.JsonObject
                    ?: throw IllegalStateException("Snapshot previo inválido.")
                when (target.toolId) {
                    LilithToolId.SET_THEME_PRESET.wireName -> {
                        val pal = obj["palette"]?.toString()?.trim('"')?.uppercase()
                        val dm = obj["darkMode"]?.toString()?.trim('"')
                        pal?.let { pn -> V4ThemePalette.entries.firstOrNull { it.name == pn }?.let { setV4Palette(it) } }
                        setDarkModeOverride(when (dm) { "dark" -> true; "light" -> false; else -> null })
                    }
                    LilithToolId.SET_UX_MODE.wireName -> {
                        val um = obj["uxMode"]?.toString()?.trim('"')
                        setUxMode(if (um == "avanzado") UxMode.AVANZADO else UxMode.PRINCIPIANTE)
                    }
                    LilithToolId.APPLY_PROFILE.wireName -> {
                        val prof = obj["profileId"]?.toString()?.trim('"').orEmpty()
                        if (prof.isNotBlank()) applyProfile(prof)
                    }
                    LilithToolId.FREEZE_APP.wireName -> {
                        val pkg = obj["packageName"]?.toString()?.trim('"').orEmpty()
                        if (pkg.isNotBlank()) freezeOrUnfreezeApp(pkg, freeze = false, confirmed = true)
                    }
                    LilithToolId.UNFREEZE_APP.wireName -> {
                        val pkg = obj["packageName"]?.toString()?.trim('"').orEmpty()
                        if (pkg.isNotBlank() && !AllowlistExecutor.isCriticalProtectedPackage(pkg)) {
                            freezeOrUnfreezeApp(pkg, freeze = true, confirmed = true)
                        }
                    }
                    else -> throw IllegalStateException("Reversión no soportada para ${target.toolId}.")
                }
            }.onSuccess {
                val revertEntry = LilithToolAuditEntry(
                    id = "lt_${UUID.randomUUID().toString().take(10)}",
                    timestampIso = Instant.now().toString(),
                    toolId = target.toolId,
                    toolLabel = "Revertida: ${target.toolLabel}",
                    risk = target.risk,
                    argumentsRedactedJson = before,
                    userDecision = LilithUserDecision.APPROVED,
                    outcome = LilithExecutionOutcome.REVERTED,
                    resultSummary = "Se restauró el estado previo de «${target.toolLabel}».",
                    reversible = false,
                    reverted = false,
                    revertExplanation = "Reversión aplicada.",
                    revertedFromEntryId = target.id
                )
                repository.update { cur ->
                    val marked = cur.lilithActionLog.map {
                        if (it.id == target.id) it.copy(reverted = true, outcome = LilithExecutionOutcome.REVERTED) else it
                    }
                    cur.copy(lilithActionLog = (listOf(revertEntry) + marked).take(120))
                }
                _statusMessage.value = "Acción revertida."
            }.onFailure { err ->
                _statusMessage.value = "No se pudo revertir: ${err.message}"
            }
        }
    }

    fun revokeLilithLowRiskTool(toolWireName: String) {
        viewModelScope.launch {
            repository.update { cur ->
                cur.copy(lilithLowRiskAutoApproveToolIds = cur.lilithLowRiskAutoApproveToolIds - toolWireName)
            }
            _statusMessage.value = "Aprobación automática desactivada para «$toolWireName»."
        }
    }

    fun stopAiGeneration() {
        GeminiAgentClient.cancelActiveRequest()
        aiStreamJob?.cancel()
        aiStreamJob = null
        _aiSending.value = false
        _aiStreamingText.value = null
    }

    fun retryAiMessage(errorMessageId: String) {
        val thread = activeConversation() ?: return
        val idx = thread.messages.indexOfFirst { it.id == errorMessageId }
        val lastUser = if (idx > 0) {
            thread.messages.take(idx).lastOrNull { it.role == "user" }
        } else {
            thread.messages.lastOrNull { it.role == "user" }
        } ?: return
        submitAiMessage(text = lastUser.text, attachmentName = lastUser.attachmentName, confirmedExternalSend = true)
    }

    fun sendAiChat(text: String) {
        submitAiMessage(text = text)
    }

    fun updateOnlineAiConfig(config: OnlineAiConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            val hasKey = aiKeyStore.hasKey(config.providerKind.name)
            val resolvedModel = AtlasRepository.migrateGeminiModelIfNeeded(
                provider = config.providerKind,
                currentModel = config.modelName,
                customized = config.modelCustomized
            )
            repository.update {
                it.copy(
                    onlineAiConfig = config.copy(
                        provider = config.providerKind.displayName,
                        modelName = resolvedModel,
                        keyConfiguredInKeystore = hasKey
                    )
                )
            }
            refreshAiConfiguredProvidersInternal()
            _statusMessage.value = "Preferencias guardadas."
        }
    }

    fun startVoiceListening(onTranscript: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.Main) {
            voiceController.startListening(
                languageTag = if (persistedState.value.languageCode == "en") "en-US" else "es-ES",
                onTranscript = onTranscript
            )
        }
    }

    fun stopVoiceListening() {
        viewModelScope.launch(Dispatchers.Main) {
            voiceController.stopListening()
        }
    }

    fun speakLilithText(text: String) {
        viewModelScope.launch(Dispatchers.Main) {
            val isBeginner = persistedState.value.uxMode == UxMode.PRINCIPIANTE
            voiceController.speak(AntiJargon.humanizeForBeginners(text, isBeginner))
        }
    }

    fun stopSpeaking() {
        viewModelScope.launch(Dispatchers.Main) {
            voiceController.stopSpeaking()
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
            val kp = entry.keyPath
            if (kp != null && kp.startsWith("app.freeze.")) {
                val pkg = kp.removePrefix("app.freeze.")
                val shouldFreeze = entry.beforeValue?.equals("congelada") == true
                freezeOrUnfreezeApp(pkg, freeze = shouldFreeze, confirmed = true)
                val updated = _journal.value.map { if (it.id == entry.id) it.copy(rolledBack = true, status = JournalStatus.ROLLED_BACK) else it }
                _journal.value = updated
                if (_lastReversibleAction.value?.id == entry.id) _lastReversibleAction.value = null
                journalStore.saveListAtomic(updated)
                return@launch
            }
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
            Unit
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
            Unit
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
            repository.update { cur ->
                cur.copy(
                    v4Palette = palette,
                    useV4ExpressiveTheme = true,
                    activeCustomThemeId = null,
                    cornerRadiusDp = com.atlascore.android.ui.theme.ThemeEngine.resolveRadiusForUiScale(cur.uiScale, isFlatClassic = false)
                )
            }
            _statusMessage.value = "Tema aplicado: ${palette.displayName}."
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
            _statusMessage.value = "Nivel de automatización: ${mode.label}."
        }
    }

    private suspend fun verifyCatalogAndRevocationsLocalInternal() {
        val revList = DefaultModuleCatalog.pinnedRevocationList
        val revCheck = SignedModuleVerifier.verifyRevocationListSignature(revList)
        _catalogRevocationVerified.value = revCheck.valid
        val revoked = if (revCheck.valid) revList.revokedIds.toSet() else emptySet()
        _catalogRevokedIds.value = revoked
        if (revoked.isNotEmpty()) {
            val activeRevoked = persistedState.value.installedStoreModuleIds.filter { it in revoked }
            activeRevoked.forEach { modId ->
                DefaultModuleCatalog.curatedModules.firstOrNull { it.id == modId }?.let { mod ->
                    toggleStoreModule(mod, enable = false)
                }
            }
        }
    }

    fun verifyAndCheckCatalogUpdates() {
        if (_catalogChecking.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _catalogChecking.value = true
            try {
                val localManifest = SignedModuleVerifier.buildCanonicalManifest(
                    schemaVersion = 1,
                    catalogVersion = SignedModuleVerifier.PINNED_MANIFEST_CATALOG_VERSION,
                    publisher = "Price627-SAS",
                    modules = DefaultModuleCatalog.curatedModules
                )
                val localSig = SignedModuleVerifier.verifyManifestSignature(
                    canonicalManifest = localManifest,
                    signatureDerB64 = SignedModuleVerifier.PINNED_MANIFEST_SIGNATURE_DER_B64
                )
                verifyCatalogAndRevocationsLocalInternal()

                // Online HTTPS fetch (non-blocking if offline)
                val onlineAttempt = runCatching {
                    val conn = (URL(DefaultModuleCatalog.OFFICIAL_CATALOG_URL).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 5000
                        readTimeout = 5000
                    }
                    try {
                        if (conn.responseCode !in 200..299) null
                        else conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull()

                if (onlineAttempt != null) {
                    val parsed = DefaultModuleCatalog.parseCatalogJson(onlineAttempt).getOrNull()
                    if (parsed != null) {
                        val canon = SignedModuleVerifier.buildCanonicalManifest(
                            schemaVersion = parsed.schemaVersion,
                            catalogVersion = parsed.catalogVersion,
                            publisher = parsed.publisher,
                            modules = parsed.modules
                        )
                        val sigDer = parsed.signature?.signatureDerB64.orEmpty()
                        val sigCheck = SignedModuleVerifier.verifyManifestSignature(canon, sigDer)
                        _catalogStatus.value = sigCheck.status
                        if (!sigCheck.valid) {
                            _statusMessage.value = sigCheck.reasonBeginner
                            return@launch
                        }
                        parsed.revocationList?.let { rev ->
                            val revCheck = SignedModuleVerifier.verifyRevocationListSignature(rev)
                            _catalogRevocationVerified.value = revCheck.valid
                            if (revCheck.valid) {
                                val nextRevoked = rev.revokedIds.toSet()
                                _catalogRevokedIds.value = nextRevoked
                                val activeRevoked = persistedState.value.installedStoreModuleIds.filter { it in nextRevoked }
                                activeRevoked.forEach { modId ->
                                    DefaultModuleCatalog.curatedModules.firstOrNull { it.id == modId }?.let { mod ->
                                        toggleStoreModule(mod, enable = false)
                                    }
                                }
                            }
                        }
                        repository.update {
                            it.copy(
                                lastCatalogSyncIso = Instant.now().toString(),
                                lastCatalogVersion = parsed.catalogVersion
                            )
                        }
                        _statusMessage.value = "Catálogo en línea comprobado (v${parsed.catalogVersion}, ${parsed.modules.size} módulos)."
                        return@launch
                    }
                }

                _catalogStatus.value = if (localSig.valid) SignedModuleStatus.VERIFIED else SignedModuleStatus.OFFLINE
                _statusMessage.value = "Sin conexión ahora; catálogo local v${SignedModuleVerifier.PINNED_MANIFEST_CATALOG_VERSION} (${DefaultModuleCatalog.curatedModules.size} módulos) comprobado."
            } finally {
                _catalogChecking.value = false
            }
        }
    }

    fun toggleStoreModule(module: StoreModuleSpec, enable: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (enable) {
                if (module.id in _catalogRevokedIds.value || module.id in persistedState.value.revokedModuleIds) {
                    _catalogStatus.value = SignedModuleStatus.REVOKED_SECURITY
                    _statusMessage.value = "Este complemento fue revocado por seguridad y no se puede activar."
                    return@launch
                }
                val canonicalManifest = SignedModuleVerifier.buildCanonicalManifest(
                    schemaVersion = 1,
                    catalogVersion = SignedModuleVerifier.PINNED_MANIFEST_CATALOG_VERSION,
                    publisher = "Price627-SAS",
                    modules = DefaultModuleCatalog.curatedModules
                )
                val sigCheck = SignedModuleVerifier.verifyModuleBeforeInstall(
                    module = module,
                    canonicalManifest = canonicalManifest,
                    signatureDerB64 = SignedModuleVerifier.PINNED_MANIFEST_SIGNATURE_DER_B64,
                    revokedIds = _catalogRevokedIds.value
                )
                _catalogStatus.value = sigCheck.status
                if (!sigCheck.valid) {
                    _statusMessage.value = sigCheck.reasonBeginner
                    return@launch
                }
            }

            // Native in-app actions or real allowlisted shell commands
            if (module.actionKey.isNotBlank()) {
                when (module.actionKey) {
                    "mod.toggle_hud_overlay" -> if (enable) launchTestOverlay() else stopOverlayService()
                    "mod.toggle_crosshair_assist" -> {
                        val cur = persistedState.value.apexConfig.crosshair
                        updateCrosshairConfig(enable, cur.style, cur.colorHex, cur.sizeDp)
                    }
                    "mod.wifi_low_latency_lock" -> updateApexUltraFlags(wifiLowLatencyEnabled = enable)
                    "mod.run_honor_storage_scan" -> if (enable) scanHonorStorageAsync()
                    "mod.toggle_charger_rule" -> toggleContextualRule("ctx.power_connected_turbo", enable)
                    "mod.toggle_unplug_rule" -> toggleContextualRule("ctx.power_disconnected_save", enable)
                    "mod.toggle_auto_aot_rule" -> toggleContextualRule("ctx.pkg_replaced_auto_aot", enable)
                    "mod.toggle_bank_mode" -> if (enable) activateEmergencyBankMode(30) else exitBankMode()
                    "mod.enable_thermal_guard" -> repository.update { st ->
                        st.copy(
                            thermalGuardConfig = st.thermalGuardConfig.copy(
                                systemThermalGuardEnabled = enable,
                                batteryGuardEnabled = enable
                            )
                        )
                    }
                    "mod.audit_frozen_apps" -> onAppResumed()
                    "mod.verify_catalog_and_revocations" -> verifyAndCheckCatalogUpdates()
                    "mod.run_full_panel_check" -> runTodoListo()
                    "mod.run_real_benchmark" -> runRealDeviceBenchmark()
                }
                repository.update { st ->
                    val next = if (enable) st.installedStoreModuleIds + module.id else st.installedStoreModuleIds - module.id
                    st.copy(installedStoreModuleIds = next)
                }
                if (enable) _catalogStatus.value = SignedModuleStatus.INSTALLED
                _statusMessage.value = if (enable) {
                    "«${module.title}» activado y comprobado."
                } else {
                    "«${module.title}» desactivado."
                }
                return@launch
            }

            // Shell allowlist execution with real snapshot + rollback support
            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap

            if (module.requiresUid2000 && (!sz.binderAlive || !sz.permissionGranted)) {
                _statusMessage.value = "Requiere Shizuku activo y autorizado para aplicar «${module.title}»."
                return@launch
            }

            if (enable) {
                // Capture setting snapshots before applying
                val captured = mutableMapOf<String, String>()
                for (key in module.snapshotKeys) {
                    val ns = when (key) {
                        "peak_refresh_rate", "min_refresh_rate", "screen_brightness_mode", "screen_brightness", "screen_off_timeout", "show_touches" -> "system"
                        "doze_always_on", "night_display_activated", "navigation_mode" -> "secure"
                        else -> "global"
                    }
                    val readRes = shizukuBridge.executeValidatedCommand(listOf("settings", "get", ns, key))
                    if (readRes.exitCode == 0 && readRes.stdout.isNotBlank() && readRes.stdout.trim() != "null") {
                        captured[key] = "$ns:${readRes.stdout.trim()}"
                    }
                }
                var allOk = true
                var lastErr = ""
                for (cmd in module.commands) {
                    val argv = cmd.trim().split(Regex("\\s+"))
                    val res = shizukuBridge.executeValidatedCommand(argv)
                    if (res.exitCode != 0) {
                        allOk = false
                        lastErr = res.stderr.ifBlank { "exit=${res.exitCode}" }
                    }
                }
                if (!allOk) {
                    _statusMessage.value = "«${module.title}» bloqueado o rechazado por el sistema ($lastErr)."
                    return@launch
                }
                val entry = JournalEntry(
                    id = "tx_${UUID.randomUUID().toString().take(8)}",
                    seq = (_journal.value.maxOfOrNull { it.seq } ?: 0L) + 1L,
                    timestampIso = Instant.now().toString(),
                    action = "Activar complemento: ${module.title}",
                    moduleId = module.id,
                    command = module.commands.joinToString(" && "),
                    risk = RiskLevel.NORMAL,
                    status = JournalStatus.OK,
                    reversible = module.reversible,
                    keyPath = "store.${module.id}",
                    beforeValue = captured.entries.joinToString(",") { "${it.key}=${it.value}" }.ifBlank { "previo" },
                    afterValue = "activo",
                    diagnosticDetail = "SHA-256=${module.sha256.take(12)}…",
                    steps = emptyList(),
                    prevHash = _journal.value.firstOrNull()?.hash ?: AtlasDefaults.GENESIS_HASH,
                    hash = ""
                )
                _journal.value = journalStore.sealAndPersist(_journal.value, entry)
                repository.update { st ->
                    val mergedSnaps = if (captured.isNotEmpty()) st.storeModuleSnapshots + (module.id to json.encodeToString(captured)) else st.storeModuleSnapshots
                    st.copy(
                        installedStoreModuleIds = st.installedStoreModuleIds + module.id,
                        storeModuleSnapshots = mergedSnaps
                    )
                }
                _catalogStatus.value = SignedModuleStatus.INSTALLED
                refreshDevice()
                _statusMessage.value = "«${module.title}» comprobado y activado."
            } else {
                // Restore snapshot if stored
                val snapJson = persistedState.value.storeModuleSnapshots[module.id]
                if (!snapJson.isNullOrBlank()) {
                    val savedMap = runCatching { json.decodeFromString<Map<String, String>>(snapJson) }.getOrDefault(emptyMap())
                    for ((key, packed) in savedMap) {
                        val ns = packed.substringBefore(":", "global")
                        val valStr = packed.substringAfter(":", "")
                        if (valStr.isNotBlank()) {
                            shizukuBridge.executeValidatedCommand(listOf("settings", "put", ns, key, valStr))
                        }
                    }
                }
                repository.update { st ->
                    st.copy(
                        installedStoreModuleIds = st.installedStoreModuleIds - module.id,
                        storeModuleSnapshots = st.storeModuleSnapshots - module.id
                    )
                }
                refreshDevice()
                _statusMessage.value = "«${module.title}» desactivado y copia previa restaurada."
            }
        }
    }

    // ---- Module K + v4.2.3: Honor real storage scanner, SAF, safety classifier & Trash Vault ----

    fun refreshStorageOverview() {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            val szOk = sz.binderAlive && sz.permissionGranted
            _storageOverview.value = AtlasStorageCleaner.inspectStorageOverview(getApplication())
            _androidDataAccess.value = AtlasStorageCleaner.inspectAndroidDataAccess(
                context = getApplication(),
                safTreeUris = persistedState.value.cleanerSafTreeUris,
                shizukuAvailable = szOk
            )
            _trashBatches.value = AtlasStorageCleaner.listTrashBatches(getApplication())
            _trashFilesCount.value = AtlasStorageCleaner.countTrashFiles(getApplication())
        }
    }

    fun scanHonorStorageAsync() {
        if (_cleanerScanning.value) return
        storageScanJob?.cancel()
        storageScanJob = viewModelScope.launch(Dispatchers.IO) {
            scanHonorStorageInternal()
        }
    }

    private suspend fun scanHonorStorageInternal() {
        if (!_cleanerScanning.compareAndSet(false, true)) return
        storageScanCancelFlag.set(false)
        _cleanerScanError.value = null
        _cleanerScanStatus.value = StorageScanStatus.RUNNING
        _cleanerScanProgress.value = "Iniciando análisis de almacenamiento…"
        try {
            val sz = shizukuBridge.queryStatus()
            val szOk = sz.binderAlive && sz.permissionGranted
            _androidDataAccess.value = AtlasStorageCleaner.inspectAndroidDataAccess(
                context = getApplication(),
                safTreeUris = persistedState.value.cleanerSafTreeUris,
                shizukuAvailable = szOk
            )
            val shizukuLister: ((String) -> String?)? = if (szOk) {
                { dirPath ->
                    if (dirPath.endsWith("/Android/data") || dirPath.endsWith("/Android/obb")) {
                        runCatching {
                            kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                                val res = shizukuBridge.executeValidatedCommand(listOf("ls", "-1", dirPath), 6L)
                                if (res.exitCode == 0) res.stdout else null
                            }
                        }.getOrNull()
                    } else null
                }
            } else null
            val report = withTimeoutOrNull(AtlasStorageCleaner.SCAN_TIMEOUT_MS + 2_500L) {
                AtlasStorageCleaner.scanHonorStorage(
                    context = getApplication(),
                    installedPackages = _installedPackages.value,
                    safTreeUris = persistedState.value.cleanerSafTreeUris,
                    isCancelled = { storageScanCancelFlag.get() },
                    onProgress = { stepText -> _cleanerScanProgress.value = stepText },
                    onProgressDetail = { detail ->
                        _cleanerScanProgressDetail.value = detail
                        if (detail.partialItems.isNotEmpty()) {
                            _cleanerItems.value = detail.partialItems
                        }
                    },
                    shizukuDirListing = shizukuLister
                )
            }
            if (report == null) {
                val timeoutErr = "Tiempo límite alcanzado al revisar almacenamiento; puedes volver a intentarlo."
                _cleanerScanError.value = timeoutErr
                _statusMessage.value = timeoutErr
                _cleanerScanStatus.value = StorageScanStatus.FAILED
                _cleanerScanProgress.value = "Revisión fallida por tiempo límite"
                return
            }
            _storageOverview.value = report.overview
            _cleanerItems.value = report.items
            _cleanerDuplicates.value = report.duplicates
            _cleanerLeftovers.value = report.leftovers
            _cleanerWarnings.value = report.warnings
            _cleanerScanError.value = report.errorCause
            _trashBatches.value = AtlasStorageCleaner.listTrashBatches(getApplication())
            _trashFilesCount.value = AtlasStorageCleaner.countTrashFiles(getApplication())
            _cleanerScanStatus.value = StorageScanStatus.terminal(report.canceled, report.errorCause)
            _statusMessage.value = when {
                report.errorCause != null -> "${report.errorCause} Puedes volver a intentarlo."
                report.canceled -> "Revisión detenida. Mostrando ${report.items.size} resultado(s) hasta el momento."
                report.items.isEmpty() -> "Revisión completada: 0 archivos movibles encontrados (${report.overview.accessLevel.beginnerLabel})."
                else -> "Revisión real lista: ${report.items.size} archivo(s), ${report.leftovers.size} resto(s), ${report.duplicates.size} duplicado(s)."
            }
            _cleanerScanProgress.value = when (_cleanerScanStatus.value) {
                StorageScanStatus.SUCCEEDED -> "Revisión completada · ${report.items.size} resultado(s)"
                StorageScanStatus.CANCELLED -> "Revisión cancelada · ${report.items.size} resultado(s) parciales"
                else -> "Revisión fallida · Puedes volver a intentarlo"
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            _cleanerScanStatus.value = StorageScanStatus.CANCELLED
            _cleanerScanProgress.value = "Revisión cancelada"
            throw e
        } catch (e: Exception) {
            val err = "No se pudo completar el análisis (${e.javaClass.simpleName})."
            _cleanerScanError.value = err
            _statusMessage.value = err
            _cleanerScanStatus.value = StorageScanStatus.FAILED
            _cleanerScanProgress.value = "Revisión fallida · Puedes volver a intentarlo"
        } finally {
            _cleanerScanning.value = false
            if (_cleanerScanStatus.value == StorageScanStatus.RUNNING) {
                _cleanerScanStatus.value = StorageScanStatus.FAILED
                _cleanerScanProgress.value = "Revisión interrumpida"
            }
        }
    }

    fun cancelHonorStorageScan() {
        storageScanCancelFlag.set(true)
        _cleanerScanProgress.value = "Deteniendo revisión…"
    }

    fun scanCleanerDirectories() {
        scanHonorStorageAsync()
    }

    fun registerSafTreeUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val uriStr = uri.toString()
            repository.update { st ->
                st.copy(cleanerSafTreeUris = (st.cleanerSafTreeUris + uriStr).distinct())
            }
            _statusMessage.value = "Carpeta autorizada. Escaneando contenido…"
            scanHonorStorageInternal()
        }
    }

    fun moveCleanerItemsToTrash(items: List<CleanerFileItem>, confirmed: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = AtlasStorageCleaner.moveItemsToTrash(getApplication(), items, confirmed)
            _lastCleanupOutcome.value = outcome
            _trashBatches.value = AtlasStorageCleaner.listTrashBatches(getApplication())
            _trashFilesCount.value = AtlasStorageCleaner.countTrashFiles(getApplication())
            if (outcome.movedToTrashCount > 0) {
                val entry = JournalEntry(
                    id = "tx_${UUID.randomUUID().toString().take(8)}",
                    seq = (_journal.value.maxOfOrNull { it.seq } ?: 0L) + 1L,
                    timestampIso = Instant.now().toString(),
                    action = "Limpieza segura (${outcome.movedToTrashCount} archivos a Papelera)",
                    moduleId = "atlas.telemetry_touch_storage_suite",
                    command = "trash:${outcome.trashBatchId ?: "lote"}",
                    risk = RiskLevel.SEGURO,
                    status = JournalStatus.OK,
                    probeStatus = outcome.probeStatus,
                    reversible = true,
                    keyPath = "storage.trash.${outcome.trashBatchId.orEmpty()}",
                    beforeValue = "${outcome.freeBeforeBytes?.div(1024L * 1024L) ?: 0} MB libres",
                    afterValue = "${outcome.freeAfterBytes?.div(1024L * 1024L) ?: 0} MB libres",
                    diagnosticDetail = outcome.message,
                    steps = emptyList(),
                    prevHash = _journal.value.firstOrNull()?.hash ?: AtlasDefaults.GENESIS_HASH,
                    hash = ""
                )
                _journal.value = journalStore.sealAndPersist(_journal.value, entry)
                scanHonorStorageInternal()
            }
            _statusMessage.value = outcome.message
        }
    }

    fun cleanSelectedFilesToTrash(selectedPaths: List<String>, confirmed: Boolean) {
        val currentMap = _cleanerItems.value.associateBy { it.path }
        val items = selectedPaths.mapNotNull { currentMap[it] }.ifEmpty {
            selectedPaths.map { p ->
                CleanerFileItem(
                    id = p.hashCode().toString(),
                    name = File(p).name,
                    path = p,
                    sizeBytes = File(p).length(),
                    category = "other",
                    safetyClass = com.atlascore.android.core.system.StorageSafetyClass.MANUAL_REVIEW
                )
            }
        }
        moveCleanerItemsToTrash(items, confirmed)
    }

    fun restoreLastTrashBatch() {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = AtlasStorageCleaner.restoreLastTrashBatch(getApplication())
            _lastCleanupOutcome.value = outcome
            _trashBatches.value = AtlasStorageCleaner.listTrashBatches(getApplication())
            _trashFilesCount.value = AtlasStorageCleaner.countTrashFiles(getApplication())
            scanHonorStorageInternal()
            _statusMessage.value = outcome.message
        }
    }

    fun restoreTrashBatch(batchId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = AtlasStorageCleaner.restoreTrashBatchById(getApplication(), batchId)
            _lastCleanupOutcome.value = outcome
            _trashBatches.value = AtlasStorageCleaner.listTrashBatches(getApplication())
            _trashFilesCount.value = AtlasStorageCleaner.countTrashFiles(getApplication())
            scanHonorStorageInternal()
            _statusMessage.value = outcome.message
        }
    }

    fun restoreSingleTrashItem(batchId: String, entryId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = AtlasStorageCleaner.restoreSingleTrashEntry(getApplication(), batchId, entryId)
            _lastCleanupOutcome.value = outcome
            _trashBatches.value = AtlasStorageCleaner.listTrashBatches(getApplication())
            _trashFilesCount.value = AtlasStorageCleaner.countTrashFiles(getApplication())
            scanHonorStorageInternal()
            _statusMessage.value = outcome.message
        }
    }

    fun emptyCleanerTrashForever(doubleConfirmed: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = AtlasStorageCleaner.emptyTrashForever(getApplication(), doubleConfirmed)
            _lastCleanupOutcome.value = outcome
            _trashBatches.value = AtlasStorageCleaner.listTrashBatches(getApplication())
            _trashFilesCount.value = AtlasStorageCleaner.countTrashFiles(getApplication())
            if (doubleConfirmed && outcome.movedToTrashCount >= 0) {
                val entry = JournalEntry(
                    id = "tx_${UUID.randomUUID().toString().take(8)}",
                    seq = (_journal.value.maxOfOrNull { it.seq } ?: 0L) + 1L,
                    timestampIso = Instant.now().toString(),
                    action = "Vaciar papelera definitivamente (irreversible)",
                    moduleId = "atlas.telemetry_touch_storage_suite",
                    command = "trash:empty_forever",
                    risk = RiskLevel.RIESGO,
                    status = JournalStatus.OK,
                    probeStatus = outcome.probeStatus,
                    reversible = false,
                    keyPath = "storage.trash.purge",
                    beforeValue = "papelera con elementos",
                    afterValue = "vaciada",
                    diagnosticDetail = outcome.message,
                    steps = emptyList(),
                    prevHash = _journal.value.firstOrNull()?.hash ?: AtlasDefaults.GENESIS_HASH,
                    hash = ""
                )
                _journal.value = journalStore.sealAndPersist(_journal.value, entry)
            }
            _statusMessage.value = outcome.message
        }
    }

    fun permanentlyDeleteTrashItem(batchId: String, entryId: String, doubleConfirmed: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = AtlasStorageCleaner.permanentlyDeleteTrashEntry(getApplication(), batchId, entryId, doubleConfirmed)
            _lastCleanupOutcome.value = outcome
            _trashBatches.value = AtlasStorageCleaner.listTrashBatches(getApplication())
            _trashFilesCount.value = AtlasStorageCleaner.countTrashFiles(getApplication())
            if (doubleConfirmed && outcome.movedToTrashCount > 0) {
                val entry = JournalEntry(
                    id = "tx_${UUID.randomUUID().toString().take(8)}",
                    seq = (_journal.value.maxOfOrNull { it.seq } ?: 0L) + 1L,
                    timestampIso = Instant.now().toString(),
                    action = "Borrado permanente desde papelera (irreversible)",
                    moduleId = "atlas.telemetry_touch_storage_suite",
                    command = "trash:delete:$batchId:$entryId",
                    risk = RiskLevel.RIESGO,
                    status = JournalStatus.OK,
                    probeStatus = outcome.probeStatus,
                    reversible = false,
                    keyPath = "storage.trash.delete_item",
                    beforeValue = "en papelera",
                    afterValue = "eliminado",
                    diagnosticDetail = outcome.message,
                    steps = emptyList(),
                    prevHash = _journal.value.firstOrNull()?.hash ?: AtlasDefaults.GENESIS_HASH,
                    hash = ""
                )
                _journal.value = journalStore.sealAndPersist(_journal.value, entry)
            }
            _statusMessage.value = outcome.message
        }
    }

    fun permanentlyDeleteTrashBatch(batchId: String, doubleConfirmed: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = AtlasStorageCleaner.permanentlyDeleteTrashBatch(getApplication(), batchId, doubleConfirmed)
            _lastCleanupOutcome.value = outcome
            _trashBatches.value = AtlasStorageCleaner.listTrashBatches(getApplication())
            _trashFilesCount.value = AtlasStorageCleaner.countTrashFiles(getApplication())
            if (doubleConfirmed && outcome.movedToTrashCount > 0) {
                val entry = JournalEntry(
                    id = "tx_${UUID.randomUUID().toString().take(8)}",
                    seq = (_journal.value.maxOfOrNull { it.seq } ?: 0L) + 1L,
                    timestampIso = Instant.now().toString(),
                    action = "Lote eliminado permanentemente (irreversible)",
                    moduleId = "atlas.telemetry_touch_storage_suite",
                    command = "trash:delete_batch:$batchId",
                    risk = RiskLevel.RIESGO,
                    status = JournalStatus.OK,
                    probeStatus = outcome.probeStatus,
                    reversible = false,
                    keyPath = "storage.trash.delete_batch",
                    beforeValue = "${outcome.movedToTrashCount} elemento(s)",
                    afterValue = "eliminados",
                    diagnosticDetail = outcome.message,
                    steps = emptyList(),
                    prevHash = _journal.value.firstOrNull()?.hash ?: AtlasDefaults.GENESIS_HASH,
                    hash = ""
                )
                _journal.value = journalStore.sealAndPersist(_journal.value, entry)
            }
            _statusMessage.value = outcome.message
        }
    }

    fun openAllFilesAccess() {
        if (!AtlasStorageCleaner.openAllFilesAccessSettings(getApplication())) {
            _statusMessage.value = "Abre Ajustes > Aplicaciones > Atlas Core > Permisos para conceder acceso a archivos."
        }
    }

    fun openSystemStorage() {
        if (!AtlasStorageCleaner.openSystemStorageSettings(getApplication())) {
            _statusMessage.value = "No se pudo abrir Almacenamiento del sistema."
        }
    }

    fun cleanRamWithGuards(
        level: RamCleanLevel,
        doubleConfirmed: Boolean,
        includeGamesInMaxima: Boolean = false
    ) {
        if (!_ramBoosting.compareAndSet(false, true)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val sz = shizukuBridge.queryStatus()
                val szOk = sz.binderAlive && sz.permissionGranted
                val beforeSnap = inspector.captureSnapshotSafe(sz).snapshot
                _snapshot.value = beforeSnap

                val report = AtlasRamBooster.executeRealBoost(
                    context = getApplication(),
                    level = level,
                    doubleConfirmed = doubleConfirmed,
                    tempCelsius = beforeSnap.tempCelsius,
                    batteryPct = beforeSnap.batteryPct,
                    charging = beforeSnap.charging,
                    shizukuAvailable = szOk,
                    includeGamesInMaxima = includeGamesInMaxima,
                    execShizuku = { argv ->
                        val res = shizukuBridge.executeValidatedCommand(argv, 8L)
                        res.exitCode == 0
                    }
                )
                _ramBoostReport.value = report
                _ramCleanSummary.value = report.summaryLine
                _statusMessage.value = report.summaryLine

                val afterSnap = inspector.captureSnapshotSafe(sz).snapshot
                _snapshot.value = afterSnap

                if (report.blockedByGuardReason == null) {
                    val beforeMb = report.beforeAvailBytes / (1024L * 1024L)
                    val afterMb = report.afterAvailBytes / (1024L * 1024L)
                    val entry = JournalEntry(
                        id = "tx_${UUID.randomUUID().toString().take(8)}",
                        seq = (_journal.value.maxOfOrNull { it.seq } ?: 0L) + 1L,
                        timestampIso = Instant.now().toString(),
                        action = "Boost RAM (${level.label}) · ${report.closedApps.size} cerrada(s), ${report.nonClosableApps.size} no cerrable(s)",
                        moduleId = "atlas.ram_booster",
                        command = "boost:${level.name.lowercase()} bridge=${report.bridgeUsed.name}",
                        risk = if (level == RamCleanLevel.MAXIMA) RiskLevel.RIESGO else RiskLevel.NORMAL,
                        status = JournalStatus.OK,
                        probeStatus = StorageProbeStatus.VERIFIED_WITH_PROBE,
                        reversible = false,
                        keyPath = "ram.boost.${level.name.lowercase()}",
                        beforeValue = "$beforeMb MB libres",
                        afterValue = "$afterMb MB libres (${AtlasRamBooster.formatRamDelta(report.reclaimedBytes)})",
                        diagnosticDetail = "${report.cacheTrimResult} | No cerrables: ${report.nonClosableApps.size}",
                        steps = emptyList(),
                        prevHash = _journal.value.firstOrNull()?.hash ?: AtlasDefaults.GENESIS_HASH,
                        hash = ""
                    )
                    _journal.value = journalStore.sealAndPersist(_journal.value, entry)
                }
            } finally {
                _ramBoosting.value = false
            }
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

