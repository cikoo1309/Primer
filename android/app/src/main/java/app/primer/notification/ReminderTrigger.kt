package app.primer.notification

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.primer.MainActivity
import app.primer.data.local.entity.ReminderEventEntity
import app.primer.data.repository.DailyStatus
import app.primer.di.AppContainer
import uniffi.rust_core.FfiNotificationProfile
import uniffi.rust_core.FfiReminderDecision
import uniffi.rust_core.FfiReminderEvaluationInput
import uniffi.rust_core.FfiTriggerKind
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

object ReminderTrigger {
    suspend fun evaluateAndNotify(context: Context, container: AppContainer, sourceAction: String = ReminderReceiver.ACTION_MORNING_REMINDER) {
        val prefs = container.userPreferencesRepository.reminderPreferencesOnce()
        ReminderChannels.ensureCreated(context, prefs.soundUri)
        val now = LocalTime.now()
        val today = LocalDate.now()
        val plan = container.repository.getPlanOnce(today)
        val activities = plan.activities
        val routineCompleted = activities.isNotEmpty() && activities.all {
            val s = DailyStatus.fromRaw(it.status); s == DailyStatus.COMPLETED || s == DailyStatus.SKIPPED
        }
        val firstPending = activities.firstOrNull {
            val s = DailyStatus.fromRaw(it.status); s == DailyStatus.PENDING || s == DailyStatus.IN_PROGRESS
        }

        if (!prefs.remindersEnabled || routineCompleted || firstPending == null) {
            ReminderScheduler.cancelAll(context)
            if (prefs.remindersEnabled) ReminderScheduler.scheduleMorning(context, prefs.wakeWindow, true)
            return
        }

        val isFollowUp = sourceAction == ReminderReceiver.ACTION_FOLLOW_UP
        val isSnoozeFire = sourceAction == ReminderReceiver.ACTION_SNOOZE_FIRE
        val dao = container.database.reminderDao()
        val todayKey = today.toString()
        val initialKey = "initial-$todayKey"
        val initialSent = dao.getByKey(initialKey)?.status == "SENT"
        val followUpsSent = dao.countSentByType(todayKey, "FOLLOW_UP")
        val lastSentAt = dao.lastSentAt(todayKey)
        val minutesSinceLast = lastSentAt?.let { ((System.currentTimeMillis() - it) / 60000L).toInt().coerceAtLeast(0) }
        val snoozeActive = prefs.snoozeUntilEpochMillis > System.currentTimeMillis()
        val triggerKey = when {
            isFollowUp -> "followup-$todayKey-${followUpsSent + 1}"
            isSnoozeFire -> "snooze-fire-$todayKey-${prefs.snoozeUntilEpochMillis.takeIf { it > 0L } ?: (System.currentTimeMillis() / 60_000L)}"
            else -> initialKey
        }
        val alreadyEmitted = dao.getByKey(triggerKey)?.status == "SENT"
        val triggerType = when {
            isFollowUp -> "FOLLOW_UP"
            isSnoozeFire -> "SNOOZE_FIRE"
            else -> "INITIAL"
        }

        // A snooze is an explicit user request to be reminded again later. The pure eligibility rule
        // treats a second "initial" as already sent and would deny it, so snooze fires are handled
        // directly. Disabled/completed/no-pending prerequisites were already checked above.
        val allowed = if (isSnoozeFire) {
            !alreadyEmitted
        } else {
            val profile = if (prefs.followUpsEnabled) FfiNotificationProfile.PERSISTENT else FfiNotificationProfile.GENTLE
            val input = FfiReminderEvaluationInput(
                enabled = prefs.remindersEnabled,
                wakeWindowStartHour = prefs.wakeWindow.startHour.toUByte(),
                wakeWindowStartMinute = prefs.wakeWindow.startMinute.toUByte(),
                wakeWindowEndHour = prefs.wakeWindow.endHour.toUByte(),
                wakeWindowEndMinute = prefs.wakeWindow.endMinute.toUByte(),
                snoozeMinutes = 10u,
                maxFollowUps = if (prefs.followUpsEnabled) 2u else 0u,
                followUpIntervalMinutes = 15u,
                profile = profile,
                nowHour = now.hour.toUByte(),
                nowMinute = now.minute.toUByte(),
                routineCompleted = routineCompleted,
                initialSentToday = initialSent,
                followUpsSent = followUpsSent.toUByte(),
                minutesSinceLastReminder = minutesSinceLast?.toUShort(),
                snoozeActive = snoozeActive,
                kind = if (isFollowUp) FfiTriggerKind.FOLLOW_UP else FfiTriggerKind.INITIAL,
                triggerAlreadyEmitted = alreadyEmitted,
            )
            val decision = try { container.rustCoreGateway.evaluateReminder(input) } catch (_: Throwable) { return }
            decision == FfiReminderDecision.ALLOW_INITIAL || decision == FfiReminderDecision.ALLOW_FOLLOW_UP
        }
        if (!allowed) {
            ReminderScheduler.scheduleMorning(context, prefs.wakeWindow, prefs.remindersEnabled)
            return
        }
        if (!ReminderChannels.areNotificationsAllowed(context)) {
            // Delivery is blocked by the OS. Keep scheduling independent and persist a non-terminal
            // status so this trigger is not replayed as "sent". No follow-up is scheduled, so a
            // blocked delivery cannot loop.
            dao.insert(ReminderEventEntity(
                id = UUID.randomUUID().toString(), idempotencyKey = triggerKey, localDate = todayKey,
                triggerType = triggerType, status = "BLOCKED", scheduledAtEpochMillis = null, sentAtEpochMillis = null,
            ))
            ReminderScheduler.scheduleMorning(context, prefs.wakeWindow, prefs.remindersEnabled)
            return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(context, REQ_OPEN, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val snoozePi = PendingIntent.getBroadcast(context, REQ_SNOOZE,
            Intent(context, ReminderActionReceiver::class.java).apply { this.action = ReminderActionReceiver.ACTION_SNOOZE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val dismissPi = PendingIntent.getBroadcast(context, REQ_DISMISS,
            Intent(context, ReminderActionReceiver::class.java).apply { this.action = ReminderActionReceiver.ACTION_DISMISS },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val channelId = if (isFollowUp) {
            ReminderChannels.followUpChannelId(prefs.soundUri)
        } else {
            ReminderChannels.morningChannelId(prefs.soundUri)
        }
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(if (isFollowUp) "Masih ada langkah kecil: ${firstPending.titleSnapshot}" else "Waktunya mulai: ${firstPending.titleSnapshot}")
            .setContentText("Satu langkah kecil sudah cukup untuk mulai.")
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .addAction(0, "Tunda 10 menit", snoozePi)
            .addAction(0, "Abaikan", dismissPi)
        if (prefs.soundUri != null) builder.setSound(android.net.Uri.parse(prefs.soundUri))
        NotificationManagerCompat.from(context).notify(ReminderReceiver.NOTIFICATION_ID, builder.build())

        val sentAt = System.currentTimeMillis()
        dao.insert(ReminderEventEntity(
            id = UUID.randomUUID().toString(), idempotencyKey = triggerKey, localDate = todayKey,
            triggerType = triggerType, status = "SENT", scheduledAtEpochMillis = null, sentAtEpochMillis = sentAt,
        ))
        // Transition a previously BLOCKED trigger to SENT (insert is IGNORE for existing keys).
        dao.markStatus(triggerKey, "SENT", sentAt)
        if (!isFollowUp) {
            dao.insert(ReminderEventEntity(
                id = UUID.randomUUID().toString(), idempotencyKey = initialKey, localDate = todayKey,
                triggerType = "INITIAL", status = "SENT", scheduledAtEpochMillis = null, sentAtEpochMillis = sentAt,
            ))
            dao.markStatus(initialKey, "SENT", sentAt)
            if (isSnoozeFire) container.userPreferencesRepository.setSnoozeUntil(0L)
        }
        if (prefs.followUpsEnabled && (followUpsSent + (if (isFollowUp) 1 else 0)) < 2) {
            ReminderScheduler.scheduleFollowUp(context, System.currentTimeMillis() + 15 * 60 * 1000L)
        } else {
            ReminderScheduler.cancelFollowUp(context)
        }
        ReminderScheduler.scheduleMorning(context, prefs.wakeWindow, prefs.remindersEnabled)
    }

    private const val REQ_OPEN = 1001
    private const val REQ_SNOOZE = 1002
    private const val REQ_DISMISS = 1003
}
