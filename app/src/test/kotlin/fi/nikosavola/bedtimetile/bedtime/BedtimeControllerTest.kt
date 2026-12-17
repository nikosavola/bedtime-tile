package fi.nikosavola.bedtimetile.bedtime

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val VIBRATE = "vibrate_on"
private const val HAPTIC = "haptic_feedback_enabled"

/** Behaves like the phone: writes need the matching permission, and a test can make one fail. */
private class FakeDevice(
  var canDim: Boolean = true,
  var canSilence: Boolean = true,
  val vibration: MutableMap<String, Int> = mutableMapOf(VIBRATE to 1, HAPTIC to 1),
) : DeviceSettings {
  var extraDim = 0
  var unreadable = false
  var refuse: (String) -> Boolean = { false }

  override fun canDim() = canDim

  override fun canSilence() = canSilence

  override fun readVibration(key: String) = if (unreadable) null else vibration[key]

  override fun writeVibration(key: String, value: Int): Problem? =
    when {
      !canSilence -> Problem.NotAllowed
      refuse(key) -> Problem.Refused
      else -> {
        vibration[key] = value
        null
      }
    }

  override fun writeExtraDim(on: Boolean): Problem? =
    when {
      !canDim -> Problem.NotAllowed
      refuse("extra_dim") -> Problem.Refused
      else -> {
        extraDim = if (on) 1 else 0
        null
      }
    }
}

private class FakeStore(var saved: Saved = Saved()) : BedtimeStore {
  var saves = 0

  override fun load() = saved

  override fun save(saved: Saved) {
    this.saved = saved
    saves++
  }
}

class BedtimeControllerTest {
  private val device = FakeDevice()
  private val store = FakeStore()
  private var changes = 0
  private val bedtime = BedtimeController(device, store) { changes++ }

  @Test
  fun turningOnSilencesVibrationAndDimsTheScreen() {
    val outcome = bedtime.set(true)

    assertEquals(Outcome(active = true, dimmed = true), outcome)
    assertEquals(mapOf(VIBRATE to 0, HAPTIC to 0), device.vibration)
    assertEquals(1, device.extraDim)
    assertEquals(1, changes)
  }

  @Test
  fun turningOffBringsBackWhatWasThereBefore() {
    device.vibration[HAPTIC] = 0
    bedtime.set(true)

    val outcome = bedtime.set(false)

    assertEquals(Outcome(active = false, dimmed = false), outcome)
    assertEquals(mapOf(VIBRATE to 1, HAPTIC to 0), device.vibration)
    assertEquals(2, changes)
  }

  @Test
  fun turningOffTurnsExtraDimOff() {
    bedtime.set(true)
    bedtime.set(false)

    assertEquals(0, device.extraDim)
  }

  @Test
  fun turningOffLeavesExtraDimAloneWhenBedtimeDidNotDim() {
    device.canDim = false
    device.extraDim = 1
    bedtime.set(true)
    device.canDim = true

    bedtime.set(false)

    assertEquals(1, device.extraDim)
  }

  @Test
  fun losingTheShellGrantStillBringsVibrationBack() {
    bedtime.set(true)
    device.canDim = false

    val outcome = bedtime.set(false)

    assertEquals(Outcome(active = false, dimmed = false), outcome)
    assertEquals(mapOf(VIBRATE to 1, HAPTIC to 1), device.vibration)
  }

  @Test
  fun aRefusedWriteOnTheWayOffPutsBedtimeBack() {
    bedtime.set(true)

    listOf(HAPTIC, "extra_dim").forEach { key ->
      device.refuse = { it == key }

      val outcome = bedtime.set(false)

      assertEquals(Outcome(active = true, dimmed = true, problem = Problem.Refused), outcome)
      assertEquals(mapOf(VIBRATE to 0, HAPTIC to 0), device.vibration)
      assertEquals(1, device.extraDim)
    }
  }

