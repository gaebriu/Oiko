package com.gaebriu.oiko

import android.database.sqlite.SQLiteConstraintException
import android.icu.util.Currency
import android.icu.util.ULocale
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gaebriu.oiko.data.Backup
import com.gaebriu.oiko.data.BackupResult
import com.gaebriu.oiko.data.Goal
import com.gaebriu.oiko.data.GoalWithValue
import com.gaebriu.oiko.data.Movement
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.data.OikoDatabase
import com.gaebriu.oiko.data.OikoRepository
import com.gaebriu.oiko.money.Money
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.Date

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

        val deleted = repo.deleteBalance(revolut, "Transferência para Revolut (apagado)", "Transferência de Revolut (apagado)")!!
        val after = repo.overview.first()
        assertNull(after.find(revolut))
        assertEquals(before.find(conta)!!.value, after.find(conta)!!.value)
        assertEquals(before.find(mealheiro)!!.value, after.find(mealheiro)!!.value)
        assertEquals(emptyList<GoalWithValue>(), after.goals)
        // Revolut's own adjustment and expense are gone; the two transfers stay, rewritten.
        assertEquals(before.movements.size - 2, after.movements.size)

        repo.restore(deleted)
        val restored = repo.overview.first()
        assertEquals(before.balances, restored.balances)
        assertEquals(before.movements.sortedBy { it.id }, restored.movements.sortedBy { it.id })
        assertEquals(before.goals, restored.goals)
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

    private suspend fun move(type: MovementType, balance: Long, amount: Long, to: Long? = null, toAmount: Long? = null) =
        repo.addMovement(Movement(type = type, balanceId = balance, amount = amount, toBalanceId = to, toAmount = toAmount, date = day, createdAt = 0))

    private suspend fun goal(balance: Long, target: Long, name: String = "Viagem") =
        repo.createGoal(Goal(name = name, target = target, balanceId = balance, position = 0, createdAt = 0))

    private suspend fun theGoal() = repo.overview.first().goals.single().goal

    @Test fun goalIsReachedOnceAndStaysReached() = runBlocking {
        val a = repo.createBalance("Mealheiro", "EUR", "gem", 90000, day)
        goal(a, 100000)
        move(MovementType.IN, a, 9999)
        assertNull(theGoal().reachedAt)
        assertNull(repo.reachedGoals.tryReceive().getOrNull())

        move(MovementType.IN, a, 1)
        val at = theGoal().reachedAt
        assertNotNull(at)
        assertEquals("Viagem", repo.reachedGoals.tryReceive().getOrNull()?.name)

        move(MovementType.OUT, a, 50000)
        move(MovementType.IN, a, 60000)
        assertEquals(at, theGoal().reachedAt)
        assertNull(repo.reachedGoals.tryReceive().getOrNull())
    }

    @Test fun anIncomingTransferReachesTheGoal() = runBlocking {
        val conta = repo.createBalance("Conta", "EUR", "circle", 500000, day)
        val revolut = repo.createBalance("Revolut", "USD", "flower", 0, day)
        goal(revolut, 5400)
        move(MovementType.TRANSFER, conta, 5000, to = revolut, toAmount = 5400)
        assertNotNull(theGoal().reachedAt)
    }

    @Test fun aReopenedGoalCanBeReachedAgain() = runBlocking {
        val a = repo.createBalance("Mealheiro", "EUR", "gem", 0, day)
        goal(a, 1000)
        move(MovementType.IN, a, 1000)
        assertNotNull(theGoal().reachedAt)
        repo.reachedGoals.tryReceive()

        repo.updateGoal(theGoal().copy(target = 2000, reachedAt = null))
        assertNull(theGoal().reachedAt)
        move(MovementType.IN, a, 1000)
        assertEquals(2000L, repo.reachedGoals.tryReceive().getOrNull()?.target)
    }

    private suspend fun movements() = repo.overview.first().movements

    @Test fun editingAMovementKeepsItsPlaceAndChangesBothBalances() = runBlocking {
        val conta = repo.createBalance("Conta", "EUR", "circle", 500000, day)
        val revolut = repo.createBalance("Revolut", "USD", "flower", 0, day)
        move(MovementType.TRANSFER, conta, 5000, to = revolut, toAmount = 5400)
        val transfer = movements().first { it.type == MovementType.TRANSFER }

        repo.updateMovement(transfer.copy(type = MovementType.OUT, amount = 700, toBalanceId = null, toAmount = null))
        val after = repo.overview.first()
        assertEquals(499300L, after.find(conta)!!.value)
        assertEquals(0L, after.find(revolut)!!.value)
        val edited = after.movements.first { it.id == transfer.id }
        assertEquals(transfer.createdAt, edited.createdAt)
        assertNull(edited.toBalanceId)
    }

    @Test fun aDeletedMovementComesBackTheSameOnUndo() = runBlocking {
        val a = repo.createBalance("A", "EUR", "circle", 10000, day)
        move(MovementType.OUT, a, 120)
        val before = repo.overview.first()
        val coffee = before.movements.first { it.type == MovementType.OUT }
        repo.deleteMovement(coffee)
        assertEquals(10000L, repo.overview.first().find(a)!!.value)
        repo.restoreMovement(coffee)
        assertEquals(before, repo.overview.first())
    }

    @Test fun undoOfAMovementGivesWayToAMissingBalance() = runBlocking {
        val conta = repo.createBalance("Conta", "EUR", "circle", 500000, day)
        val revolut = repo.createBalance("Revolut", "EUR", "flower", 0, day)
        move(MovementType.TRANSFER, conta, 5000, to = revolut, toAmount = 5000)
        val transfer = movements().first { it.type == MovementType.TRANSFER }
        repo.deleteMovement(transfer)
        repo.deleteBalance(revolut, "", "")
        repo.restoreMovement(transfer)
        assertEquals(500000L, repo.overview.first().find(conta)!!.value)
    }

    @Test fun deletingOrLoweringAnExpenseReachesTheGoal() = runBlocking {
        val a = repo.createBalance("A", "EUR", "circle", 1000, day)
        move(MovementType.OUT, a, 600)
        goal(a, 1000)
        val expense = movements().first { it.type == MovementType.OUT }
        repo.updateMovement(expense.copy(amount = 1))
        assertNull(theGoal().reachedAt)
        repo.deleteMovement(expense)
        assertEquals("Viagem", repo.reachedGoals.tryReceive().getOrNull()?.name)

        repo.updateGoal(theGoal().copy(target = 1500, reachedAt = null))
        move(MovementType.IN, a, 1)
        repo.updateMovement(movements().first { it.type == MovementType.IN }.copy(amount = 500))
        assertEquals(1500L, repo.reachedGoals.tryReceive().getOrNull()?.target)
    }

    @Test fun newGoalsGoLast() = runBlocking {
        val a = repo.createBalance("A", "EUR", "circle", 0, day)
        val b = repo.createBalance("B", "EUR", "circle", 0, day)
        goal(b, 1000, "Primeiro")
        goal(a, 1000, "Segundo")
        val goals = repo.overview.first().goals.map { it.goal }
        assertEquals(listOf("Primeiro" to 0, "Segundo" to 1), goals.map { it.name to it.position })
    }

    @Test fun deletedGoalComesBackOnUndo() = runBlocking {
        val a = repo.createBalance("A", "EUR", "circle", 0, day)
        goal(a, 1000)
        val before = theGoal()
        repo.deleteGoal(before)
        assertEquals(emptyList<GoalWithValue>(), repo.overview.first().goals)
        repo.restoreGoal(before)
        assertEquals(before, theGoal())
    }

    @Test fun undoGivesWayToANewerGoalOrAMissingBalance() = runBlocking {
        val a = repo.createBalance("A", "EUR", "circle", 0, day)
        goal(a, 1000, "Antigo")
        val old = theGoal()
        repo.deleteGoal(old)
        goal(a, 2000, "Novo")
        repo.restoreGoal(old)
        assertEquals("Novo", theGoal().name)

        repo.deleteBalance(a, "", "")
        repo.restoreGoal(old)
        assertEquals(emptyList<GoalWithValue>(), repo.overview.first().goals)
    }

    @Test fun aBackupReplacesEverythingAndBringsItBackExactly() = runBlocking {
        val conta = repo.createBalance("Conta à ordem", "EUR", "circle", 124050, day)
        val ienes = repo.createBalance("Ienes", "JPY", "flower", 0, day)
        val velho = repo.createBalance("Velho", "EUR", "gem", 100, day)
        move(MovementType.TRANSFER, conta, 5000, ienes, 8120)
        repo.addMovement(Movement(type = MovementType.OUT, balanceId = conta, amount = 300, date = day.minusYears(1), note = "Café \"longo\"\n☕", createdAt = 0))
        repo.updateBalance(repo.overview.first().find(velho)!!.balance.copy(archived = true))
        goal(conta, 100000, "Cumprido")
        goal(ienes, 900000, "Japão")
        repo.updateGoal(repo.overview.first().goalOf(ienes)!!.goal.copy(deadline = day.plusYears(1)))
        repo.deleteBalance(repo.createBalance("Apagado", "EUR", "gem", 5, day), "", "") // leaves a hole in the ids
        val before = repo.overview.first()
        val file = repo.backup().toJson()

        repo.deleteBalance(conta, "para", "de")
        repo.updateGoal(repo.overview.first().goalOf(ienes)!!.goal.copy(name = "Outro"))
        val novo = repo.createBalance("Novo", "USD", "gem", 777, day)
        goal(novo, 700) // reached, and still waiting to be shown
        repo.replaceAll((Backup.read(file) as BackupResult.Valid).backup)

        assertEquals(before, repo.overview.first())
        assertNull(repo.reachedGoals.tryReceive().getOrNull())
        assertEquals(file.substringAfter("balances"), repo.backup().toJson().substringAfter("balances"))
        // New rows do not collide with the ones that came in.
        assertEquals(before.balances.size + 1, repo.run { createBalance("Depois", "EUR", "gem", 1, day); overview.first().balances.size })
    }

    @Test fun aReplacementThatFailsChangesNothing() = runBlocking {
        val a = repo.createBalance("A", "EUR", "circle", 1000, day)
        goal(a, 5000)
        val before = repo.overview.first()
        val bad = repo.backup().let { it.copy(goals = it.goals + it.goals.map { goal -> goal.copy(id = 99) }) } // two goals on one balance
        assertThrows(SQLiteConstraintException::class.java) { runBlocking { repo.replaceAll(bad) } }
        assertEquals(before, repo.overview.first())
    }

    /** Android's own currency list is not the one the unit tests run with. */
    @Test fun androidRefusesUnknownCurrenciesToo() {
        for (code in listOf("XYZ", "eur", "EURO", "", "123")) assertFalse(code, Money.isValidCurrency(code))
        // Every currency someone can choose for a balance must be accepted back.
        val inUse = ULocale.getISOCountries().flatMap { Currency.getAvailableCurrencyCodes(ULocale("", it), Date())?.asList().orEmpty() }.toSet()
        assertTrue(inUse.size > 100)
        assertEquals(emptyList<String>(), inUse.filterNot(Money::isValidCurrency))
    }

    @Test fun aSecondGoalOnTheSameBalanceIsIgnored() = runBlocking {
        val a = repo.createBalance("A", "EUR", "circle", 0, day)
        goal(a, 1000, "Primeiro")
        goal(a, 2000, "Segundo")
        assertEquals("Primeiro", theGoal().name)
    }
}
