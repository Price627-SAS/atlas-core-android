package com.atlascore.android.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atlascore.android.BuildConfig
import com.atlascore.android.core.ai.AiInsight
import com.atlascore.android.core.ai.ApexAiAgent
import com.atlascore.android.core.ai.LocalAiEngine
import com.atlascore.android.core.ai.GeminiAgentClient
import com.atlascore.android.core.automation.ApexSessionCoordinator
import com.atlascore.android.core.automation.NotificationPolicyController
import com.atlascore.android.core.data.AtlasRepository
import com.atlascore.android.core.data.DefaultModuleCatalog
import com.atlascore.android.core.data.JournalRepository
import com.atlascore.android.core.data.SessionBenchmarkStore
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
import com.atlascore.android.core.model.DeviceBenchmarkRecord
import com.atlascore.android.core.model.DiagnosticCheckResult
import com.atlascore.android.core.model.DiagnosticCheckStatus
import com.atlascore.android.core.model.GameEntry
import com.atlascore.android.core.model.GameMode
import com.atlascore.android.core.model.GameSessionSnapshot
import com.atlascore.android.core.model.JournalEntry
import com.atlascore.android.core.model.JournalActor
import com.atlascore.android.core.model.JournalStatus
import com.atlascore.android.core.model.OnlineAiConfig
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.model.SnapshotSample
import com.atlascore.android.core.model.ThemePreset
import com.atlascore.android.core.model.ThermalGuardConfig
import com.atlascore.android.core.model.UpdateChannel
import com.atlascore.android.core.network.GameFirewallVpnService
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.security.BackupCrypto
import com.atlascore.android.core.security.BackupPreview
import com.atlascore.android.core.security.DiagnosticSanitizer
import com.atlascore.android.core.security.EncryptedJournalStore
import com.atlascore.android.core.security.KeystoreCrypto
import com.atlascore.android.core.security.Sha256ChainVerifier
import com.atlascore.android.core.model.ProtocolConfig
import com.atlascore.android.core.model.UxMode
import com.atlascore.android.core.system.AnimationController
import com.atlascore.android.core.system.AudioCapabilitiesReport
import com.atlascore.android.core.system.AudioEffectsProbe
import com.atlascore.android.core.system.BenchmarkReport
import com.atlascore.android.core.system.DeviceInspector
import com.atlascore.android.core.system.DnsProfileSpec
import com.atlascore.android.core.system.EffectVerifier
import com.atlascore.android.core.system.HardwareCompatProfile
import com.atlascore.android.core.system.HardwareLab
import com.atlascore.android.core.system.NetworkDnsProbe
import com.atlascore.android.core.system.NetworkProtocolSnapshot
import com.atlascore.android.core.model.OemSettingEntry
import com.atlascore.android.core.model.SessionBenchmark
import com.atlascore.android.core.model.StoreModuleSpec
import com.atlascore.android.core.model.V4ThemePalette
import com.atlascore.android.core.system.OemCompatibility
import com.atlascore.android.core.system.OemProfile
import com.atlascore.android.core.system.OemSettingsScanner
import com.atlascore.android.core.system.ShizukuBridge
import com.atlascore.android.core.system.ShizukuStatus
import com.atlascore.android.core.system.SystemLowLevelReport
import com.atlascore.android.core.system.SystemProbeLab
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
    private val onlineAiCrypto = KeystoreCrypto(
        keyAlias = "atlas_core_online_ai_key_v1",
        packageManager = application.packageManager
    )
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

    private val _wmDensitySummary = MutableStateFlow<String?>(null)
    val wmDensitySummary: StateFlow<String?> = _wmDensitySummary.asStateFlow()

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
                    persistedState.value.snapshotHistory,
                    persistedState.value.deviceBenchmarkHistory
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
                runCatching {
                    val densityOut = shizukuBridge.executeViaUserServiceOrShell(listOf("wm", "density"))
                    if (densityOut.exitCode == 0) _wmDensitySummary.value = EffectVerifier.parseWmDensitySummary(densityOut.stdout)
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
                runCatching {
                    val densityOut = shizukuBridge.executeValidatedCommand(listOf("wm", "density"))
                    if (densityOut.exitCode == 0) _wmDensitySummary.value = EffectVerifier.parseWmDensitySummary(densityOut.stdout)
                }
                refreshDozeWhitelistInternal()
            }
            syncActiveProfileWithRealScale(inspection.snapshot.windowAnimationScale)
            _aiInsight.value = LocalAiEngine.evaluate(
                inspection.snapshot,
                persistedState.value.aiWeights,
                persistedState.value.snapshotHistory,
                persistedState.value.deviceBenchmarkHistory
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
                it.copy(themePreset = preset, darkModeOverride = nextOverride)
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
                    accentHex = spec.accentHex
                )
            }
            _statusMessage.value = "Tema «${spec.name}» aplicado."
        }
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
        val parsed = runCatching { java.net.URL(clean) }.getOrNull()
        if (parsed?.protocol?.equals("https", ignoreCase = true) != true ||
            parsed.host.isBlank() || parsed.userInfo != null || parsed.ref != null
        ) {
            _statusMessage.value = "La fuente debe ser una URL HTTPS válida sin credenciales ni fragmentos."
            return
        }
        viewModelScope.launch {
            repository.update { st ->
                if (clean in st.communitySources) st else st.copy(communitySources = listOf(clean) + st.communitySources)
            }
            _statusMessage.value = "Fuente HTTPS agregada al catálogo."
        }
    }

    fun trustModulePublisherKey(encodedKey: String) {
        val clean = encodedKey.trim()
        if (!DefaultModuleCatalog.isValidEd25519PublicKey(clean)) {
            _statusMessage.value = "Clave pública Ed25519 inválida; no se añadió."
            return
        }
        viewModelScope.launch {
            repository.update { state -> state.copy(trustedModulePublisherKeys = state.trustedModulePublisherKeys + clean) }
            _statusMessage.value = "Clave Ed25519 guardada como confiable. Verifica su origen antes de añadirla."
        }
    }

    fun fetchCommunityCatalog(url: String) {
        val clean = url.trim()
        viewModelScope.launch(Dispatchers.IO) {
            if (clean !in persistedState.value.communitySources) {
                _statusMessage.value = "Añade la fuente HTTPS antes de descargar su catálogo."
                return@launch
            }
            val result = DefaultModuleCatalog.fetchSignedCatalog(
                clean,
                persistedState.value.trustedModulePublisherKeys
            )
            result.onSuccess { payload ->
                repository.update { state ->
                    val merged = (state.downloadedStoreModules.filterNot { old ->
                        payload.modules.any { it.id == old.id }
                    } + payload.modules).distinctBy { it.id }
                    state.copy(downloadedStoreModules = merged)
                }
                _statusMessage.value = "Catálogo firmado por ${payload.publisher} verificado; ${payload.modules.size} módulos disponibles."
            }.onFailure { error ->
                _statusMessage.value = "Catálogo rechazado: ${error.message ?: error.javaClass.simpleName}"
            }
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
            if (enabled && persistedState.value.safeModeEnabled &&
                AtlasDefaults.declarativeModules.any { it.id == moduleId && it.experimental }
            ) {
                _statusMessage.value = "El Modo seguro bloquea módulos experimentales."
                return@launch
            }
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
            _statusMessage.value = if (clean == "en") "Language preference saved: English." else "Idioma guardado: Español latino."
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
                    actor = JournalActor.USER,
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
                rollback = {},
                thermalConfig = persistedState.value.thermalGuardConfig,
                systemThermalStatus = snap.systemThermalStatus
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
            val thermal = persistedState.value.thermalGuardConfig
            val shouldWaitForCooling =
                thermal.batteryGuardEnabled && snap.tempCelsius > thermal.coolingResumeCelsius ||
                    thermal.systemThermalGuardEnabled && snap.systemThermalStatus != null &&
                    snap.systemThermalStatus >= thermal.systemWarnStatus
            if (shouldWaitForCooling) {
                if (autoScheduleOnHot) {
                    repository.update { it.copy(fstrimRetryWhenCool = true) }
                    _statusMessage.value = "Guardas térmicas activas (batería ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C · Android ${snap.systemThermalStatus ?: "N/D"}): fstrim pospuesto hasta enfriar."
                }
                return@launch
            }
            repository.update { it.copy(fstrimRetryWhenCool = false) }
            executeValidatedFeatureCommand(
                featureId = "feat.fstrim",
                title = "sm fstrim mantenimiento",
                moduleId = "atlas.telemetry_touch_storage_suite",
                argv = listOf("sm", "fstrim"),
                risk = RiskLevel.AVANZADO,
                requiresFstrimGuards = true
            )
        }
    }

    fun setFstrimRetryWhenCool(enabled: Boolean) {
        viewModelScope.launch {
            repository.update { it.copy(fstrimRetryWhenCool = enabled) }
            _statusMessage.value = if (enabled) "Reintento automático fstrim activado (al bajar ≤38 °C)." else "Reintento automático fstrim desactivado."
        }
    }

    fun updateThermalGuardConfig(config: ThermalGuardConfig) {
        val warn = config.systemWarnStatus.coerceIn(2, 5)
        val normalized = config.copy(
            systemWarnStatus = warn,
            systemRollbackStatus = config.systemRollbackStatus.coerceIn(warn + 1, 6),
            batteryCriticalCelsius = config.batteryCriticalCelsius.coerceIn(39f, 45f),
            coolingResumeCelsius = config.coolingResumeCelsius.coerceIn(34f, 38f)
        )
        viewModelScope.launch {
            repository.update { it.copy(thermalGuardConfig = normalized) }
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
                    actor = JournalActor.USER,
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
                },
                thermalConfig = persistedState.value.thermalGuardConfig,
                systemThermalStatus = snap.systemThermalStatus
            )

            _journal.value = journalStore.sealAndPersist(_journal.value, result.entry)
            val afterSnap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = afterSnap
            learnFromPsevj(result.ok, afterSnap.tempCelsius)
            if (result.ok) {
                // Granular scale edits transition cleanly to "personalizado" without overwriting other profile preferences.
                val resolvedProfile = AtlasDefaults.resolveProfileIdForGranularScale(targetProfileId)
                repository.update {
                    it.copy(
                        activeProfileId = resolvedProfile,
                        preferredAnimationScale = if (saveAsPreference) scale else it.preferredAnimationScale
                    )
                }
            }
            _aiInsight.value = LocalAiEngine.evaluate(afterSnap, persistedState.value.aiWeights, persistedState.value.snapshotHistory, persistedState.value.deviceBenchmarkHistory)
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
                    actor = JournalActor.USER,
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
                        StepOutcome(res.exitCode == 0, res.summary)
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
                            StepOutcome(ok, "verify ${res.summary}$changedNote${if (expectedOutput != null) " exp=$expectedOutput" else ""}")
                        }
                        else -> StepOutcome(true, "exit=0 (sin sonda de lectura posterior disponible)")
                    }
                },
                rollback = {
                    if (rollbackArgv != null && snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) {
                        runBlocking(Dispatchers.IO) { shizukuBridge.executeValidatedCommand(rollbackArgv) }
                    }
                },
                thermalConfig = persistedState.value.thermalGuardConfig,
                systemThermalStatus = snap.systemThermalStatus
            )

            _journal.value = journalStore.sealAndPersist(_journal.value, result.entry)
            val afterSnap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = afterSnap
            learnFromPsevj(result.ok, afterSnap.tempCelsius)
            _statusMessage.value = result.message
        }
    }

    /**
     * Never imposes 0.5x and never erases custom selections.
     * Respects active profile / preferred scale and reports "Ya está óptimo" when already aligned.
     */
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

            val st = persistedState.value
            val targetScale = AtlasDefaults.resolveTodoListoTarget(st)
            val exp = targetScale.floatValue
            val scalesMatch =
                kotlin.math.abs(snap.windowAnimationScale - exp) < 0.02f &&
                    kotlin.math.abs(snap.transitionAnimationScale - exp) < 0.02f &&
                    kotlin.math.abs(snap.animatorDurationScale - exp) < 0.02f

            if (scalesMatch) {
                val msg = "Ya está óptimo según tu selección (${targetScale.value}x · perfil ${st.activeProfileId}). No se tocó nada."
                repository.update { it.copy(lastTodoListoMessage = msg) }
                _statusMessage.value = msg
                return@launch
            }

            applyAnimationScale(targetScale, targetProfileId = st.activeProfileId, saveAsPreference = false)
            repository.update { it.copy(lastTodoListoMessage = "Todo listo verificó y aplicó tu selección (${targetScale.value}x).") }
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

    fun activateEmergencyBankMode() {
        viewModelScope.launch(Dispatchers.IO) {
            apexCoordinator.rollbackActiveSession("Restauración previa al Modo Banco / Emergencia")
            val sz = shizukuBridge.queryStatus()
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            if (snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) {
                shizukuBridge.executeValidatedCommand(listOf("wm", "size", "reset"))
                shizukuBridge.executeValidatedCommand(listOf("wm", "density", "reset"))
                shizukuBridge.executeValidatedCommand(listOf("cmd", "notification", "set_dnd", "off"))
                shizukuBridge.executeValidatedCommand(listOf("cmd", "power", "set-fixed-performance-mode-enabled", "false"))
                shizukuBridge.executeValidatedCommand(listOf("settings", "put", "global", "low_power", "0"))
            }
            repository.update { it.copy(activeGameSession = null, savedExitAnimationScale = null) }
            _antiConflictWarning.value = null
            applyAnimationScale(AnimationScale.X10, targetProfileId = "equilibrado", saveAsPreference = false)
            _statusMessage.value = "Modo Banco / Emergencia aplicado: pantalla, animaciones 1.0x y estado estándar restaurados."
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
                actor = JournalActor.USER,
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
        if (target != "reset" && !Regex("""\d{3,4}x\d{3,4}""").matches(target)) {
            _statusMessage.value = "Resolución inválida; usa ancho x alto o restaurar."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val before = shizukuBridge.executeValidatedCommand(listOf("wm", "size")).stdout
            val previousOverride = EffectVerifier.parseWmSizeOverride(before)
            val rollback = previousOverride?.let { listOf("wm", "size", it) }
                ?: listOf("wm", "size", "reset")
            val expectedOverride = target.takeUnless { it == "reset" }
            executeValidatedFeatureCommand(
                featureId = "feat.wm_size",
                title = if (target == "reset") "Restaurar resolución nativa (wm size reset)" else "Resolución temporal → $target",
                moduleId = "atlas.display_density_aod",
                argv = listOf("wm", "size", target),
                risk = RiskLevel.NORMAL,
                beforeArgv = listOf("wm", "size"),
                rollbackArgv = rollback,
                customVerify = {
                    val r = runBlocking(Dispatchers.IO) { shizukuBridge.executeValidatedCommand(listOf("wm", "size")) }
                    val summary = EffectVerifier.parseWmSizeSummary(r.stdout)
                    val actualOverride = EffectVerifier.parseWmSizeOverride(r.stdout)
                    _wmSizeSummary.value = summary
                    StepOutcome(r.exitCode == 0 && actualOverride == expectedOverride, "wm size: $summary")
                }
            )
        }
    }

    fun applyWmResolutionScale(percent: Int) {
        if (percent !in setOf(75, 85, 100)) {
            _statusMessage.value = "Escala de resolución inválida."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val status = shizukuBridge.queryStatus()
            if (!status.binderAlive || !status.permissionGranted) {
                _statusMessage.value = "La resolución por porcentaje requiere Shizuku autorizado."
                return@launch
            }
            val sizeOut = shizukuBridge.executeValidatedCommand(listOf("wm", "size"))
            val physicalSize = EffectVerifier.parseWmPhysicalSize(sizeOut.stdout)
            val densityOut = shizukuBridge.executeValidatedCommand(listOf("wm", "density"))
            val physicalDpi = EffectVerifier.parseWmPhysicalDensity(densityOut.stdout)
            if (sizeOut.exitCode != 0 || physicalSize == null || physicalDpi == null) {
                _statusMessage.value = "Android/OEM no expuso resolución y DPI físicos; no se aplicó una escala estimada."
                return@launch
            }
            val plan = AtlasDefaults.calculateProportionalScale(
                physicalWidth = physicalSize.first,
                physicalHeight = physicalSize.second,
                physicalDpi = physicalDpi,
                percent = percent
            )
            val target = if (percent == 100) "reset" else plan.wmSizeCommand.substringAfterLast(' ')
            applyWmSize(target)
        }
    }

    fun applyWmDensity(target: String) {
        val dpi = target.toIntOrNull()
        if (target != "reset" && (dpi == null || dpi !in 160..640)) {
            _statusMessage.value = "DPI fuera del rango seguro (160–640)."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val before = shizukuBridge.executeValidatedCommand(listOf("wm", "density")).stdout
            val previousOverride = EffectVerifier.parseWmDensityOverride(before)
            val rollback = previousOverride?.let { listOf("wm", "density", it.toString()) }
                ?: listOf("wm", "density", "reset")
            val expectedOverride = dpi
            executeValidatedFeatureCommand(
                featureId = "feat.wm_density",
                title = if (target == "reset") "Restaurar DPI nativo" else "Densidad de pantalla → $target dpi",
                moduleId = "atlas.display_density_aod",
                argv = listOf("wm", "density", target),
                risk = RiskLevel.NORMAL,
                beforeArgv = listOf("wm", "density"),
                rollbackArgv = rollback,
                customVerify = {
                    val r = runBlocking(Dispatchers.IO) { shizukuBridge.executeValidatedCommand(listOf("wm", "density")) }
                    val summary = EffectVerifier.parseWmDensitySummary(r.stdout)
                    val actualOverride = EffectVerifier.parseWmDensityOverride(r.stdout)
                    _wmDensitySummary.value = summary
                    StepOutcome(r.exitCode == 0 && actualOverride == expectedOverride, "wm density: $summary")
                }
            )
        }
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
            val shizuku = shizukuBridge.queryStatus()
            val before = inspector.captureSnapshotSafe(shizuku).snapshot
            _snapshot.value = before
            val report = try {
                HardwareLab.runMicroBenchmark(getApplication())
            } catch (error: Exception) {
                _statusMessage.value = "Benchmark cancelado: ${error.message ?: error.javaClass.simpleName}."
                return@launch
            }
            val networkLatency = NetworkDnsProbe.measureTcpLatencyMs(
                host = "one.one.one.one",
                port = 443,
                timeoutMs = 1800
            )
            val after = inspector.captureSnapshotSafe(shizuku).snapshot
            _snapshot.value = after
            _benchmarkReport.value = report
            val record = DeviceBenchmarkRecord(
                id = "system_${UUID.randomUUID().toString().take(8)}",
                timestampEpochMs = System.currentTimeMillis(),
                cpuDurationMs = report.cpuDurationMs,
                cpuScoreOpsPerSec = report.cpuScoreOpsPerSec,
                ioWriteReadMs = report.ioWriteReadMs,
                networkTcpLatencyMs = networkLatency,
                before = before,
                after = after
            )
            repository.update { state ->
                state.copy(
                    deviceBenchmarkHistory = SessionBenchmarkStore.appendDeviceBenchmark(
                        state.deviceBenchmarkHistory,
                        record
                    )
                )
            }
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
                _aiInsight.value = LocalAiEngine.evaluate(_snapshot.value, updated, st.snapshotHistory, st.deviceBenchmarkHistory)
                st.copy(aiWeights = updated)
            }
            _statusMessage.value = if (helpful) "Gracias: peso local reforzado (Esto ayudó)." else "Registrado: ajuste local corregido (No ayudó)."
        }
    }

    fun resetAiWeights() {
        viewModelScope.launch {
            val fresh = AiNeuralWeights()
            repository.update { it.copy(aiWeights = fresh, aiChatHistory = emptyList()) }
            _aiInsight.value = LocalAiEngine.evaluate(_snapshot.value, fresh, persistedState.value.snapshotHistory, persistedState.value.deviceBenchmarkHistory)
            _statusMessage.value = "Pesos e historial de IA local borrados."
        }
    }

    fun sendAiChat(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val userMsg = AiChatMessage("u_${UUID.randomUUID().toString().take(8)}", "user", clean, Instant.now().toString())
            val reply = LocalAiEngine.respondToChat(
                clean,
                _snapshot.value,
                persistedState.value.aiWeights,
                persistedState.value.aiAutonomy,
                persistedState.value.snapshotHistory,
                persistedState.value.deviceBenchmarkHistory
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

    fun saveOnlineAiApiKey(apiKey: String) {
        val clean = apiKey.trim()
        if (clean.isBlank()) {
            _statusMessage.value = "La clave está vacía; no se guardó."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                onlineAiCrypto.encrypt(clean, "atlas_online_ai_key", Instant.now().toString())
            }.onSuccess { envelope ->
                repository.update { state ->
                    state.copy(
                        onlineAiConfig = state.onlineAiConfig.copy(
                            apiKeyEnvelope = envelope,
                            keyConfiguredInKeystore = true
                        )
                    )
                }
                _statusMessage.value = "Clave IA cifrada con Android Keystore en este dispositivo."
            }.onFailure { error ->
                _statusMessage.value = "No se pudo cifrar la clave IA: ${error.javaClass.simpleName}."
            }
        }
    }

    fun clearOnlineAiApiKey() {
        viewModelScope.launch {
            repository.update { state ->
                state.copy(
                    onlineAiConfig = state.onlineAiConfig.copy(
                        apiKeyEnvelope = null,
                        keyConfiguredInKeystore = false
                    )
                )
            }
            _statusMessage.value = "Clave IA online eliminada."
        }
    }

    fun sendOnlineAiChat(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) {
            _statusMessage.value = "Escribe un mensaje antes de enviarlo a Gemini."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val config = persistedState.value.onlineAiConfig
            val envelope = config.apiKeyEnvelope
            if (envelope == null) {
                _statusMessage.value = "Configura una clave Gemini cifrada antes de usar IA online."
                return@launch
            }
            val apiKey = runCatching { onlineAiCrypto.decrypt(envelope) }.getOrElse {
                _statusMessage.value = "No se pudo abrir la clave IA guardada; vuelve a guardarla desde el dispositivo."
                return@launch
            }
            val endpoint = "${config.endpointHint.trimEnd('/')}/${config.modelName}:generateContent"
            val response = GeminiAgentClient.requestPlanOrReply(
                endpointUrl = endpoint,
                apiKey = apiKey,
                modelName = config.modelName,
                userPrompt = clean,
                snapshot = null
            )
            response.onSuccess { reply ->
                val timestamp = Instant.now().toString()
                val user = AiChatMessage("online_u_${UUID.randomUUID().toString().take(8)}", "user", clean, timestamp)
                val assistant = AiChatMessage("online_a_${UUID.randomUUID().toString().take(8)}", "assistant", reply, timestamp)
                repository.update { state ->
                    state.copy(aiChatHistory = (state.aiChatHistory + user + assistant).takeLast(40))
                }
                _statusMessage.value = "Respuesta Gemini recibida. Solo se envió el texto que confirmaste."
            }.onFailure { error ->
                _statusMessage.value = "Falló la solicitud Gemini: ${error.message ?: error.javaClass.simpleName}"
            }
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
            repository.update { state ->
                if (!enabled) {
                    state.copy(safeModeEnabled = false)
                } else {
                    val experimentalDeclarativeIds = AtlasDefaults.declarativeModules
                        .filter { it.experimental }
                        .map { it.id }
                        .toSet()
                    val experimentalStoreIds = (DefaultModuleCatalog.curatedModules + state.downloadedStoreModules)
                        .filter { it.experimental }
                        .map { it.id }
                        .toSet()
                    state.copy(
                        safeModeEnabled = true,
                        enabledModuleIds = state.enabledModuleIds - experimentalDeclarativeIds,
                        installedStoreModuleIds = state.installedStoreModuleIds - experimentalStoreIds
                    )
                }
            }
            _statusMessage.value = if (enabled) "Modo seguro activado; módulos experimentales desactivados." else "Modo normal activado; los módulos no se reactivaron automáticamente."
        }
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
        if (persistedState.value.uxMode != UxMode.AVANZADO) {
            _statusMessage.value = "Las reglas de comandos solo se pueden modificar en modo Avanzado."
            return
        }
        viewModelScope.launch {
            repository.update { st -> st.copy(allowlist = st.allowlist.map { if (it.id == id) it.copy(enabled = enabled) else it }) }
        }
    }

    fun restoreFactoryAllowlist() {
        if (persistedState.value.uxMode != UxMode.AVANZADO) {
            _statusMessage.value = "La lista de comandos solo se puede restaurar en modo Avanzado."
            return
        }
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
            try {
                val result = UpdateChecker.checkLatestRelease(
                    BuildConfig.VERSION_NAME,
                    persistedState.value.updateChannel
                )
                _updateCheckResult.value = result
                _statusMessage.value = when (result) {
                    is UpdateCheckResult.UpdateAvailable ->
                        "Nueva versión disponible: v${result.latestVersion} en canal ${persistedState.value.updateChannel.label} (no se instala automáticamente)."
                    is UpdateCheckResult.UpToDate ->
                        "Ya estás en la última versión del canal ${persistedState.value.updateChannel.label}."
                    is UpdateCheckResult.NoReleasesPublished ->
                        "Aún no hay GitHub Releases publicadas en ese canal."
                    is UpdateCheckResult.Error -> result.message
                }
            } finally {
                _checkingUpdates.value = false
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

    fun updateOverlayStyle(sizePercent: Int, colorHex: String, opacityPercent: Int) {
        val safeColor = colorHex.takeIf { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) } ?: "#3DD6A4"
        viewModelScope.launch {
            repository.update { state ->
                state.copy(
                    apexConfig = state.apexConfig.copy(
                        overlaySizePercent = sizePercent.coerceIn(75, 125),
                        overlayColorHex = safeColor,
                        overlayOpacityPercent = opacityPercent.coerceIn(35, 100)
                    )
                )
            }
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
            _statusMessage.value = "Solicitud de inicio del Firewall VPN enviada (${targets.size} apps seleccionadas); espera la confirmación del sistema."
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
        }.onSuccess {
            _statusMessage.value = "Solicitud de detención del Firewall VPN enviada."
        }.onFailure {
            _statusMessage.value = "Error deteniendo Firewall VPN: ${it.javaClass.simpleName}"
        }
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
            repository.update { it.copy(v4Palette = palette, useV4ExpressiveTheme = true) }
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
                if (persistedState.value.safeModeEnabled && module.experimental) {
                    _statusMessage.value = "El Modo seguro bloquea la instalación de módulos experimentales."
                    return@launch
                }
                if (module.id in persistedState.value.revokedModuleIds) {
                    _statusMessage.value = "Módulo revocado localmente; restaura su confianza antes de instalar."
                    return@launch
                }
                val check = DefaultModuleCatalog.verifyModuleIntegrity(module)
                if (!check.valid) {
                    _statusMessage.value = "Módulo rechazado: ${check.reason}"
                    return@launch
                }
            }
            repository.update { st ->
                val next = if (enable) st.installedStoreModuleIds + module.id else st.installedStoreModuleIds - module.id
                st.copy(installedStoreModuleIds = next)
            }
            _statusMessage.value = if (enable) {
                "Pack «${module.title}» verificado e instalado en la biblioteca local; sus acciones no se ejecutaron."
            } else {
                "Pack «${module.title}» desactivado."
            }
        }
    }

    fun revokeStoreModule(moduleId: String) {
        viewModelScope.launch {
            repository.update { state ->
                state.copy(
                    revokedModuleIds = state.revokedModuleIds + moduleId,
                    installedStoreModuleIds = state.installedStoreModuleIds - moduleId
                )
            }
            _statusMessage.value = "Módulo revocado localmente y retirado de la biblioteca instalada."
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

