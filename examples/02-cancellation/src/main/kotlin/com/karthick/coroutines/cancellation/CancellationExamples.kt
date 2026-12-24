package com.karthick.coroutines.cancellation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

class CancellationExamples {

    /**
     * Cooperative loop: calls ensureActive() so cancellation stops work immediately
     * instead of wasting CPU until the loop finishes.
     */
    suspend fun processStepsCooperatively(
        totalSteps: Int,
        stepDelayMs: Long = 100L,
        onStep: (Int) -> Unit = {},
    ): Int {
        var completed = 0
        for (step in 1..totalSteps) {
            coroutineContext.ensureActive()
            delay(stepDelayMs)
            completed = step
            onStep(step)
        }
        return completed
    }

    /**
     * Demonstrates cleanup after cancellation using withContext(NonCancellable)
     * so suspending cleanup (closing files/DB/transactions) still runs.
     */
    suspend fun runWithGuaranteedCleanup(
        onLog: (String) -> Unit,
    ) {
        try {
            onLog("Started work")
            delay(1_000L)
            onLog("Finished work")
        } finally {
            withContext(NonCancellable) {
                delay(50L)
                onLog("Cleaned up resources safely")
            }
        }
    }

    /**
     * Safe error wrapper: always rethrows CancellationException so parent scopes
     * cancel cleanly instead of hanging.
     */
    suspend fun <T> runCatchingPreservingCancellation(
        block: suspend () -> T,
    ): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
