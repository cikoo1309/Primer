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
        val action = intent.action ?: return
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
        } ?: return

        val isSnoozeFire = action == ACTION_SNOOZE_FIRE
        val key = if (isSnoozeFire) "snooze-fire-${today}-${System.currentTimeMillis() / 60000}" else "initial-${today}"
        val alreadySent = container.database.reminderDao().getByKey(key)?.status == "SENT"
        val snoozeActive = prefs.snoozeUntilEpochMillis > System.currentTimeMillis()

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
            initialSentToday = if (isSnoozeFire) false else alreadySent,
            followUpsSent = 0u,
            minutesSinceLastReminder = null,
            snoozeActive = snoozeActive,
            kind = FfiTriggerKind.INITIAL,
            triggerAlreadyEmitted = alreadySent,
        )

        val decision = try {
            container.rustCoreGateway.evaluateReminder(input)
        } catch (_: Throwable) {
            return
        }
        if (decision != FfiReminderDecision.ALLOW_INITIAL) {
            if (!isSnoozeFire) ReminderScheduler.scheduleMorning(context, prefs.wakeWindow, prefs.remindersEnabled)
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context, REQ_OPEN, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val snoozePi = PendingIntent.getBroadcast(
            context, REQ_SNOOZE,
            Intent(context, ReminderActionReceiver::class.java).apply { this.action = ReminderActionReceiver.ACTION_SNOOZE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val dismissPi = PendingIntent.getBroadcast(
            context, REQ_DISMISS,
            Intent(context, ReminderActionReceiver::class.java).apply { this.action = ReminderActionReceiver.ACTION_DISMISS },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, ReminderChannels.MORNING_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Waktunya mulai: ${firstPending.titleSnapshot}")
            .setContentText("Satu langkah kecil sudah cukup untuk mulai.")
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .addAction(0, "Tunda 10 menit", snoozePi)
            .addAction(0, "Abaikan", dismissPi)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        container.database.reminderDao().insert(
            ReminderEventEntity(
                id = UUID.randomUUID().toString(),
                idempotencyKey = key,
                localDate = today.toString(),
                triggerType = if (isSnoozeFire) "SNOOZE_FIRE" else "INITIAL",
                status = "SENT",
                scheduledAtEpochMillis = null,
                sentAtEpochMillis = System.currentTimeMillis(),
            ),
        )
        // Mark main initial key too when snooze fire delivers, so morning alarm won't duplicate.
        if (isSnoozeFire) {
            container.database.reminderDao().insert(
                ReminderEventEntity(
                    id = UUID.randomUUID().toString(),
                    idempotencyKey = "initial-${today}",
                    localDate = today.toString(),
                    triggerType = "INITIAL",
                    status = "SENT",
                    scheduledAtEpochMillis = null,
                    sentAtEpochMillis = System.currentTimeMillis(),
                ),
            )
            container.userPreferencesRepository.setSnoozeUntil(0L)
        }
        ReminderScheduler.scheduleMorning(context, prefs.wakeWindow, prefs.remindersEnabled)
    }

    companion object {
        const val ACTION_MORNING_REMINDER = "app.primer.action.MORNING_REMINDER"
        const val ACTION_SNOOZE_FIRE = "app.primer.action.SNOOZE_FIRE"
        const val NOTIFICATION_ID = 1001
        private const val REQ_OPEN = 1001
        private const val REQ_SNOOZE = 1002
        private const val REQ_DISMISS = 1003
    }
}
