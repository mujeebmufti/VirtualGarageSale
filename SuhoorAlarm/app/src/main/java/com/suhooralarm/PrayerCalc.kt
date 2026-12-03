package com.suhooralarm

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.*

/** Fajr calculation conventions (sun angle below horizon). */
enum class CalcMethod(val label: String, val fajrAngle: Double) {
    MWL("Muslim World League (18°)", 18.0),
    ISNA("ISNA – North America (15°)", 15.0),
    EGYPT("Egyptian Authority (19.5°)", 19.5),
    UMM_AL_QURA("Umm al-Qura, Makkah (18.5°)", 18.5),
    KARACHI("Karachi (18°)", 18.0),
    TEHRAN("Tehran (17.7°)", 17.7),
    GULF("Gulf Region (19.5°)", 19.5),
}

/**
 * Pure astronomical Fajr computation (standard sun-position algorithm used by
 * most prayer-time apps). No network needed: works offline anywhere.
 */
object PrayerCalc {

    private fun dsin(d: Double) = sin(Math.toRadians(d))
    private fun dcos(d: Double) = cos(Math.toRadians(d))
    private fun darcsin(x: Double) = Math.toDegrees(asin(x))
    private fun darccos(x: Double) = Math.toDegrees(acos(x))
    private fun darctan2(y: Double, x: Double) = Math.toDegrees(atan2(y, x))
    private fun fixAngle(a: Double) = a - 360.0 * floor(a / 360.0)
    private fun fixHour(a: Double) = a - 24.0 * floor(a / 24.0)

    private fun julian(date: LocalDate): Double {
        var y = date.year
        var m = date.monthValue
        val d = date.dayOfMonth
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + d + b - 1524.5
    }

    /** Returns (declination, equation of time in hours) for a julian date. */
    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = fixHour(darctan2(dcos(e) * dsin(l), dcos(l)) / 15.0)
        val eqt = q / 15.0 - ra
        val decl = darcsin(dsin(e) * dsin(l))
        return decl to (eqt - 24.0 * Math.round(eqt / 24.0))
    }

    /** Hours between midday and the moment the sun is [angle]° below the horizon. */
    private fun hourAngle(angle: Double, lat: Double, decl: Double): Double =
        darccos((-dsin(angle) - dsin(decl) * dsin(lat)) / (dcos(decl) * dcos(lat))) / 15.0

    /**
     * Fajr on [date] at ([lat],[lng]) in zone [zone]. Uses the "angle-based"
     * high-latitude rule when the sun never gets low enough (e.g. UK summer).
     */
    fun fajr(date: LocalDate, lat: Double, lng: Double, zone: ZoneId, method: CalcMethod): ZonedDateTime {
        val jdLocal = julian(date) - lng / (15.0 * 24.0)
        // Sun position sampled near each event (fajr ~5h, sunrise ~6h, sunset ~18h).
        val (_, eqtNoon) = sunPosition(jdLocal + 0.5)
        val noon = 12.0 - eqtNoon // solar noon, in hours relative to the meridian at [lng]

        val (declF, _) = sunPosition(jdLocal + 5.0 / 24.0)
        val (declR, _) = sunPosition(jdLocal + 6.0 / 24.0)
        val (declS, _) = sunPosition(jdLocal + 18.0 / 24.0)

        var fajr = noon - hourAngle(method.fajrAngle, lat, declF)
        val sunrise = noon - hourAngle(0.833, lat, declR)
        val sunset = noon + hourAngle(0.833, lat, declS)

        // High-latitude adjustment: Fajr no earlier than sunrise - (angle/60) of the night.
        val night = 24.0 - (sunset - sunrise)
        val portion = method.fajrAngle / 60.0 * night
        if (fajr.isNaN() || (sunrise - fajr) > portion) fajr = sunrise - portion
        if (fajr.isNaN()) fajr = noon - 6.0 // polar fallback; should be extremely rare

        // Convert from "UTC hours at the given longitude" to absolute UTC hours.
        val utcHours = fajr - lng / 15.0
        val midnightUtc = date.atStartOfDay(ZoneId.of("UTC"))
        val secs = Math.round(utcHours * 3600.0)
        return midnightUtc.plusSeconds(secs).withZoneSameInstant(zone)
    }
}
