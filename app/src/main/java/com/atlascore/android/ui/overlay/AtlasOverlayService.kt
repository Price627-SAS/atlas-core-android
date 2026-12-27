package com.atlascore.android.ui.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.net.VpnService
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.atlascore.android.MainActivity
import com.atlascore.android.R
import com.atlascore.android.core.automation.ApexSessionCoordinator
import com.atlascore.android.core.data.AtlasRepository
import com.atlascore.android.core.model.AnimationScale
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.CrosshairConfig
import com.atlascore.android.core.model.GameMode
import com.atlascore.android.core.model.UxMode
import com.atlascore.android.ui.theme.AtlasTheme
import com.atlascore.android.ui.theme.LocalAtlasColors
import com.atlascore.android.core.network.GameFirewallVpnService
import com.atlascore.android.core.security.ApexThermalAction
import com.atlascore.android.core.security.ThermalGuard
import com.atlascore.android.core.system.DeviceInspector
import com.atlascore.android.core.system.ShizukuBridge
import com.atlascore.android.core.system.SurfaceFlingerFpsProbe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight Jetpack Compose Foreground Overlay Service (`specialUse`) displaying live
 * game telemetry, instant profile controls, background RAM cleaner, VPN firewall toggle,
 * and a `FLAG_NOT_TOUCHABLE` Tactical Crosshair reticle.
 */
