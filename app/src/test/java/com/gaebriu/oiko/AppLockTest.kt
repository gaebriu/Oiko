package com.gaebriu.oiko

import com.gaebriu.oiko.lock.AppLock
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTest {
    private var now = 1_000L
    private var secure = true
    private val lock = AppLock(now = { now }, isPhoneSecure = { secure })

    private fun away(millis: Long) {
        lock.left()
        now += millis
        lock.returned()
    }

    @Test
    fun `a new process starts locked`() = assertTrue(lock.shut(enabled = true))

    @Test
    fun `never shut with the setting off`() = assertFalse(lock.shut(enabled = false))

    @Test
    fun `a minute away stays open, more than a minute locks`() {
        lock.unlock()
        away(60_000)
        assertFalse(lock.shut(enabled = true))
        away(60_001)
        assertTrue(lock.shut(enabled = true))
    }

    @Test
    fun `short absences do not add up`() {
        lock.unlock()
        repeat(3) { away(40_000); now += 40_000 }
        assertFalse(lock.shut(enabled = true))
    }

    @Test
    fun `coming back does not unlock`() {
        away(1_000)
        assertTrue(lock.shut(enabled = true))
    }

    @Test
    fun `opening the app anew locks it even within the minute`() {
        lock.unlock()
        lock.left()
        lock.opened()
        lock.returned()
        assertTrue(lock.shut(enabled = true))
    }

    @Test
    fun `a phone without a screen lock has nothing to ask for, so the app opens`() {
        secure = false
        away(120_000)
        assertFalse(lock.shut(enabled = true))
        // A screen lock again: the app asks again.
        secure = true
        away(1_000)
        assertTrue(lock.shut(enabled = true))
    }
}
