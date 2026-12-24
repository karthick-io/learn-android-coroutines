package com.karthick.coroutines.flows

import app.cash.turbine.test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FlowExamplesTest {

    private val examples = FlowExamples()

    @Test
    fun `cold countdownFlow emits values in descending order`() = runTest {
        val emissions = examples.countdownFlow(from = 3, intervalMs = 100L).toList()
        assertEquals(listOf(3, 2, 1, 0), emissions)
    }

    @Test
    fun `searchPipeline debounces rapid typing and cancels stale queries`() = runTest {
        val typedQueries = flow {
            emit("K")
            delay(100L)
            emit("Ko")
            delay(100L)
            emit("Kotlin")
            delay(500L)
        }

        examples.searchPipeline(typedQueries, debounceMs = 300L, searchDelayMs = 100L).test {
            assertEquals(listOf("Kotlin Coroutines", "Kotlin Flow"), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `combineUserAndBadges emits merged state when either flow updates`() = runTest {
        val user = MutableStateFlow("Karthick")
        val unread = MutableStateFlow(2)

        examples.combineUserAndBadges(user, unread).test {
            assertEquals(CombinedScreenState("Hello, Karthick", 2), awaitItem())
            unread.value = 5
            assertEquals(CombinedScreenState("Hello, Karthick", 5), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `CounterStateHolder exposes latest state via StateFlow and milestones via SharedFlow`() = runTest {
        val holder = CounterStateHolder()

        holder.events.test {
            repeat(5) { holder.increment() }
            assertEquals(5, holder.count.value)
            assertEquals("Milestone reached: 5!", awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
