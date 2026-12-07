package app.plugbrain.android.appsusage

/**
 * A day of phone use, for the journal: each app's time in the foreground and how often it was
 * opened, and the screen's time on, how often it turned on, and how often the phone was unlocked.
 */
data class DayUsage(
  val foregroundMillis: Map<String, Long> = emptyMap(),
  val opens: Map<String, Int> = emptyMap(),
  val screenOnMillis: Long = 0,
  val screenOns: Int = 0,
  val unlocks: Int = 0,
) {
  /** Nothing at all: Android no longer keeps that day's events, or had none. */
  val isEmpty: Boolean get() = foregroundMillis.isEmpty() && opens.isEmpty() && screenOnMillis == 0L && screenOns == 0 && unlocks == 0
}

/** A screen or lock event from Android's usage events. */
data class DeviceEvent(val type: DeviceEventType, val timestamp: Long)

enum class DeviceEventType { SCREEN_ON, SCREEN_OFF, UNLOCKED }

object DayUsageCalculator {
  /** The use between [startTime] and [endTime], from the window's [appEvents] and [deviceEvents] in time order. */
  fun compute(appEvents: List<AppEvent>, deviceEvents: List<DeviceEvent>, startTime: Long, endTime: Long): DayUsage {
    val screen = screenOn(deviceEvents, startTime, endTime)
    return DayUsage(
      foregroundMillis = UsageCalculator.totalTimePerPackage(appEvents, startTime, endTime).filterValues { it > 0 },
      opens = opens(appEvents),
      screenOnMillis = screen,
      screenOns = deviceEvents.count { it.type == DeviceEventType.SCREEN_ON },
      unlocks = deviceEvents.count { it.type == DeviceEventType.UNLOCKED },
    )
  }

  /**
   * How often each app came to the foreground: resumed while another app, or none with the screen
   * off, was in front. Going from one of its screens to another isn't a new open.
   */
  fun opens(appEvents: List<AppEvent>): Map<String, Int> {
    val opens = mutableMapOf<String, Int>()
    var inFront: String? = null
    appEvents.forEach { event ->
      when (event.type) {
        EventType.APP_STARTED -> {
          if (event.packageName != inFront) opens[event.packageName] = (opens[event.packageName] ?: 0) + 1
          inFront = event.packageName
        }
        EventType.SCREEN_OFF -> inFront = null
        EventType.APP_PAUSED, EventType.APP_STOPPED -> Unit
      }
    }
    return opens
  }

  /** The screen's time on in the window; when its first event turns it off, it was on from the start. */
  fun screenOn(deviceEvents: List<DeviceEvent>, startTime: Long, endTime: Long): Long {
    val screenEvents = deviceEvents.filter { it.type != DeviceEventType.UNLOCKED }
    var onSince: Long? = if (screenEvents.firstOrNull()?.type == DeviceEventType.SCREEN_OFF) startTime else null
    var total = 0L
    screenEvents.forEach { event ->
      if (event.type == DeviceEventType.SCREEN_ON) {
        if (onSince == null) onSince = event.timestamp
      } else {
        onSince?.let { total += event.timestamp - it }
        onSince = null
      }
    }
    onSince?.let { total += endTime - it }
    return total
  }
}
