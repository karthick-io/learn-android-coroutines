# ⚡ Learn Android Coroutines

> A 10-minute guide & multi-module Jetpack Compose playground for mastering **Android Coroutines & Flow**—covering internals, builders, dispatchers, cancellation, error handling, Flow, testing, and 6 runnable example modules.

---

## 1. What Are Coroutines & Why Android Needs Them

A **Kotlin Coroutine** is a lightweight, cancellable computation that can **suspend** (pause without blocking a thread) and **resume** later on the right thread.

- **Prevent ANRs & UI jank:** Android renders UI on a single **Main thread** (~8.3ms per frame at 120fps / ~16.6ms at 60fps). Coroutines offload network, database, and CPU work to background pools while keeping UI smooth. *(Deep dive: [PREVENT_ANRS_AND_UI_JANK.md](PREVENT_ANRS_AND_UI_JANK.md))*
- **Replace callback hell:** Write async logic sequentially from top to bottom.
- **Prevent memory leaks (Structured Concurrency):** Every coroutine belongs to a parent `CoroutineScope` / `Job` (`viewModelScope`, `lifecycleScope`). Parents wait for children, cancelling a parent cancels all children, and unhandled errors propagate cleanly.
  - **Avoid `GlobalScope`:** It lives for the entire app process, ignores screen lifecycles, leaks memory, and is hard to test. Use `viewModelScope`, `lifecycleScope`, or an injected app-level `CoroutineScope`.
- **Scale cheaply:** One OS thread reserves ~1 MB of stack memory; thousands of suspended coroutines fit in a few kilobytes on the heap.

![Android Coroutine Execution and Suspension Flow](assets/coroutine-execution-flow.svg)

> Mermaid source: [`assets/coroutine-execution-flow.mmd`](assets/coroutine-execution-flow.mmd)

---

## 2. Under the Hood: How Coroutines Work

Coroutines are **not** OS threads—they are a **Kotlin compiler transformation**:

1. **Continuation-Passing Style (CPS):** The compiler adds a hidden `Continuation<T>` parameter to every `suspend fun` that knows how to resume execution when a result arrives.
2. **State Machine (`label` switch):** Each suspension point becomes a `label` inside a generated `when (label)` block. Local variables are saved as fields on the `Continuation` heap object.
3. **Suspend ≠ Block:** At a suspension point, the coroutine returns `COROUTINE_SUSPENDED` and **releases the thread** back to the Dispatcher pool so UI frames or other coroutines run immediately.
4. **CoroutineContext & Job Tree:** Every coroutine carries a `CoroutineContext` (`Job` + `CoroutineDispatcher` + `CoroutineExceptionHandler`). Cancelling a parent `Job` cascades cancellation down its entire child tree.

![Under the Hood: Kotlin Compiler State Machine (CPS)](assets/coroutine-under-the-hood.svg)

> Mermaid source: [`assets/coroutine-under-the-hood.mmd`](assets/coroutine-under-the-hood.mmd)

```kotlin
// What you write:
suspend fun loadUser(): User {
    val token = fetchToken()     // Suspension point #1
    return fetchProfile(token)   // Suspension point #2
}

// What kotlinc generates (simplified CPS state machine):
fun loadUser(cont: LoadUserContinuation): Any {
    when (cont.label) {
        0 -> {
            cont.label = 1
            val token = fetchToken(cont)
            if (token == COROUTINE_SUSPENDED) return COROUTINE_SUSPENDED
            cont.token = token as String
            cont.label = 2
            return fetchProfile(cont.token, cont)
        }
        1 -> {
            cont.token = cont.result as String
            cont.label = 2
            return fetchProfile(cont.token, cont)
        }
        2 -> return cont.result as User
        else -> error("Invalid state")
    }
}
```

---

## 3. Core Builders & Dispatchers

### `launch` vs. `async`
- **`launch`** is fire-and-forget and returns a `Job` (uncaught exceptions propagate immediately to the parent scope).
- **`async`** returns a `Deferred<T>` so you can retrieve a value via `.await()`.
- **Common trap:** Writing `async { fetchA() }.await()` then `async { fetchB() }.await()` runs **sequentially**. Start both `async` blocks first inside `coroutineScope`, then call `.await()` / `awaitAll()` (see [`01-basics`](examples/01-basics)).

### Dispatchers (Always Inject Them!)

