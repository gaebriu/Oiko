package com.gaebriu.oiko

import com.gaebriu.oiko.data.Movement
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.money.History
import com.gaebriu.oiko.money.Ledger
import com.gaebriu.oiko.money.MovementFilter
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class HistoryTest {
    private val day = LocalDate.of(2026, 12, 21)
    private fun move(id: Long, type: MovementType, from: Long, amount: Long, to: Long? = null, toAmount: Long? = null, date: LocalDate = day, createdAt: Long = id) =
        Movement(id, type, from, amount, to, toAmount, date, null, createdAt)

    // 1 = Mealheiro (EUR), 2 = Revolut (USD)
    private val start = move(1, MovementType.ADJUST, 1, 10000)
    private val coffee = move(2, MovementType.OUT, 1, 120)
    private val transfer = move(3, MovementType.TRANSFER, 1, 5000, to = 2, toAmount = 5400)
    private val count = move(4, MovementType.ADJUST, 1, -180)
    private val salary = move(5, MovementType.IN, 1, 2550)
    private val all = listOf(start, coffee, transfer, count, salary)

    private fun ids(filter: MovementFilter) = all.filter(filter::matches).map { it.id }

    @Test fun anEmptyFilterShowsEverything() = assertEquals(listOf(1L, 2, 3, 4, 5), ids(MovementFilter()))

    @Test fun filtersByType() = assertEquals(listOf(1L, 4), ids(MovementFilter(type = MovementType.ADJUST)))

    @Test fun aTransferBelongsToBothItsBalances() {
        assertEquals(listOf(3L), ids(MovementFilter(balanceId = 2)))
        assertEquals(listOf(1L, 2, 3, 4, 5), ids(MovementFilter(balanceId = 1)))
    }

    @Test fun bothFiltersApplyTogether() {
        assertEquals(listOf(3L), ids(MovementFilter(MovementType.TRANSFER, balanceId = 2)))
        assertEquals(emptyList<Long>(), ids(MovementFilter(MovementType.OUT, balanceId = 2)))
    }

    @Test fun effectIsSignedAndInTheBalancesOwnCurrency() {
        assertEquals(-120L, History.effect(coffee, 1))
        assertEquals(2550L, History.effect(salary, 1))
        assertEquals(-180L, History.effect(count, 1))
        assertEquals(-5000L, History.effect(transfer, 1))
        assertEquals(5400L, History.effect(transfer, 2))
        assertEquals(0L, History.effect(coffee, 2))
    }

    @Test fun effectsAddUpToTheLedger() {
        val values = Ledger.values(all)
        for (id in listOf(1L, 2L)) assertEquals(values[id], all.sumOf { History.effect(it, id) })
    }

    @Test fun valueAfterStopsAtThatMovement() {
        assertEquals(10000L - 120 - 5000 - 180, History.valueAfter(count, 1, all))
        // The order the list arrives in makes no difference.
        assertEquals(10000L - 120 - 5000 - 180, History.valueAfter(count, 1, all.reversed()))
    }

    @Test fun valueAfterGoesByDateThenByWhenItWasRegistered() {
        val lateEntry = move(6, MovementType.OUT, 1, 1000, date = day.minusDays(3)) // registered last, happened first
        val sameInstant = move(7, MovementType.IN, 1, 40, createdAt = count.createdAt) // same date and time: the id decides
        val movements = all + lateEntry + sameInstant
        assertEquals(-1000L, History.valueAfter(lateEntry, 1, movements))
        assertEquals(10000L - 1000 - 120 - 5000 - 180, History.valueAfter(count, 1, movements))
        assertEquals(10000L - 1000 - 120 - 5000 - 180 + 40, History.valueAfter(sameInstant, 1, movements))
    }
}
