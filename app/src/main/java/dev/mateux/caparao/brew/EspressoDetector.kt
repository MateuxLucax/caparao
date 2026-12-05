package dev.mateux.caparao.brew

import dev.mateux.caparao.model.BrewPhase
import kotlin.math.abs

internal data class EspressoConfig(
    val cupMinGrams: Double = 20.0,
    val stableSpreadGrams: Double = 0.3,
    val stableWindowMs: Long = 1_000,
    val tare: TareConfig = TareConfig(),
    val firstDropGrams: Double = 0.3,
    val cupLiftedGrams: Double = -5.0,
    val flatRiseGrams: Double = 0.2,
    val flatWindowMs: Long = 4_000,
    val minBrewMs: Long = 5_000,
    val liftDropGrams: Double = 5.0,
    val liftWindowMs: Long = 500,
)

internal data class TareConfig(
    val zeroToleranceGrams: Double = 0.3,
    val zeroHoldMs: Long = 500,
    val retryAfterMs: Long = 3_000,
    val giveUpAfterRetryMs: Long = 5_000,
)

class EspressoDetector : BrewDetector {
    private val config = EspressoConfig()
    override var phase: BrewPhase = BrewPhase.WAITING_FOR_CUP
        private set
    override var result: BrewResult? = null
        private set
    override val tareTimedOut: Boolean get() = tare.timedOut

    private val tare = TareWatcher(config.tare)
    private val recent = ArrayDeque<TimedReading>()
    private var firstAtMs: Long? = null
    private var baselineGrams: Double? = null
    private var checkedAlreadyPlaced = false
    private var pendingDrop: TimedReading? = null
    private var taredAtMs: Long? = null
    private var startedAtMs = 0L
    private var maxGrams = 0.0
    private var lastGrams = 0.0
    private var lastNearMaxAtMs = 0L

    fun armNow(atMs: Long): ScaleCommand {
        startTaring(atMs)
        return ScaleCommand.TARE
    }

    fun beginWaitingFromBaseline(reading: TimedReading?) {
        phase = BrewPhase.WAITING_FOR_CUP
        baselineGrams = reading?.reading?.weightGrams
        firstAtMs = reading?.atMs
        checkedAlreadyPlaced = true
        recent.clear()
        if (reading != null) {
            remember(reading)
            lastGrams = reading.reading.weightGrams
        }
    }

    override fun retryTare(atMs: Long): ScaleCommand {
        startTaring(atMs)
        return ScaleCommand.TARE
    }

    override fun onReading(reading: TimedReading): ScaleCommand? {
        val grams = reading.reading.weightGrams
        lastGrams = grams
        remember(reading)
        return when (phase) {
            BrewPhase.WAITING_FOR_CUP -> waitForCup(reading)
            BrewPhase.TARING -> tare.onReading(reading).also { if (tare.zeroedAtMs != null) becomeReady() }
            BrewPhase.READY -> { awaitFirstDrop(reading); null }
            BrewPhase.BREWING -> { followBrew(reading); null }
            BrewPhase.PAUSED, BrewPhase.DONE -> null
        }
    }

    override fun stop(atMs: Long) = end(atMs, interrupted = false)

    override fun interrupt(atMs: Long) = end(atMs, interrupted = true)

    private fun end(atMs: Long, interrupted: Boolean) {
        if (phase == BrewPhase.BREWING && maxGrams - lastGrams >= config.liftDropGrams) {
            finish(lastNearMaxAtMs, maxGrams, interrupted)
        } else {
            finish(atMs, lastGrams, interrupted)
        }
    }

    private fun finish(atMs: Long, yieldGrams: Double, interrupted: Boolean) {
        if (phase == BrewPhase.DONE) return
        result = if (phase == BrewPhase.BREWING) {
            BrewResult(startedAtMs, atMs, yieldGrams, taredAtMs, interrupted)
        } else {
            null
        }
        phase = BrewPhase.DONE
    }

    private fun remember(reading: TimedReading) {
        recent.addLast(reading)
        val keepMs = maxOf(config.flatWindowMs, config.stableWindowMs) + 1_000
        while (reading.atMs - recent.first().atMs > keepMs) recent.removeFirst()
    }

