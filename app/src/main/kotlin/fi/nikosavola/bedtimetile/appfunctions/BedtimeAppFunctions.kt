package fi.nikosavola.bedtimetile.appfunctions

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionSerializable
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import fi.nikosavola.bedtimetile.bedtime.Outcome
import fi.nikosavola.bedtimetile.bedtime.bedtimeController
import fi.nikosavola.bedtimetile.bedtime.message

/** Whether bedtime mode is on. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class BedtimeStatus(
  /** True when bedtime mode is on: vibration and haptics are off. */
  val active: Boolean,
  /**
   * True when bedtime mode also turned Extra Dim on. It stays off when the app was not given the
   * permission for it.
   */
  val dimmed: Boolean = false,
  /**
   * The phone's "Use vibration & haptics" switch right now. Null where Android does not let apps
   * read it.
   */
  val vibrationOn: Boolean? = null,
)

/** What happened when a bedtime change was asked for. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class BedtimeResult(
  /** True when the phone is now in the state that was asked for. */
  val applied: Boolean,
  /** Whether bedtime mode is on after the call. */
  val active: Boolean,
  /** Whether bedtime mode turned Extra Dim on. */
  val dimmed: Boolean = false,
  /** Why nothing changed, usually missing permissions. Null when the change went through. */
  val problem: String? = null,
)

/**
 * Bedtime mode for the system assistant: read it, set it, or flip it.
 *
 * Everything here is reversible, and goes through the same code as the Quick Settings tile, so the
 * tile and an assistant always agree on the state.
 */
@RequiresApi(Build.VERSION_CODES.BAKLAVA)
@AppFunctionServiceEntryPoint(
  serviceName = "BedtimeAppFunctionService",
  appFunctionXmlFileName = "bedtime_app_function_service",
)
abstract class BedtimeAppFunctions : AppFunctionService() {
  /**
   * Reports whether bedtime mode is on.
   *
   * Use this to answer questions such as "is bedtime mode on?" or "is vibration off?". It only
   * reads state and changes nothing.
   */
  @AppFunctionDeclaration(isDescribedByKDoc = true)
  internal fun getBedtimeStatus(): BedtimeStatus {
    val bedtime = bedtimeController()
    val state = bedtime.current()
    return BedtimeStatus(state.active, state.dimmed, bedtime.vibrationOn())
  }

  /**
   * Turns bedtime mode on or off.
   *
   * On turns off vibration and haptics, and turns on Extra Dim where the app is allowed to. Off
   * brings vibration and haptics back to how they were, and turns Extra Dim off if bedtime mode
   * turned it on. Use this for "get my phone ready for bed", "turn on bedtime mode" or "turn
   * vibration back on". Asking for the state it is already in changes nothing.
   *
   * @param enabled true to turn bedtime mode on, false to turn it off.
   */
  @AppFunctionDeclaration(isDescribedByKDoc = true)
  internal fun setBedtimeMode(enabled: Boolean): BedtimeResult =
    bedtimeController().set(enabled).toResult(this, enabled)

  /**
   * Switches bedtime mode to the other state, the same as tapping the Bedtime tile.
   *
   * Use this for "toggle bedtime mode" when the user has not said whether they want it on or off.
   */
  @AppFunctionDeclaration(isDescribedByKDoc = true)
  internal fun toggleBedtimeMode(): BedtimeResult {
    val bedtime = bedtimeController()
    val wanted = !bedtime.current().active
    return bedtime.set(wanted).toResult(this, wanted)
  }
}

private fun Outcome.toResult(context: Context, wanted: Boolean) =
  BedtimeResult(
    applied = problem == null && active == wanted,
    active = active,
    dimmed = dimmed,
    problem = problem?.message(context),
  )
