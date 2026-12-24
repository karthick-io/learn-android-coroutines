package com.karthick.coroutines.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.karthick.coroutines.basics.BasicsExamples
import com.karthick.coroutines.callbacks.CallbackBridgeExamples
import com.karthick.coroutines.callbacks.LegacyConnectivityMonitor
import com.karthick.coroutines.cancellation.CancellationExamples
import com.karthick.coroutines.errors.ErrorHandlingExamples
import com.karthick.coroutines.flows.CounterStateHolder
import com.karthick.coroutines.flows.FlowExamples
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.system.measureTimeMillis

enum class LabTopic(val label: String) {
    BASICS("01 Basics"),
    CANCELLATION("02 Cancel"),
    ERRORS("03 Errors"),
    FLOWS("04 Flows"),
    CALLBACKS("05 Callbacks"),
}

data class LabUiState(
    val selectedTopic: LabTopic = LabTopic.BASICS,
    val isRunning: Boolean = false,
    val isCancellableJobActive: Boolean = false,
    val searchQuery: String = "",
    val isConnectivityOnline: Boolean = true,
    val logs: List<String> = listOf("Pick a topic and tap a button to run live coroutine examples."),
)

class CoroutineLabViewModel : ViewModel() {

    private val basics = BasicsExamples()
    private val cancellation = CancellationExamples()
    private val errors = ErrorHandlingExamples()
    private val flows = FlowExamples()
    private val callbacks = CallbackBridgeExamples()
    private val counterHolder = CounterStateHolder()
    private val connectivityMonitor = LegacyConnectivityMonitor()

    private val _uiState = MutableStateFlow(LabUiState())
    val uiState: StateFlow<LabUiState> = _uiState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val queryFlow = MutableStateFlow("")
    val searchResults: StateFlow<List<String>> = flows
        .searchPipeline(queryFlow)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val counterCount: StateFlow<Int> = counterHolder.count

    private var activeCancellableJob: Job? = null

    init {
        viewModelScope.launch {
            counterHolder.events.collect { event ->
                appendLog("SharedFlow event -> $event")
                _snackbarEvents.tryEmit(event)
            }
        }
        viewModelScope.launch {
            callbacks.observeConnectivity(connectivityMonitor).collect { isOnline ->
                _uiState.update { it.copy(isConnectivityOnline = isOnline) }
                appendLog("callbackFlow emitted -> network is ${if (isOnline) "ONLINE" else "OFFLINE"}")
            }
        }
    }

    fun selectTopic(topic: LabTopic) {
        _uiState.update { it.copy(selectedTopic = topic) }
    }

    fun clearLogs() {
        _uiState.update { it.copy(logs = emptyList()) }
    }

    fun runSequentialVsParallel() {
        viewModelScope.launch {
            setRunning(true)
            appendLog("--- 01 Basics: Sequential vs. Parallel ---")
            val seqMs = measureTimeMillis {
                val result = basics.loadDashboardSequentially(delayMs = 400L)
                appendLog("Sequential loaded ${result.userName} (${result.notifications.size} alerts)")
            }
            appendLog("Sequential time: ~${seqMs}ms")

            val parMs = measureTimeMillis {
                val result = basics.loadDashboardInParallel(delayMs = 400L)
                appendLog("Parallel loaded ${result.userName} (${result.notifications.size} alerts)")
            }
            appendLog("Parallel time: ~${parMs}ms (nearly 2x faster!)")
            setRunning(false)
        }
    }

    fun startCancellableJob() {
        activeCancellableJob?.cancel()
        activeCancellableJob = viewModelScope.launch {
            _uiState.update { it.copy(isCancellableJobActive = true) }
            appendLog("--- 02 Cancellation: Starting 10 cooperative steps ---")
            try {
                cancellation.processStepsCooperatively(totalSteps = 10, stepDelayMs = 400L) { step ->
                    appendLog("Step $step / 10 completed")
                }
                appendLog("All 10 steps completed!")
            } finally {
                _uiState.update { it.copy(isCancellableJobActive = false) }
                appendLog("Cleanup finished (job stopped cleanly)")
            }
        }
    }

    fun cancelActiveJob() {
        if (activeCancellableJob?.isActive == true) {
            appendLog("User tapped Cancel -> cancelling Job...")
            activeCancellableJob?.cancel()
        }
    }

    fun runSupervisorVsAtomic() {
        viewModelScope.launch {
            setRunning(true)
            appendLog("--- 03 Error Handling: coroutineScope vs. supervisorScope ---")
            val atomicResult = cancellation.runCatchingPreservingCancellation {
                errors.loadAtomicPair(failRecommendations = true)
            }
            appendLog("coroutineScope (atomic) -> failed: ${atomicResult.exceptionOrNull()?.message}")

            val resilient = errors.loadResilientHomeFeed(failRecommendations = true)
            appendLog(
                "supervisorScope (resilient) -> profile=${resilient.profile}, " +
                    "errors=${resilient.errors}",
            )
            setRunning(false)
        }
    }

    fun runTimeoutAndRetry() {
        viewModelScope.launch {
            setRunning(true)
            val timedOut = errors.fetchWithTimeoutFallback(workDelayMs = 800L, timeoutMs = 200L)
            appendLog("withTimeoutOrNull -> $timedOut")

            val recovered = errors.retryWithBackoff(maxAttempts = 3, initialDelayMs = 150L) { attempt ->
                appendLog("retryWithBackoff attempt #$attempt...")
                if (attempt < 3) throw IllegalStateException("Temporary 503")
                "Success on attempt #$attempt"
            }
            appendLog("retryWithBackoff result -> $recovered")
            setRunning(false)
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        queryFlow.value = query
    }

    fun incrementCounter() {
        counterHolder.increment()
        appendLog("StateFlow count -> ${counterHolder.count.value}")
    }

    fun toggleMockConnectivity() {
        val next = !_uiState.value.isConnectivityOnline
        connectivityMonitor.dispatchStatus(next)
    }

    private fun setRunning(running: Boolean) {
        _uiState.update { it.copy(isRunning = running) }
    }

    private fun appendLog(message: String) {
        _uiState.update { current ->
            current.copy(logs = (current.logs + message).takeLast(30))
        }
    }
}
