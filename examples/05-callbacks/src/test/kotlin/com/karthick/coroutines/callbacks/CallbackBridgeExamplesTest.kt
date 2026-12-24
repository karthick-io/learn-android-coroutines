package com.karthick.coroutines.callbacks

import app.cash.turbine.test
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CallbackBridgeExamplesTest {

    private val bridge = CallbackBridgeExamples()

    @Test
    fun `suspendCancellableCoroutine resumes with token on success`() = runTest {
        val api = object : LegacyOneShotApi {
            override fun fetchToken(
                onSuccess: (String) -> Unit,
                onError: (Throwable) -> Unit,
            ): CancellableHandle {
                onSuccess("token-abc-123")
                return CancellableHandle { }
            }
        }

        val token = bridge.fetchTokenSuspending(api)
        assertEquals("token-abc-123", token)
    }

    @Test
    fun `suspendCancellableCoroutine cancels legacy handle when coroutine is cancelled`() = runTest {
        var handleCancelled = false
        val api = object : LegacyOneShotApi {
            override fun fetchToken(
                onSuccess: (String) -> Unit,
                onError: (Throwable) -> Unit,
            ): CancellableHandle = CancellableHandle { handleCancelled = true }
        }

        val job = launch {
            bridge.fetchTokenSuspending(api)
        }
        testScheduler.runCurrent()
        job.cancelAndJoin()

        assertTrue(handleCancelled)
    }

    @Test
    fun `callbackFlow streams events and unregisters listener on cancel`() = runTest {
        val monitor = LegacyConnectivityMonitor()

        bridge.observeConnectivity(monitor).test {
            assertEquals(1, monitor.activeListenerCount)

            monitor.dispatchStatus(true)
            assertEquals(true, awaitItem())

            monitor.dispatchStatus(false)
            assertEquals(false, awaitItem())

            cancelAndIgnoreRemainingEvents()
        }

        assertEquals(0, monitor.activeListenerCount)
    }
}