| Dispatcher | Purpose | Threading Detail |
| :--- | :--- | :--- |
| **`Dispatchers.Main`** | UI updates on Android | Posts work to the Main Looper queue |
| **`Dispatchers.Main.immediate`** | Default for `viewModelScope` | Runs immediately without re-dispatching if already on Main |
| **`Dispatchers.Default`** | CPU-heavy work (sorting, JSON, diffing) | Thread pool sized to CPU cores |
| **`Dispatchers.IO`** | Blocking I/O (network, Room, files) | Scales to 64+ threads and **shares threads** with `Default`, keeping `withContext(Dispatchers.IO)` switches cheap |

> **Best practice:** Make repository `suspend` functions **main-safe** with `withContext(ioDispatcher)` and inject `CoroutineDispatcher` via constructor for fast, deterministic tests.

---

## 4. Cancellation & Error Handling

### Cooperative Cancellation Rules
- **Cancellation is cooperative:** `job.cancel()` only marks the job as *Cancelling*—it never forcefully kills a thread. Standard suspending functions (`delay`, `yield`, `withContext`) check cancellation automatically and throw `CancellationException`. Inside tight CPU loops, call `coroutineContext.ensureActive()` or check `isActive`.
- **Never swallow `CancellationException`:** Because `CancellationException` extends `IllegalStateException` (an `Exception`), a broad `catch (e: Exception)` breaks structured concurrency. Always rethrow it first (`catch (e: CancellationException) { throw e }`).
- **Suspending cleanup needs `NonCancellable`:** Once cancelled, any `suspend` call inside `finally` throws `CancellationException` immediately. Wrap async cleanup (closing transactions/streams) in `withContext(NonCancellable) { ... }`—and never use `NonCancellable` for normal work (see [`02-cancellation`](examples/02-cancellation)).

### Error Handling & Supervision
- **`coroutineScope` (Atomic):** All-or-nothing. If one child fails, all siblings are cancelled and the exception propagates up.
- **`supervisorScope` (Isolated):** Children fail independently—if a recommendations widget throws, the user profile still loads.
  - **Subtle trap:** Passing `launch(SupervisorJob())` does **not** supervise sibling children—it breaks the parent-child link instead. Always use `supervisorScope { ... }` or configure the parent `CoroutineScope(SupervisorJob() + ...)`.
- **Why outer `try/catch` around `launch { throw }` fails:** `launch` starts asynchronously and returns a `Job` immediately, so the outer `try/catch` exits before the lambda throws. Catch errors *inside* the `launch` block, or use `supervisorScope` + `async` and catch around `.await()` (see [`03-error-handling`](examples/03-error-handling)).

---

## 5. Kotlin Flow & Lifecycle on Android

### Cold `Flow` vs. `StateFlow` vs. `SharedFlow`

| Type | Behavior | Best Used For |
| :--- | :--- | :--- |
| **Cold `Flow`** | Starts fresh for each collector; stops when cancelled | Repository streams (Room queries, pagination) |
| **Hot `StateFlow`** | Always holds a value, conflates duplicates (`distinctUntilChanged`), `replay = 1` | Screen `UiState` surviving config changes |
| **Hot `SharedFlow`** | Configurable `replay` / buffer; emits duplicate values | One-shot events (snackbars, navigation, toasts) |

### Transforming Streams (`flatMap*` Operators)
- **`flatMapConcat`:** Runs inner flows sequentially (old search queries delay newer ones).
- **`flatMapMerge`:** Runs inner flows concurrently and merges results (stale responses can overwrite newer results).
- **`flatMapLatest`:** **Best for live search**—cancels the previous in-flight flow immediately when a new query arrives. Pair with `debounce(300)` + `distinctUntilChanged()` (see [`04-flows`](examples/04-flows)).

### Lifecycle-Safe Collection & `stateIn`
- **Use `collectAsStateWithLifecycle()`** (backed by `repeatOnLifecycle(Lifecycle.State.STARTED)`) instead of plain `collectAsState()`. Plain `collectAsState()` keeps upstream Flows running in the background, wasting battery and network; `collectAsStateWithLifecycle()` stops in `onStop` and restarts in `onStart`.
- **Use `SharingStarted.WhileSubscribed(5_000)`** with `stateIn` in ViewModels (instead of `Eagerly` which runs forever, or `Lazily` which never stops). The 5-second grace period survives screen rotations without restarting network/DB work while still freeing resources when backgrounded.

---

## 6. Bridging Callbacks & Testing

