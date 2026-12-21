package com.gaebriu.oiko.money

import android.icu.number.LocalizedNumberFormatter
import android.icu.number.NumberFormatter
import android.icu.number.NumberFormatter.DecimalSeparatorDisplay
import android.icu.number.NumberFormatter.SignDisplay
import android.icu.number.Precision
import android.icu.util.Currency
import android.icu.util.ULocale
import java.math.BigDecimal

/** Currency text for the screen and for TalkBack, always from ICU and the app's locale. */
object MoneyFormat {
    private val cache = HashMap<String, LocalizedNumberFormatter>()

    private fun cached(key: String, build: () -> LocalizedNumberFormatter) = synchronized(cache) { cache.getOrPut(key, build) }

    private fun base(currency: String, locale: ULocale) = NumberFormatter.withLocale(locale).unit(Currency.getInstance(currency))

    private fun decimal(minor: Long, currency: String) = BigDecimal.valueOf(minor, Money.fractionDigits(currency))

    /** "1240,50 €" in pt-PT, "€1,240.50" in English; [signed] adds "+" to positive amounts. Negatives use a true minus sign (−). */
    fun format(minor: Long, currency: String, locale: ULocale = ULocale.getDefault(), signed: Boolean = false): String =
        cached("f|$currency|$locale|$signed") {
            base(currency, locale)
                .precision(Precision.fixedFraction(Money.fractionDigits(currency)))
                .sign(if (signed) SignDisplay.EXCEPT_ZERO else SignDisplay.AUTO)
        }.format(decimal(minor, currency)).toString().replace('-', '\u2212')

    /** "1240,50 euros": what TalkBack reads. */
    fun spoken(minor: Long, currency: String, locale: ULocale = ULocale.getDefault()): String =
        cached("s|$currency|$locale") {
            base(currency, locale)
                .precision(Precision.fixedFraction(Money.fractionDigits(currency)))
                .unitWidth(NumberFormatter.UnitWidth.FULL_NAME)
        }.format(decimal(minor, currency)).toString()

    /** The keypad's amount as typed so far: "12, €" right after the decimal key, then "12,5 €". */
    fun typing(input: AmountInput, currency: String, locale: ULocale = ULocale.getDefault()): String =
        cached("t|$currency|$locale|${input.typedFractionDigits}|${input.hasDecimal}") {
            base(currency, locale)
                .precision(Precision.fixedFraction(input.typedFractionDigits))
                .decimal(if (input.hasDecimal) DecimalSeparatorDisplay.ALWAYS else DecimalSeparatorDisplay.AUTO)
        }.format(BigDecimal(input.text.removeSuffix(".").ifEmpty { "0" })).toString()

    /** "1 € = 1,08 US$". */
    fun rate(rate: BigDecimal, from: String, to: String, locale: ULocale = ULocale.getDefault()): String {
        val one = cached("r1|$from|$locale") { base(from, locale).precision(Precision.integer()) }.format(1).toString()
        val other = cached("r|$to|$locale") { base(to, locale).precision(Precision.minMaxFraction(0, 6)) }.format(rate).toString()
        return "$one = $other"
    }
}
