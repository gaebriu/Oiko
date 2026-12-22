package com.gaebriu.oiko.lock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** How long the app can be off screen before it asks again. */
private const val AwayLimit = 60_000L

/**
 * Whether the app is locked. There is one for the whole process, so a rotation does not lock the app and a
 * new process always starts locked. [now] must be a clock that nobody can change, one that counts since boot.
 */
class AppLock(private val now: () -> Long, private val isPhoneSecure: () -> Boolean) {
    private var locked by mutableStateOf(true)
    private var leftAt: Long? = null

    /** Whether the phone has a screen lock. Without one there is nothing to ask for. */
    var phoneSecure by mutableStateOf(isPhoneSecure())
        private set

    /** Whether the system's prompt is on screen, so that a rotation does not open a second one. */
    var prompting = false

    /**
     * Whether to show the lock screen instead of the app. If the phone lost its screen lock the app opens:
     * the prompt could never succeed, and the money's records would be out of reach for good.
     */
    fun shut(enabled: Boolean): Boolean = enabled && phoneSecure && locked

    /** The app was opened, and not just brought back. */
    fun opened() {
        locked = true
    }

    /** The app left the screen. */
    fun left() {
        leftAt = now()
    }

    /** The app is on screen again. */
    fun returned() {
        phoneSecure = isPhoneSecure()
        val left = leftAt ?: return
        if (now() - left > AwayLimit) locked = true
        leftAt = null
    }

    fun unlock() {
        locked = false
    }
}
