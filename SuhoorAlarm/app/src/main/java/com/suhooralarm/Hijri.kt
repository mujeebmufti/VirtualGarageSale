package com.suhooralarm

import android.icu.util.IslamicCalendar
import java.time.LocalDate
import java.util.TimeZone

object Hijri {
    /**
     * True if the fast of [date] is a Ramadan fast (Umm al-Qura calendar), shifted by
     * [offsetDays] to match local moon sighting (+1 = Ramadan starts a day later here).
     */
    fun isRamadan(date: LocalDate, offsetDays: Int): Boolean {
        val d = date.minusDays(offsetDays.toLong())
        val cal = IslamicCalendar(TimeZone.getTimeZone("UTC"))
        cal.calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
        cal.timeInMillis = d.atStartOfDay(java.time.ZoneOffset.UTC).plusHours(12).toInstant().toEpochMilli()
        return cal.get(IslamicCalendar.MONTH) == IslamicCalendar.RAMADAN
    }
}
