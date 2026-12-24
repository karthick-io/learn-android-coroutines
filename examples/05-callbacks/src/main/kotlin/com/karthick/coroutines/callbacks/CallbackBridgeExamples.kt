package com.karthick.coroutines.callbacks

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Simulated legacy one-shot callback API (e.g., an older SDK client). */
interface LegacyOneShotApi {
    fun fetchToken(
        onSuccess: (String) -> Unit,
        onError: (Throwable) -> Unit,
    ): CancellableHandle
}

fun interface CancellableHandle {
    fun cancel()
}

/** Simulated legacy multi-event listener API (e.g., ConnectivityManager / LocationListener). */
class LegacyConnectivityMonitor {
    private val listeners = mutableSetOf<(Boolean) -> Unit>()

    val activeListenerCount: Int
        get() = listeners.size

    fun register(listener: (Boolean) -> Unit) {
        listeners += listener
    }

    fun unregister(listener: (Boolean) -> Unit) {
        listeners -= listener
    }

    fun dispatchStatus(isOnline: Boolean) {
        listeners.toList().forEach { it(isOnline) }
    }
}

class CallbackBridgeExamples {

    /**
     * Bridges a one-shot callback into a cancellable suspend function.
     * If the caller cancels the coroutine, handle.cancel() is invoked automatically.
     */
    suspend fun fetchTokenSuspending(api: LegacyOneShotApi): String =
        suspendCancellableCoroutine { continuation ->
            val handle = api.fetchToken(
                onSuccess = { token ->
                    if (continuation.isActive) continuation.resume(token)
                },
                onError = { error ->
                    if (continuation.isActive) continuation.resumeWithException(error)
                },
            )

            continuation.invokeOnCancellation {
                handle.cancel()
            }
        }

    /**
     * Bridges a multi-event listener into a cold Flow using callbackFlow.
     * awaitClose guarantees the listener is unregistered when collection stops.
     */
    fun observeConnectivity(monitor: LegacyConnectivityMonitor): Flow<Boolean> = callbackFlow {
        val listener: (Boolean) -> Unit = { isOnline ->
            trySend(isOnline)
        }
        monitor.register(listener)

        awaitClose {
            monitor.unregister(listener)
        }
    }
}
