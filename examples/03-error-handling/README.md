# 03 — Error Handling, Timeouts & Retry

Covers resilient coroutine error patterns:
- **`coroutineScope` (all-or-nothing):** one failing child cancels sibling jobs
- **`supervisorScope` (independent children):** one failing card does not break the rest of the screen
- **`withTimeoutOrNull`:** clean fallback when a call takes too long
- **Exponential backoff retry:** safely retries transient failures without retrying cancellation

### Pitfall vs. Fix
- ❌ Wrapping `launch { throw ... }` in `try/catch` outside the `launch` (exceptions propagate to the parent scope, not the outer `try/catch`).
- ✅ Handle errors inside the coroutine or isolate independent tasks with `supervisorScope`.
