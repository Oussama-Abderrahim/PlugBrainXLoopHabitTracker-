package app.plugbrain.android.util

import java.time.Instant
import java.time.ZoneId

/** When the local day of [millis] started: today's app use counts from there. */
fun startOfDay(millis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
  Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()

/** When the local day after [millis]'s starts: what's counted per day starts over then. */
fun startOfNextDay(millis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
  Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
