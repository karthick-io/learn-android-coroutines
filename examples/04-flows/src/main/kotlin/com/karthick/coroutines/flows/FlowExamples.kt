package com.karthick.coroutines.flows

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

data class CombinedScreenState(
    val greeting: String,
    val badgeCount: Int,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class FlowExamples {

    private val catalog = listOf(
        "Kotlin Coroutines",
        "Kotlin Flow",
        "Jetpack Compose",
        "Android CLI",
        "Structured Concurrency",
        "StateFlow & SharedFlow",
    )

    /** Cold flow: emits a countdown only when a collector subscribes. */
    fun countdownFlow(from: Int, intervalMs: Long = 100L): Flow<Int> = flow {
        for (value in from downTo 0) {
            emit(value)
            if (value > 0) delay(intervalMs)
        }
    }

    /**
     * Live search pipeline:
     * 1. debounce waits for the user to pause typing
     * 2. distinctUntilChanged skips duplicate queries
     * 3. flatMapLatest cancels any in-flight search when a newer query arrives
     */
    fun searchPipeline(
        queries: Flow<String>,
        debounceMs: Long = 300L,
        searchDelayMs: Long = 150L,
    ): Flow<List<String>> = queries
        .map { it.trim() }
        .debounce(debounceMs)
        .distinctUntilChanged()
        .flatMapLatest { query ->
            flow {
                if (query.isEmpty()) {
                    emit(catalog)
                } else {
                    delay(searchDelayMs)
                    emit(catalog.filter { it.contains(query, ignoreCase = true) })
                }
            }
        }

    /** Combines two independent StateFlows into one derived UI model. */
    fun combineUserAndBadges(
        userName: Flow<String>,
        unreadCount: Flow<Int>,
    ): Flow<CombinedScreenState> = combine(userName, unreadCount) { name, count ->
        CombinedScreenState(greeting = "Hello, $name", badgeCount = count)
    }
}

/**
 * Demonstrates StateFlow (holds latest UI state) vs. SharedFlow (one-shot UI events).
 */
class CounterStateHolder {
    private val _count = MutableStateFlow(0)
    val count: StateFlow<Int> = _count.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val events: SharedFlow<String> = _events.asSharedFlow()

    fun increment() {
        val next = _count.value + 1
        _count.value = next
        if (next % 5 == 0) {
            _events.tryEmit("Milestone reached: $next!")
        }
    }
}