### Bridging Legacy APIs ([`05-callbacks`](examples/05-callbacks))
- **`suspendCancellableCoroutine`:** Wraps a **single-shot** callback (`onSuccess`/`onError`). Always cancel the underlying request inside `continuation.invokeOnCancellation { ... }`.
- **`callbackFlow`:** Wraps a **multi-emission listener** (connectivity, location, sensors) using `trySend(...)`. Always unregister inside `awaitClose { ... }` to prevent memory leaks.

### Fast, Deterministic Testing ([`06-testing`](examples/06-testing))
- Never use `Thread.sleep()`. Run tests inside **`runTest`** (`kotlinx-coroutines-test`) with an injected test dispatcher so multi-second delays finish in milliseconds using a virtual clock:
  - **`StandardTestDispatcher`:** Queues new coroutines so you can assert intermediate states (`Idle` → `runCurrent()` → `Loading` → `advanceUntilIdle()` → `Loaded`).
  - **`UnconfinedTestDispatcher`:** Runs coroutines eagerly up to the first suspension point (convenient for simple `StateFlow` assertions).
- For infinite Flows (tickers, connectivity), collect with **Turbine** (`flow.test { awaitItem(); cancelAndIgnoreRemainingEvents() }`) or `backgroundScope` so `runTest` never hangs.

---

## 7. Multi-Module Playground & Interview Practice

![Learn Android Coroutines Multi-Module Architecture](assets/coroutines-roadmap.svg)

> Mermaid source: [`assets/coroutines-roadmap.mmd`](assets/coroutines-roadmap.mmd)

| Module | What's Inside | Verification |
| :--- | :--- | :--- |
| [**`app`**](app) | Interactive **Coroutine Lab** Compose app (`viewModelScope`, live search, cancellation controls, live log, `@Preview`) | `./gradlew :app:assembleDebug` |
| [**`examples/01-basics`**](examples/01-basics) | `suspend`, sequential vs. parallel `async`/`awaitAll`, injectable `Dispatchers` | `BasicsExamplesTest` (3 tests) |
| [**`examples/02-cancellation`**](examples/02-cancellation) | `ensureActive()`, `NonCancellable` cleanup, `CancellationException` safety | `CancellationExamplesTest` (4 tests) |
| [**`examples/03-error-handling`**](examples/03-error-handling) | `coroutineScope` vs. `supervisorScope`, `withTimeoutOrNull`, exponential retry | `ErrorHandlingExamplesTest` (4 tests) |
| [**`examples/04-flows`**](examples/04-flows) | Cold `Flow`, debounced `flatMapLatest`, `combine`, `StateFlow` vs. `SharedFlow` | `FlowExamplesTest` (4 tests) |
| [**`examples/05-callbacks`**](examples/05-callbacks) | `suspendCancellableCoroutine` & `callbackFlow` + `awaitClose` | `CallbackBridgeExamplesTest` (3 tests) |
| [**`examples/06-testing`**](examples/06-testing) | `runTest`, `StandardTestDispatcher`, `advanceTimeBy`, `Turbine` | `TestingPatternsTest` (3 tests) |

### Quick Start
```bash
./gradlew test                 # Run all 21 unit tests across all 6 modules
./gradlew :app:assembleDebug   # Build the Coroutine Lab Android app
android run                    # Or deploy & run with Android CLI
```

### 🛡️ Deep Dive — Preventing ANRs & UI Jank
Want to avoid the hidden coroutine traps that still freeze the Main thread? Read [**`PREVENT_ANRS_AND_UI_JANK.md`**](PREVENT_ANRS_AND_UI_JANK.md) for the **8.3ms frame budget**, 6 real-world ANR/jank traps (`viewModelScope` running on Main, `runBlocking`, missing `flowOn`, `Mutex` vs `synchronized`), and a `StrictMode` + Perfetto verification checklist.

### 🎯 Test Yourself — Top 15 Interview Questions
Finished reading this guide? Open [**`INTERVIEW_QUESTIONS.md`**](INTERVIEW_QUESTIONS.md) to quiz yourself on all **15 must-know Android Coroutines & Flow interview questions** (collapsible answers)—every single answer is covered right here above!

**Tech Stack:** Kotlin `2.3.20` · Coroutines `1.10.2` · Turbine `1.2.0` · AGP `9.0.1` · Gradle `9.1.0` · Compose BOM `2025.05.00` · SDK `36`
