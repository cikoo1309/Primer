package app.primer.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderChannelIdsTest {
    @Test
    fun nullOrBlankSoundUsesStableDefaultChannel() {
        assertEquals(ReminderChannelIds.MORNING, ReminderChannelIds.morning(null))
        assertEquals(ReminderChannelIds.FOLLOW_UP, ReminderChannelIds.followUp(""))
        assertTrue(ReminderChannelIds.isDefault(ReminderChannelIds.morning(null)))
    }

    @Test
    fun sameSoundUriProducesSameChannelId() {
        val uri = "content://media/internal/audio/media/42"
        assertEquals(ReminderChannelIds.morning(uri), ReminderChannelIds.morning(uri))
        assertEquals(ReminderChannelIds.followUp(uri), ReminderChannelIds.followUp(uri))
    }

    @Test
    fun differentSoundUrisProduceDifferentChannelIds() {
        val a = ReminderChannelIds.morning("content://media/internal/audio/media/1")
        val b = ReminderChannelIds.morning("content://media/internal/audio/media/2")
        assertNotEquals(a, b)
    }

    @Test
    fun morningAndFollowUpStayDistinctForSameSound() {
        val uri = "content://media/internal/audio/media/42"
        assertNotEquals(ReminderChannelIds.morning(uri), ReminderChannelIds.followUp(uri))
    }

    @Test
    fun customChannelIdsAreBoundedAndNotDefault() {
        val id = ReminderChannelIds.morning("content://media/internal/audio/media/42")
        assertTrue(id.startsWith(ReminderChannelIds.MORNING))
        assertEquals(ReminderChannelIds.MORNING.length + ".snd_".length + 12, id.length)
        assertTrue(!ReminderChannelIds.isDefault(id))
    }
}
