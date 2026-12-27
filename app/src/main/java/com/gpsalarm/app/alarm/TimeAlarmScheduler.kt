package com.gpsalarm.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import com.gpsalarm.app.diagnostics.DiagnosticsLog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TimeAlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun schedule(alarmId: Long, hour: Int, minute: Int, repeatDays: Int) {
        val triggerAt = nextTriggerMillis(hour, minute, repeatDays)
        setExact(triggerAt, pendingIntentFor(alarmId), alarmId)
    }

    /** The "Alarm set for X from now" toast stock Clock shows after you set/enable an alarm —
     *  called explicitly from the UI actions that (re-)enable one, not from [schedule] itself,
     *  so it doesn't also fire for the silent boot-time reschedule of every enabled alarm. */
    fun announceTimeUntilNext(hour: Int, minute: Int, repeatDays: Int) {
        val triggerAt = nextTriggerMillis(hour, minute, repeatDays)
        val totalMinutes = ((triggerAt - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0)
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        fun plural(n: Long, unit: String) = "$n $unit${if (n == 1L) "" else "s"}"
        val duration = when {
            hours > 0 && minutes > 0 -> "${plural(hours, "hour")} ${plural(minutes, "minute")}"
            hours > 0 -> plural(hours, "hour")
            minutes > 0 -> plural(minutes, "minute")
            else -> "less than a minute"
        }
        Toast.makeText(context.applicationContext, "Alarm set for $duration from now", Toast.LENGTH_SHORT).show()
    }

    fun scheduleSnooze(alarmId: Long, minutes: Int) {
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        setExact(triggerAt, pendingIntentFor(alarmId), alarmId)
    }

    fun cancel(alarmId: Long) {
        alarmManager.cancel(pendingIntentFor(alarmId))
    }

    private fun setExact(triggerAt: Long, pendingIntent: PendingIntent, alarmId: Long) {
        val whenText = SimpleDateFormat("EEE MMM d HH:mm:ss", Locale.US).format(Date(triggerAt))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            DiagnosticsLog.record(context, "Time alarm #$alarmId scheduled for $whenText (INEXACT: exact-alarm permission is off)")
            // User hasn't granted the exact-alarm permission; an inexact alarm still fires,
            // just not necessarily at the precise minute.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            return
        }
        DiagnosticsLog.record(context, "Time alarm #$alarmId scheduled for $whenText (exact)")
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
    }

    private fun pendingIntentFor(alarmId: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).putExtra(EXTRA_ALARM_ID, alarmId)
        return PendingIntent.getBroadcast(
            context,
            alarmId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val EXTRA_ALARM_ID = "extra_alarm_id"
    }
}
