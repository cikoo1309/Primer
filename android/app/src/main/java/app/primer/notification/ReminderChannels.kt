package app.primer.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationManagerCompat

object ReminderChannels {
    const val MORNING_ID = ReminderChannelIds.MORNING
    const val FOLLOW_UP_ID = ReminderChannelIds.FOLLOW_UP

    fun morningChannelId(soundUri: String?): String = ReminderChannelIds.morning(soundUri)

    fun followUpChannelId(soundUri: String?): String = ReminderChannelIds.followUp(soundUri)

    fun ensureCreated(context: Context, soundUri: String? = null) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        createChannel(
            nm,
            morningChannelId(soundUri),
            "Morning reminder",
            "Pengingat aksi pertama sesuai wake window.",
            soundUri,
        )
        createChannel(
            nm,
            followUpChannelId(soundUri),
            "Follow-up reminder",
            "Pengingat lanjutan terbatas (opsional).",
            soundUri,
        )
    }

    /**
     * Applies a new sound selection.
     *
     * A channel's sound cannot be changed after creation, so a new sound gets its own stable
     * channel id. The channel previously created for the old custom sound is removed so the total
     * number of channels stays bounded (at most the two defaults plus the active custom pair).
     * Default (user/system) channels are never deleted, respecting user-controlled settings.
     */
    fun updateForSound(context: Context, previousSoundUri: String?, newSoundUri: String?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (previousSoundUri != null && previousSoundUri != newSoundUri) {
            deleteIfCustom(nm, morningChannelId(previousSoundUri))
            deleteIfCustom(nm, followUpChannelId(previousSoundUri))
        }
        ensureCreated(context, newSoundUri)
    }

    /** Reads back the sound actually registered on a channel, for verification/debugging. */
    fun readSound(context: Context, channelId: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val nm = context.getSystemService(NotificationManager::class.java) ?: return null
        return nm.getNotificationChannel(channelId)?.sound
    }

    fun areNotificationsAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun createChannel(
        nm: NotificationManager,
        id: String,
        name: String,
        description: String,
        soundUri: String?,
    ) {
        if (nm.getNotificationChannel(id) != null) return
        val channel = NotificationChannel(id, name, NotificationManager.IMPORTANCE_DEFAULT).apply {
            this.description = description
            val sound = soundUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
            if (sound != null) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                setSound(sound, attrs)
            }
        }
        nm.createNotificationChannel(channel)
    }

    private fun deleteIfCustom(nm: NotificationManager, channelId: String) {
        if (ReminderChannelIds.isDefault(channelId)) return
        runCatching { nm.deleteNotificationChannel(channelId) }
    }
}
