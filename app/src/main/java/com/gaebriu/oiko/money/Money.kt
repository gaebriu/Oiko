package com.gaebriu.oiko.money

import java.util.Currency

/**
 * Money is always a Long in the currency's minor units (cents for EUR, yen for JPY, fils for BHD).
 * Nothing here touches Double or Float.
 */
object Money {
    /** Largest whole part the app accepts: 999 999 999 999. */
    const val MAX_INTEGER_DIGITS = 12

    // Not Currency.getInstance, because Android's makes up a currency for any three letters.
    private val currencies by lazy { Currency.getAvailableCurrencies().mapTo(HashSet()) { it.currencyCode } }

    fun isValidCurrency(code: String): Boolean = code in currencies

    /** Decimal places of an ISO 4217 code: EUR 2, JPY 0, BHD 3. Codes without a fixed number (XAU) get 0. */
    fun fractionDigits(currencyCode: String): Int =
        Currency.getInstance(currencyCode).defaultFractionDigits.coerceAtLeast(0)

    /**
     * Parses a plain amount ("1234", "1234.5", "0.05") into minor units, with '.' as the decimal
     * separator. Returns null when the text is not a valid amount for [fractionDigits] decimals.
     */
    fun parseMinor(text: String, fractionDigits: Int): Long? {
        val parts = text.split('.')
        if (parts.size > 2) return null
        val whole = parts[0]
        val fraction = parts.getOrElse(1) { "" }
        if (whole.isEmpty() || whole.length > MAX_INTEGER_DIGITS || !whole.all(Char::isDigit)) return null
        if (parts.size == 2 && (fractionDigits == 0 || fraction.length > fractionDigits)) return null
        if (!fraction.all(Char::isDigit)) return null
        return whole.toLong() * pow10(fractionDigits) + (fraction.padEnd(fractionDigits, '0').ifEmpty { "0" }).toLong()
    }

    /** Minor units back to a plain decimal string with '.' ("1234.50", "-3.20", "12000"). */
    fun toPlain(minor: Long, fractionDigits: Int): String {
        if (fractionDigits == 0) return minor.toString()
        val abs = minor.toString().removePrefix("-").padStart(fractionDigits + 1, '0')
        val sign = if (minor < 0) "-" else ""
        return sign + abs.dropLast(fractionDigits) + "." + abs.takeLast(fractionDigits)
    }

    /** The largest amount the keypad takes: 999 999 999 999,99 €. */
    fun largest(currencyCode: String): Long = pow10(MAX_INTEGER_DIGITS + fractionDigits(currencyCode)) - 1

    fun pow10(n: Int): Long {
        var r = 1L
        repeat(n) { r *= 10 }
        return r
    }
}
