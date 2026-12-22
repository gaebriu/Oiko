package com.gaebriu.oiko.data

import com.gaebriu.oiko.money.CurrencyTotal
import com.gaebriu.oiko.money.Ledger
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

/** A balance with its current value, in its own minor units. */
data class BalanceWithValue(val balance: Balance, val value: Long)

/** A goal and the balance it follows. */
data class GoalWithValue(val goal: Goal, val item: BalanceWithValue)

data class Overview(
    val balances: List<BalanceWithValue>,
    val totals: List<CurrencyTotal>,
    val movements: List<Movement>,
    val goals: List<GoalWithValue>,
) {
    val active: List<BalanceWithValue> get() = balances.filterNot { it.balance.archived }
    val archived: List<BalanceWithValue> get() = balances.filter { it.balance.archived }
    /** Balances that can take a new goal: active and without one. */
    val withoutGoal: List<BalanceWithValue> get() = active.filter { goalOf(it.balance.id) == null }
    fun goalOf(balanceId: Long): GoalWithValue? = goals.firstOrNull { it.goal.balanceId == balanceId }
    fun find(id: Long?): BalanceWithValue? = balances.firstOrNull { it.balance.id == id }
}

class OikoRepository(private val dao: OikoDao) {
    /**
     * Goals that just got to their target, each one once. A queue, so a goal reached while no screen
     * is showing waits for the next one.
     */
    val reachedGoals = Channel<Goal>(Channel.UNLIMITED)

    val overview: Flow<Overview> = combine(dao.balances(), dao.movements(), dao.goals()) { balances, movements, goals ->
        val values = Ledger.values(movements)
        val items = balances.map { BalanceWithValue(it, values[it.id] ?: 0L) }
        Overview(
            balances = items,
            totals = Ledger.totals(balances, values),
            movements = movements,
            // The three tables arrive separately, so for an instant a goal can be ahead of its balance.
            goals = goals.mapNotNull { goal -> items.firstOrNull { it.balance.id == goal.balanceId }?.let { GoalWithValue(goal, it) } },
        )
    }

    /** Runs after every write that can take a balance to its target. */
    private suspend fun checkGoals() = dao.markReachedGoals(System.currentTimeMillis()).forEach { reachedGoals.send(it) }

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

    suspend fun addMovement(movement: Movement): Long =
        dao.insert(movement.copy(createdAt = System.currentTimeMillis())).also { checkGoals() }

    suspend fun updateMovement(movement: Movement) {
        dao.update(movement)
        checkGoals()
    }

    /** Checks the goals too: without an expense, its balance goes up. */
    suspend fun deleteMovement(movement: Movement) {
        dao.delete(movement)
        checkGoals()
    }

    suspend fun restoreMovement(movement: Movement) {
        dao.restoreMovement(movement)
        checkGoals()
    }

    suspend fun createGoal(goal: Goal) {
        dao.createGoal(goal.copy(createdAt = System.currentTimeMillis()))
        checkGoals()
    }

    /** Also reopens a goal, when [goal] comes without its reachedAt. */
    suspend fun updateGoal(goal: Goal) {
        dao.update(goal)
        checkGoals()
    }

    suspend fun backup(): Backup = dao.backup(System.currentTimeMillis())

    /** Swaps everything in the app for what is in [backup]. */
    suspend fun replaceAll(backup: Backup) {
        dao.replaceAll(backup)
        while (reachedGoals.tryReceive().isSuccess) { /* those goals are gone */ }
    }

    suspend fun deleteGoal(goal: Goal) = dao.delete(goal)

    suspend fun restoreGoal(goal: Goal) {
        dao.restoreGoal(goal)
        checkGoals()
    }
}
