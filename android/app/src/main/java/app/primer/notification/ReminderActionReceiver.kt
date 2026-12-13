package app.primer.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import app.primer.PrimerApplication
import app.primer.data.local.entity.ReminderEventEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

class ReminderActionReceiver : BroadcastReceiver() {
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
        val app = context.applicationContext as PrimerApplication
        val container = app.container
        val today = LocalDate.now().toString()
        when (intent.action) {
            ACTION_SNOOZE -> {
                val snoozeUntil = System.currentTimeMillis() + 10 * 60 * 1000L
                container.userPreferencesRepository.setSnoozeUntil(snoozeUntil)
                ReminderScheduler.cancelSnooze(context)
                ReminderScheduler.cancelFollowUp(context)
                ReminderScheduler.scheduleSnooze(context, snoozeUntil)
                container.database.reminderDao().insert(
                    ReminderEventEntity(
                        id = UUID.randomUUID().toString(),
                        idempotencyKey = "snooze-$today-${snoozeUntil / 60000}",
                        localDate = today,
                        triggerType = "SNOOZE",
                        status = "SCHEDULED",
                        scheduledAtEpochMillis = snoozeUntil,
                        sentAtEpochMillis = null,
                    ),
                )
                NotificationManagerCompat.from(context).cancel(ReminderReceiver.NOTIFICATION_ID)
            }
            ACTION_DISMISS -> {
                container.userPreferencesRepository.setSnoozeUntil(0L)
                ReminderScheduler.cancelSnooze(context)
                ReminderScheduler.cancelFollowUp(context)
                container.database.reminderDao().insert(
                    ReminderEventEntity(
                        id = UUID.randomUUID().toString(),
                        idempotencyKey = "dismiss-$today-${System.currentTimeMillis() / 60000}",
                        localDate = today,
                        triggerType = "DISMISS",
                        status = "DISMISSED",
                        scheduledAtEpochMillis = null,
                        sentAtEpochMillis = System.currentTimeMillis(),
                    ),
                )
                NotificationManagerCompat.from(context).cancel(ReminderReceiver.NOTIFICATION_ID)
            }
        }
    }

    companion object {
        const val ACTION_SNOOZE = "app.primer.action.SNOOZE"
        const val ACTION_DISMISS = "app.primer.action.DISMISS"
    }
}
