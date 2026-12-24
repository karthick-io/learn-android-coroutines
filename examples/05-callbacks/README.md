# 05 — Bridging Legacy Callbacks (`callbackFlow` & `suspendCancellableCoroutine`)

Covers wrapping callback-based Android/Java APIs (network monitors, location listeners, sensors):
- **`suspendCancellableCoroutine`:** bridges a **one-shot** callback (`onSuccess` / `onError`) into a `suspend` function with cancellation cleanup
- **`callbackFlow` + `awaitClose`:** bridges a **multi-event listener** into a cold Kotlin `Flow` that automatically unregisters on cancellation

### Pitfall vs. Fix
- ❌ Forgetting `awaitClose { unregister(listener) }` inside `callbackFlow` (causes memory leaks and throws an exception).
- ✅ Always unregister your listener inside `awaitClose` so cancelling the Flow cleans up automatically.
