package app.primer.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build

object ReminderChannels {
    const val MORNING_ID = "primer_morning_reminder"
    const val FOLLOW_UP_ID = "primer_follow_up_reminder"

    fun ensureCreated(context: Context, soundUri: String? = null) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val sound = soundUri?.let { Uri.parse(it) }
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        if (nm.getNotificationChannel(MORNING_ID) == null) {
            val morning = NotificationChannel(MORNING_ID, "Morning reminder", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Pengingat aksi pertama sesuai wake window."
                if (sound != null) setSound(sound, attrs)
            }
            nm.createNotificationChannel(morning)
        }
        if (nm.getNotificationChannel(FOLLOW_UP_ID) == null) {
            val followUp = NotificationChannel(FOLLOW_UP_ID, "Follow-up reminder", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Pengingat lanjutan terbatas (opsional)."
                if (sound != null) setSound(sound, attrs)
            }
            nm.createNotificationChannel(followUp)
        }
    }

    fun recreateForSound(context: Context, soundUri: String?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.deleteNotificationChannel(MORNING_ID)
        nm.deleteNotificationChannel(FOLLOW_UP_ID)
        ensureCreated(context, soundUri)
    }
}
