package com.karthick.coroutines.testing

import app.cash.turbine.test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TestingPatternsTest {

    @Test
    fun `StandardTestDispatcher lets you assert intermediate Loading state before Loaded`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val controller = SyncController(
            repository = SyncRepository(ioDispatcher = dispatcher),
            scope = this,
        )

        assertEquals(SyncUiState.Idle, controller.state.value)

        controller.refresh()
        // Advance only queued work at time=0 (before the 1_000ms delay finishes)
        runCurrent()
        assertEquals(SyncUiState.Loading, controller.state.value)

        // Fast-forward virtual clock past the 1_000ms delay instantaneously
        advanceUntilIdle()
        assertEquals(
            SyncUiState.Loaded(listOf("Coroutines", "Flows", "Structured Concurrency")),
            controller.state.value,
        )
    }

    @Test
    fun `SyncController emits Error state when repository throws`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val controller = SyncController(
            repository = SyncRepository(ioDispatcher = dispatcher, shouldFail = true),
            scope = this,
        )

        controller.refresh()
        advanceUntilIdle()

        assertEquals(SyncUiState.Error("Sync failed"), controller.state.value)
    }

    @Test
    fun `infinite heartbeat flow tested cleanly with virtual time and Turbine`() = runTest {
        val repository = SyncRepository()

        repository.periodicHeartbeat(intervalMs = 5_000L).test {
            assertEquals(1, awaitItem())
            advanceTimeBy(5_000L)
            assertEquals(2, awaitItem())
            advanceTimeBy(5_000L)
            assertEquals(3, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
