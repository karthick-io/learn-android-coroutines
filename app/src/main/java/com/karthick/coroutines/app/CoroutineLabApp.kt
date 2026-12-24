package com.karthick.coroutines.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoroutineLabScreen(
    viewModel: CoroutineLabViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val counter by viewModel.counterCount.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    CoroutineLabContent(
        uiState = uiState,
        searchResults = searchResults,
        counter = counter,
        snackbarHostState = snackbarHostState,
        onSelectTopic = viewModel::selectTopic,
        onRunSequentialVsParallel = viewModel::runSequentialVsParallel,
        onStartCancellable = viewModel::startCancellableJob,
        onCancelJob = viewModel::cancelActiveJob,
        onRunSupervisorVsAtomic = viewModel::runSupervisorVsAtomic,
        onRunTimeoutAndRetry = viewModel::runTimeoutAndRetry,
        onSearchChanged = viewModel::onSearchQueryChanged,
        onIncrementCounter = viewModel::incrementCounter,
        onToggleConnectivity = viewModel::toggleMockConnectivity,
        onClearLogs = viewModel::clearLogs,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoroutineLabContent(
    uiState: LabUiState,
    searchResults: List<String>,
    counter: Int,
    snackbarHostState: SnackbarHostState,
    onSelectTopic: (LabTopic) -> Unit,
    onRunSequentialVsParallel: () -> Unit,
    onStartCancellable: () -> Unit,
    onCancelJob: () -> Unit,
    onRunSupervisorVsAtomic: () -> Unit,
    onRunTimeoutAndRetry: () -> Unit,
    onSearchChanged: (String) -> Unit,
    onIncrementCounter: () -> Unit,
    onToggleConnectivity: () -> Unit,
    onClearLogs: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Coroutine Lab") },
                actions = {
                    TextButton(onClick = onClearLogs) {
                        Text("Clear Logs")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(LabTopic.entries) { topic ->
                    FilterChip(
                        selected = uiState.selectedTopic == topic,
                        onClick = { onSelectTopic(topic) },
                        label = { Text(topic.label) },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    when (uiState.selectedTopic) {
                        LabTopic.BASICS -> {
                            Text("Sequential vs. Parallel async/await", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = onRunSequentialVsParallel, enabled = !uiState.isRunning) {
                                Text("Run Timing Comparison")
                            }
                        }

                        LabTopic.CANCELLATION -> {
                            Text("Cooperative Cancellation & Cleanup", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = onStartCancellable, enabled = !uiState.isCancellableJobActive) {
                                    Text("Start 10 Steps")
                                }
                                OutlinedButton(onClick = onCancelJob, enabled = uiState.isCancellableJobActive) {
                                    Text("Cancel Job")
                                }
                            }
                        }

                        LabTopic.ERRORS -> {
                            Text("supervisorScope, Timeout & Retry", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = onRunSupervisorVsAtomic, enabled = !uiState.isRunning) {
                                    Text("Compare Scopes")
                                }
                                OutlinedButton(onClick = onRunTimeoutAndRetry, enabled = !uiState.isRunning) {
                                    Text("Timeout & Retry")
                                }
                            }
                        }

                        LabTopic.FLOWS -> {
                            Text("Debounced Search & StateFlow/SharedFlow", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = uiState.searchQuery,
                                onValueChange = onSearchChanged,
                                label = { Text("Search Kotlin topics (300ms debounce)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Matches: ${searchResults.joinToString(", ").ifEmpty { "None" }}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = onIncrementCounter) {
                                Text("Count: $counter (SharedFlow toast every 5)")
                            }
                        }

                        LabTopic.CALLBACKS -> {
                            Text("callbackFlow Bridge", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Status: ${if (uiState.isConnectivityOnline) "ONLINE" else "OFFLINE"}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = onToggleConnectivity) {
                                Text("Dispatch Legacy Callback Event")
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("Live Execution Log", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(uiState.logs) { entry ->
                    Text(
                        text = "• $entry",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CoroutineLabPreview() {
    MaterialTheme {
        CoroutineLabContent(
            uiState = LabUiState(
                logs = listOf(
                    "Sequential time: ~804ms",
                    "Parallel time: ~402ms (nearly 2x faster!)",
                ),
            ),
            searchResults = listOf("Kotlin Coroutines", "Kotlin Flow"),
            counter = 3,
            snackbarHostState = remember { SnackbarHostState() },
            onSelectTopic = {},
            onRunSequentialVsParallel = {},
            onStartCancellable = {},
            onCancelJob = {},
            onRunSupervisorVsAtomic = {},
            onRunTimeoutAndRetry = {},
            onSearchChanged = {},
            onIncrementCounter = {},
            onToggleConnectivity = {},
            onClearLogs = {},
        )
    }
}
