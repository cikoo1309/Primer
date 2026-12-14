package app.primer.feature.insights

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class InsightsWeekKeyTest {
    @Test
    fun `first day of 2021 belongs to final ISO week of 2020`() {
        assertEquals("2020-W53", isoWeekKey(LocalDate.of(2021, 1, 1)))
    }

    @Test
    fun `first Monday of 2021 starts ISO week one of 2021`() {
        assertEquals("2021-W01", isoWeekKey(LocalDate.of(2021, 1, 4)))
    }

    @Test
    fun `dates in the same ISO week share a key`() {
        assertEquals(
            isoWeekKey(LocalDate.of(2021, 1, 1)),
            isoWeekKey(LocalDate.of(2021, 1, 3)),
        )
    }

    @Test
    fun `adjacent ISO weeks differ`() {
        assertNotEquals(
            isoWeekKey(LocalDate.of(2021, 1, 3)),
            isoWeekKey(LocalDate.of(2021, 1, 4)),
        )
    }
}
