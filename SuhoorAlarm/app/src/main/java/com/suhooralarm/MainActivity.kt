package com.suhooralarm

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings as SysSettings
import android.view.View
import android.widget.*
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var s: AppSettings
    private val offsets = listOf(-2, -1, 0, 1, 2)
    private val tf = DateTimeFormatter.ofPattern("h:mm a")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        s = Settings.load(this)

        findViewById<Spinner>(R.id.methodSpinner).adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, CalcMethod.entries.map { it.label }
        )
        findViewById<Spinner>(R.id.offsetSpinner).adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item,
            listOf("2 days earlier", "1 day earlier", "None", "1 day later", "2 days later")
        )
        findViewById<RadioGroup>(R.id.endByGroup).setOnCheckedChangeListener { _, id ->
            findViewById<View>(R.id.imsakRow).visibility = if (id == R.id.rbImsak) View.VISIBLE else View.GONE
        }
        findViewById<Button>(R.id.btnLocate).setOnClickListener { requestLocation() }
        findViewById<Button>(R.id.btnSave).setOnClickListener { saveFromUi() }

        bindUi()
        askPermissions()
        if (s.lat == null) requestLocation()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun bindUi() {
        findViewById<RadioButton>(if (s.endBy == EndBy.IMSAK) R.id.rbImsak else R.id.rbFajr).isChecked = true
        findViewById<EditText>(R.id.imsakMinutes).setText(s.imsakMinutes.toString())
        findViewById<EditText>(R.id.prepMinutes).setText(s.prepMinutes.toString())
        findViewById<Spinner>(R.id.methodSpinner).setSelection(s.method.ordinal)
        findViewById<Spinner>(R.id.offsetSpinner).setSelection(offsets.indexOf(s.ramadanOffsetDays).coerceAtLeast(0))
        findViewById<Switch>(R.id.swEnabled).isChecked = s.enabled
        findViewById<Switch>(R.id.swRamadanOnly).isChecked = s.ramadanOnly
    }

    private fun saveFromUi() {
        val prep = findViewById<EditText>(R.id.prepMinutes).text.toString().toIntOrNull()
        if (prep == null || prep !in 1..240) { toast("Prep time must be 1–240 minutes"); return }
        val imsak = findViewById<EditText>(R.id.imsakMinutes).text.toString().toIntOrNull()?.coerceIn(0, 60) ?: 10
        s = s.copy(
            endBy = if (findViewById<RadioButton>(R.id.rbImsak).isChecked) EndBy.IMSAK else EndBy.FAJR,
            imsakMinutes = imsak,
            prepMinutes = prep,
            method = CalcMethod.entries[findViewById<Spinner>(R.id.methodSpinner).selectedItemPosition],
            ramadanOffsetDays = offsets[findViewById<Spinner>(R.id.offsetSpinner).selectedItemPosition],
            enabled = findViewById<Switch>(R.id.swEnabled).isChecked,
            ramadanOnly = findViewById<Switch>(R.id.swRamadanOnly).isChecked,
        )
        Settings.save(this, s)
        toast("Saved")
        refresh()
    }

    /** Re-arm the alarm and redraw the summary + 7-day table. */
    private fun refresh() {
        s = Settings.load(this)
        findViewById<TextView>(R.id.locationText).text = if (s.lat == null) "Location not set yet"
        else "${s.placeLabel.ifBlank { "Lat/Lng" }}  (%.3f, %.3f)".format(s.lat, s.lng)

        val next = AlarmScheduler.reschedule(this)
        val endLabel = if (s.endBy == EndBy.IMSAK) "Imsak" else "Fajr"
        findViewById<TextView>(R.id.nextAlarm).text = when {
            s.lat == null -> "Set your location to start"
            !s.enabled -> "Alarm is off"
            next == null -> "No Ramadan days found in the next year"
            else -> "Next alarm: ${next.alarm.format(DateTimeFormatter.ofPattern("EEE d MMM, h:mm a"))}\n" +
                "$endLabel ${next.suhoorEnds.format(tf)} · ${s.prepMinutes} min to prepare"
        }

        if (s.lat != null) {
            val zone = ZoneId.systemDefault()
            val start = next?.date ?: LocalDate.now()
            val sb = StringBuilder("Date        Alarm      $endLabel\n")
            for (i in 0 until 7) {
                val d = SuhoorPlanner.day(start.plusDays(i.toLong()), s, zone) { Hijri.isRamadan(it, s.ramadanOffsetDays) }
                if (s.ramadanOnly && !d.isRamadan) continue
                sb.append("%-11s %-10s %s\n".format(
                    d.date.format(DateTimeFormatter.ofPattern("EEE d MMM")), d.alarm.format(tf), d.suhoorEnds.format(tf)
                ))
            }
            findViewById<TextView>(R.id.schedule).text = sb.toString()
        }
        showWarnings()
    }

    private fun showWarnings() {
        val w = mutableListOf<String>()
        if (!AlarmScheduler.canScheduleExact(this)) w += "• Exact alarms are not allowed: the alarm may be late. Allow in system settings."
        val nm = getSystemService(NotificationManager::class.java)
        if (!nm.areNotificationsEnabled()) w += "• Notifications are off: the alarm can't show."
        if (Build.VERSION.SDK_INT >= 34 && !nm.canUseFullScreenIntent())
            w += "• Full-screen alarms are off: tap here to allow them."
        val tv = findViewById<TextView>(R.id.warnings)
        tv.text = w.joinToString("\n")
        tv.setOnClickListener {
            if (Build.VERSION.SDK_INT >= 34) startActivity(
                Intent(SysSettings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName"))
            )
        }
    }

    private fun askPermissions() {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            perms += Manifest.permission.ACCESS_COARSE_LOCATION
        if (perms.isNotEmpty()) requestPermissions(perms.toTypedArray(), REQ_PERMS)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (s.lat == null && checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED)
            requestLocation()
        refresh()
    }

    @Suppress("MissingPermission")
    private fun requestLocation() {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            askPermissions(); return
        }
        val lm = getSystemService(LocationManager::class.java)
        val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { lm.isProviderEnabled(it) }
        if (provider == null) { toast("Turn on location services"); return }
        toast("Finding your location…")
        if (Build.VERSION.SDK_INT >= 30) {
            lm.getCurrentLocation(provider, null, mainExecutor) { loc ->
                (loc ?: lm.getLastKnownLocation(provider))?.let(::onLocation) ?: toast("Couldn't get location")
            }
        } else {
            @Suppress("DEPRECATION")
            lm.requestSingleUpdate(provider, { onLocation(it) }, mainLooper)
        }
    }

    private fun onLocation(loc: Location) {
        var label = ""
        Thread {
            runCatching {
                @Suppress("DEPRECATION")
                Geocoder(this, Locale.getDefault()).getFromLocation(loc.latitude, loc.longitude, 1)
                    ?.firstOrNull()?.let { label = listOfNotNull(it.locality, it.countryName).joinToString(", ") }
            }
            runOnUiThread {
                s = Settings.load(this).copy(lat = loc.latitude, lng = loc.longitude, placeLabel = label)
                Settings.save(this, s)
                toast("Location updated")
                refresh()
            }
        }.start()
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()

    companion object { private const val REQ_PERMS = 7 }
}
