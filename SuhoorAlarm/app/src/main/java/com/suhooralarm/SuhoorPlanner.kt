package com.suhooralarm

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

data class SuhoorDay(
    val date: LocalDate,
    val fajr: ZonedDateTime,
    val suhoorEnds: ZonedDateTime, // Fajr or Imsak, per user choice
    val alarm: ZonedDateTime,      // suhoorEnds minus prep time
    val isRamadan: Boolean,
)

/** Pure planning logic: which time to ring for a given day, and the next alarm. */
object SuhoorPlanner {

    fun day(date: LocalDate, s: AppSettings, zone: ZoneId, isRamadan: (LocalDate) -> Boolean): SuhoorDay {
        val fajr = PrayerCalc.fajr(date, s.lat!!, s.lng!!, zone, s.method)
        val ends = if (s.endBy == EndBy.IMSAK) fajr.minusMinutes(s.imsakMinutes.toLong()) else fajr
        val alarm = ends.minusMinutes(s.prepMinutes.toLong())
        return SuhoorDay(date, fajr, ends, alarm, isRamadan(date))
    }

    /** Next alarm strictly after [now], or null if disabled / no location / no Ramadan day ahead. */
    fun nextAlarm(now: ZonedDateTime, s: AppSettings, isRamadan: (LocalDate) -> Boolean): SuhoorDay? {
        if (!s.enabled || s.lat == null || s.lng == null) return null
        var date = now.toLocalDate().minusDays(1) // alarm may fall before midnight with long prep
        repeat(400) {
            val d = day(date, s, now.zone, isRamadan)
            if (d.alarm.isAfter(now) && (!s.ramadanOnly || d.isRamadan)) return d
            date = date.plusDays(1)
        }
        return null
    }

    /** The suhoor end time that is coming up next (used on the ringing screen). */
    fun upcomingEnd(now: ZonedDateTime, s: AppSettings): ZonedDateTime? {
        if (s.lat == null || s.lng == null) return null
        var date = now.toLocalDate()
        repeat(3) {
            val d = day(date, s, now.zone) { true }
            if (d.suhoorEnds.isAfter(now)) return d.suhoorEnds
            date = date.plusDays(1)
        }
        return null
    }
}
