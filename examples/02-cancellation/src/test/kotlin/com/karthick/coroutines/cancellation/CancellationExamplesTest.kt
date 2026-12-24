package com.karthick.coroutines.cancellation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CancellationExamplesTest {

    private val examples = CancellationExamples()

    @Test
    fun `cooperative job stops promptly when cancelled`() = runTest {
        val completedSteps = mutableListOf<Int>()

        val job = launch {
            examples.processStepsCooperatively(totalSteps = 10, stepDelayMs = 100L) { step ->
                completedSteps += step
            }
        }

        advanceTimeBy(350L)
        job.cancelAndJoin()

        assertEquals(listOf(1, 2, 3), completedSteps)
    }

    @Test
    fun `nonCancellable finally block still executes on cancellation`() = runTest {
        val logs = mutableListOf<String>()

        val job = launch {
            examples.runWithGuaranteedCleanup { logs += it }
        }

        advanceTimeBy(200L)
        job.cancelAndJoin()

        assertEquals(listOf("Started work", "Cleaned up resources safely"), logs)
    }

    @Test
    fun `runCatchingPreservingCancellation rethrows CancellationException`() = runTest {
        var caughtCancellation = false

        val job = launch {
            try {
                examples.runCatchingPreservingCancellation {
                    delay(1_000L)
                }
            } catch (e: CancellationException) {
                caughtCancellation = true
                throw e
            }
        }

        advanceTimeBy(100L)
        job.cancelAndJoin()

        assertTrue(caughtCancellation)
    }

    @Test
    fun `runCatchingPreservingCancellation wraps normal exceptions as failure`() = runTest {
        val result = examples.runCatchingPreservingCancellation<String> {
            throw IllegalStateException("Network offline")
        }

        assertTrue(result.isFailure)
        assertEquals("Network offline", result.exceptionOrNull()?.message)
    }
}
