package dev.amrakshay.aaher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountEntryTest {

    @Test
    fun `digits accumulate in rupees and convert to paise`() {
        var d = ""
        "11000".forEach { d = AmountEntry.push(d, it) }

        assertEquals("11000", d)
        assertEquals(11_000L * 100, AmountEntry.toPaise(d))
    }

    @Test
    fun `nothing typed stays pending rather than becoming zero`() {
        // An envelope nobody has opened is not an envelope containing nothing,
        // and the difference shows up in the total.
        assertNull(AmountEntry.toPaise(""))
    }

    @Test
    fun `a leading zero is ignored`() {
        assertEquals("", AmountEntry.push("", '0'))
        assertEquals("5", AmountEntry.push(AmountEntry.push("", '0'), '5'))
        assertEquals("50", AmountEntry.push("5", '0'))
    }

    @Test
    fun `the length is capped`() {
        val long = (1..20).fold("") { acc, _ -> AmountEntry.push(acc, '9') }
        assertEquals(AmountEntry.MAX_DIGITS, long.length)
    }

    @Test
    fun `backspace removes one digit and stops at empty`() {
        assertEquals("110", AmountEntry.backspace("1100"))
        assertEquals("", AmountEntry.backspace(""))
    }

    @Test
    fun `non digits are refused`() {
        assertEquals("51", AmountEntry.push("51", '.'))
        assertEquals("51", AmountEntry.push("51", 'x'))
    }

    @Test
    fun `an existing amount opens in the field`() {
        assertEquals("5100", AmountEntry.fromPaise(510_000L))
        assertEquals("", AmountEntry.fromPaise(null))
    }

    @Test
    fun `the display groups the Indian way`() {
        assertEquals("0", AmountEntry.display(""))
        assertEquals("11,000", AmountEntry.display("11000"))
        assertEquals("4,86,500", AmountEntry.display("486500"))
    }
}
