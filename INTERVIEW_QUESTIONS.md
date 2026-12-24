# 🎯 Android Coroutines & Flow — Top 15 Interview Questions

> High-signal questions frequently asked in Android interviews (Mid → Senior/Staff), with concise answers and links to runnable examples in this repo. Click any question to reveal the answer.

---

## 🧠 Core & Under the Hood

<details>
<summary><b>1. How is a coroutine different from a thread, and how does <code>suspend</code> work without blocking?</b></summary>

- A **thread** is an OS resource (~1 MB stack, expensive context switches). A **coroutine** is a lightweight user-space computation (~a few bytes on the heap) scheduled onto a thread pool.
- Under the hood, `kotlinc` uses **Continuation-Passing Style (CPS)**: every `suspend fun` receives a hidden `Continuation<T>` and is compiled into a `when (label)` state machine. At a suspension point, it saves `label` + local variables on the heap, returns `COROUTINE_SUSPENDED`, and **frees the thread** until `resumeWith(result)` resumes it.
</details>

<details>
<summary><b>2. What is the difference between <code>launch</code> and <code>async</code>? When does <code>async</code> accidentally run sequentially?</b></summary>

- `launch` is fire-and-forget and returns a `Job` (exceptions propagate immediately to the parent scope).
- `async` returns a `Deferred<T>` so you can retrieve a result with `.await()`.
- **Common trap:** Calling `async { fetchA() }.await()` followed by `async { fetchB() }.await()` runs **sequentially**. Start both `async` blocks first inside `coroutineScope`, then call `.await()` / `awaitAll()`.
- *See runnable example:* [`examples/01-basics`](examples/01-basics)
</details>

<details>
<summary><b>3. Explain <code>Dispatchers.Main</code>, <code>Main.immediate</code>, <code>IO</code>, and <code>Default</code>.</b></summary>

- **`Dispatchers.Main`:** Android UI thread (posts work to the Looper queue).
- **`Dispatchers.Main.immediate`:** Runs immediately without re-dispatching if already on the Main thread (default for `viewModelScope`).
- **`Dispatchers.Default`:** CPU-bound work (sorting, JSON parsing, diffing); sized to CPU cores.
- **`Dispatchers.IO`:** Blocking I/O (network, Room/SQLite, files); scales up to 64+ threads and **shares the underlying thread pool** with `Default`, making `withContext(Dispatchers.IO)` switches very cheap.
</details>

<details>
<summary><b>4. What is Structured Concurrency, and why should you avoid <code>GlobalScope</code>?</b></summary>

- **Structured Concurrency** ties every coroutine to a parent `CoroutineScope` / `Job`. Parents wait for children, cancelling a parent cancels all children, and unhandled child errors propagate up—preventing leaked background work.
- `GlobalScope` lives for the entire app process, ignores screen/ViewModel lifecycles, leaks memory, and makes unit testing hard. Use `viewModelScope`, `lifecycleScope`, or an injected app-level `CoroutineScope` instead.
</details>

---

## 🛑 Cancellation & Error Handling

<details>
<summary><b>5. Why is coroutine cancellation cooperative, and how do you cancel a tight CPU loop?</b></summary>

- Calling `job.cancel()` only marks the `Job` as *Cancelling*; it never forcefully kills a thread.
- Standard `kotlinx.coroutines` suspending functions (`delay`, `yield`, `withContext`) automatically check cancellation and throw `CancellationException`.
- Inside a CPU-bound loop without suspending calls, explicitly call `coroutineContext.ensureActive()` or check `isActive`.
- *See runnable example:* [`examples/02-cancellation`](examples/02-cancellation)
</details>

<details>
<summary><b>6. What happens if you catch <code>Exception</code> inside a coroutine without rethrowing <code>CancellationException</code>?</b></summary>

- Because `CancellationException` extends `IllegalStateException` (an `Exception`), a broad `catch (e: Exception)` **swallows cancellation**. The coroutine keeps running and breaks structured concurrency.
- **Fix:** Always rethrow `CancellationException` first (`catch (e: CancellationException) { throw e }`).
- *See runnable example:* [`examples/02-cancellation`](examples/02-cancellation)
</details>

<details>
<summary><b>7. Difference between <code>coroutineScope</code> (<code>Job</code>) and <code>supervisorScope</code> (<code>SupervisorJob</code>)?</b></summary>

- **`coroutineScope`:** Atomic (all-or-nothing). If one child fails, all sibling children are cancelled and the failure propagates up.
- **`supervisorScope`:** Isolated children. If one child fails (e.g., a recommendations card fails to load), sibling children (e.g., user profile) continue unaffected.
- **Subtle trap:** Passing `SupervisorJob()` directly into `launch(SupervisorJob())` does **not** make sibling children supervised—it breaks the parent-child link instead. Use `supervisorScope { ... }` or create the parent `CoroutineScope(SupervisorJob() + ...)`.
- *See runnable example:* [`examples/03-error-handling`](examples/03-error-handling)
</details>

<details>
<summary><b>8. Why doesn't an outer <code>try/catch</code> around <code>launch { throw ... }</code> catch the exception?</b></summary>