class AtlasOverlayService :
    Service(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    companion object {
        const val ACTION_START_SESSION = "com.atlascore.android.overlay.START_SESSION"
        const val ACTION_STOP_SESSION = "com.atlascore.android.overlay.STOP_SESSION"
        const val ACTION_LAUNCH_PREVIEW = "com.atlascore.android.overlay.LAUNCH_PREVIEW"
        const val EXTRA_GAME_PACKAGE = "extra_game_pkg"
        const val EXTRA_GAME_NAME = "extra_game_name"

        private const val CHANNEL_ID = "atlas_apex_hud_channel"
        private const val NOTIFICATION_ID = 3001

        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var telemetryJob: Job? = null
    private var fpsJob: Job? = null

    private lateinit var windowManager: WindowManager
    private lateinit var repository: AtlasRepository
    private lateinit var inspector: DeviceInspector
    private lateinit var coordinator: ApexSessionCoordinator
    private lateinit var shizukuBridge: ShizukuBridge

    private var hudView: ComposeView? = null
    private var hudLayoutParams: WindowManager.LayoutParams? = null

    private var crosshairView: ComposeView? = null
    private var crosshairLayoutParams: WindowManager.LayoutParams? = null

    private var hudState by mutableStateOf(OverlayHudState())
    private var currentGamePackage: String? = null

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        repository = AtlasRepository(applicationContext)
        inspector = DeviceInspector(applicationContext)
        coordinator = ApexSessionCoordinator(applicationContext)
        shizukuBridge = ShizukuBridge()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SESSION -> {
                stopOverlayAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START_SESSION, ACTION_LAUNCH_PREVIEW, null -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                currentGamePackage = intent?.getStringExtra(EXTRA_GAME_PACKAGE)
                val gameName = intent?.getStringExtra(EXTRA_GAME_NAME)
                isRunning = true
                startForegroundCompat(gameName)
                lifecycleRegistry.currentState = Lifecycle.State.STARTED
                lifecycleRegistry.currentState = Lifecycle.State.RESUMED
                attachHudWindowIfNeeded(gameName)
                startTelemetryLoop()
                startFpsProbeLoop()
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isRunning = false
        telemetryJob?.cancel()
        fpsJob?.cancel()
        CoroutineScope(Dispatchers.IO).launch {
            SurfaceFlingerFpsProbe.disableCapture(bridge = shizukuBridge)
        }
        detachAllWindows()
        serviceScope.cancel()
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        store.clear()
        super.onDestroy()
    }

    private fun startForegroundCompat(gameName: String?) {
        val notification = buildSilentNotification(gameName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun resolveSafeOverlayBounds(): HudBoundsPx {
        val dm = resources.displayMetrics
        val density = dm.density
        val statusBarResId = resources.getIdentifier("status_bar_height", "dimen", "android")
        val statusBarPx = if (statusBarResId > 0) resources.getDimensionPixelSize(statusBarResId) else (24 * density).toInt()
        val navBarResId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        val navBarPx = if (navBarResId > 0) resources.getDimensionPixelSize(navBarResId) else (48 * density).toInt()
        val cutout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            hudView?.rootWindowInsets?.displayCutout
        } else {
            null
        }
        val effectiveMode = if (hudState.expanded) HudDisplayMode.EXPANDED else hudState.displayMode
        val baseW = when (effectiveMode) {
            HudDisplayMode.MINIMAL -> 92
            HudDisplayMode.COMPACT -> 164
            HudDisplayMode.EXPANDED -> 268
        }
        val baseH = when (effectiveMode) {
            HudDisplayMode.MINIMAL -> 30
            HudDisplayMode.COMPACT -> 36
            HudDisplayMode.EXPANDED -> 340
        }
        val estimatedW = baseW * density * HudBoundsCalculator.clampScale(hudState.scale)
        val estimatedH = baseH * density * HudBoundsCalculator.clampScale(hudState.scale)
        return HudBoundsCalculator.computeSafeBounds(
            screenWidthPx = dm.widthPixels,
            screenHeightPx = dm.heightPixels,
            hudWidthPx = estimatedW.toInt(),
            hudHeightPx = estimatedH.toInt(),
            insets = HudInsetsPx(
                statusBarPx = statusBarPx,
                navBarPx = navBarPx,
                cutoutTopPx = cutout?.safeInsetTop ?: 0,
                cutoutBottomPx = cutout?.safeInsetBottom ?: 0,
                cutoutLeftPx = cutout?.safeInsetLeft ?: 0,
                cutoutRightPx = cutout?.safeInsetRight ?: 0,
                headerClearancePx = (72 * density).toInt(),
                floatingNavClearancePx = (88 * density).toInt(),
                edgeMarginPx = (12 * density).toInt()
            )
        )
    }

    private fun attachHudWindowIfNeeded(gameName: String?) {
        if (hudView != null) {
            hudState = hudState.copy(activeGameName = gameName ?: hudState.activeGameName)
            return
        }

        val bounds = resolveSafeOverlayBounds()
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (16 * resources.displayMetrics.density).toInt().coerceIn(bounds.minX, bounds.maxX)
            y = bounds.minY
        }
        hudLayoutParams = lp

        var persistedThemeState by mutableStateOf(AtlasPersistedState())
        serviceScope.launch(Dispatchers.IO) {
            val persisted = repository.stateFlow.first()
            val mode = HudDisplayMode.fromRaw(persisted.apexConfig.overlayDisplayMode)
            val effectiveMode = if (!persisted.apexConfig.overlayCollapsed) HudDisplayMode.EXPANDED else mode
            val clamped = HudBoundsCalculator.clampPosition(
                persisted.apexConfig.overlayAnchorX,
                persisted.apexConfig.overlayAnchorY,
                bounds
            )
            serviceScope.launch(Dispatchers.Main.immediate) {
                persistedThemeState = persisted
                hudState = hudState.copy(
                    expanded = effectiveMode == HudDisplayMode.EXPANDED,
                    displayMode = effectiveMode,
                    snapEdges = persisted.apexConfig.overlaySnapEdges,
                    opacity = HudBoundsCalculator.clampOpacity(persisted.apexConfig.overlayOpacity),
                    scale = HudBoundsCalculator.clampScale(persisted.apexConfig.overlayScale),
                    isBeginner = persisted.uxMode == UxMode.PRINCIPIANTE
                )
                hudLayoutParams?.let { params ->
                    params.x = clamped.x
                    params.y = clamped.y
                    hudView?.let { runCatching { windowManager.updateViewLayout(it, params) } }
                }
            }
        }

        val compose = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@AtlasOverlayService)
            setViewTreeViewModelStoreOwner(this@AtlasOverlayService)
            setViewTreeSavedStateRegistryOwner(this@AtlasOverlayService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AtlasTheme(
                    preset = persistedThemeState.themePreset,
                    darkModeOverride = persistedThemeState.darkModeOverride,
                    cornerRadiusDp = persistedThemeState.cornerRadiusDp,
                    fontScale = persistedThemeState.uiScale,
                    v4Palette = persistedThemeState.v4Palette,
                    useV4ExpressiveTheme = persistedThemeState.useV4ExpressiveTheme,
                    oledBlack = persistedThemeState.oledBlackEnabled,
                    adaptiveAccentEnabled = persistedThemeState.adaptiveAccentEnabled,
                    activeProfileId = persistedThemeState.activeProfileId,
                    tempCelsius = hudState.tempCelsius.takeIf { it > 0f } ?: 32f,
                    customAccentHex = persistedThemeState.accentHex,
                    highContrastEnabled = persistedThemeState.highContrastEnabled,
                    uiDensity = persistedThemeState.uiDensity
                ) {
                    val ac = LocalAtlasColors.current
                    val syncedState = hudState.copy(
                        themeColors = AtlasHudThemeColors(
                            surface = ac.surface,
                            surfaceAlt = ac.surface2,
                            ink = ac.ink,
                            inkMuted = ac.inkMuted,
                            accent = ac.accent,
                            accentSoft = ac.accentSoft,
                            accentInk = ac.accentInk,
                            border = ac.borderStrong,
                            ok = ac.ok,
                            warn = ac.warn,
                            danger = ac.danger
                        )
                    )
                    AtlasHudOverlay(
                        state = syncedState,
                        onDrag = { dx, dy ->
                            hudLayoutParams?.let { params ->
                                val safe = resolveSafeOverlayBounds()
                                val clamped = HudBoundsCalculator.clampPosition(params.x + dx, params.y + dy, safe)
                                params.x = clamped.x
                                params.y = clamped.y
                                runCatching { windowManager.updateViewLayout(this, params) }
                            }
                        },
                        onDragEnd = {
                            hudLayoutParams?.let { params ->
                                val safe = resolveSafeOverlayBounds()
                                val thresholdPx = (HudBoundsCalculator.DEFAULT_SNAP_THRESHOLD_PX * resources.displayMetrics.density).toInt()
                                val finalPos = if (hudState.snapEdges) {
                                    HudBoundsCalculator.snapToEdges(params.x, params.y, safe, thresholdPx)
                                } else {
                                    HudBoundsCalculator.clampPosition(params.x, params.y, safe)
                                }
                                params.x = finalPos.x
                                params.y = finalPos.y
                                runCatching { windowManager.updateViewLayout(this, params) }
                                serviceScope.launch(Dispatchers.IO) {
                                    repository.update {
                                        it.copy(apexConfig = it.apexConfig.copy(overlayAnchorX = finalPos.x, overlayAnchorY = finalPos.y))
                                    }
                                }
                            }
                        },
                        onToggleExpand = {
                            val nextMode = if (hudState.expanded) HudDisplayMode.COMPACT else HudDisplayMode.EXPANDED
                            hudState = hudState.copy(expanded = nextMode == HudDisplayMode.EXPANDED, displayMode = nextMode)
                            serviceScope.launch(Dispatchers.IO) {
                                repository.update {
                                    it.copy(
                                        apexConfig = it.apexConfig.copy(
                                            overlayCollapsed = nextMode != HudDisplayMode.EXPANDED,
                                            overlayDisplayMode = nextMode.raw
                                        )
                                    )
                                }
                            }
                        },
                        onChangeDisplayMode = { nextMode ->
                            hudState = hudState.copy(
                                expanded = nextMode == HudDisplayMode.EXPANDED,
                                displayMode = nextMode
                            )
                            serviceScope.launch(Dispatchers.IO) {
                                repository.update {
                                    it.copy(
                                        apexConfig = it.apexConfig.copy(
                                            overlayCollapsed = nextMode != HudDisplayMode.EXPANDED,
                                            overlayDisplayMode = nextMode.raw
                                        )
                                    )
                                }
                            }
                        },
                        onToggleSnapEdges = { enabled ->
                            hudState = hudState.copy(snapEdges = enabled)
                            serviceScope.launch(Dispatchers.IO) {
                                repository.update {
                                    it.copy(apexConfig = it.apexConfig.copy(overlaySnapEdges = enabled))
                                }
                            }
                        },
                        onSelectQuickProfile = { profileId ->
                            applyQuickProfileFromOverlay(profileId)
                        },
                        onFreeRamNow = {
                            serviceScope.launch(Dispatchers.IO) {
                                coordinator.freeHibernationAppsNow()
                            }
                        },
                        onToggleFirewall = { enabled ->
                            toggleFirewallFromOverlay(enabled)
                        },
                        onToggleCrosshair = { enabled ->
                            toggleCrosshairFromOverlay(enabled)
                        },
                        onTogglePixelShift = { enabled ->
                            togglePixelShiftFromOverlay(enabled)
                        },
                        onOpacityChange = { next ->
                            val clamped = HudBoundsCalculator.clampOpacity(next)
                            hudState = hudState.copy(opacity = clamped)
                            serviceScope.launch(Dispatchers.IO) {
                                repository.update {
                                    it.copy(apexConfig = it.apexConfig.copy(overlayOpacity = clamped))
                                }
                            }
                        },
                        onScaleChange = { next ->
                            val clamped = HudBoundsCalculator.clampScale(next)
                            hudState = hudState.copy(scale = clamped)
                            serviceScope.launch(Dispatchers.IO) {
                                repository.update {
                                    it.copy(apexConfig = it.apexConfig.copy(overlayScale = clamped))
                                }
                            }
                        },
                        onPixelShiftDelta = { dx, dy ->
                            applyPixelShiftToWindows(dx, dy)
                        },
                        onRollbackAll = {
                            serviceScope.launch(Dispatchers.IO) {
                                coordinator.rollbackActiveSession("Restauración manual desde HUD flotante")
                                stopOverlayAndSelf()
                            }
                        },
                        onCloseOverlay = {
                            stopOverlayAndSelf()
                        }
                    )
                }
            }
        }
        hudView = compose
        runCatching { windowManager.addView(compose, lp) }
        hudState = hudState.copy(activeGameName = gameName)
    }

    private fun syncCrosshairWindow(config: CrosshairConfig) {
        if (!config.enabled) {
            crosshairView?.let { runCatching { windowManager.removeView(it) } }
            crosshairView = null
            crosshairLayoutParams = null
            return
        }
        if (crosshairView == null) {
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }
            crosshairLayoutParams = lp
            val cv = ComposeView(this).apply {
                setViewTreeLifecycleOwner(this@AtlasOverlayService)
                setViewTreeViewModelStoreOwner(this@AtlasOverlayService)
                setViewTreeSavedStateRegistryOwner(this@AtlasOverlayService)
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setContent {
                    TacticalCrosshairOverlay(config = hudState.crosshair)
                }
            }
            crosshairView = cv
            runCatching { windowManager.addView(cv, lp) }
        }
    }

    private fun startTelemetryLoop() {
        telemetryJob?.cancel()
        telemetryJob = serviceScope.launch(Dispatchers.IO) {
            while (isActive) {
                val snap = inspector.captureSnapshotSafe(shizukuBridge.queryStatus()).snapshot
                val persisted = repository.stateFlow.first()
                val freeRam = (snap.ramTotalMb - snap.ramUsedMb).coerceAtLeast(0L)
                val thermal = ThermalGuard.evaluateApexSessionThermal(snap.tempCelsius)

                if (thermal.action == ApexThermalAction.FORCE_ROLLBACK && persisted.activeGameSession?.active == true) {
                    coordinator.rollbackActiveSession(thermal.reason)
                } else if (thermal.action == ApexThermalAction.DEGRADE_TO_BALANCED && persisted.activeGameSession?.active == true) {
                    coordinator.evaluateAndHandleThermal()
                }

                val profileLabel = when {
                    persisted.activeGameSession?.thermalDegraded == true -> "Equilibrado (Térmica)"
                    persisted.activeProfileId == "jugar" || persisted.activeProfileId == "rendimiento" -> "Apex Rend."
                    persisted.activeProfileId == "ahorro" -> "Ahorro 0.5x"
                    else -> "Equilibrado 1.0x"
                }

                val crosshairCfg = persisted.apexConfig.crosshair
                val oledShift = persisted.apexConfig.oledPixelShiftEnabled
                serviceScope.launch(Dispatchers.Main.immediate) {
                    hudState = hudState.copy(
                        tempCelsius = snap.tempCelsius,
                        refreshRateHz = snap.refreshRateHz,
                        freeRamMb = freeRam,
                        activeProfileLabel = profileLabel,
                        activeGameName = persisted.activeGameSession?.gameName ?: hudState.activeGameName,
                        thermalWarning = if (thermal.action == ApexThermalAction.OPTIMAL) null else thermal.reason,
                        firewallActive = GameFirewallVpnService.isRunning || persisted.activeGameSession?.firewallActive == true,
                        oledPixelShiftEnabled = oledShift,
                        crosshair = crosshairCfg
                    )
                    syncCrosshairWindow(crosshairCfg)
                }
                delay(2500L)
            }
        }
    }

    private fun startFpsProbeLoop() {
        fpsJob?.cancel()
        fpsJob = serviceScope.launch(Dispatchers.IO) {
            val status = shizukuBridge.queryStatus()
            if (!status.binderAlive || !status.permissionGranted) {
                return@launch
            }
            shizukuBridge.bindShellUserService(applicationContext)
            SurfaceFlingerFpsProbe.enableCapture(bridge = shizukuBridge)
            while (isActive) {
                val activePkg = currentGamePackage
                    ?: repository.stateFlow.first().activeGameSession?.packageName
                val fps = SurfaceFlingerFpsProbe.sampleRealFps(activePkg, bridge = shizukuBridge)
                serviceScope.launch(Dispatchers.Main.immediate) {
                    hudState = hudState.copy(realFps = fps)
                }
                delay(1000L)
            }
        }
    }

    private fun applyPixelShiftToWindows(dx: Int, dy: Int) {
        if (dx == 0 && dy == 0) return
        val hud = hudView
        val hudLp = hudLayoutParams
        if (hud != null && hudLp != null) {
            val safe = resolveSafeOverlayBounds()
            hudLp.x = (hudLp.x + dx).coerceIn(safe.minX, safe.maxX)
            hudLp.y = (hudLp.y + dy).coerceIn(safe.minY, safe.maxY)
            runCatching { windowManager.updateViewLayout(hud, hudLp) }
        }
        val ch = crosshairView
        val chLp = crosshairLayoutParams
        if (ch != null && chLp != null) {
            chLp.x += dx
            chLp.y += dy
            runCatching { windowManager.updateViewLayout(ch, chLp) }
        }
    }

    private fun applyQuickProfileFromOverlay(profileId: String) {
        serviceScope.launch(Dispatchers.IO) {
            val scale = when (profileId) {
                "ahorro" -> AnimationScale.X05
                "rendimiento" -> AnimationScale.X00
                else -> AnimationScale.X10
            }
            val mode = when (profileId) {
                "ahorro" -> GameMode.BATTERY
                "rendimiento" -> GameMode.PERFORMANCE
                else -> GameMode.STANDARD
            }
            val status = shizukuBridge.queryStatus()
            if (status.binderAlive && status.permissionGranted) {
                listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale").forEach { key ->
                    shizukuBridge.executeViaUserServiceOrShell(listOf("settings", "put", "global", key, scale.value))
                }
                val pkg = currentGamePackage ?: repository.stateFlow.first().activeGameSession?.packageName
                if (!pkg.isNullOrBlank()) {
                    shizukuBridge.executeViaUserServiceOrShell(listOf("cmd", "game", "set", "--mode", mode.numericString, pkg))
                }
            }
            repository.update {
                it.copy(activeProfileId = AtlasDefaults.resolveProfileIdForGranularScale(profileId))
            }
        }
    }

    private fun toggleFirewallFromOverlay(enable: Boolean) {
        serviceScope.launch(Dispatchers.IO) {
            val state = repository.stateFlow.first()
            if (enable) {
                if (VpnService.prepare(applicationContext) == null && state.apexConfig.firewallPackages.isNotEmpty()) {
                    val intent = Intent(applicationContext, GameFirewallVpnService::class.java).apply {
                        action = GameFirewallVpnService.ACTION_START
                        putStringArrayListExtra(
                            GameFirewallVpnService.EXTRA_BLOCKED_PACKAGES,
                            ArrayList(state.apexConfig.firewallPackages)
                        )
                        putExtra(GameFirewallVpnService.EXTRA_ACTIVE_GAME_PKG, currentGamePackage)
                    }
                    ContextCompat.startForegroundService(applicationContext, intent)
                }
            } else {
                startService(Intent(applicationContext, GameFirewallVpnService::class.java).apply {
                    action = GameFirewallVpnService.ACTION_STOP
                })
            }
        }
    }

    private fun toggleCrosshairFromOverlay(enable: Boolean) {
        serviceScope.launch(Dispatchers.IO) {
            repository.update {
                it.copy(apexConfig = it.apexConfig.copy(crosshair = it.apexConfig.crosshair.copy(enabled = enable)))
            }
        }
    }

    private fun togglePixelShiftFromOverlay(enable: Boolean) {
        serviceScope.launch(Dispatchers.IO) {
            repository.update {
                it.copy(apexConfig = it.apexConfig.copy(oledPixelShiftEnabled = enable))
            }
        }
    }

    private fun detachAllWindows() {
        hudView?.let { runCatching { windowManager.removeView(it) } }
        hudView = null
        crosshairView?.let { runCatching { windowManager.removeView(it) } }
        crosshairView = null
    }

    private fun stopOverlayAndSelf() {
        isRunning = false
        telemetryJob?.cancel()
        fpsJob?.cancel()
        CoroutineScope(Dispatchers.IO).launch {
            SurfaceFlingerFpsProbe.disableCapture(bridge = shizukuBridge)
        }
        detachAllWindows()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "HUD Flotante Apex Ultra",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Notificación silenciosa mientras el HUD sobre juegos está activo."
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildSilentNotification(gameName: String?): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, AtlasOverlayService::class.java).apply { action = ACTION_STOP_SESSION },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Atlas Core HUD activo")
            .setContentText(gameName?.let { "Supervisando $it en tiempo real" } ?: "Monitor flotante de rendimiento y térmica")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, "Cerrar HUD", stopIntent)
            .build()
    }
}
