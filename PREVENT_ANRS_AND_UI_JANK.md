# 🛡️ Preventing ANRs & UI Jank with Kotlin Coroutines

> A practical Android performance guide covering the **8.3ms frame budget**, why `viewModelScope.launch` still runs on Main, the **6 coroutine traps that still cause ANRs & dropped frames**, and how to prove your app stays main-safe.

---

## 1. The Frame Budget & ANR Reality

Android renders every frame, processes touch events, and runs Jetpack Compose recompositions on a single **Main thread** (`Looper.getMainLooper()`).

| Metric | Threshold | What the User Feels |
| :--- | :--- | :--- |
| **120Hz frame budget** | **8.3 ms** | Stuttery scrolling on modern flagship & mid-range phones |
| **90Hz frame budget** | **11.1 ms** | Noticeable micro-stutters during animations |
| **60Hz frame budget** | **16.6 ms** | Dropped frames (jank) when Choreographer misses a VSYNC |
| **Frozen frame** | **> 700 ms** | Screen visibly hangs; flagged in Android Vitals |
| **ANR (Input Dispatch)** | **> 5 seconds** | *"App isn't responding"* dialog; directly hurts Play Store rankings |

> **Key takeaway:** Using Kotlin Coroutines does **not** automatically move work off the Main thread. Coroutines only prevent ANRs and UI jank when **every slow call explicitly runs on the right dispatcher**.

![Main Thread Frame Budget: Blocked vs Main-Safe Coroutines](assets/anr-jank-frame-budget.svg)

> Mermaid source: [`assets/anr-jank-frame-budget.mmd`](assets/anr-jank-frame-budget.mmd)

---

## 2. The #1 Myth: "`viewModelScope.launch` Runs in the Background"

**It doesn't.** `viewModelScope` uses **`Dispatchers.Main.immediate`** by default.

```kotlin
// ❌ MYTH: Many devs assume launch {} automatically runs off-main
fun loadDashboard() {
    viewModelScope.launch {
        // Still running on Dispatchers.Main.immediate!
        val rawJson = context.assets.open("catalog.json").bufferedReader().readText()
        val sorted = Json.decodeFromString<List<Item>>(rawJson)
            .filter { it.inStock }
            .sortedByDescending { it.rating } // Blocks Main -> Dropped frames / ANR!
        _uiState.value = UiState.Ready(sorted)
    }
}
```

```kotlin
// ✅ FIX: Keep ViewModel on Main, make Repository/UseCase main-safe
fun loadDashboard() {
    viewModelScope.launch {
        _uiState.value = UiState.Loading
        val sorted = catalogRepository.loadTopItems() // Suspends & frees Main
        _uiState.value = UiState.Ready(sorted)        // Resumes on Main (< 1ms)
    }
}

class CatalogRepository(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    suspend fun loadTopItems(): List<Item> {
        val rawJson = withContext(ioDispatcher) {
            assets.open("catalog.json").bufferedReader().use { it.readText() }
        }
        return withContext(defaultDispatcher) {
            Json.decodeFromString<List<Item>>(rawJson)
                .filter { it.inStock }
                .sortedByDescending { it.rating }
        }
    }
}
```

---

## 3. Six Coroutine Traps That Still Cause ANRs & UI Jank

### Trap 1: Calling `runBlocking` on the Main Thread
`runBlocking` **blocks the current thread** until its coroutine finishes. Calling it inside `Application.onCreate()`, Activity/Fragment callbacks, DI providers, or synchronous property getters freezes the Main Looper and is one of the fastest ways to trigger a startup or interaction ANR.

```kotlin
// ❌ Blocks the Main thread while waiting on disk I/O (classic ANR culprit!)
fun getAuthToken(): String = runBlocking {
    dataStore.data.first()[TOKEN_KEY].orEmpty()
}

// ✅ Expose a suspend function or Flow and collect asynchronously
suspend fun getAuthToken(): String = withContext(ioDispatcher) {
    dataStore.data.first()[TOKEN_KEY].orEmpty()
}
```

> **Rule:** Reserve `runBlocking` for `main()` entry points and legacy non-`runTest` code. Never call it on Android's Main thread.

---

