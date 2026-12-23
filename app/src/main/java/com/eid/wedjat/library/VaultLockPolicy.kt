package com.eid.wedjat.library

/**
 * When the vault asks for a fingerprint again.
 *
 * A timeout of 0 means every visit asks. A timeout of N means one unlock keeps the
 * vault open for N seconds, then it locks itself again even if the phone was never
 * put down: leaving it open on a table is the case this covers.
 */
class VaultLockPolicy(private val timeoutSeconds: Long) {

    fun locked(now: Long, unlockedAt: Long?): Boolean {
        if (unlockedAt == null) return true
        if (timeoutSeconds <= 0L) return true
        if (now < unlockedAt) return false
        return now - unlockedAt >= timeoutSeconds * 1000L
    }

    fun deadline(unlockedAt: Long): Long = unlockedAt + timeoutSeconds * 1000L
}

object VaultLockTimeouts {

    /** 0 = ask every time. */
    val choices: List<Long> = listOf(0L, 60L, 300L, 900L)

    fun parse(raw: String?): Long {
        val seconds = raw?.trim()?.toLongOrNull() ?: 60L
        return if (seconds < 0L) 0L else seconds.coerceAtMost(3600L)
    }

    fun label(seconds: Long): String = when (seconds) {
        0L -> "كل مرة"
        60L -> "دقيقة"
        300L -> "٥ دقايق"
        900L -> "ربع ساعة"
        else -> "$seconds ثانية"
    }
}
