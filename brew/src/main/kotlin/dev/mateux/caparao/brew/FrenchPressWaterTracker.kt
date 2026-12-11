package dev.mateux.caparao.brew

import kotlin.math.min

class FrenchPressWaterTracker(private val startedAtMs: Long) {
    private val readings = ArrayList<TimedReading>()

    private var topIndex = -1
    private var topFallStart = 0

    private var fallStart = 0

    private val landings = ArrayDeque<Landing>()

    private var cut = 0
    private var cutWater: Double? = null

    var waterGrams: Double? = null
        private set

    fun update(reading: TimedReading): Double? {
        if (reading.atMs < startedAtMs) return waterGrams
        val grams = reading.reading.weightGrams
        val previous = readings.lastOrNull()?.reading?.weightGrams
        readings += reading
        val index = readings.lastIndex

        if (grams > FrenchPressWater.OFF_SCALE_GRAMS) {
            for (landing in landings) landing.onReading(reading.atMs, grams)
            while (landings.isNotEmpty() && landings.first().returned) landings.removeFirst()
        }

        var low = Double.POSITIVE_INFINITY
        var j = index - 1
        while (j >= 0 && reading.atMs - readings[j].atMs <= FrenchPressWater.LANDING_WINDOW_MS) {
            low = min(low, readings[j].reading.weightGrams)
            j--
        }
        if (low > FrenchPressWater.OFF_SCALE_GRAMS && grams - low >= FrenchPressWater.LANDING_GRAMS) {
            landings += Landing(index, low)
        }

        fallStart = if (previous != null && previous > grams + FrenchPressWater.SETTLED_TOLERANCE_GRAMS) fallStart else index
        if (grams > FrenchPressWater.OFF_SCALE_GRAMS) {
            topIndex = index
            topFallStart = fallStart
        }
        val fallCut = if (topIndex >= 0 && grams <= FrenchPressWater.OFF_SCALE_GRAMS) topFallStart + 1 else fallStart + 1
        val landingCut = landings.firstOrNull()?.index ?: Int.MAX_VALUE
        val next = min(fallCut, landingCut)
        if (next != cut) {
            cut = next
            cutWater = settledAt(cut - 1)
        }
        waterGrams = cutWater
        return waterGrams
    }

    private fun settledAt(index: Int): Double? {
        if (index < 0) return null
        val last = readings[index]
        val window = ArrayList<Double>()
        var k = index
        while (k >= 0 && readings[k].atMs >= last.atMs - FrenchPressWater.SETTLED_WINDOW_MS) {
            window += readings[k].reading.weightGrams
            k--
        }
        window.sort()
        return FrenchPressWater.settledLevel(window, last.reading.weightGrams)
    }

    private class Landing(val index: Int, val lowGrams: Double) {
        private var runStartMs: Long? = null

        var returned = false
            private set

        fun onReading(atMs: Long, grams: Double) {
            if (returned) return
            if (grams > lowGrams + FrenchPressWater.LEFT_TOLERANCE_GRAMS) {
                runStartMs = null
                return
            }
            val start = runStartMs ?: atMs.also { runStartMs = it }
            if (atMs - start >= FrenchPressWater.LEFT_MS) returned = true
        }
    }
}
