package com.gaebriu.oiko.money

import com.gaebriu.oiko.data.Balance
import com.gaebriu.oiko.data.Movement
import com.gaebriu.oiko.data.MovementType

/** Totals of one currency, never mixed with another. */
data class CurrencyTotal(val currency: String, val minor: Long)

object Ledger {
    /**
     * Value of every balance, in its own minor units.
     * shortcut: sums every movement in memory; fine for a personal ledger (tens of thousands of rows),
     * move to a SQL SUM if it ever gets slow.
     */
    fun values(movements: List<Movement>): Map<Long, Long> {
        val values = HashMap<Long, Long>()
        fun add(id: Long, delta: Long) { values[id] = Math.addExact(values[id] ?: 0L, delta) }
        for (m in movements) when (m.type) {
            MovementType.IN -> add(m.balanceId, m.amount)
            MovementType.OUT -> add(m.balanceId, -m.amount)
            MovementType.ADJUST -> add(m.balanceId, m.amount)
            MovementType.TRANSFER -> {
                add(m.balanceId, -m.amount)
                add(requireNotNull(m.toBalanceId), requireNotNull(m.toAmount))
            }
        }
        return values
    }

    /**
     * One total per currency, in the order the currencies first appear in the user's balance order.
     * Archived balances are left out.
     */
    fun totals(balances: List<Balance>, values: Map<Long, Long>): List<CurrencyTotal> =
        balances.filterNot { it.archived }
            .sortedBy { it.position }
            .groupBy { it.currency }
            .map { (currency, list) -> CurrencyTotal(currency, list.sumOf { values[it.id] ?: 0L }) }
}
