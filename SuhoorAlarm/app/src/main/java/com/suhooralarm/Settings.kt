package com.suhooralarm

import android.content.Context

object Settings {
    private const val P = "settings"

    fun load(ctx: Context): AppSettings {
        val p = ctx.getSharedPreferences(P, Context.MODE_PRIVATE)
        return AppSettings(
            lat = if (p.contains("lat")) p.getFloat("lat", 0f).toDouble() else null,
            lng = if (p.contains("lng")) p.getFloat("lng", 0f).toDouble() else null,
            placeLabel = p.getString("place", "") ?: "",
            method = runCatching { CalcMethod.valueOf(p.getString("method", "")!!) }.getOrDefault(CalcMethod.MWL),
            endBy = runCatching { EndBy.valueOf(p.getString("endBy", "")!!) }.getOrDefault(EndBy.FAJR),
            imsakMinutes = p.getInt("imsak", 10),
            prepMinutes = p.getInt("prep", 40),
            enabled = p.getBoolean("enabled", true),
            ramadanOnly = p.getBoolean("ramadanOnly", true),
            ramadanOffsetDays = p.getInt("ramadanOffset", 0),
        )
    }

    fun save(ctx: Context, s: AppSettings) {
        ctx.getSharedPreferences(P, Context.MODE_PRIVATE).edit().apply {
            if (s.lat != null && s.lng != null) {
                putFloat("lat", s.lat.toFloat()); putFloat("lng", s.lng.toFloat())
            }
            putString("place", s.placeLabel)
            putString("method", s.method.name)
            putString("endBy", s.endBy.name)
            putInt("imsak", s.imsakMinutes)
            putInt("prep", s.prepMinutes)
            putBoolean("enabled", s.enabled)
            putBoolean("ramadanOnly", s.ramadanOnly)
            putInt("ramadanOffset", s.ramadanOffsetDays)
        }.apply()
    }
}
