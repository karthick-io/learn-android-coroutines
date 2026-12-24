package com.karthick.coroutines.errors

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull

data class HomeFeedResult(
    val profile: String?,
    val recommendations: List<String>,
    val errors: List<String>,
)

class ErrorHandlingExamples {

    /**
     * All-or-nothing: if one child fails inside coroutineScope, the sibling is cancelled
     * and the exception propagates to the caller.
     */
    suspend fun loadAtomicPair(failRecommendations: Boolean): Pair<String, List<String>> =
        coroutineScope {
            val profile = async {
                delay(150L)
                "Karthick"
            }
            val recs = async {
                delay(100L)
                if (failRecommendations) throw RuntimeException("Recommendations 503")
                listOf("Coroutines Deep Dive", "Compose Performance")
            }
            profile.await() to recs.await()
        }

    /**
     * Independent children: supervisorScope isolates failures so the profile still loads
     * even when recommendations fail.
     */
    suspend fun loadResilientHomeFeed(failRecommendations: Boolean): HomeFeedResult =
        supervisorScope {
            val errors = mutableListOf<String>()

            val profileDeferred = async {
                delay(150L)
                "Karthick"
            }
            val recsDeferred = async {
                delay(100L)
                if (failRecommendations) throw RuntimeException("Recommendations 503")
                listOf("Coroutines Deep Dive", "Compose Performance")
            }

            val profile = runCatching { profileDeferred.await() }
                .onFailure { if (it is CancellationException) throw it else errors += (it.message ?: "Profile failed") }
                .getOrNull()

            val recs = runCatching { recsDeferred.await() }
                .onFailure { if (it is CancellationException) throw it else errors += (it.message ?: "Recs failed") }
                .getOrDefault(emptyList())

            HomeFeedResult(profile = profile, recommendations = recs, errors = errors)
        }

    /** Returns a fallback value instead of hanging when an operation exceeds timeoutMs. */
    suspend fun fetchWithTimeoutFallback(
        workDelayMs: Long,
        timeoutMs: Long,
        fallback: String = "Cached fallback",
    ): String = withTimeoutOrNull(timeoutMs) {
        delay(workDelayMs)
        "Fresh network response"
    } ?: fallback

    /** Retries a transient operation with exponential backoff while preserving cancellation. */
    suspend fun <T> retryWithBackoff(
        maxAttempts: Int = 3,
        initialDelayMs: Long = 100L,
        factor: Double = 2.0,
        block: suspend (attempt: Int) -> T,
    ): T {
        var currentDelay = initialDelayMs
        repeat(maxAttempts - 1) { index ->
            try {
                return block(index + 1)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                delay(currentDelay)
                currentDelay = (currentDelay * factor).toLong()
            }
        }
        return block(maxAttempts)
    }
}
