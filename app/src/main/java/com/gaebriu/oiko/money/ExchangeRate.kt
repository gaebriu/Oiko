package com.gaebriu.oiko.money

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

object ExchangeRate {
    /**
     * How much one unit of the sent currency bought of the received one, to 4 significant digits:
     * 50,00 € sent and 54,00 US$ received gives 1.08. Null while either side is still zero.
     */
    fun of(sentMinor: Long, sentDigits: Int, receivedMinor: Long, receivedDigits: Int): BigDecimal? {
        if (sentMinor <= 0 || receivedMinor <= 0) return null
        val sent = BigDecimal.valueOf(sentMinor, sentDigits)
        val received = BigDecimal.valueOf(receivedMinor, receivedDigits)
        return received.divide(sent, MathContext(4, RoundingMode.HALF_EVEN)).stripTrailingZeros()
    }
}
