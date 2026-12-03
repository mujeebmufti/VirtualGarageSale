package com.suhooralarm

enum class EndBy { FAJR, IMSAK }

data class AppSettings(
    val lat: Double?,
    val lng: Double?,
    val placeLabel: String,
    val method: CalcMethod,
    val endBy: EndBy,
    val imsakMinutes: Int,     // Imsak = Fajr minus this
    val prepMinutes: Int,      // how long the user needs to prepare suhoor
    val enabled: Boolean,
    val ramadanOnly: Boolean,
    val ramadanOffsetDays: Int // local moon-sighting correction, -2..+2
)
