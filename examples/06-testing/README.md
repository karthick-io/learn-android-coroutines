# 06 — Testing Coroutines & Flows

Covers fast, deterministic coroutine tests using `kotlinx-coroutines-test` and **Turbine**:
- **Dependency-injected dispatchers:** pass `CoroutineDispatcher` into repositories/controllers so tests never touch real thread pools
- **`StandardTestDispatcher` vs. `UnconfinedTestDispatcher`:** explicit virtual-clock control (`runCurrent`, `advanceTimeBy`, `advanceUntilIdle`) vs. eager execution
- **Testing infinite background flows** safely with `backgroundScope`

### Pitfall vs. Fix
- ❌ Using `Thread.sleep(500)` in coroutine tests (slow and flaky!).
- ✅ Use `runTest` + virtual time (`advanceTimeBy`) so 10-second delays finish in < 1 millisecond.
