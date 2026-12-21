package com.gaebriu.oiko

import com.gaebriu.oiko.data.BalanceDeletion
import com.gaebriu.oiko.data.Movement
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.money.Ledger
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class BalanceDeletionTest {
    private var nextId = 1L
    private fun move(type: MovementType, from: Long, amount: Long, to: Long? = null, toAmount: Long? = null, note: String? = null) =
        Movement(nextId++, type, from, amount, to, toAmount, LocalDate.of(2026, 12, 21), note, 0)

    // 1 = Revolut (USD, to delete), 2 = Conta à ordem (EUR), 3 = Mealheiro (EUR)
    private val movements = listOf(
        move(MovementType.ADJUST, 2, 124050),
        move(MovementType.ADJUST, 1, 10000),
        move(MovementType.TRANSFER, 2, 5000, to = 1, toAmount = 5400), // Conta à ordem paid into Revolut
        move(MovementType.TRANSFER, 1, 2000, to = 3, toAmount = 1850, note = "Jantar"), // Revolut paid into Mealheiro
        move(MovementType.TRANSFER, 2, 1000, to = 3, toAmount = 1000), // not involved
        move(MovementType.OUT, 1, 300),
    )

    @Test fun survivorsKeepTheirValues() {
        val converted = BalanceDeletion.convertTransfers(1, movements, "Transferência para Revolut (apagado)", "Transferência de Revolut (apagado)")
        val after = movements.map { m -> converted.firstOrNull { it.id == m.id } ?: m }
            .filter { it.balanceId != 1L && it.toBalanceId != 1L }
        val before = Ledger.values(movements)
        val now = Ledger.values(after)
        assertEquals(before[2], now[2])
        assertEquals(before[3], now[3])
        assertEquals(null, now[1])
    }

    @Test fun rewritesBothDirections() {
        val converted = BalanceDeletion.convertTransfers(1, movements, "Transferência para Revolut (apagado)", "Transferência de Revolut (apagado)")
        assertEquals(2, converted.size)
        val out = converted.first { it.id == 3L }
        assertEquals(MovementType.OUT, out.type)
        assertEquals(2L, out.balanceId)
        assertEquals(5000L, out.amount)
        assertEquals(null, out.toBalanceId)
        assertEquals("Transferência para Revolut (apagado)", out.note)
        val inn = converted.first { it.id == 4L }
        assertEquals(MovementType.IN, inn.type)
        assertEquals(3L, inn.balanceId)
        assertEquals(1850L, inn.amount)
        assertEquals(null, inn.toAmount)
        assertEquals("Jantar · Transferência de Revolut (apagado)", inn.note)
    }
}
