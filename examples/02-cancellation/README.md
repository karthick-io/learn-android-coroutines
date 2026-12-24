# 02 — Structured Concurrency & Cancellation

Covers how cancellation actually works in Kotlin Coroutines:
- **Cooperative cancellation** with `ensureActive()` inside CPU loops
- **Cleanup in `finally` with `NonCancellable`** when releasing resources after cancellation
- **The `CancellationException` trap:** catching `Exception` and forgetting to rethrow breaks structured concurrency

### Pitfall vs. Fix
- ❌ `catch (e: Exception) { log(e) }` — silently swallows `CancellationException`!
- ✅ `catch (e: CancellationException) { throw e }` before catching general exceptions.
