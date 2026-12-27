package com.catpet.app

import android.content.Intent
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * O bat/tat nhanh Pets-Care tren thanh thong bao (Quick Settings Tile).
 */
class CatTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (CatPrefs.isOverlayRunning(this)) {
            stopService(Intent(this, CatOverlayService::class.java).apply {
                action = CatOverlayService.ACTION_STOP
            })
            CatPrefs.setOverlayRunning(this, false)
        } else if (Settings.canDrawOverlays(this)) {
            startForegroundService(Intent(this, CatOverlayService::class.java))
            CatPrefs.setOverlayRunning(this, true)
        } else {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivityAndCollapse(intent)
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val active = CatPrefs.isOverlayRunning(this)
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Pets-Care"
        tile.subtitle = if (active) "Đang chạy" else "Đã tắt"
        tile.updateTile()
    }
}
