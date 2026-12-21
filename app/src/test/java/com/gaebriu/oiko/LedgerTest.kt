package com.gaebriu.oiko

import com.gaebriu.oiko.data.Balance
import com.gaebriu.oiko.data.Movement
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.money.CurrencyTotal
import com.gaebriu.oiko.money.Ledger
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class LedgerTest {
    private val day = LocalDate.of(2026, 12, 21)
    private fun move(type: MovementType, from: Long, amount: Long, to: Long? = null, toAmount: Long? = null) =
        Movement(type = type, balanceId = from, amount = amount, toBalanceId = to, toAmount = toAmount, date = day, createdAt = 0)
    private fun balance(id: Long, currency: String, position: Int, archived: Boolean = false) =
        Balance(id = id, name = "b$id", currency = currency, shape = "circle", position = position, archived = archived, createdAt = 0)

    @Test fun allFourTypes() {
        val values = Ledger.values(
            listOf(
                move(MovementType.ADJUST, 1, 10000), // initial value 100,00 €
                move(MovementType.IN, 1, 2550),
                move(MovementType.OUT, 1, 120),
                move(MovementType.ADJUST, 1, -30), // the wallet held 0,30 € less than the app said
                move(MovementType.TRANSFER, 1, 5000, to = 2, toAmount = 5400), // 50 € became 54 US$
                move(MovementType.ADJUST, 3, 12000), // 12 000 ¥
            ),
        )
        assertEquals(10000L + 2550 - 120 - 30 - 5000, values[1])
        assertEquals(5400L, values[2])
        assertEquals(12000L, values[3])
    }

    @Test fun emptyLedgerHasNoValues() {
        assertEquals(emptyMap<Long, Long>(), Ledger.values(emptyList()))
    }

    @Test fun totalsNeverMixCurrenciesAndFollowBalanceOrder() {
        val balances = listOf(
            balance(1, "USD", position = 2),
            balance(2, "EUR", position = 0),
            balance(3, "EUR", position = 1),
            balance(4, "JPY", position = 3, archived = true),
        )
        val values = mapOf(1L to 31200L, 2L to 124050L, 3L to 8620L, 4L to 12000L)
        assertEquals(
            listOf(CurrencyTotal("EUR", 132670L), CurrencyTotal("USD", 31200L)),
            Ledger.totals(balances, values),
        )
    }
}
