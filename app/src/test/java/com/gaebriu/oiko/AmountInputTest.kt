package com.gaebriu.oiko

import com.gaebriu.oiko.money.AmountInput
import com.gaebriu.oiko.money.ExchangeRate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class AmountInputTest {
    private fun type(keys: String, digits: Int = 2): AmountInput? {
        var s: AmountInput? = AmountInput(fractionDigits = digits)
        for (k in keys) s = when (k) {
            '.' -> s?.decimal()
            '<' -> s?.backspace()
            else -> s?.digit(k)
        }
        return s
    }

    @Test fun typesEuros() {
        assertEquals("12.5", type("12.5")?.text)
        assertEquals(1250L, type("12.5")?.minor)
        assertEquals(1250L, type("12.50")?.minor)
        assertEquals(1200L, type("12.")?.minor)
        assertEquals(1, type("12.5")?.typedFractionDigits)
    }

    @Test fun leadingZero() {
        assertEquals("5", type("05")?.text)
        assertEquals("0.", type("0.")?.text)
        assertEquals("0.", type(".")?.text)
        assertEquals("0.05", type("0.05")?.text)
        assertNull(type("00"))
    }

    @Test fun refusesWhatTheCurrencyCannotHold() {
        assertNull(type("12.345"))
        assertNull(type("1.2.3"))
        assertNull(type("12.", digits = 0))
        assertEquals("1.234", type("1.234", digits = 3)?.text)
        assertNull(type("1.2345", digits = 3))
    }

    @Test fun twelveIntegerDigits() {
        assertEquals("999999999999", type("999999999999")?.text)
        assertNull(type("9999999999999"))
        assertEquals(99999999999999L, type("999999999999.99")?.minor)
    }

    @Test fun backspaceAndClear() {
        assertEquals("12.", type("12.5<")?.text)
        assertEquals("", type("0.<")?.text)
        assertEquals("", type("5<")?.text)
        assertNull(type("<"))
        assertEquals("", type("123")?.clear()?.text)
    }

    @Test fun startsFromStoredAmount() {
        assertEquals("86.20", AmountInput.of(8620, 2).text)
        assertEquals(8620L, AmountInput.of(8620, 2).minor)
        assertEquals("12000", AmountInput.of(12000, 0).text)
        assertEquals("", AmountInput.of(0, 2).text)
        assertEquals("", AmountInput.of(-320, 2).text)
        assertNull(AmountInput.of(8620, 2).digit('1'))
    }

    @Test fun changingCurrencyKeepsWhatFits() {
        val typed = AmountInput("20.55", 2)
        assertEquals(AmountInput("20.55", 2), typed.withFractionDigits(2))
        assertEquals(AmountInput("20.5", 1), typed.withFractionDigits(1))
        assertEquals(AmountInput("20", 0), typed.withFractionDigits(0))
        assertEquals(AmountInput("", 0), AmountInput("0.5", 2).withFractionDigits(0))
        assertEquals(AmountInput("20.", 2), AmountInput("20.", 3).withFractionDigits(2))
        assertEquals(AmountInput("1500", 2), AmountInput("1500", 0).withFractionDigits(2))
        assertEquals(20550L, typed.withFractionDigits(3).minor)
    }

    @Test fun exchangeRate() {
        assertEquals(BigDecimal("1.08"), ExchangeRate.of(5000, 2, 5400, 2))
        assertEquals(BigDecimal("1.6E+2"), ExchangeRate.of(5000, 2, 8000, 0))
        assertEquals(BigDecimal("2.433"), ExchangeRate.of(1500, 3, 365, 2))
        assertEquals(BigDecimal("0.9259"), ExchangeRate.of(5400, 2, 5000, 2))
        assertNull(ExchangeRate.of(0, 2, 5400, 2))
        assertNull(ExchangeRate.of(5000, 2, 0, 2))
    }
}
