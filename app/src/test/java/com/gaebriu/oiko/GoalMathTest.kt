package com.gaebriu.oiko

import com.gaebriu.oiko.data.Goal
import com.gaebriu.oiko.money.GoalMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GoalMathTest {
    private val today = LocalDate.of(2026, 12, 21)

    private fun goal(id: Long, balance: Long, target: Long, reachedAt: Long? = null) =
        Goal(id = id, name = "Viagem", target = target, balanceId = balance, reachedAt = reachedAt, position = 0, createdAt = 0)

    @Test fun percentRoundsDownSoItOnlyReads100AtTheTarget() {
        assertEquals(70, GoalMath.percent(84000, 120000))
        assertEquals(99, GoalMath.percent(119999, 120000))
        assertEquals(100, GoalMath.percent(120000, 120000))
        assertEquals(100, GoalMath.percent(500000, 120000))
    }

    @Test fun percentOfANegativeBalanceIsZero() = assertEquals(0, GoalMath.percent(-5000, 120000))

    @Test fun percentSurvivesTheLargestAmounts() {
        val max = 999_999_999_999_999L // twelve whole digits and three decimals
        assertEquals(99, GoalMath.percent(max - 1, max))
        assertEquals(100, GoalMath.percent(Long.MAX_VALUE, max))
    }

    @Test fun fractionStaysBetweenZeroAndOne() {
        assertEquals(0f, GoalMath.fraction(-5000, 120000))
        assertEquals(0.7f, GoalMath.fraction(84000, 120000))
        assertEquals(1f, GoalMath.fraction(Long.MAX_VALUE, 999_999_999_999_999L))
    }

    @Test fun nearStartsAt90PercentAndEndsAtTheTarget() {
        assertFalse(GoalMath.isNear(107999, 120000))
        assertTrue(GoalMath.isNear(108000, 120000))
        assertTrue(GoalMath.isNear(119999, 120000))
        assertFalse(GoalMath.isNear(120000, 120000))
    }

    @Test fun monthsLeftRoundUpWithAMinimumOfOne() {
        assertEquals(1, GoalMath.monthsLeft(today, today))
        assertEquals(1, GoalMath.monthsLeft(today, today.plusDays(30)))
        assertEquals(2, GoalMath.monthsLeft(today, today.plusDays(31)))
        assertEquals(4, GoalMath.monthsLeft(today, LocalDate.of(2027, 3, 31)))
        assertEquals(16, GoalMath.monthsLeft(today, today.plusDays(487))) // exactly 16 months of 30.4375 days
        assertEquals(17, GoalMath.monthsLeft(today, today.plusDays(488)))
    }

    @Test fun perMonthRoundsUpToTheMinorUnit() {
        assertEquals(8500L, GoalMath.perMonth(34000, 4))
        assertEquals(3334L, GoalMath.perMonth(10000, 3))
        assertEquals(1L, GoalMath.perMonth(1, 12))
    }

    @Test fun findsOnlyOpenGoalsWhoseBalanceGotThere() {
        val goals = listOf(
            goal(1, balance = 1, target = 1000), // exactly there
            goal(2, balance = 2, target = 1000), // short
            goal(3, balance = 3, target = 1000, reachedAt = 5), // already counted
            goal(4, balance = 4, target = 1000), // no movements at all
        )
        assertEquals(listOf(1L), GoalMath.newlyReached(goals, mapOf(1L to 1000L, 2L to 999L, 3L to 2000L)).map { it.id })
    }
}
