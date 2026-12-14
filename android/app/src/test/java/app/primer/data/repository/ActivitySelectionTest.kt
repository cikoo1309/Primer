package app.primer.data.repository

import app.primer.data.local.entity.DailyActivityEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ActivitySelectionTest {
    private fun activity(
        id: String,
        position: Int,
        status: DailyStatus = DailyStatus.PENDING,
        first: Boolean = false,
    ) = DailyActivityEntity(
        id = id,
        intentionId = "intent",
        routineStepId = null,
        scheduledLocalDate = "2026-12-13",
        titleSnapshot = id,
        status = status.name,
        position = position,
        isFirstAction = first,
        scheduledLocalTime = null,
        durationMinutes = null,
        createdAtEpochMillis = 0L,
        completedAtEpochMillis = null,
    )

    @Test
    fun `designated first action wins over position order`() {
        val list = listOf(activity("a", 0), activity("b", 1, first = true), activity("c", 2))
        assertEquals("b", nextActionableActivity(list)?.id)
    }

    @Test
    fun `falls back to first actionable when designated action is completed`() {
        val list = listOf(
            activity("a", 0, DailyStatus.COMPLETED),
            activity("b", 1, first = true, status = DailyStatus.COMPLETED),
            activity("c", 2),
        )
        assertEquals("c", nextActionableActivity(list)?.id)
    }

    @Test
    fun `in progress counts as actionable`() {
        val list = listOf(activity("a", 0, DailyStatus.IN_PROGRESS))
        assertEquals("a", nextActionableActivity(list)?.id)
    }

    @Test
    fun `skipped is not actionable`() {
        val list = listOf(activity("a", 0, DailyStatus.SKIPPED), activity("b", 1))
        assertEquals("b", nextActionableActivity(list)?.id)
    }

    @Test
    fun `empty list yields null`() {
        assertNull(nextActionableActivity(emptyList()))
    }

    @Test
    fun `all completed yields null`() {
        val list = listOf(
            activity("a", 0, DailyStatus.COMPLETED),
            activity("b", 1, DailyStatus.SKIPPED),
        )
        assertNull(nextActionableActivity(list))
    }
}
