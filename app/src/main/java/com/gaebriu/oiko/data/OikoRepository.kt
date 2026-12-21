package com.gaebriu.oiko.data

import com.gaebriu.oiko.money.CurrencyTotal
import com.gaebriu.oiko.money.Ledger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

/** A balance with its current value, in its own minor units. */
data class BalanceWithValue(val balance: Balance, val value: Long)

data class Overview(
    val balances: List<BalanceWithValue>,
    val totals: List<CurrencyTotal>,
    val movements: List<Movement>,
) {
    val active: List<BalanceWithValue> get() = balances.filterNot { it.balance.archived }
    val archived: List<BalanceWithValue> get() = balances.filter { it.balance.archived }
    fun find(id: Long?): BalanceWithValue? = balances.firstOrNull { it.balance.id == id }
}

class OikoRepository(private val dao: OikoDao) {
    val goals: Flow<List<Goal>> = dao.goals()

    val overview: Flow<Overview> = combine(dao.balances(), dao.movements()) { balances, movements ->
        val values = Ledger.values(movements)
        Overview(
            balances = balances.map { BalanceWithValue(it, values[it.id] ?: 0L) },
            totals = Ledger.totals(balances, values),
            movements = movements,
        )
    }

    suspend fun createBalance(name: String, currency: String, shape: String, initialMinor: Long, today: LocalDate): Long {
        val now = System.currentTimeMillis()
        val initial = if (initialMinor == 0L) null else
            Movement(type = MovementType.ADJUST, balanceId = 0, amount = initialMinor, date = today, createdAt = now)
        return dao.createBalance(Balance(name = name, currency = currency, shape = shape, position = 0, createdAt = now), initial)
    }

    suspend fun updateBalance(balance: Balance) = dao.update(balance)

    suspend fun deleteBalance(id: Long, noteTo: String, noteFrom: String): DeletedBalance? =
        dao.deleteBalance(id) { BalanceDeletion.convertTransfers(id, it, noteTo, noteFrom) }

    suspend fun restore(deleted: DeletedBalance) = dao.restore(deleted)

    suspend fun reorder(ids: List<Long>) = dao.reorder(ids)

    suspend fun addMovement(movement: Movement): Long = dao.insert(movement.copy(createdAt = System.currentTimeMillis()))
}
