package fi.nikosavola.bedtimetile

import android.content.ContentResolver
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log

class BedtimeTileService : TileService() {
  private val prefs by lazy { getSharedPreferences("baseline", MODE_PRIVATE) }

  override fun onStartListening() = refresh()

  override fun onClick() {
    val cr = contentResolver
    try {
      if (!prefs.getBoolean(ACTIVE, false)) {
        val editor = prefs.edit()
        VIBRATION_KEYS.forEach { editor.putInt(it, cr.readSystem(it, default = 1)) }
        editor.putBoolean(ACTIVE, true).apply()
        Settings.Secure.putInt(cr, EXTRA_DIM, 1)
        VIBRATION_KEYS.forEach { Settings.System.putInt(cr, it, 0) }
      } else {
        // Extra Dim is left as it is: apps can't read it on Android 17, so there is no baseline.
        VIBRATION_KEYS.forEach { Settings.System.putInt(cr, it, prefs.getInt(it, 1)) }
        prefs.edit().putBoolean(ACTIVE, false).apply()
      }
    } catch (e: IllegalArgumentException) {
      Log.e(TAG, "settings write refused", e)
    } catch (e: SecurityException) {
      Log.e(TAG, "settings write refused, are the adb grants in place?", e)
    }
    refresh()
  }

  private fun refresh() {
    val tile = qsTile ?: return
    val on = prefs.getBoolean(ACTIVE, false)
    tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
    tile.subtitle = getString(if (on) R.string.tile_on else R.string.tile_off)
    tile.updateTile()
  }

  private companion object {
    const val TAG = "BedtimeTile"
    const val ACTIVE = "active"
    const val EXTRA_DIM = "reduce_bright_colors_activated"

    // keyboard_vibration_enabled would be the explicit keyboard switch, but apps can't write it.
    val VIBRATION_KEYS = listOf("vibrate_on", "haptic_feedback_enabled")

    // Hidden keys throw on read for non-system apps since Android 12.
    fun ContentResolver.readSystem(
      key: String,
      default: Int,
    ): Int =
      try {
        Settings.System.getInt(this, key, default)
      } catch (_: SecurityException) {
        default
      }
  }
}