    private fun waitForCup(reading: TimedReading): ScaleCommand? {
        val grams = reading.reading.weightGrams
        val first = firstAtMs ?: reading.atMs.also { firstAtMs = it }
        val baseline = baselineGrams ?: grams.also { baselineGrams = it }
        if (!stableOver(reading.atMs, config.stableWindowMs)) return null
        val alreadyPlaced = !checkedAlreadyPlaced && reading.atMs - first >= config.stableWindowMs &&
            grams >= config.cupMinGrams
        if (reading.atMs - first >= config.stableWindowMs) checkedAlreadyPlaced = true
        if (alreadyPlaced || grams - baseline >= config.cupMinGrams) {
            startTaring(reading.atMs)
            return ScaleCommand.TARE
        }
        return null
    }

    private fun stableOver(nowMs: Long, windowMs: Long): Boolean {
        if (nowMs - recent.first().atMs < windowMs) return false
        val window = recent.filter { it.atMs >= nowMs - windowMs }.map { it.reading.weightGrams }
        return window.max() - window.min() <= config.stableSpreadGrams + EPSILON
    }

    private fun startTaring(atMs: Long) {
        phase = BrewPhase.TARING
        tare.begin(atMs)
    }

    private fun becomeReady() {
        taredAtMs = tare.zeroedAtMs
        pendingDrop = null
        phase = BrewPhase.READY
    }

    private fun awaitFirstDrop(reading: TimedReading) {
        val grams = reading.reading.weightGrams
        if (grams <= config.cupLiftedGrams) {
            phase = BrewPhase.WAITING_FOR_CUP
            baselineGrams = grams
            firstAtMs = reading.atMs
            checkedAlreadyPlaced = true
            taredAtMs = null
            recent.clear()
            recent.addLast(reading)
            return
        }
        val pending = pendingDrop
        when {
            grams < config.firstDropGrams - EPSILON -> pendingDrop = null
            pending != null && grams >= pending.reading.weightGrams -> startBrew(pending)
            else -> pendingDrop = reading
        }
    }

    private fun startBrew(first: TimedReading) {
        phase = BrewPhase.BREWING
        startedAtMs = first.atMs
        maxGrams = first.reading.weightGrams
        lastNearMaxAtMs = first.atMs
    }

    private fun followBrew(reading: TimedReading) {
        val now = reading.atMs
        val grams = reading.reading.weightGrams

        val liftWindow = recent.filter { it.atMs >= now - config.liftWindowMs && it.atMs >= startedAtMs }
        val peak = liftWindow.maxBy { it.reading.weightGrams }
        if (peak.reading.weightGrams - grams >= config.liftDropGrams) {
            finish(peak.atMs, maxGrams, interrupted = false)
            return
        }
        maxGrams = maxOf(maxGrams, grams)
        if (maxGrams - grams < config.liftDropGrams) lastNearMaxAtMs = now

        if (now - startedAtMs < config.minBrewMs) return
        val windowStart = recent.lastOrNull { it.atMs <= now - config.flatWindowMs } ?: return
        if (windowStart.atMs < startedAtMs) return
        val windowMax = recent.filter { it.atMs >= windowStart.atMs }.maxOf { it.reading.weightGrams }
        if (windowMax - windowStart.reading.weightGrams <= config.flatRiseGrams + EPSILON) {
            finish(windowStart.atMs, windowMax, interrupted = false)
        }
    }
}

internal const val EPSILON = 1e-6

internal class TareWatcher(private val config: TareConfig) {
    private var requestedAtMs = 0L
    private var retried = false
    private var retriedAtMs = 0L
    private var zeroSinceMs: Long? = null

    var timedOut = false
        private set

    var zeroedAtMs: Long? = null
        private set

    fun begin(atMs: Long) {
        requestedAtMs = atMs
        retried = false
        zeroSinceMs = null
        zeroedAtMs = null
        timedOut = false
    }

    fun onReading(reading: TimedReading): ScaleCommand? {
        val now = reading.atMs
        if (abs(reading.reading.weightGrams) <= config.zeroToleranceGrams + EPSILON) {
            val since = zeroSinceMs ?: now.also { zeroSinceMs = it }
            if (now - since >= config.zeroHoldMs) {
                zeroedAtMs = since
                timedOut = false
            }
            return null
        }
        zeroSinceMs = null
        if (!retried && now - requestedAtMs >= config.retryAfterMs) {
            retried = true
            retriedAtMs = now
            return ScaleCommand.TARE
        }
        if (retried && now - retriedAtMs >= config.giveUpAfterRetryMs) timedOut = true
        return null
    }
}
