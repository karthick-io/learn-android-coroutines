package com.karthick.coroutines.testing

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface SyncUiState {
    data object Idle : SyncUiState
    data object Loading : SyncUiState
    data class Loaded(val items: List<String>) : SyncUiState
    data class Error(val message: String) : SyncUiState
}

/** Example repository with injectable dispatcher for deterministic tests. */
class SyncRepository(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val shouldFail: Boolean = false,
) {
    suspend fun fetchItems(): List<String> = withContext(ioDispatcher) {
        delay(1_000L)
        if (shouldFail) error("Sync failed")
        listOf("Coroutines", "Flows", "Structured Concurrency")
    }

    /** Infinite periodic ticker — best tested with runTest's backgroundScope or Turbine. */
    fun periodicHeartbeat(intervalMs: Long = 5_000L): Flow<Int> = flow {
        var tick = 0
        while (true) {
            emit(++tick)
            delay(intervalMs)
        }
    }
}

/** ViewModel-style controller that drives SyncUiState inside an injected CoroutineScope. */
class SyncController(
    private val repository: SyncRepository,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<SyncUiState>(SyncUiState.Idle)
    val state: StateFlow<SyncUiState> = _state.asStateFlow()

    fun refresh() {
        scope.launch {
            _state.value = SyncUiState.Loading
            _state.value = try {
                SyncUiState.Loaded(repository.fetchItems())
            } catch (e: Exception) {
                SyncUiState.Error(e.message ?: "Unknown error")
            }
        }
    }
}