  @Test
  fun askingForTheCurrentStateChangesNothing() {
    assertEquals(Outcome(active = false, dimmed = false), bedtime.set(false))
    bedtime.set(true)
    val savesAfterOn = store.saves

    assertEquals(Outcome(active = true, dimmed = true), bedtime.set(true))

    assertEquals(savesAfterOn, store.saves)
    assertEquals(1, changes)
  }

  @Test
  fun toggleFlipsTheState() {
    assertTrue(bedtime.toggle().active)
    assertFalse(bedtime.toggle().active)
  }

  @Test
  fun withoutPermissionsNothingIsWrittenOrRemembered() {
    device.canSilence = false
    device.canDim = false

    val outcome = bedtime.set(true)

    assertEquals(Outcome(active = false, dimmed = false, problem = Problem.NotAllowed), outcome)
    assertEquals(mapOf(VIBRATE to 1, HAPTIC to 1), device.vibration)
    assertEquals(0, store.saves)
    assertEquals(0, changes)
  }

  @Test
  fun withoutTheShellGrantItOnlySilencesVibration() {
    device.canDim = false

    val outcome = bedtime.set(true)

    assertEquals(Outcome(active = true, dimmed = false), outcome)
    assertEquals(0, device.extraDim)
    assertEquals(mapOf(VIBRATE to 0, HAPTIC to 0), device.vibration)
  }

  @Test
  fun losingTheSilencePermissionMidwayLeavesNothingHalfDone() {
    device.canSilence = false

    val outcome = bedtime.set(true)

    assertEquals(Problem.NotAllowed, outcome.problem)
    assertFalse(outcome.active)
    assertEquals(0, device.extraDim)
    assertEquals(0, changes)
  }

  @Test
  fun aRefusedWriteHalfwayRollsTheFirstOneBack() {
    device.refuse = { it == HAPTIC }

    val outcome = bedtime.set(true)

    assertEquals(Outcome(active = false, dimmed = false, problem = Problem.Refused), outcome)
    assertEquals(mapOf(VIBRATE to 1, HAPTIC to 1), device.vibration)
    assertEquals(0, device.extraDim)
    assertEquals(0, store.saves)
    assertEquals(0, changes)
  }

  @Test
  fun retryingAfterAHalfwayFailureStillRemembersTheRealBaseline() {
    device.refuse = { it == HAPTIC }
    bedtime.set(true)
    device.refuse = { false }

    bedtime.set(true)
    bedtime.set(false)

    assertEquals(mapOf(VIBRATE to 1, HAPTIC to 1), device.vibration)
  }

  @Test
  fun aRefusedExtraDimPutsVibrationBack() {
    device.refuse = { it == "extra_dim" }

    val outcome = bedtime.set(true)

    assertEquals(Problem.Refused, outcome.problem)
    assertEquals(mapOf(VIBRATE to 1, HAPTIC to 1), device.vibration)
    assertFalse(outcome.active)
  }

  @Test
  fun aFailedTurnOffKeepsBedtimeOnAndCanBeRetried() {
    bedtime.set(true)
    device.refuse = { it == HAPTIC }

    val failed = bedtime.set(false)
    device.refuse = { false }
    val retried = bedtime.set(false)

    assertEquals(Outcome(active = true, dimmed = true, problem = Problem.Refused), failed)
    assertFalse(retried.active)
    assertEquals(mapOf(VIBRATE to 1, HAPTIC to 1), device.vibration)
  }

  @Test
  fun unreadableVibrationIsTreatedAsOnWhenRestoring() {
    device.unreadable = true
    bedtime.set(true)

    bedtime.set(false)

    assertEquals(mapOf(VIBRATE to 1, HAPTIC to 1), device.vibration)
  }

  @Test
  fun stateSurvivesANewControllerOverTheSameStore() {
    bedtime.set(true)

    val other = BedtimeController(device, store).current()

    assertEquals(Outcome(active = true, dimmed = true), other)
  }

  @Test
  fun vibrationOnFollowsTheLiveSetting() {
    assertEquals(true, bedtime.vibrationOn())
    device.vibration[VIBRATE] = 0
    assertEquals(false, bedtime.vibrationOn())
    device.unreadable = true
    assertNull(bedtime.vibrationOn())
  }
}
