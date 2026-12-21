package com.gaebriu.oiko.money

import com.gaebriu.oiko.data.Movement
import com.gaebriu.oiko.data.MovementType

/** The filters of the transactions screen. A null field lets everything through. */
data class MovementFilter(val type: MovementType? = null, val balanceId: Long? = null) {
    val isEmpty: Boolean get() = type == null && balanceId == null

    /** A transfer belongs to both its balances. */
    fun matches(movement: Movement): Boolean =
        (type == null || movement.type == type) &&
            (balanceId == null || movement.balanceId == balanceId || movement.toBalanceId == balanceId)
}

object History {
    /** What [movement] did to one balance, signed and in that balance's currency. */
    fun effect(movement: Movement, balanceId: Long): Long = Ledger.values(listOf(movement))[balanceId] ?: 0L

    /** What a balance was worth right after [movement], in the order the history shows them. */
    fun valueAfter(movement: Movement, balanceId: Long, movements: List<Movement>): Long =
        Ledger.values(movements.filter { order.compare(it, movement) <= 0 })[balanceId] ?: 0L

    /** Oldest first: the reverse of the DAO's movements(). */
    private val order = compareBy<Movement>({ it.date }, { it.createdAt }, { it.id })
}
