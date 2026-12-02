package fi.nikosavola.bedtimetile

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class BedtimeTileService : TileService() {
  override fun onStartListening() = refresh()

  override fun onClick() {
    BedtimeMode.toggle(this)
    refresh()
  }

  private fun refresh() {
    val tile = qsTile ?: return
    val on = BedtimeMode.isActive(this)
    tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
    tile.subtitle = getString(if (on) R.string.tile_on else R.string.tile_off)
    tile.updateTile()
  }
}
