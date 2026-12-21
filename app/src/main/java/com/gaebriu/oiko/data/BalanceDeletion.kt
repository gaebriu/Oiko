package com.gaebriu.oiko.data

/** Everything a deleted balance took with it, so "Undo" can put it all back with the same ids. */
data class DeletedBalance(val balance: Balance, val movements: List<Movement>, val goal: Goal?)

object BalanceDeletion {
    /**
     * The transfers between [balanceId] and other balances, rewritten as plain money in or out on the
     * side that stays, with that side's amount. Deleting a balance never changes another one.
     * [noteTo] and [noteFrom] are "Transfer to X (deleted)" and "Transfer from X (deleted)"; an
     * existing note is kept in front of them.
     */
    fun convertTransfers(balanceId: Long, movements: List<Movement>, noteTo: String, noteFrom: String): List<Movement> =
        movements.filter { it.type == MovementType.TRANSFER && (it.balanceId == balanceId) != (it.toBalanceId == balanceId) }
            .map { m ->
                if (m.balanceId == balanceId) {
                    m.copy(
                        type = MovementType.IN,
                        balanceId = requireNotNull(m.toBalanceId),
                        amount = requireNotNull(m.toAmount),
                        toBalanceId = null,
                        toAmount = null,
                        note = join(m.note, noteFrom),
                    )
                } else {
                    m.copy(type = MovementType.OUT, toBalanceId = null, toAmount = null, note = join(m.note, noteTo))
                }
            }

    private fun join(note: String?, generated: String) = if (note.isNullOrBlank()) generated else "$note · $generated"
}
