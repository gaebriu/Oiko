package com.gaebriu.oiko.money

/**
 * What the keypad has typed so far, as plain text with '.' as the decimal point ("12.5", "0.", "").
 * Every key returns the next state, or null when the key is refused (the caller then shakes and
 * plays the REJECT haptic).
 */
data class AmountInput(val text: String = "", val fractionDigits: Int) {
    val hasDecimal: Boolean get() = '.' in text
    val typedFractionDigits: Int get() = if (hasDecimal) text.substringAfter('.').length else 0
    val minor: Long get() = if (text.isEmpty()) 0 else Money.parseMinor(text, fractionDigits) ?: 0

    fun digit(d: Char): AmountInput? {
        require(d in '0'..'9')
        return when {
            hasDecimal -> if (typedFractionDigits >= fractionDigits) null else copy(text = text + d)
            text == "0" -> if (d == '0') null else copy(text = d.toString())
            text.length >= Money.MAX_INTEGER_DIGITS -> null
            else -> copy(text = text + d)
        }
    }

    fun decimal(): AmountInput? = when {
        fractionDigits == 0 || hasDecimal -> null
        text.isEmpty() -> copy(text = "0.")
        else -> copy(text = "$text.")
    }

    fun backspace(): AmountInput? = if (text.isEmpty()) null else copy(text = text.dropLast(1).let { if (it == "0") "" else it })

    fun clear(): AmountInput = copy(text = "")

    /** Keeps what was typed when the currency changes, dropping decimals the new one does not have. */
    fun withFractionDigits(digits: Int): AmountInput {
        if (!hasDecimal) return copy(fractionDigits = digits)
        val whole = text.substringBefore('.')
        val kept = if (digits == 0) whole else "$whole." + text.substringAfter('.').take(digits)
        return AmountInput(if (kept == "0") "" else kept, digits)
    }

    companion object {
        /** Starts from an amount already stored. The keypad has no minus key, so negatives start empty. */
        fun of(minor: Long, fractionDigits: Int): AmountInput =
            AmountInput(if (minor <= 0) "" else Money.toPlain(minor, fractionDigits), fractionDigits)
    }
}
