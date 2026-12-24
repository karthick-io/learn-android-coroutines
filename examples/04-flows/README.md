# 04 — Kotlin Flow, StateFlow & SharedFlow

Covers reactive streams on Android:
- **Cold `Flow`:** only runs when collected
- **Debounced live search:** `debounce` + `distinctUntilChanged` + `flatMapLatest` (auto-cancels outdated requests)
- **`combine`:** merges multiple state streams into one UI model
- **`StateFlow` vs. `SharedFlow`:** durable UI state vs. one-shot events (snackbars, navigation)

### Pitfall vs. Fix
- ❌ Using `flatMapConcat` for a search box (forces old, slow queries to finish before newer ones).
- ✅ Use `flatMapLatest` so typing a new letter immediately cancels the previous search.
