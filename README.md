# ⚡ Learn Android Coroutines

> A multi-module Kotlin & Jetpack Compose playground for mastering **Android Coroutines & Flow**—covering what they are, why they're required, how they work under the hood, how to use them effectively, plus 6 runnable modules with unit tests.

---

## 1. What Are Coroutines & Why Are They Required?

A **Kotlin Coroutine** is a lightweight, cancellable computation that can **suspend** (pause without blocking a thread) and **resume** later on the right thread.

### Why Android Needs Coroutines

- **Prevent ANRs & UI jank:** Android draws frames on a single **Main thread** (~16ms per frame at 60fps). Coroutines offload network, database, and CPU work to background pools without freezing the UI.
- **Replace callback hell:** Write async code sequentially from top to bottom instead of nesting callbacks.
- **Stop memory leaks automatically:** Through **Structured Concurrency**, scopes like `viewModelScope` and `lifecycleScope` automatically cancel child work when a screen or ViewModel is destroyed.
- **Scale cheaply:** One OS thread reserves ~1 MB of stack memory; thousands of suspended coroutines fit inside a few kilobytes on the heap.

![Android Coroutine Execution and Suspension Flow](assets/coroutine-execution-flow.svg)

> Mermaid source: [`assets/coroutine-execution-flow.mmd`](assets/coroutine-execution-flow.mmd)

---

## 2. Under the Hood: How Coroutines Actually Work

Coroutines are **not** OS threads and **not** magic JVM primitives—they are a **Kotlin compiler transformation**:

1. **Continuation-Passing Style (CPS):** The compiler adds a hidden `Continuation<T>` parameter to every `suspend fun`—an object that knows how to resume execution when a result is ready.
2. **State Machine (`label` switch):** Every suspension point (`delay`, `withContext`, network I/O) becomes a numbered `label` inside a generated `when (label)` state machine. Local variables are saved as fields on the `Continuation` object.
3. **Suspend ≠ Block:** At a suspension point, the coroutine returns a `COROUTINE_SUSPENDED` marker and **frees the thread** back to the Dispatcher pool so UI frames or other coroutines can run immediately.
4. **CoroutineContext & Job Tree:** Every coroutine carries a `CoroutineContext` (`Job` + `CoroutineDispatcher` + `CoroutineExceptionHandler`). Parent `Job`s track their children, so cancelling a parent cascades cancellation down the tree.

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

## 3. How to Use Coroutines Effectively

| Practice | Why & How | Module |
| :--- | :--- | :--- |
| **Start `async` calls together** | Don't write `async { }.await()` per line (that runs sequentially). Launch all `async` blocks inside `coroutineScope`, then `.await()` / `awaitAll()`. | [`01-basics`](examples/01-basics) |
| **Keep functions main-safe & inject dispatchers** | Switch threads inside repositories with `withContext(ioDispatcher)` and inject `CoroutineDispatcher` so unit tests stay fast and deterministic. | [`01-basics`](examples/01-basics) · [`06-testing`](examples/06-testing) |
| **Never swallow `CancellationException`** | Always rethrow `CancellationException` before catching general exceptions; check `ensureActive()` in CPU loops and use `NonCancellable` only for `finally` cleanup. | [`02-cancellation`](examples/02-cancellation) |
| **Match scope to failure policy** | Use `coroutineScope` when all calls must succeed together; use `supervisorScope` for independent UI cards where one failure shouldn't break the rest. | [`03-error-handling`](examples/03-error-handling) |
| **Cancel stale streams & respect lifecycle** | Use `debounce` + `flatMapLatest` for search boxes, `StateFlow` for UI state, `SharedFlow` for one-shot events, and `collectAsStateWithLifecycle()` in Compose. | [`04-flows`](examples/04-flows) · [`app`](app) |
| **Always clean up bridged callbacks** | Unregister listeners inside `awaitClose { ... }` in `callbackFlow` and cancel handles in `invokeOnCancellation` for `suspendCancellableCoroutine`. | [`05-callbacks`](examples/05-callbacks) |
| **Test with virtual time, never `Thread.sleep`** | Use `runTest`, `StandardTestDispatcher`, `advanceTimeBy()`, and `Turbine` so multi-second flows test in milliseconds. | [`06-testing`](examples/06-testing) |

---

## 4. Multi-Module Playground & Examples

![Learn Android Coroutines Multi-Module Architecture](assets/coroutines-roadmap.svg)

> Mermaid source: [`assets/coroutines-roadmap.mmd`](assets/coroutines-roadmap.mmd)

| Module | What's Inside | Verification |
| :--- | :--- | :--- |
| [**`app`**](app) | Interactive **Coroutine Lab** Compose app (`viewModelScope`, live search, cancellation controls, live execution log, `@Preview`) | `./gradlew :app:assembleDebug` |
| [**`examples/01-basics`**](examples/01-basics) | `suspend`, sequential vs. parallel `async`/`awaitAll`, `Dispatchers` | `BasicsExamplesTest` (3 tests) |
| [**`examples/02-cancellation`**](examples/02-cancellation) | `ensureActive()`, `NonCancellable` cleanup, `CancellationException` safety | `CancellationExamplesTest` (4 tests) |
| [**`examples/03-error-handling`**](examples/03-error-handling) | `coroutineScope` vs. `supervisorScope`, `withTimeoutOrNull`, exponential retry | `ErrorHandlingExamplesTest` (4 tests) |
| [**`examples/04-flows`**](examples/04-flows) | Cold `Flow`, debounced `flatMapLatest`, `combine`, `StateFlow` vs. `SharedFlow` | `FlowExamplesTest` (4 tests) |
| [**`examples/05-callbacks`**](examples/05-callbacks) | `suspendCancellableCoroutine` & `callbackFlow` + `awaitClose` | `CallbackBridgeExamplesTest` (3 tests) |
| [**`examples/06-testing`**](examples/06-testing) | `runTest`, `StandardTestDispatcher`, `advanceTimeBy`, `Turbine` | `TestingPatternsTest` (3 tests) |

---

## 5. Quick Start

```bash
# Run all 21 unit tests across all 6 modules
./gradlew test

# Build the Coroutine Lab Android app
./gradlew :app:assembleDebug

# Or deploy / render Compose previews with Android CLI
android run
android preview render
```

**Tech Stack:** Kotlin `2.3.20` · Coroutines `1.10.2` · Turbine `1.2.0` · AGP `9.0.1` · Gradle `9.1.0` · Compose BOM `2025.05.00` · SDK `36`

---

## 6. Top Interview Questions

Preparing for Android interviews? Check out [**`INTERVIEW_QUESTIONS.md`**](INTERVIEW_QUESTIONS.md) for **15 high-signal Coroutines & Flow Q&As** with collapsible answers linked straight to the runnable modules—covering:

- **Under the hood:** CPS state machines, `launch` vs. `async`, `Dispatchers.IO` vs. `Default`, `GlobalScope` pitfalls
- **Cancellation & errors:** Cooperative loops, the `CancellationException` trap, `coroutineScope` vs. `supervisorScope`, `NonCancellable`
- **Flow & Compose:** Cold `Flow` vs. `StateFlow` vs. `SharedFlow`, `collectAsStateWithLifecycle`, `flatMapLatest` search, `WhileSubscribed(5_000)`
- **Callbacks & testing:** `suspendCancellableCoroutine` vs. `callbackFlow`, `StandardTestDispatcher` vs. `UnconfinedTestDispatcher`, and Turbine
