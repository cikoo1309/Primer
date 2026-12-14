package app.primer.feature.insights

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InsightsSummaryTest {
    @Test
    fun `empty window has no rate`() {
        assertNull(InsightsSummary.completionRatePercent(0, 0))
    }

    @Test
    fun `nothing completed yields zero`() {
        assertEquals(0, InsightsSummary.completionRatePercent(0, 5))
    }

    @Test
    fun `half completed rounds to fifty`() {
        assertEquals(50, InsightsSummary.completionRatePercent(5, 10))
    }

    @Test
    fun `rounds to nearest integer percent`() {
        assertEquals(75, InsightsSummary.completionRatePercent(3, 4))
        assertEquals(67, InsightsSummary.completionRatePercent(2, 3))
    }

    @Test
    fun `all completed is one hundred`() {
        assertEquals(100, InsightsSummary.completionRatePercent(4, 4))
    }

    @Test
    fun `clamps inconsistent completed greater than total`() {
        assertEquals(100, InsightsSummary.completionRatePercent(9, 4))
    }
}
