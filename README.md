# ⚡ Learn Android Coroutines

> A multi-module Kotlin & Jetpack Compose playground for mastering **Android Coroutines & Flow**—with 6 focused topic modules, fast unit tests, and an interactive **Coroutine Lab** Android app.

![Learn Android Coroutines Multi-Module Architecture](assets/coroutines-roadmap.svg)

> Mermaid source: [`assets/coroutines-roadmap.mmd`](assets/coroutines-roadmap.mmd)

---

## 📦 Modules Included

| Module | Topics Covered | Unit Tests |
| :--- | :--- | :--- |
| [**`app`**](app) | Interactive **Coroutine Lab** Compose UI (`viewModelScope`, `collectAsStateWithLifecycle`, live execution log, `@Preview`) | Runnable APK |
| [**`examples/01-basics`**](examples/01-basics) | `suspend`, sequential vs. parallel `async`/`awaitAll`, injectable `Dispatchers` | `BasicsExamplesTest` |
| [**`examples/02-cancellation`**](examples/02-cancellation) | Cooperative cancellation (`ensureActive`), `NonCancellable` cleanup, rethrowing `CancellationException` | `CancellationExamplesTest` |
| [**`examples/03-error-handling`**](examples/03-error-handling) | `coroutineScope` vs. `supervisorScope`, `withTimeoutOrNull`, exponential backoff retry | `ErrorHandlingExamplesTest` |
| [**`examples/04-flows`**](examples/04-flows) | Cold `Flow`, debounced `flatMapLatest` search, `combine`, `StateFlow` vs. `SharedFlow` | `FlowExamplesTest` |
| [**`examples/05-callbacks`**](examples/05-callbacks) | `suspendCancellableCoroutine` (one-shot) & `callbackFlow` + `awaitClose` (listeners) | `CallbackBridgeExamplesTest` |
| [**`examples/06-testing`**](examples/06-testing) | `runTest`, `StandardTestDispatcher`, virtual clock (`runCurrent` / `advanceTimeBy`), `Turbine` | `TestingPatternsTest` |

---

## 🚀 How to Run

### Run All Unit Tests (Fast, Virtual Time)
```bash
./gradlew test
```

### Build & Run the Coroutine Lab Android App
```bash
./gradlew :app:assembleDebug

# Or with Android CLI:
android run
android preview render
```

---

## ⚠️ Common Coroutine Mistakes vs. Fixes

| Mistake | Correct Pattern | Module |
| :--- | :--- | :--- |
| Calling `async { }.await()` immediately on each line | Start all `async` blocks first inside `coroutineScope`, then `.await()` | `01-basics` |
| Swallowing `CancellationException` in `catch (e: Exception)` | Always rethrow `CancellationException` before handling errors | `02-cancellation` |
| Using `coroutineScope` for independent home screen widgets | Use `supervisorScope` so one failed call doesn't cancel siblings | `03-error-handling` |
| Using `flatMapConcat` for live search inputs | Use `debounce` + `distinctUntilChanged` + `flatMapLatest` | `04-flows` |
| Forgetting `awaitClose` in `callbackFlow` | Always unregister listeners inside `awaitClose { ... }` | `05-callbacks` |
| Calling `Thread.sleep()` in coroutine unit tests | Use `runTest` + `StandardTestDispatcher` + `advanceTimeBy()` | `06-testing` |

---

## 🛠️ Tech Stack

- **Kotlin** `2.3.20` · **Coroutines** `1.10.2` · **Turbine** `1.2.0`
- **AGP** `9.0.1` (built-in Kotlin) · **Gradle** `9.1.0` · **Compile/Target SDK** `36`
- **Jetpack Compose BOM** `2025.05.00` · **Material 3** · **Lifecycle Compose** `2.9.0`
