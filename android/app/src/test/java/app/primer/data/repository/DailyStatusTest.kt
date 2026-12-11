package app.primer.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class DailyStatusTest {
    @Test
    fun fromRaw_defaultsToPendingForUnknownValue() {
        assertEquals(DailyStatus.PENDING, DailyStatus.fromRaw("UNKNOWN"))
    }

    @Test
    fun fromRaw_parsesKnownValues() {
        assertEquals(DailyStatus.COMPLETED, DailyStatus.fromRaw("COMPLETED"))
        assertEquals(DailyStatus.IN_PROGRESS, DailyStatus.fromRaw("IN_PROGRESS"))
        assertEquals(DailyStatus.SKIPPED, DailyStatus.fromRaw("SKIPPED"))
    }
}
