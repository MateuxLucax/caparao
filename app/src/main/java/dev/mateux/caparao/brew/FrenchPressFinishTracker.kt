package dev.mateux.caparao.brew

class FrenchPressFinishTracker(
    private val removalThresholdGrams: Double = REMOVAL_THRESHOLD_GRAMS,
    private val removalHoldMs: Long = REMOVAL_HOLD_MS,
) {
    init {
        require(removalThresholdGrams >= 0.0)
        require(removalHoldMs > 0)
    }

    var removalStartedAtMs: Long? = null
        private set

    var removedAtMs: Long? = null
        private set

    fun backdateFrom(readings: List<TimedReading>, sinceMs: Long, atMs: Long) {
        if (removedAtMs != null || readings.lastOrNull()?.atMs != atMs) return
        var began: Long? = null
        for (timed in readings.asReversed()) {
            if (timed.atMs < sinceMs || !isLow(timed.reading.weightGrams)) break
            began = timed.atMs
        }
        removalStartedAtMs = began
    }

    fun update(atMs: Long, weightGrams: Double): Boolean {
        if (removedAtMs != null) return true
        if (!isLow(weightGrams)) {
            removalStartedAtMs = null
            return false
        }
        val began = removalStartedAtMs ?: atMs.also { removalStartedAtMs = it }
        if (atMs - began < removalHoldMs) return false
        removedAtMs = began
        return true
    }

    private fun isLow(weightGrams: Double): Boolean = weightGrams.isFinite() && weightGrams <= removalThresholdGrams

    companion object {
        const val REMOVAL_THRESHOLD_GRAMS = 5.0
        const val REMOVAL_HOLD_MS = 5_000L
    }
}
