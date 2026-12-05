package dev.mateux.caparao.brew

import kotlin.math.abs

object FrenchPressWater {
    internal const val LANDING_GRAMS = 18.0
    internal const val LANDING_WINDOW_MS = 500L

    internal const val LEFT_TOLERANCE_GRAMS = 2.0
    internal const val LEFT_MS = 1_000L

    internal const val OFF_SCALE_GRAMS = FrenchPressFinishTracker.REMOVAL_THRESHOLD_GRAMS

    internal val SETTLED_TOLERANCE_GRAMS = FilterDetector.CONFIG.settledWeightToleranceGrams
    internal val SETTLED_WINDOW_MS = FilterDetector.CONFIG.settledWeightHoldMs

    fun of(readings: List<TimedReading>, startedAtMs: Long, endedAtMs: Long): Double? {
        val brew = readings.filter { it.atMs in startedAtMs..endedAtMs }
        var cut = brew.size
        var top = brew.indexOfLast { it.grams() > OFF_SCALE_GRAMS }
        if (top >= 0 && brew.last().grams() <= OFF_SCALE_GRAMS) {
            while (top > 0 && brew[top - 1].grams() > brew[top].grams() + SETTLED_TOLERANCE_GRAMS) top--
            cut = top + 1
        } else if (brew.size >= 2) {
            var k = brew.size - 1
            while (k > 0 && brew[k - 1].grams() > brew[k].grams() + SETTLED_TOLERANCE_GRAMS) k--
            cut = k + 1
        }
        landing(brew)?.let { cut = minOf(cut, it) }
        if (cut <= 0) return null
        val before = brew.subList(0, cut)
        val last = before.last()
        val window = before.filter { it.atMs >= last.atMs - SETTLED_WINDOW_MS }.map { it.grams() }.sorted()
        return settledLevel(window, last.grams())
    }

    internal fun settledLevel(window: List<Double>, lastGrams: Double): Double {
        val median = window[window.size / 2]
        val settled = window.size >= 3 && window.all { abs(it - median) <= SETTLED_TOLERANCE_GRAMS }
        return if (settled) median else lastGrams
    }

    private fun landing(brew: List<TimedReading>): Int? {
        val last = brew.lastOrNull() ?: return null
        for (i in brew.indices) {
            val at = brew[i].atMs
            var low = Double.POSITIVE_INFINITY
            var j = i - 1
            while (j >= 0 && at - brew[j].atMs <= LANDING_WINDOW_MS) {
                low = minOf(low, brew[j].grams())
                j--
            }
            if (low <= OFF_SCALE_GRAMS || brew[i].grams() - low < LANDING_GRAMS) continue
            if (!leftAfter(brew, i, low)) return i
        }
        return null
    }

    private fun leftAfter(brew: List<TimedReading>, index: Int, low: Double): Boolean {
        var runStart: Long? = null
        for (k in index + 1 until brew.size) {
            val r = brew[k]
            if (r.grams() <= OFF_SCALE_GRAMS) continue
            if (r.grams() <= low + LEFT_TOLERANCE_GRAMS) {
                val start = runStart ?: r.atMs.also { runStart = it }
                if (r.atMs - start >= LEFT_MS) return true
            } else {
                runStart = null
            }
        }
        return false
    }

    private fun TimedReading.grams() = reading.weightGrams
}
