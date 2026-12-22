package com.gaebriu.oiko.lock

import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal

/**
 * Asks for the fingerprint or, failing that, the phone's PIN, pattern or password. [onSuccess] opens [lock] first,
 * so nothing it does can lock the app. [onError] gets the system's explanation, or null when it was just cancelled.
 */
fun authenticate(context: Context, lock: AppLock, title: String, onError: (String?) -> Unit = {}, onSuccess: () -> Unit = {}) {
    lock.prompting = true
    BiometricPrompt.Builder(context)
        .setTitle(title)
        .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL)
        .build()
        .authenticate(CancellationSignal(), context.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                lock.prompting = false
                lock.unlock()
                onSuccess()
            }

            override fun onAuthenticationError(code: Int, message: CharSequence) {
                lock.prompting = false
                val cancelled = code == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED || code == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                onError(message.toString().takeUnless { cancelled })
            }
        })
}
