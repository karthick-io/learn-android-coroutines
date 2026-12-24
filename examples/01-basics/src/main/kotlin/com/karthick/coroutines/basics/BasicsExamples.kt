package com.karthick.coroutines.basics

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class DashboardData(
    val userName: String,
    val notifications: List<String>,
    val mode: String,
)

class BasicsExamples(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    /** Simulates an I/O network call using an injected dispatcher. */
    suspend fun fetchUserName(delayMs: Long = 300L): String = withContext(ioDispatcher) {
        delay(delayMs)
        "Karthick"
    }

    /** Simulates fetching notifications over the network. */
    suspend fun fetchNotifications(delayMs: Long = 300L): List<String> = withContext(ioDispatcher) {
        delay(delayMs)
        listOf("Build succeeded", "PR approved", "New Compose release")
    }

    /**
     * Sequential execution: total time = delay1 + delay2 (~600ms).
     * Use when the second call depends on the result of the first.
     */
    suspend fun loadDashboardSequentially(delayMs: Long = 300L): DashboardData {
        val user = fetchUserName(delayMs)
        val notifications = fetchNotifications(delayMs)
        return DashboardData(user, notifications, mode = "Sequential")
    }

    /**
     * Parallel execution with async/await inside coroutineScope:
     * total time = max(delay1, delay2) (~300ms).
     */
    suspend fun loadDashboardInParallel(delayMs: Long = 300L): DashboardData = coroutineScope {
        val userDeferred = async { fetchUserName(delayMs) }
        val notificationsDeferred = async { fetchNotifications(delayMs) }

        DashboardData(
            userName = userDeferred.await(),
            notifications = notificationsDeferred.await(),
            mode = "Parallel",
        )
    }

    /** Runs independent items concurrently and collects all results with awaitAll. */
    suspend fun fetchItemsInParallel(ids: List<Int>, delayMs: Long = 100L): List<String> =
        coroutineScope {
            ids.map { id ->
                async(ioDispatcher) {
                    delay(delayMs)
                    "Item #$id"
                }
            }.awaitAll()
        }

    /** Demonstrates offloading CPU-heavy computation onto Dispatchers.Default. */
    suspend fun computeSquares(limit: Int): List<Int> = withContext(defaultDispatcher) {
        (1..limit).map { it * it }
    }
}
