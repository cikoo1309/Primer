package app.primer.notification

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.primer.MainActivity
import app.primer.PrimerApplication
import app.primer.data.local.entity.ReminderEventEntity
import app.primer.data.repository.DailyStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import uniffi.rust_core.FfiNotificationProfile
import uniffi.rust_core.FfiReminderDecision
import uniffi.rust_core.FfiReminderEvaluationInput
import uniffi.rust_core.FfiTriggerKind
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                handle(context, intent)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun handle(context: Context, intent: Intent) {
        ReminderChannels.ensureCreated(context)
        val app = context.applicationContext as PrimerApplication
        val container = app.container
        val prefs = container.userPreferencesRepository.reminderPreferencesOnce()
        val now = LocalTime.now()
        val today = LocalDate.now()
        val plan = container.repository.getPlanOnce(today)
        val activities = plan.activities
        val routineCompleted = activities.isNotEmpty() && activities.all {
            val s = DailyStatus.fromRaw(it.status)
            s == DailyStatus.COMPLETED || s == DailyStatus.SKIPPED
        }
        val firstPending = activities.firstOrNull {
            val s = DailyStatus.fromRaw(it.status)
            s == DailyStatus.PENDING || s == DailyStatus.IN_PROGRESS
        }
        val key = "initial-${today}"
        val alreadySent = container.database.reminderDao().getByKey(key)?.status == "SENT"

        val input = FfiReminderEvaluationInput(
            enabled = prefs.remindersEnabled,
            wakeWindowStartHour = prefs.wakeWindow.startHour.toUByte(),
            wakeWindowStartMinute = prefs.wakeWindow.startMinute.toUByte(),
            wakeWindowEndHour = prefs.wakeWindow.endHour.toUByte(),
            wakeWindowEndMinute = prefs.wakeWindow.endMinute.toUByte(),
            snoozeMinutes = 10u,
            maxFollowUps = 0u,
            followUpIntervalMinutes = 15u,
            profile = FfiNotificationProfile.GENTLE,
            nowHour = now.hour.toUByte(),
            nowMinute = now.minute.toUByte(),
            routineCompleted = routineCompleted,
            initialSentToday = alreadySent,
            followUpsSent = 0u,
            minutesSinceLastReminder = null,
            snoozeActive = false,
            kind = FfiTriggerKind.INITIAL,
            triggerAlreadyEmitted = alreadySent,
        )

        val decision = try {
            container.rustCoreGateway.evaluateReminder(input)
        } catch (_: Throwable) {
            return
        }
        if (decision != FfiReminderDecision.ALLOW_INITIAL) return
        if (firstPending == null) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context, 1001, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, ReminderChannels.MORNING_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Waktunya mulai: ${firstPending.titleSnapshot}")
            .setContentText("Satu langkah kecil sudah cukup untuk mulai.")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        NotificationManagerCompat.from(context).notify(1001, notification)
        container.database.reminderDao().insert(
            ReminderEventEntity(
                id = UUID.randomUUID().toString(),
                idempotencyKey = key,
                localDate = today.toString(),
                triggerType = "INITIAL",
                status = "SENT",
                scheduledAtEpochMillis = null,
                sentAtEpochMillis = System.currentTimeMillis(),
            ),
        )
        ReminderScheduler.scheduleMorning(context, prefs.wakeWindow, prefs.remindersEnabled)
    }

    companion object {
        const val ACTION_MORNING_REMINDER = "app.primer.action.MORNING_REMINDER"
    }
}
