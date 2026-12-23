package com.eid.wedjat.engine

import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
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

    /** True when this phone can actually ask for a fingerprint. */
    fun available(): Boolean {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val fingerprint = context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        return keyguard?.isDeviceSecure == true && fingerprint
    }
}