### Trap 2: Heavy `Flow` Operators Without `flowOn`
In Kotlin Flow, **context preservation** means upstream operators (`map`, `filter`, `sortedBy`, diffing, JSON decoding) run on the **collector's dispatcher**—which is usually `Dispatchers.Main` in a ViewModel or Compose screen.

```kotlin
// ❌ map {} and sortedBy {} execute on Dispatchers.Main!
val productsUi: StateFlow<List<ProductUi>> = productDao.observeAll()
    .map { entities ->
        entities
            .filter { it.isActive }
            .sortedBy { it.price }
            .map { it.toUiModel() }
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

// ✅ Move heavy upstream transforms off Main with flowOn(defaultDispatcher)
val productsUi: StateFlow<List<ProductUi>> = productDao.observeAll()
    .map { entities ->
        entities
            .filter { it.isActive }
            .sortedBy { it.price }
            .map { it.toUiModel() }
    }
    .flowOn(defaultDispatcher) // Applies to everything ABOVE it
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
```

---

### Trap 3: Mixing `Dispatchers.Default` and `Dispatchers.IO`
Although `Default` and `IO` share an underlying thread pool (so switching between them is cheap), they are tuned for completely different workloads:

- **`Dispatchers.Default`** is capped to the number of CPU cores (minimum 2). Running blocking disk/network calls here **starves all CPU-bound coroutines** across the entire app.
- **`Dispatchers.IO`** scales up to 64+ threads for blocking I/O. Running tight CPU loops across dozens of `IO` threads causes excessive context-switching and battery/thermal throttling—which indirectly degrades UI frame times.
- **`Dispatchers.IO.limitedParallelism(n)`** lets you cap concurrency for a specific subsystem (e.g., max 4 concurrent image decodes or DB writes) so one noisy feature cannot saturate the shared I/O pool.

---

### Trap 4: Flooding Main with High-Frequency State Emissions
Even if all background work happens off-main, emitting 60–200 updates per second into a `StateFlow` (typing, scroll offsets, sensors, download progress) forces Jetpack Compose to recompose on every frame—causing visible jank.

```kotlin
// ❌ Every single keystroke or sensor tick triggers work & recomposition
queryFlow
    .flatMapLatest { query -> searchRepository.search(query) }
    .collect { _uiState.value = it }

// ✅ Throttle, deduplicate, and cancel stale work
queryFlow
    .debounce(300)            // Wait for user pause
    .distinctUntilChanged()   // Drop identical consecutive values
    .flatMapLatest { query -> searchRepository.search(query) }
    .flowOn(defaultDispatcher)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState.Empty)
```

For fast streams where you only care about the latest value (like download progress or scroll metrics), use **`.conflate()`** or **`.sample(100)`** so slow UI frames skip intermediate emissions instead of backing up.

And in Compose, always collect with **`collectAsStateWithLifecycle()`** so upstream Flows pause automatically when the app goes to the background (`onStop`).

---

### Trap 5: Blocking Locks (`synchronized` / `ReentrantLock`) Inside Coroutines
Holding a JVM `synchronized` lock across blocking work—or acquiring a lock on the Main thread that a background coroutine currently holds—causes **lock contention and ANRs** (often showing up in ANR traces as `BLOCKED` on `main` waiting for a worker thread!).

```kotlin
// ❌ Blocks the calling thread (if Main calls this, Main freezes!)
private val lock = Any()
fun updateCache(item: Item) = synchronized(lock) {
    // heavy work or I/O while holding lock
}

// ✅ Non-blocking Mutex suspends instead of blocking the thread
private val mutex = Mutex()
suspend fun updateCache(item: Item) = mutex.withLock {
    withContext(ioDispatcher) {
        // safe, suspending critical section
    }
}
```

---

### Trap 6: Uncancellable Tight Loops Burning CPU
When a user leaves a screen (`viewModelScope` cancels), a tight CPU loop that never suspends keeps burning CPU cores in the background—stealing CPU time from the next screen's UI rendering and causing jank during navigation transitions.

```kotlin
// ❌ Ignores cancellation until the entire loop finishes
suspend fun indexItems(items: List<Item>) = withContext(defaultDispatcher) {
    items.forEach { heavyCompute(it) }
}

// ✅ Cooperative cancellation frees CPU immediately when the user navigates away
suspend fun indexItems(items: List<Item>) = withContext(defaultDispatcher) {
    for (item in items) {
        ensureActive() // Throws CancellationException immediately if cancelled
        heavyCompute(item)
    }
}
```

