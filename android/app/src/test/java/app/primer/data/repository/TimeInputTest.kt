package app.primer.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeInputTest {
    @Test
    fun normalize_acceptsValidAndPads() {
        assertEquals("05:07", normalizeLocalTimeInput("5:7"))
        assertEquals("23:59", normalizeLocalTimeInput("23:59"))
    }

    @Test
    fun normalize_rejectsInvalid() {
        assertNull(normalizeLocalTimeInput("24:00"))
        assertNull(normalizeLocalTimeInput("aa:bb"))
        assertNull(normalizeLocalTimeInput("7-30"))
        assertNull(normalizeLocalTimeInput(""))
    }

    @Test
    fun isValid_matchesNormalize() {
        assertTrue(isValidLocalTimeInput("07:30"))
        assertFalse(isValidLocalTimeInput("99:10"))
    }
}
