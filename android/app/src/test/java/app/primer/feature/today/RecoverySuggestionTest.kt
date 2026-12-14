package app.primer.feature.today

import app.primer.data.local.entity.DailyActivityEntity
import app.primer.data.repository.DailyStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecoverySuggestionTest {
    private val wakeWindowEnd = 9 * 60

    private fun activity(
        id: String,
        position: Int,
        status: DailyStatus = DailyStatus.PENDING,
        first: Boolean = false,
        time: String? = null,
    ) = DailyActivityEntity(
        id = id,
        intentionId = "intent",
        routineStepId = null,
        scheduledLocalDate = "2026-12-14",
        titleSnapshot = id,
        status = status.name,
        position = position,
        isFirstAction = first,
        scheduledLocalTime = time,
        durationMinutes = null,
        createdAtEpochMillis = 0L,
        completedAtEpochMillis = null,
    )

    @Test
    fun `no activities yields no prompt`() {
        assertNull(recoverySuggestion(emptyList(), nowMinutesOfDay = 12 * 60, fallbackThresholdMinutesOfDay = wakeWindowEnd))
    }

    @Test
    fun `before threshold yields no prompt`() {
        val list = listOf(activity("a", 0))
        assertNull(recoverySuggestion(list, nowMinutesOfDay = 8 * 60, fallbackThresholdMinutesOfDay = wakeWindowEnd))
    }

    @Test
    fun `after fallback threshold suggests designated first action`() {
        val list = listOf(activity("a", 0), activity("b", 1, first = true), activity("c", 2))
        assertEquals("b", recoverySuggestion(list, nowMinutesOfDay = 10 * 60, fallbackThresholdMinutesOfDay = wakeWindowEnd)?.id)
    }

    @Test
    fun `latest scheduled time overrides fallback threshold`() {
        val list = listOf(activity("a", 0, time = "18:00"))
        assertNull(recoverySuggestion(list, nowMinutesOfDay = 12 * 60, fallbackThresholdMinutesOfDay = wakeWindowEnd))
        assertEquals(
            "a",
            recoverySuggestion(list, nowMinutesOfDay = 18 * 60, fallbackThresholdMinutesOfDay = wakeWindowEnd)?.id,
        )
    }

    @Test
    fun `completing any activity suppresses the prompt`() {
        val list = listOf(activity("a", 0, DailyStatus.COMPLETED), activity("b", 1))
        assertNull(recoverySuggestion(list, nowMinutesOfDay = 23 * 60, fallbackThresholdMinutesOfDay = wakeWindowEnd))
    }

    @Test
    fun `in progress suppresses the prompt`() {
        val list = listOf(activity("a", 0, DailyStatus.IN_PROGRESS), activity("b", 1))
        assertNull(recoverySuggestion(list, nowMinutesOfDay = 23 * 60, fallbackThresholdMinutesOfDay = wakeWindowEnd))
    }

    @Test
    fun `all skipped yields no actionable activity`() {
        val list = listOf(activity("a", 0, DailyStatus.SKIPPED), activity("b", 1, DailyStatus.SKIPPED))
        assertNull(recoverySuggestion(list, nowMinutesOfDay = 23 * 60, fallbackThresholdMinutesOfDay = wakeWindowEnd))
    }

    @Test
    fun `invalid scheduled time falls back to threshold`() {
        val list = listOf(activity("a", 0, time = "not-a-time"))
        assertEquals(
            "a",
            recoverySuggestion(list, nowMinutesOfDay = wakeWindowEnd, fallbackThresholdMinutesOfDay = wakeWindowEnd)?.id,
        )
    }
}