- `launch` starts work asynchronously and returns a `Job` immediately—the outer `try/catch` finishes before the lambda throws. Uncaught exceptions propagate to the parent `Job` / `CoroutineExceptionHandler`.
- **Fix:** Place `try/catch` *inside* the `launch` block, or use `supervisorScope` + `async` and wrap `.await()` in `try/catch`.
</details>

<details>
<summary><b>9. Why do you need <code>withContext(NonCancellable)</code> inside a <code>finally</code> block?</b></summary>

- Once a coroutine is cancelled, its `Job` is in the *Cancelling* state—any `suspend` call inside `finally` (like flushing a DB transaction or closing an async stream) will immediately throw `CancellationException`.
- Wrapping cleanup in `withContext(NonCancellable) { ... }` allows that suspending cleanup to complete safely. Never use `NonCancellable` for regular work.
- *See runnable example:* [`examples/02-cancellation`](examples/02-cancellation)
</details>

---

## 🌊 Kotlin Flow & Jetpack Compose

<details>
<summary><b>10. Cold <code>Flow</code> vs. Hot <code>StateFlow</code> vs. <code>SharedFlow</code> — when to use each?</b></summary>

| Type | Behavior | Best For |
| :--- | :--- | :--- |
| **Cold `Flow`** | Starts fresh for each collector; stops when collection ends | Repository streams (Room queries, network pagination) |
| **Hot `StateFlow`** | Always has a value, conflates duplicates (`distinctUntilChanged`), replays latest value (`replay = 1`) | Screen UI state (`UiState`) that survives config changes |
| **Hot `SharedFlow`** | Configurable `replay` / buffer; emits identical values | One-shot UI events (snackbars, toasts, navigation) or broadcast events |

- *See runnable example:* [`examples/04-flows`](examples/04-flows)
</details>

<details>
<summary><b>11. Why use <code>collectAsStateWithLifecycle()</code> or <code>repeatOnLifecycle(STARTED)</code> instead of <code>collectAsState()</code>?</b></summary>

- Plain `collectAsState()` keeps upstream Flows active even when the app is backgrounded—wasting battery, CPU, and network/location resources.
- `collectAsStateWithLifecycle()` (backed by `repeatOnLifecycle(Lifecycle.State.STARTED)`) automatically **stops** upstream collection in `onStop` and **restarts** it in `onStart`.
- *See runnable example:* [`app/CoroutineLabApp.kt`](app/src/main/java/com/karthick/coroutines/app/CoroutineLabApp.kt)
</details>

<details>
<summary><b>12. <code>flatMapLatest</code> vs. <code>flatMapMerge</code> vs. <code>flatMapConcat</code> — which fits a live search bar?</b></summary>

- **`flatMapConcat`:** Runs inner flows sequentially, waiting for each old query to finish (bad UX for search).
- **`flatMapMerge`:** Runs inner flows concurrently and interleaves results (stale responses can overwrite newer ones!).
- **`flatMapLatest`:** **Best for search.** As soon as a new query arrives, it **cancels** the previous in-flight flow. Pair with `debounce(300)` + `distinctUntilChanged()`.
- *See runnable example:* [`examples/04-flows`](examples/04-flows)
</details>

<details>
<summary><b>13. Why is <code>SharingStarted.WhileSubscribed(5_000)</code> recommended with <code>stateIn</code> in Android ViewModels?</b></summary>

- `Eagerly` runs forever while the ViewModel is alive, even in the background.
- `Lazily` never stops once started.
- `WhileSubscribed(5_000)` stops the upstream flow **5 seconds after the last UI collector disappears**—long enough to survive screen rotations without restarting expensive network/DB calls, while still freeing resources when the user backgrounds the app.
- *See runnable example:* [`app/CoroutineLabViewModel.kt`](app/src/main/java/com/karthick/coroutines/app/CoroutineLabViewModel.kt)
</details>

---

## 🔌 Callbacks & Testing

<details>
<summary><b>14. When should you use <code>suspendCancellableCoroutine</code> vs. <code>callbackFlow</code>?</b></summary>

- **`suspendCancellableCoroutine`:** Bridging a **single-shot** callback (`onSuccess` / `onError`), cancelling the underlying request inside `continuation.invokeOnCancellation { ... }`.
- **`callbackFlow`:** Bridging a **multi-emission listener** (connectivity, location, sensors), emitting with `trySend(...)` and always unregistering inside `awaitClose { ... }` to prevent leaks.
- *See runnable example:* [`examples/05-callbacks`](examples/05-callbacks)
</details>

<details>
<summary><b>15. How do you test coroutines and infinite Flows reliably without <code>Thread.sleep()</code>?</b></summary>

- Inject `CoroutineDispatcher` into repositories/ViewModels and use `runTest` from `kotlinx-coroutines-test`, which skips real `delay()` calls using a virtual clock.
- **`StandardTestDispatcher`:** Queues new coroutines so you can assert intermediate states (e.g., `Idle` → `runCurrent()` → `Loading` → `advanceUntilIdle()` → `Loaded`).
- **`UnconfinedTestDispatcher`:** Runs coroutines eagerly up to the first suspension point (handy for simple StateFlow tests).
- Use **Turbine** (`flow.test { awaitItem(); cancelAndIgnoreRemainingEvents() }`) or `backgroundScope` to test infinite Flows without hanging `runTest`.
- *See runnable example:* [`examples/06-testing`](examples/06-testing)
</details>
