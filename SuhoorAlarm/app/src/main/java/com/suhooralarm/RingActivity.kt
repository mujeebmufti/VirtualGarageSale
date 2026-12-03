package com.suhooralarm

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** Full-screen alarm shown over the lock screen. */
class RingActivity : Activity() {
    private val closer = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        else @Suppress("DEPRECATION") window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_ring)

        val s = Settings.load(this)
        val endLabel = if (s.endBy == EndBy.IMSAK) "Imsak" else "Fajr"
        val now = ZonedDateTime.now()
        findViewById<TextView>(R.id.ringDetail).text = SuhoorPlanner.upcomingEnd(now, s)?.let {
            val mins = java.time.Duration.between(now, it).toMinutes()
            "$endLabel at ${it.format(DateTimeFormatter.ofPattern("h:mm a"))}. You have $mins minutes."
        } ?: ""

        findViewById<Button>(R.id.btnDismiss).setOnClickListener {
            AlarmService.send(this, AlarmService.ACTION_DISMISS); finish()
        }
        findViewById<Button>(R.id.btnSnooze).apply {
            text = "Snooze ${AlarmService.SNOOZE_MIN} min"
            setOnClickListener { AlarmService.send(this@RingActivity, AlarmService.ACTION_SNOOZE); finish() }
        }
        val filter = IntentFilter(AlarmService.ACTION_STOPPED)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(closer, filter, RECEIVER_NOT_EXPORTED)
        else registerReceiver(closer, filter)
    }

    override fun onDestroy() {
        unregisterReceiver(closer)
        super.onDestroy()
    }
}
