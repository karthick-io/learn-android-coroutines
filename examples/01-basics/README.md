# 01 — Coroutine Basics

Covers the core building blocks:
- **`suspend` functions** that pause without blocking threads
- **Sequential vs. parallel execution** (`launch` vs. `async`/`await`)
- **Dispatchers** (`Dispatchers.Default` for CPU work, `Dispatchers.IO` for I/O, injected for testability)

### Pitfall vs. Fix
- ❌ Calling `async { ... }.await()` immediately on every line (runs sequentially!).
- ✅ Start all `async` calls first inside `coroutineScope`, then call `.await()` / `awaitAll()`.
