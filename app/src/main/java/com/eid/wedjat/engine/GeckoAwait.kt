package com.eid.wedjat.engine

import kotlinx.coroutines.suspendCancellableCoroutine
import org.mozilla.geckoview.GeckoResult
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Bridges GeckoResult to coroutines. Must be called from the main thread.
 */
suspend fun <T> GeckoResult<T>.await(): T? = suspendCancellableCoroutine { cont ->
    accept(
        { value: T? -> cont.resume(value) },
        { error: Throwable? -> cont.resumeWithException(error ?: RuntimeException("GeckoView error")) },
    )
}