---

## 4. Dispatcher Routing Reference

![Main-Safe Thread Routing Across Android Layers](assets/dispatcher-routing-flow.svg)

> Mermaid source: [`assets/dispatcher-routing-flow.mmd`](assets/dispatcher-routing-flow.mmd)

| Dispatcher | Pool Size | Use It For | Never Use It For |
| :--- | :--- | :--- | :--- |
| **`Dispatchers.Main`** | 1 (Main Looper) | UI updates, Compose state writes, animations | I/O, JSON parsing, sorting, `runBlocking` |
| **`Dispatchers.Main.immediate`** | 1 (Main Looper) | Default for `viewModelScope` / `lifecycleScope` (avoids extra dispatch hop if already on Main) | Anything exceeding a few milliseconds |
| **`Dispatchers.Default`** | CPU cores (min 2) | Sorting/filtering big lists, JSON parsing, diffing, image transforms | Blocking network, disk, or Room calls |
| **`Dispatchers.IO`** | 64+ (on demand) | Retrofit, Room/SQLite, DataStore, file I/O | Massive CPU-bound loops |
| **`IO.limitedParallelism(n)`** | Capped at `n` | Isolating heavy subsystems (DB queue, file uploads, bitmap decoding) | Sharing unbounded spikes |

> **Golden Rule of Main-Safety:** Callers on the Main thread should be able to call **any** `suspend fun` in your Repository or UseCase layer without ever needing to know which dispatcher it uses internally. Always inject dispatchers via constructor so unit tests can substitute `StandardTestDispatcher`.

---

## 5. Prove You Didn't Block Main (Verification Tools)

Don't guess that your coroutines stayed off the Main thread—**measure it**:

### 1. Enable `StrictMode` in Debug Builds
Catches accidental disk reads, disk writes, network calls, and slow calls on the Main thread immediately during development:

```kotlin
if (BuildConfig.DEBUG) {
    StrictMode.setThreadPolicy(
        StrictMode.ThreadPolicy.Builder()
            .detectDiskReads()
            .detectDiskWrites()
            .detectNetwork()
            .detectCustomSlowCalls()
            .penaltyLog() // Or .penaltyDeath() in CI/strict dev runs
            .build()
    )
}
```

### 2. Inspect Frames with Perfetto / Android Studio Profiler
- Record a **System Trace** (Android Studio Profiler or `android profiler systemtrace`) while scrolling, navigating, and launching cold.
- Check the `main` thread slice durations against the **8.3ms / 16.6ms VSYNC** boundaries and look for red/orange janky frames.

### 3. Track Real-World Jank & ANRs
- **JankStats (`androidx.metrics:metrics-performance`):** Logs slow frames with custom state tags (which screen/action was active).
- **Macrobenchmark (`FrameTimingMetric`):** Automates P50/P90/P99 frame-time regression checks in CI (in release/minified builds with Baseline Profiles).
- **Real low-end device check:** Emulators and flagship phones mask 15–30ms Main-thread spikes that turn into visible jank or ANRs on budget Android devices under low memory.

---

## 6. Pre-PR Anti-ANR & Anti-Jank Checklist

- [ ] Every repository/data-source `suspend fun` is **main-safe** (`withContext(ioDispatcher)` / `withContext(defaultDispatcher)`).
- [ ] Zero `runBlocking` calls on the Main thread (including `Application.onCreate()` and DI singletons).
- [ ] Heavy `Flow` transforms (`map`, `filter`, `sortedBy`) have `.flowOn(defaultDispatcher)` directly below them.
- [ ] High-frequency Flows use `debounce`, `conflate`, or `distinctUntilChanged` before updating UI state.
- [ ] Compose screens collect with `collectAsStateWithLifecycle()` and ViewModels use `SharingStarted.WhileSubscribed(5_000)`.
- [ ] Tight CPU loops check `ensureActive()` so navigating away cancels background work immediately.
- [ ] No JVM `synchronized` locks held across slow work or shared between Main and worker threads.
- [ ] Verified in debug with `StrictMode` and profiled on a real device (ideally a mid-range/budget phone).
