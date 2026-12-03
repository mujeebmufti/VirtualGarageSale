package com.suhooralarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime

/**
 * Keeps exactly one alarm armed: the next suhoor alarm. After it rings, the next
 * day's time is recomputed, so the alarm moves with Fajr automatically.
 */
object AlarmScheduler {
    private const val REQ_MAIN = 1
    private const val REQ_SNOOZE = 2

    fun reschedule(ctx: Context): SuhoorDay? {
        val s = Settings.load(ctx)
        val next = SuhoorPlanner.nextAlarm(ZonedDateTime.now(), s) { Hijri.isRamadan(it, s.ramadanOffsetDays) }
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = ringIntent(ctx, REQ_MAIN)
        if (next == null) {
            am.cancel(pi)
        } else {
            setAlarmClock(ctx, am, next.alarm.toInstant().toEpochMilli(), pi)
        }
        return next
    }

    fun snooze(ctx: Context, minutes: Int) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val at = System.currentTimeMillis() + minutes * 60_000L
        setAlarmClock(ctx, am, at, ringIntent(ctx, REQ_SNOOZE))
    }

    fun canScheduleExact(ctx: Context): Boolean {
        val am = ctx.getSystemService(AlarmManager::class.java)
        return android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
    }

    private fun setAlarmClock(ctx: Context, am: AlarmManager, at: Long, pi: PendingIntent) {
        val show = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        if (canScheduleExact(ctx)) {
            // Alarm-clock alarms are exact, survive Doze, and show in the status bar.
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun ringIntent(ctx: Context, req: Int): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, req, Intent(ctx, AlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
