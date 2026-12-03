package com.suhooralarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Fires at alarm time: start ringing, then arm tomorrow's (recomputed) alarm. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        ctx.startForegroundService(Intent(ctx, AlarmService::class.java))
        AlarmScheduler.reschedule(ctx)
    }
}

/** Re-arm after reboot, app update, clock or timezone change (e.g. travel). */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        AlarmScheduler.reschedule(ctx)
    }
}
