package com.gaebriu.oiko

import android.icu.util.ULocale
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gaebriu.oiko.money.AmountInput
import com.gaebriu.oiko.money.MoneyFormat
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal

/** ICU only runs on the device, so the screen format is checked here. Spaces are normalised. */
@RunWith(AndroidJUnit4::class)
class MoneyFormatTest {
    private val pt = ULocale("pt", "PT")
    private val en = ULocale("en", "US")
    private fun f(minor: Long, currency: String, locale: ULocale) =
        MoneyFormat.format(minor, currency, locale).replace('\u00A0', ' ').replace('\u202F', ' ')

    @Test fun portuguese() {
        assertEquals("1240,50 €", f(124050, "EUR", pt))
        assertEquals("12 000,00 €", f(1200000, "EUR", pt))
        assertEquals("1 234 567,89 €", f(123456789, "EUR", pt))
        assertEquals("312,00 US$", f(31200, "USD", pt))
        assertEquals("12 000 JP¥", f(12000, "JPY", pt))
        assertEquals("\u22123,20 €", f(-320, "EUR", pt))
        assertEquals("+3,20 €", MoneyFormat.format(320, "EUR", pt, signed = true).replace('\u00A0', ' ').replace('\u202F', ' '))
    }

    @Test fun shortDropsOnlyEmptyDecimals() {
        fun s(minor: Long, currency: String, locale: ULocale) =
            MoneyFormat.format(minor, currency, locale, short = true).replace('\u00A0', ' ').replace('\u202F', ' ')
        assertEquals("1200 €", s(120000, "EUR", pt))
        assertEquals("1200,50 €", s(120050, "EUR", pt))
        assertEquals("€1,200", s(120000, "EUR", en))
        assertEquals("12 000 JP¥", s(12000, "JPY", pt))
    }

    @Test fun percent() {
        assertEquals("72%", MoneyFormat.percent(72, pt).replace('\u00A0', ' '))
        assertEquals("72%", MoneyFormat.percent(72, en))
    }

    @Test fun typing() {
        fun t(text: String, digits: Int, currency: String) =
            MoneyFormat.typing(AmountInput(text, digits), currency, pt).replace('\u00A0', ' ').replace('\u202F', ' ')
        assertEquals("0 €", t("", 2, "EUR"))
        assertEquals("12, €", t("12.", 2, "EUR"))
        assertEquals("12,5 €", t("12.5", 2, "EUR"))
        assertEquals("1234 JP¥", t("1234", 0, "JPY"))
    }

    @Test fun rate() {
        assertEquals("1 € = 1,08 US$", MoneyFormat.rate(BigDecimal("1.08"), "EUR", "USD", pt).replace('\u00A0', ' ').replace('\u202F', ' '))
    }

    @Test fun english() {
        assertEquals("€1,240.50", f(124050, "EUR", en))
        assertEquals("¥12,000", f(12000, "JPY", en))
        assertEquals("BHD 1.500", f(1500, "BHD", en))
    }
}
