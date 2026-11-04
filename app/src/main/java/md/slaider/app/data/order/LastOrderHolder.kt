package md.slaider.app.data.order

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Holds the most recently submitted mock order so the confirmation screen can
 * display it. There is no order history in Phase 1 — this is in-memory only
 * and gets overwritten by the next checkout.
 */
@Singleton
class LastOrderHolder @Inject constructor() {
    private val _current = MutableStateFlow<OrderSummary?>(null)
    val current: StateFlow<OrderSummary?> = _current

    fun set(summary: OrderSummary) {
        _current.value = summary
    }
}
