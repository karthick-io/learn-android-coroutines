package com.karthick.coroutines.errors

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ErrorHandlingExamplesTest {

    private val examples = ErrorHandlingExamples()

    @Test(expected = RuntimeException::class)
    fun `coroutineScope fails atomically when one child throws`() = runTest {
        examples.loadAtomicPair(failRecommendations = true)
    }

    @Test
    fun `supervisorScope keeps healthy children when one child fails`() = runTest {
        val result = examples.loadResilientHomeFeed(failRecommendations = true)

        assertEquals("Karthick", result.profile)
        assertTrue(result.recommendations.isEmpty())
        assertEquals(listOf("Recommendations 503"), result.errors)
    }

    @Test
    fun `withTimeoutOrNull returns fallback when slow`() = runTest {
        val slow = examples.fetchWithTimeoutFallback(workDelayMs = 1_000L, timeoutMs = 200L)
        val fast = examples.fetchWithTimeoutFallback(workDelayMs = 100L, timeoutMs = 500L)

        assertEquals("Cached fallback", slow)
        assertEquals("Fresh network response", fast)
    }

    @Test
    fun `retryWithBackoff succeeds on third attempt with exponential delays`() = runTest {
        val attempts = mutableListOf<Int>()
        val start = currentTime

        val value = examples.retryWithBackoff(maxAttempts = 3, initialDelayMs = 100L, factor = 2.0) { attempt ->
            attempts += attempt
            if (attempt < 3) throw IllegalStateException("Temporary glitch")
            "Recovered on attempt $attempt"
        }

        assertEquals("Recovered on attempt 3", value)
        assertEquals(listOf(1, 2, 3), attempts)
        // Delays: 100ms (after attempt 1) + 200ms (after attempt 2) = 300ms
        assertEquals(300L, currentTime - start)
    }
}
