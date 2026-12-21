package com.gaebriu.oiko

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gaebriu.oiko.data.Goal
import com.gaebriu.oiko.data.Movement
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.data.OikoDatabase
import com.gaebriu.oiko.data.OikoRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private val db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, OikoDatabase::class.java).build()
    private val repo = OikoRepository(db.dao())
    private val day = LocalDate.of(2026, 12, 21)

    @After fun close() = db.close()

    @Test fun deleteKeepsOtherValuesAndUndoRestoresEverything() = runBlocking {
        val conta = repo.createBalance("Conta à ordem", "EUR", "circle", 124050, day)
        val revolut = repo.createBalance("Revolut", "USD", "flower", 10000, day)
        val mealheiro = repo.createBalance("Mealheiro", "EUR", "gem", 0, day)
        repo.addMovement(Movement(type = MovementType.TRANSFER, balanceId = conta, amount = 5000, toBalanceId = revolut, toAmount = 5400, date = day, createdAt = 0))
        repo.addMovement(Movement(type = MovementType.TRANSFER, balanceId = revolut, amount = 2000, toBalanceId = mealheiro, toAmount = 1850, date = day, createdAt = 0))
        repo.addMovement(Movement(type = MovementType.OUT, balanceId = revolut, amount = 300, date = day, createdAt = 0))
        db.dao().insert(Goal(name = "Viagem", target = 50000, balanceId = revolut, position = 0, createdAt = 0))

        val before = repo.overview.first()
        val goalsBefore = repo.goals.first()

        val deleted = repo.deleteBalance(revolut, "Transferência para Revolut (apagado)", "Transferência de Revolut (apagado)")!!
        val after = repo.overview.first()
        assertNull(after.find(revolut))
        assertEquals(before.find(conta)!!.value, after.find(conta)!!.value)
        assertEquals(before.find(mealheiro)!!.value, after.find(mealheiro)!!.value)
        assertEquals(emptyList<Goal>(), repo.goals.first())
        // Revolut's own adjustment and expense are gone; the two transfers stay, rewritten.
        assertEquals(before.movements.size - 2, after.movements.size)

        repo.restore(deleted)
        val restored = repo.overview.first()
        assertEquals(before.balances, restored.balances)
        assertEquals(before.movements.sortedBy { it.id }, restored.movements.sortedBy { it.id })
        assertEquals(goalsBefore, repo.goals.first())
    }

    @Test fun zeroStartingAmountAddsNoMovement() = runBlocking {
        repo.createBalance("Mealheiro", "EUR", "gem", 0, day)
        assertEquals(0, repo.overview.first().movements.size)
    }

    @Test fun reorderSavesPositions() = runBlocking {
        val a = repo.createBalance("A", "EUR", "circle", 0, day)
        val b = repo.createBalance("B", "EUR", "circle", 0, day)
        val c = repo.createBalance("C", "EUR", "circle", 0, day)
        repo.reorder(listOf(c, a, b))
        assertEquals(listOf(c, a, b), repo.overview.first().balances.map { it.balance.id })
    }
}
