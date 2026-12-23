package com.atlascore.android.core.automation

import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.atlascore.android.R
import com.atlascore.android.core.data.AtlasRepository
import com.atlascore.android.core.model.AnimationScale
import com.atlascore.android.core.system.ShizukuBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Quick Settings Tile toggling between Balanced (1.0x) and Apex Performance (0.0x)
 * without leaving the active app.
 */
class ApexModeTileService : TileService() {

    private var tileScope: CoroutineScope? = null

    override fun onCreate() {
        super.onCreate()
        tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    override fun onDestroy() {
        tileScope?.cancel()
        tileScope = null
        super.onDestroy()
    }

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        val scope = tileScope ?: return
        scope.launch {
            val repo = AtlasRepository(applicationContext)
            val state = repo.stateFlow.first()
            val currentlyApex = state.activeProfileId == "rendimiento" || state.activeProfileId == "jugar"
            val targetProfile = if (currentlyApex) "equilibrado" else "rendimiento"
            val targetScale = if (currentlyApex) AnimationScale.X10 else AnimationScale.X00

            val bridge = ShizukuBridge()
            val status = bridge.queryStatus()
            if (status.binderAlive && status.permissionGranted) {
                listOf(
                    "window_animation_scale",
                    "transition_animation_scale",
                    "animator_duration_scale"
                ).forEach { key ->
                    bridge.executeViaUserServiceOrShell(
                        listOf("settings", "put", "global", key, targetScale.value),
                        timeoutSeconds = 10L
                    )
                }
            } else {
                runCatching {
                    val v = targetScale.floatValue
                    Settings.Global.putFloat(contentResolver, Settings.Global.WINDOW_ANIMATION_SCALE, v)
                    Settings.Global.putFloat(contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, v)
                    Settings.Global.putFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, v)
                }
            }

            repo.update {
                it.copy(
                    activeProfileId = targetProfile,
                    preferredAnimationScale = targetScale
                )
            }
            applyTileUi(isApexActive = !currentlyApex)
        }
    }

    private fun refreshTileState() {
        val scope = tileScope ?: return
        scope.launch {
            val state = runCatching {
                AtlasRepository(applicationContext).stateFlow.first()
            }.getOrNull()
            val isApex = state?.activeProfileId in setOf("rendimiento", "jugar")
            applyTileUi(isApexActive = isApex)
        }
    }

    private fun applyTileUi(isApexActive: Boolean) {
        val tile = qsTile ?: return
        tile.label = getString(R.string.qs_tile_apex_label)
        tile.state = if (isApexActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (isApexActive) "Apex Rendimiento" else "Equilibrado 1.0x"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            tile.stateDescription = if (isApexActive) "Apex Rendimiento activo" else "Perfil Equilibrado 1.0x"
        }
        runCatching { tile.updateTile() }
    }
}
