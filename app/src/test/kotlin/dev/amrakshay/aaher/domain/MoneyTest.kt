package dev.amrakshay.aaher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun `groups in the Indian style, not thousands`() {
        assertEquals("500", Money.groupIndian(500))
        assertEquals("5,100", Money.groupIndian(5_100))
        assertEquals("86,500", Money.groupIndian(86_500))
        assertEquals("4,86,500", Money.groupIndian(486_500))
        assertEquals("11,42,600", Money.groupIndian(1_142_600))
        assertEquals("1,00,00,000", Money.groupIndian(10_000_000))
    }

    @Test
    fun `formats whole rupees without trailing paise`() {
        assertEquals("₹ 5,100", Money.format(510_000))
        assertEquals("₹ 4,86,500", Money.format(48_650_000))
    }

    @Test
    fun `shows paise only when there are some`() {
        assertEquals("₹ 5,100.50", Money.format(510_050))
        assertEquals("₹ 0.01", Money.format(1))
    }

    @Test
    fun `parses what people actually type`() {
        assertEquals(510_000L, Money.parse("5100"))
        assertEquals(510_000L, Money.parse("5,100"))
        assertEquals(510_000L, Money.parse(" ₹5100 "))
        assertEquals(510_050L, Money.parse("5100.50"))
        // "5100.5" is fifty paise, not five.
        assertEquals(510_050L, Money.parse("5100.5"))
        assertEquals(0L, Money.parse("0"))
    }

    @Test
    fun `refuses what it cannot read rather than guessing zero`() {
        // A silent zero here would quietly understate the total, which is the
        // one number this app exists to get right.
        assertNull(Money.parse(""))
        assertNull(Money.parse("   "))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("51-00"))
        assertNull(Money.parse("5100.505"))
        assertNull(Money.parse("1.2.3"))
    }

    @Test
    fun `survives a wedding-sized total`() {
        // Twenty lakh in paise, well inside Long.
        assertEquals("₹ 20,00,000", Money.format(200_000_000L))
    }
}
