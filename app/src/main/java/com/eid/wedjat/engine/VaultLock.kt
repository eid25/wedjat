package com.eid.wedjat.engine

import android.content.Context
import com.eid.wedjat.core.BatchOneSettings
import com.eid.wedjat.library.VaultLockPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The fingerprint gate in front of the password vault.
 *
 * Only the state lives here: the prompt itself is shown by the screen, because a
 * BiometricPrompt needs the running activity. The rule that decides whether the
 * vault is still open is `VaultLockPolicy`, which the unit tests cover.
 */
class VaultLock(
    private val context: Context,
    private val settings: BatchOneSettings,
) {

    private val _unlockedAt = MutableStateFlow<Long?>(null)
    val unlockedAt: StateFlow<Long?> = _unlockedAt.asStateFlow()

    fun policy(): VaultLockPolicy = VaultLockPolicy(settings.vaultTimeout.value)

    fun locked(now: Long = System.currentTimeMillis()): Boolean =
        policy().locked(now, _unlockedAt.value)

    fun markUnlocked() {
        _unlockedAt.value = System.currentTimeMillis()
    }

    fun relock() {
        _unlockedAt.value = null
    }

    /**
     * True when this phone can actually get the user through the gate.
     *
     * A fingerprint sensor with nothing enrolled is not enough: asking for a
     * fingerprint nobody has would lock the vault for good. The device credential
     * counts too, so a phone with a PIN and no fingerprint still has a way in.
     */
    fun available(): Boolean {
        val manager = context.getSystemService(android.hardware.biometrics.BiometricManager::class.java)
        val authenticators = android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG or
            android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val result = manager?.canAuthenticate(authenticators)
        return result == android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS
    }
}
