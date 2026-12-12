package app.primer.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object ReminderChannels {
    const val MORNING_ID = "primer_morning_reminder"
    const val FOLLOW_UP_ID = "primer_follow_up_reminder"

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val morning = NotificationChannel(
            MORNING_ID,
            "Morning reminder",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = "Pengingat aksi pertama sesuai wake window." }
        val followUp = NotificationChannel(
            FOLLOW_UP_ID,
            "Follow-up reminder",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = "Pengingat lanjutan terbatas (opsional)." }
        nm.createNotificationChannel(morning)
        nm.createNotificationChannel(followUp)
    }
}
