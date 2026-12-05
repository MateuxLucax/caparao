package dev.mateux.caparao.brew

class FlowSmoother(private val windowMs: Long = 1_000, private val minSpanMs: Long = 500) {
    private val points = ArrayDeque<Pair<Long, Double>>()

    fun add(atMs: Long, weightGrams: Double): Double {
        points.addLast(atMs to weightGrams)
        while (atMs - points.first().first > windowMs) points.removeFirst()
        return flow()
    }

    fun add(reading: TimedReading): Double = add(reading.atMs, reading.reading.weightGrams)

    fun flow(): Double {
        if (points.isEmpty() || points.last().first - points.first().first < minSpanMs) return 0.0
        val t0 = points.first().first
        val n = points.size
        val meanT = points.sumOf { (it.first - t0) / 1000.0 } / n
        val meanW = points.sumOf { it.second } / n
        var num = 0.0
        var den = 0.0
        for ((at, w) in points) {
            val dt = (at - t0) / 1000.0 - meanT
            num += dt * (w - meanW)
            den += dt * dt
        }
        return if (den == 0.0) 0.0 else (num / den).coerceAtLeast(0.0)
    }

    fun reset() = points.clear()
}
