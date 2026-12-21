package com.gaebriu.oiko

import com.gaebriu.oiko.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyTest {
    @Test fun fractionDigitsFollowIso4217() {
        assertEquals(2, Money.fractionDigits("EUR"))
        assertEquals(0, Money.fractionDigits("JPY"))
        assertEquals(3, Money.fractionDigits("BHD"))
    }

    @Test fun parsesEuros() {
        assertEquals(124050L, Money.parseMinor("1240.50", 2))
        assertEquals(124050L, Money.parseMinor("1240.5", 2))
        assertEquals(124000L, Money.parseMinor("1240", 2))
        assertEquals(124000L, Money.parseMinor("1240.", 2))
        assertEquals(5L, Money.parseMinor("0.05", 2))
        assertEquals(123456789L, Money.parseMinor("1234567.89", 2))
    }

    @Test fun yenHasNoDecimals() {
        assertEquals(12000L, Money.parseMinor("12000", 0))
        assertNull(Money.parseMinor("12000.5", 0))
        assertNull(Money.parseMinor("12000.", 0))
    }

    @Test fun bahrainiDinarHasThreeDecimals() {
        assertEquals(1500L, Money.parseMinor("1.5", 3))
        assertEquals(1234L, Money.parseMinor("1.234", 3))
        assertNull(Money.parseMinor("1.2345", 3))
    }

    @Test fun rejectsBadInput() {
        assertNull(Money.parseMinor("", 2))
        assertNull(Money.parseMinor(".5", 2))
        assertNull(Money.parseMinor("1.2.3", 2))
        assertNull(Money.parseMinor("1,50", 2))
        assertNull(Money.parseMinor("-5", 2))
        assertNull(Money.parseMinor("1.234", 2))
        assertNull(Money.parseMinor("12a", 2))
    }

    @Test fun integerDigitLimit() {
        assertEquals(99999999999999L, Money.parseMinor("999999999999.99", 2))
        assertNull(Money.parseMinor("1000000000000", 2))
        // The largest amount in the currency with most decimals still fits a Long with room to sum.
        assertEquals(999999999999999L, Money.parseMinor("999999999999.999", 3))
    }

    @Test fun backToPlainText() {
        assertEquals("1240.50", Money.toPlain(124050, 2))
        assertEquals("0.05", Money.toPlain(5, 2))
        assertEquals("-3.20", Money.toPlain(-320, 2))
        assertEquals("-0.05", Money.toPlain(-5, 2))
        assertEquals("12000", Money.toPlain(12000, 0))
        assertEquals("1.500", Money.toPlain(1500, 3))
        for (minor in listOf(0L, 1L, 99L, 100L, 124050L, 99999999999999L)) {
            assertEquals(minor, Money.parseMinor(Money.toPlain(minor, 2), 2))
        }
    }

    @Test fun validatesCurrencyCodes() {
        assertTrue(Money.isValidCurrency("EUR"))
        assertTrue(Money.isValidCurrency("JPY"))
        assertFalse(Money.isValidCurrency("XYZ"))
        assertFalse(Money.isValidCurrency("eu"))
    }
}
