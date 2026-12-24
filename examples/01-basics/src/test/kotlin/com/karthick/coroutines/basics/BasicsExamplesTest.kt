package com.karthick.coroutines.basics

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BasicsExamplesTest {

    @Test
    fun `sequential load takes sum of delays while parallel takes max delay`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val examples = BasicsExamples(ioDispatcher = dispatcher, defaultDispatcher = dispatcher)

        val seqStart = currentTime
        val sequential = examples.loadDashboardSequentially(delayMs = 300L)
        val seqDuration = currentTime - seqStart

        val parStart = currentTime
        val parallel = examples.loadDashboardInParallel(delayMs = 300L)
        val parDuration = currentTime - parStart

        assertEquals("Karthick", sequential.userName)
        assertEquals(3, sequential.notifications.size)
        assertEquals(600L, seqDuration)

        assertEquals("Karthick", parallel.userName)
        assertEquals(3, parallel.notifications.size)
        assertEquals(300L, parDuration)
    }

    @Test
    fun `fetchItemsInParallel preserves order and runs concurrently`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val examples = BasicsExamples(ioDispatcher = dispatcher, defaultDispatcher = dispatcher)

        val start = currentTime
        val result = examples.fetchItemsInParallel(listOf(1, 2, 3, 4), delayMs = 200L)
        val elapsed = currentTime - start

        assertEquals(listOf("Item #1", "Item #2", "Item #3", "Item #4"), result)
        assertEquals(200L, elapsed)
    }

    @Test
    fun `computeSquares runs on default dispatcher`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val examples = BasicsExamples(ioDispatcher = dispatcher, defaultDispatcher = dispatcher)

        assertEquals(listOf(1, 4, 9, 16), examples.computeSquares(4))
    }
}
