package dev.amrakshay.aaher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayNumberTest {

    @Test
    fun `display number joins prefix and serial`() {
        assertEquals("W-128", displayNumber("W", 128))
        assertEquals("H-1", displayNumber("H", 1))
    }

    @Test
    fun `serial is not padded`() {
        // The operator writes what is on screen. Padding would mean "H-007" on
        // screen and "H-7" in the export, which is the sort of mismatch that
        // makes a missing envelope hard to trace.
        assertEquals("H-7", displayNumber("H", 7))
    }

    @Test
    fun `prefixes are one or two alphanumeric characters`() {
        assertTrue(isValidPrefix("H"))
        assertTrue(isValidPrefix("HA"))
        assertTrue(isValidPrefix("1"))
        assertFalse(isValidPrefix(""))
        assertFalse(isValidPrefix("HAL"))
        assertFalse(isValidPrefix("H-"))
        assertFalse(isValidPrefix("H "))
    }
}
