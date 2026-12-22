package com.gaebriu.oiko.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.room.Upsert
import com.gaebriu.oiko.money.GoalMath
import com.gaebriu.oiko.money.Ledger
import kotlinx.coroutines.flow.Flow

@Dao
abstract class OikoDao {
    @Query("SELECT * FROM balance ORDER BY position")
    abstract fun balances(): Flow<List<Balance>>

    @Query("SELECT * FROM movement ORDER BY date DESC, createdAt DESC, id DESC")
    abstract fun movements(): Flow<List<Movement>>

    @Query("SELECT * FROM goal ORDER BY position")
    abstract fun goals(): Flow<List<Goal>>

    @Insert abstract suspend fun insert(balance: Balance): Long
    @Update abstract suspend fun update(balance: Balance)
    @Insert abstract suspend fun insert(movement: Movement): Long
    @Insert abstract suspend fun insert(goal: Goal): Long
    @Update abstract suspend fun update(goal: Goal)
    @Delete abstract suspend fun delete(goal: Goal)
    @Update abstract suspend fun update(movement: Movement)
    @Delete abstract suspend fun delete(movement: Movement)
    @Update abstract suspend fun update(movements: List<Movement>)
    @Upsert abstract suspend fun upsert(movements: List<Movement>)

    @Query("SELECT * FROM balance WHERE id = :id") abstract suspend fun balance(id: Long): Balance?
    @Query("SELECT * FROM movement WHERE balanceId = :id OR toBalanceId = :id") abstract suspend fun movementsOf(id: Long): List<Movement>
    @Query("SELECT * FROM goal WHERE balanceId = :id") abstract suspend fun goalOf(id: Long): Goal?
    @Query("SELECT * FROM goal WHERE reachedAt IS NULL") abstract suspend fun openGoals(): List<Goal>
    @Query("SELECT * FROM movement") abstract suspend fun allMovements(): List<Movement>
    @Query("SELECT COALESCE(MAX(position), -1) FROM goal") abstract suspend fun maxGoalPosition(): Int
    @Query("SELECT COALESCE(MAX(position), -1) FROM balance") abstract suspend fun maxPosition(): Int
    @Query("UPDATE balance SET position = :position WHERE id = :id") abstract suspend fun setPosition(id: Long, position: Int)
    @Query("DELETE FROM balance WHERE id = :id") abstract suspend fun deleteBalanceRow(id: Long)

    @Query("SELECT * FROM balance") abstract suspend fun allBalances(): List<Balance>
    @Query("SELECT * FROM goal") abstract suspend fun allGoals(): List<Goal>
    @Query("DELETE FROM balance") abstract suspend fun deleteAllBalances()
    @Insert abstract suspend fun insert(balances: List<Balance>, movements: List<Movement>, goals: List<Goal>)

    /** The three tables at the same instant. */
    @Transaction
    open suspend fun backup(now: Long) = Backup(exportedAt = now, balances = allBalances(), movements = allMovements(), goals = allGoals())

    /** Deleting the balances takes the movements and the goals with them. If anything fails, everything stays as it was. */
    @Transaction
    open suspend fun replaceAll(backup: Backup) {
        deleteAllBalances()
        insert(backup.balances, backup.movements, backup.goals)
    }

    /** A new balance goes last; a starting amount other than zero is its first adjustment. */
    @Transaction
    open suspend fun createBalance(balance: Balance, initial: Movement?): Long {
        val id = insert(balance.copy(position = maxPosition() + 1))
        if (initial != null) insert(initial.copy(balanceId = id))
        return id
    }

    /**
     * Rewrites the transfers with other balances first, because the foreign keys would otherwise
     * delete them together with the balance.
     */
    @Transaction
    open suspend fun deleteBalance(id: Long, convert: (List<Movement>) -> List<Movement>): DeletedBalance? {
        val balance = balance(id) ?: return null
        val movements = movementsOf(id)
        val goal = goalOf(id)
        update(convert(movements))
        deleteBalanceRow(id)
        return DeletedBalance(balance, movements, goal)
    }

    @Transaction
    open suspend fun restore(deleted: DeletedBalance) {
        insert(deleted.balance)
        upsert(deleted.movements)
        deleted.goal?.let { insert(it) }
    }

    /** Undo, unless one of its balances is gone in the meantime. */
    @Transaction
    open suspend fun restoreMovement(movement: Movement) {
        if (listOfNotNull(movement.balanceId, movement.toBalanceId).all { balance(it) != null }) insert(movement)
    }

    /** A new goal goes last. A balance takes one goal, so a second one (a double tap on Save) is ignored. */
    @Transaction
    open suspend fun createGoal(goal: Goal) {
        if (goalOf(goal.balanceId) == null) insert(goal.copy(position = maxGoalPosition() + 1))
    }

    /** Undo, unless the balance is gone or took another goal in the meantime. */
    @Transaction
    open suspend fun restoreGoal(goal: Goal) {
        if (balance(goal.balanceId) != null && goalOf(goal.balanceId) == null) insert(goal)
    }

    /** Stamps the open goals that got to their target and returns them, each one only this once. */
    @Transaction
    open suspend fun markReachedGoals(now: Long): List<Goal> {
        val open = openGoals()
        if (open.isEmpty()) return emptyList()
        return GoalMath.newlyReached(open, Ledger.values(allMovements())).map { it.copy(reachedAt = now) }.onEach { update(it) }
    }

    @Transaction
    open suspend fun reorder(ids: List<Long>) {
        ids.forEachIndexed { position, id -> setPosition(id, position) }
    }
}

@Database(entities = [Balance::class, Movement::class, Goal::class], version = 1)
@TypeConverters(Converters::class)
abstract class OikoDatabase : RoomDatabase() {
    abstract fun dao(): OikoDao
}
