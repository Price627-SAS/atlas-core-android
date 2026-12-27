package com.atlascore.android.core.automation

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.atlascore.android.R
import com.atlascore.android.ui.overlay.AtlasOverlayService

/**
 * Quick Settings Tile toggling the floating Jetpack Compose Live HUD overlay.
 */
class HudOverlayTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileUi()
    }

    override fun onClick() {
        super.onClick()
        val canDraw = Settings.canDrawOverlays(applicationContext)
        if (!canDraw) {
            openOverlayPermission()
            refreshTileUi()
            return
        }

        if (AtlasOverlayService.isRunning) {
            runCatching {
                startService(
                    Intent(applicationContext, AtlasOverlayService::class.java).apply {
                        action = AtlasOverlayService.ACTION_STOP_SESSION
                    }
                )
            }
            applyTileUi(running = false, canDraw = true)
        } else {
            runCatching {
                val intent = Intent(applicationContext, AtlasOverlayService::class.java).apply {
                    action = AtlasOverlayService.ACTION_LAUNCH_PREVIEW
                    putExtra(AtlasOverlayService.EXTRA_GAME_NAME, "HUD Apex Ultra")
                }
                ContextCompat.startForegroundService(applicationContext, intent)
            }
            applyTileUi(running = true, canDraw = true)
        }
    }

    private fun refreshTileUi() {
        val canDraw = Settings.canDrawOverlays(applicationContext)
        applyTileUi(running = AtlasOverlayService.isRunning && canDraw, canDraw = canDraw)
    }

    private fun applyTileUi(running: Boolean, canDraw: Boolean) {
        val tile = qsTile ?: return
        tile.label = getString(R.string.qs_tile_hud_label)
        tile.state = when {
            running -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                !canDraw -> "Requiere permiso"
                running -> "HUD activo"
                else -> "Apagado"
            }
        }
        runCatching { tile.updateTile() }
    }

    private fun openOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                3102,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            runCatching { startActivityAndCollapse(pi) }
        } else {
            @Suppress("StartActivityAndCollapseDeprecated", "DEPRECATION")
            runCatching { startActivityAndCollapse(intent) }
        }
    }
}
