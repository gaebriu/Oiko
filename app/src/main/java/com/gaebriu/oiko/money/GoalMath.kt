package com.gaebriu.oiko.money

import com.gaebriu.oiko.data.Goal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Everything a goal says about its balance. Amounts are minor units of the balance's currency. */
object GoalMath {
    /** Rounded down, so 100 only appears once the target is really there. */
    fun percent(value: Long, target: Long): Int = if (value >= target) 100 else (value.coerceAtLeast(0) * 100 / target).toInt()

    /** How full the indicator is, 0 to 1, in steps of a thousandth. Only for drawing. */
    fun fraction(value: Long, target: Long): Float = (value.coerceIn(0, target) * 1000 / target) / 1000f

    /** "Quase cumprido": 90% or more, but not there yet. */
    fun isNear(value: Long, target: Long): Boolean = percent(value, target) in 90..99

    /** Months of 30.4375 days (487/16) from [today] to [deadline], rounded up, at least 1. */
    fun monthsLeft(today: LocalDate, deadline: LocalDate): Int =
        Math.ceilDiv(ChronoUnit.DAYS.between(today, deadline) * 16, 487).toInt().coerceAtLeast(1)

    fun perMonth(missing: Long, months: Int): Long = Math.ceilDiv(missing, months.toLong())

    /** Open goals whose balance is at the target or past it. A goal already reached never comes back here. */
    fun newlyReached(goals: List<Goal>, values: Map<Long, Long>): List<Goal> =
        goals.filter { it.reachedAt == null && (values[it.balanceId] ?: 0L) >= it.target }
}
