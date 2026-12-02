package fi.nikosavola.bedtimetile.bedtime

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.service.quicksettings.TileService
import android.util.Log
import androidx.core.content.edit
import fi.nikosavola.bedtimetile.BedtimeTileService
import fi.nikosavola.bedtimetile.R

private const val TAG = "BedtimeTile"
private const val EXTRA_DIM = "reduce_bright_colors_activated"
private const val PREFS = "baseline"
private const val ACTIVE = "active"
private const val DIMMED = "dimmed"

/** The bedtime controller for this app, wired to the real settings and the tile. */
fun Context.bedtimeController(): BedtimeController {
  val app = applicationContext
  return BedtimeController(AndroidDeviceSettings(app), PrefsBedtimeStore(app)) {
    TileService.requestListeningState(app, ComponentName(app, BedtimeTileService::class.java))
  }
}

/** The text for a problem, in the user's language. */
fun Problem.message(context: Context): String =
  context.getString(
    when (this) {
      Problem.NotAllowed -> R.string.problem_not_allowed
      Problem.Refused -> R.string.problem_refused
    },
  )

internal class AndroidDeviceSettings(private val context: Context) : DeviceSettings {
  private val resolver
    get() = context.contentResolver

  override fun canDim() =
    context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
      PackageManager.PERMISSION_GRANTED

  override fun canSilence() = Settings.System.canWrite(context)

  // Hidden keys throw on read for non-system apps since Android 12.
  override fun readVibration(key: String): Int? =
    try {
      Settings.System.getInt(resolver, key)
    } catch (_: SecurityException) {
      null
    } catch (_: Settings.SettingNotFoundException) {
      null
    }

  override fun writeVibration(key: String, value: Int) =
    attempt(key) { Settings.System.putInt(resolver, key, value) }

  override fun writeExtraDim(on: Boolean) =
    attempt(EXTRA_DIM) { Settings.Secure.putInt(resolver, EXTRA_DIM, if (on) 1 else 0) }

  // putInt reports a refusal by returning false as often as by throwing.
  private fun attempt(key: String, write: () -> Boolean): Problem? =
    try {
      if (write()) null else Problem.Refused.also { Log.e(TAG, "$key write returned false") }
    } catch (e: SecurityException) {
      Log.e(TAG, "$key write not allowed", e)
      Problem.NotAllowed
    } catch (e: IllegalArgumentException) {
      Log.e(TAG, "$key write refused", e)
      Problem.Refused
    }
}

internal class PrefsBedtimeStore(context: Context) : BedtimeStore {
  private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  override fun load() =
    Saved(
      active = prefs.getBoolean(ACTIVE, false),
      dimmed = prefs.getBoolean(DIMMED, false),
      baseline =
        prefs.all.mapNotNull { (key, value) -> (value as? Int)?.let { key to it } }.toMap(),
    )

  override fun save(saved: Saved) = prefs.edit {
    saved.baseline.forEach { (key, value) -> putInt(key, value) }
    putBoolean(DIMMED, saved.dimmed)
    putBoolean(ACTIVE, saved.active)
  }
}
