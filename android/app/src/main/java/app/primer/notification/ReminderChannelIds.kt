package app.primer.notification

import java.security.MessageDigest

/**
 * Pure channel-id derivation, kept free of Android imports so it can be unit tested on the JVM.
 *
 * Android locks a notification channel's sound/importance after it is created, and re-creating a
 * deleted channel with the same id restores the old settings. To change the sound we therefore
 * derive a stable, bounded channel id from the selected sound URI.
 */
object ReminderChannelIds {
    const val MORNING = "primer_morning_reminder"
    const val FOLLOW_UP = "primer_follow_up_reminder"

    private const val SOUND_SUFFIX = ".snd_"
    private const val HASH_HEX_CHARS = 12

    fun morning(soundUri: String?): String = id(MORNING, soundUri)

    fun followUp(soundUri: String?): String = id(FOLLOW_UP, soundUri)

    fun id(base: String, soundUri: String?): String {
        if (soundUri.isNullOrBlank()) return base
        return "$base$SOUND_SUFFIX${shortHash(soundUri)}"
    }

    fun isDefault(channelId: String): Boolean = channelId == MORNING || channelId == FOLLOW_UP

    internal fun shortHash(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        val hex = StringBuilder(HASH_HEX_CHARS)
        for (i in 0 until HASH_HEX_CHARS / 2) {
            hex.append("%02x".format(digest[i].toInt() and 0xFF))
        }
        return hex.toString()
    }
}
