package app.primer.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import app.primer.data.preferences.WakeWindowPreferences
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object ReminderScheduler {
    private const val REQUEST_MORNING = 2001
    private const val REQUEST_SNOOZE = 2002
    private const val REQUEST_FOLLOW_UP = 2003

    fun scheduleMorning(context: Context, wakeWindow: WakeWindowPreferences, enabled: Boolean) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(context, ReminderReceiver.ACTION_MORNING_REMINDER, REQUEST_MORNING)
        if (!enabled) {
            cancelAll(context)
            return
        }
        val now = LocalDateTime.now()
        var target = LocalDateTime.of(
            LocalDate.now(),
            LocalTime.of(wakeWindow.startHour.coerceIn(0, 23), wakeWindow.startMinute.coerceIn(0, 59)),
        )
        if (!target.isAfter(now)) target = target.plusDays(1)
        setAlarm(am, target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pi)
    }

    fun scheduleSnooze(context: Context, triggerAtEpochMillis: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(context, ReminderReceiver.ACTION_SNOOZE_FIRE, REQUEST_SNOOZE)
        setAlarm(am, triggerAtEpochMillis, pi)
    }

    fun scheduleFollowUp(context: Context, triggerAtEpochMillis: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(context, ReminderReceiver.ACTION_FOLLOW_UP, REQUEST_FOLLOW_UP)
        setAlarm(am, triggerAtEpochMillis, pi)
    }

    fun cancelMorning(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(context, ReminderReceiver.ACTION_MORNING_REMINDER, REQUEST_MORNING))
    }

    fun cancelSnooze(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(context, ReminderReceiver.ACTION_SNOOZE_FIRE, REQUEST_SNOOZE))
    }

    fun cancelFollowUp(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(context, ReminderReceiver.ACTION_FOLLOW_UP, REQUEST_FOLLOW_UP))
    }

    fun cancelAll(context: Context) {
        cancelMorning(context)
        cancelSnooze(context)
        cancelFollowUp(context)
    }

    private fun setAlarm(am: AlarmManager, triggerAt: Long, pi: PendingIntent) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
        if (canExact) {
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                return
            } catch (_: SecurityException) {
                // fall through to inexact
            }
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
    }

    private fun pendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply { this.action = action }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, requestCode, intent, flags)
    }
}
