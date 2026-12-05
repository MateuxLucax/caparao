package dev.mateux.caparao.ui.widget

import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull

internal object BrewWidgetRefresh {
    const val TIMEOUT_MS = 8_000L

    private val mutex = Mutex()
    private val rerunRequested = AtomicBoolean(false)

    enum class Outcome {
        COMPLETED,

        COALESCED,

        TIMED_OUT,
    }

    suspend fun <T> run(
        read: suspend () -> T,
        publish: (T) -> Unit,
    ): Outcome {
        if (!mutex.tryLock()) {
            rerunRequested.set(true)
            return Outcome.COALESCED
        }
        try {
            val finished = withTimeoutOrNull(TIMEOUT_MS) {
                publish(read())
                if (rerunRequested.getAndSet(false)) publish(read())
                true
            }
            return if (finished == true) Outcome.COMPLETED else Outcome.TIMED_OUT
        } finally {
            rerunRequested.set(false)
            mutex.unlock()
        }
    }
}
