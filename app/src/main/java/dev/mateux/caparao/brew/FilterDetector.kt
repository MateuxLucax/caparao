package dev.mateux.caparao.brew

import dev.mateux.caparao.model.BrewPhase

internal data class FilterConfig(
    val tare: TareConfig = TareConfig(),
    val firstWaterGrams: Double = 1.0,
    val liftDropGrams: Double = 30.0,
    val liftDropFraction: Double = 0.12,
    val liftMinDropGrams: Double = 5.0,
    val settledWeightHoldMs: Long = 1_000,
    val settledWeightToleranceGrams: Double = 1.0,
    val maxWaterRiseGramsPerSecond: Double = 25.0,
    val fastRiseHoldMs: Long = 2_000,
    val stepTargetHoldMs: Long = 1_000,
    val pauseTimeoutMs: Long = 30_000,
    val pauseReturnToleranceGrams: Double = 3.0,
    val pauseReturnAboveGrams: Double = 10.0,
    val pauseResumeHoldMs: Long = 1_000,
    val pauseSustainedAboveMs: Long = 3_000,
    val resumeSettleWindowMs: Long = 2_000,
)

class FilterDetector(private val detectLifts: Boolean = true) : BrewDetector {
    private val config = CONFIG
    override var phase: BrewPhase = BrewPhase.TARING
        private set
    override var result: BrewResult? = null
        private set
    override val tareTimedOut: Boolean get() = tare.timedOut

    private val tare = TareWatcher(config.tare)
    private var tareSent = false
    private var taredAtMs: Long? = null
    private var pendingWater = false
    private var firstWaterAtMs = 0L
    private var previous: TimedReading? = null
    var startedAtMs: Long? = null
        private set
    private var maxGrams = 0.0
    private var candidateStartedAtMs: Long? = null
    private var candidateMaxGrams = 0.0
    private var candidateLastGrams = 0.0
    private var candidateFell = false
    private var candidateReturnedAtMs: Long? = null
    private var candidateRequiresFastRiseHold = false
    private var decreaseStartedAtMs: Long? = null
    private var decreaseMinGrams = 0.0
    private var dropBeganAtMs: Long? = null
    private var dropYieldGrams = 0.0
    private var pauseStartedAtMs: Long? = null
        private set
    private var resumeCandidateAtMs: Long? = null
    private var backOnScaleAtMs: Long? = null
    private var aboveBandSinceMs: Long? = null
    private var resumeSettleUntilMs: Long? = null
    private var pausedDurationMs = 0L

    var lastResumedAtMs: Long? = null
        private set

    override val pauseState: BrewPauseState?
        get() = pauseStartedAtMs?.takeIf { phase == BrewPhase.PAUSED }?.let { BrewPauseState(it, dropYieldGrams) }

    override fun onReading(reading: TimedReading): ScaleCommand? {
        val prev = previous
        previous = reading
        return when (phase) {
            BrewPhase.TARING -> taring(reading)
            BrewPhase.READY -> { awaitWater(reading); null }
            BrewPhase.BREWING -> { followBrew(reading, prev); null }
            BrewPhase.PAUSED -> { followPause(reading); null }
            BrewPhase.WAITING_FOR_CUP, BrewPhase.DONE -> null
        }
    }

    override fun retryTare(atMs: Long): ScaleCommand {
        tare.begin(atMs)
        return ScaleCommand.TARE
    }

    override fun stop(atMs: Long) = end(atMs, interrupted = false)

    override fun interrupt(atMs: Long) = end(atMs, interrupted = true)

    private fun end(atMs: Long, interrupted: Boolean) {
        val began = dropBeganAtMs
        when {
            phase == BrewPhase.PAUSED && began != null -> finish(began - pausedDurationMs, dropYieldGrams, interrupted)
            else -> finish(atMs - pausedDurationMs, maxGrams, interrupted)
        }
    }

    private fun finish(atMs: Long, yieldGrams: Double, interrupted: Boolean) {
        if (phase == BrewPhase.DONE) return
        result = if (phase == BrewPhase.BREWING || phase == BrewPhase.PAUSED) {
            BrewResult(requireNotNull(startedAtMs), atMs, yieldGrams, taredAtMs, interrupted)
        } else {
            null
        }
        phase = BrewPhase.DONE
    }

    private fun taring(reading: TimedReading): ScaleCommand? {
        if (!tareSent) {
            tareSent = true
            tare.begin(reading.atMs)
            return ScaleCommand.TARE
        }
        val command = tare.onReading(reading)
        if (tare.zeroedAtMs != null) {
            taredAtMs = tare.zeroedAtMs
            phase = BrewPhase.READY
        }
        return command
    }

    private fun awaitWater(reading: TimedReading) {
        val grams = reading.reading.weightGrams
        if (grams < config.firstWaterGrams - EPSILON) {
            pendingWater = false
            return
        }
        if (pendingWater) {
            phase = BrewPhase.BREWING
            startedAtMs = firstWaterAtMs
            maxGrams = grams
        } else {
            pendingWater = true
            firstWaterAtMs = reading.atMs
        }
    }

    private fun followBrew(reading: TimedReading, prev: TimedReading?) {
        if (detectLifts) {
            followFilterBrew(reading, prev)
            return
        }

        val grams = reading.reading.weightGrams
        maxGrams = maxOf(maxGrams, grams)
    }

    private fun followFilterBrew(reading: TimedReading, prev: TimedReading?) {
        val settleUntil = resumeSettleUntilMs
        if (settleUntil != null) {
            if (reading.atMs < settleUntil) return
            resumeSettleUntilMs = null
        }

        val grams = reading.reading.weightGrams
        val previousGrams = prev?.reading?.weightGrams
        var fastRise = false
        if (previousGrams != null && grams > previousGrams) {
            val elapsedMs = (reading.atMs - prev.atMs).coerceAtLeast(1L)
            val maxRise = config.maxWaterRiseGramsPerSecond * elapsedMs / 1_000.0
            fastRise = grams - previousGrams > maxRise
        }

        val drop = maxGrams - grams
        val lifted = drop >= config.liftDropGrams ||
            (drop >= config.liftMinDropGrams && drop >= maxGrams * config.liftDropFraction)
        if (lifted) {
            clearDecreaseCandidate()
            if (candidateStartedAtMs != null && candidateReturnedAtMs == null && grams <= maxGrams) {
                candidateReturnedAtMs = reading.atMs
            }
            val began = dropBeganAtMs ?: (prev?.atMs ?: reading.atMs).also {
                dropBeganAtMs = it
                dropYieldGrams = maxGrams
            }
            pauseStartedAtMs = began
            resumeCandidateAtMs = null
            phase = BrewPhase.PAUSED
            return
        }

        dropBeganAtMs = null
        dropYieldGrams = maxGrams
        if (grams <= maxGrams) {
            if (candidateRequiresFastRiseHold) {
                clearCandidate()
            }
            if (candidateStartedAtMs != null && candidateReturnedAtMs == null) candidateReturnedAtMs = reading.atMs
            if (candidateReturnedAtMs?.let { reading.atMs - it >= config.settledWeightHoldMs } == true) clearCandidate()
            if (grams < maxGrams) updateSettledDecrease(reading) else clearDecreaseCandidate()
        } else {
            clearDecreaseCandidate()
            if (candidateReturnedAtMs != null) clearCandidate()
            if (fastRise) candidateRequiresFastRiseHold = true
            updateSettledCandidate(reading)
        }
    }

    private fun followPause(reading: TimedReading) {
        val pausedAt = pauseStartedAtMs ?: return
        if (reading.atMs - pausedAt >= config.pauseTimeoutMs) {
            finish(pausedAt - pausedDurationMs, dropYieldGrams, interrupted = false)
            return
        }

        val grams = reading.reading.weightGrams
        if (grams < maxGrams - config.pauseReturnToleranceGrams) {
            backOnScaleAtMs = null
            aboveBandSinceMs = null
            resumeCandidateAtMs = null
            return
        }
        val backAt = backOnScaleAtMs ?: reading.atMs.also { backOnScaleAtMs = it }

        if (grams > maxGrams + config.pauseReturnAboveGrams) {
            resumeCandidateAtMs = null
            val since = aboveBandSinceMs ?: reading.atMs.also { aboveBandSinceMs = it }
            if (reading.atMs - since >= config.pauseSustainedAboveMs) {
                maxGrams = maxOf(maxGrams, grams)
                resumeFromPause(resumedAtMs = backAt, settleFromMs = null)
            }
            return
        }

        aboveBandSinceMs = null
        val candidate = resumeCandidateAtMs
        if (candidate == null) {
            resumeCandidateAtMs = reading.atMs
            return
        }
        if (reading.atMs - candidate >= config.pauseResumeHoldMs) resumeFromPause(resumedAtMs = reading.atMs, settleFromMs = reading.atMs)
    }

    private fun resumeFromPause(resumedAtMs: Long, settleFromMs: Long?) {
        val pausedAt = pauseStartedAtMs ?: return
        pausedDurationMs += resumedAtMs - pausedAt
        lastResumedAtMs = resumedAtMs
        pauseStartedAtMs = null
        resumeCandidateAtMs = null
        backOnScaleAtMs = null
        aboveBandSinceMs = null
        dropBeganAtMs = null
        dropYieldGrams = maxGrams
        clearCandidate()
        clearDecreaseCandidate()
        resumeSettleUntilMs = settleFromMs?.plus(config.resumeSettleWindowMs)
        phase = BrewPhase.BREWING
    }

    private fun updateSettledCandidate(reading: TimedReading) {
        val grams = reading.reading.weightGrams
        val startedAt = candidateStartedAtMs
        if (startedAt == null) {
            candidateStartedAtMs = reading.atMs
            candidateMaxGrams = grams
            candidateLastGrams = grams
            return
        }

        if (grams < candidateLastGrams - config.settledWeightToleranceGrams) {
            candidateFell = true
            candidateLastGrams = grams
            return
        }

        val nextMax = maxOf(candidateMaxGrams, grams)
        candidateMaxGrams = nextMax
        candidateLastGrams = grams
        val holdMs = if (candidateRequiresFastRiseHold) config.fastRiseHoldMs else config.settledWeightHoldMs
        if (!candidateFell && reading.atMs - startedAt >= holdMs) {
            maxGrams = maxOf(maxGrams, candidateMaxGrams)
            clearCandidate()
        }
    }

    private fun clearCandidate() {
        candidateStartedAtMs = null
        candidateMaxGrams = 0.0
        candidateLastGrams = 0.0
        candidateFell = false
        candidateReturnedAtMs = null
        candidateRequiresFastRiseHold = false
    }

    private fun updateSettledDecrease(reading: TimedReading) {
        val grams = reading.reading.weightGrams
        val startedAt = decreaseStartedAtMs
        if (startedAt == null || grams < decreaseMinGrams - config.settledWeightToleranceGrams) {
            decreaseStartedAtMs = reading.atMs
            decreaseMinGrams = grams
            return
        }

        if (grams - decreaseMinGrams > config.settledWeightToleranceGrams) {
            clearDecreaseCandidate()
            return
        }

        decreaseMinGrams = minOf(decreaseMinGrams, grams)
        if (reading.atMs - startedAt >= config.settledWeightHoldMs) {
            maxGrams = decreaseMinGrams
            clearDecreaseCandidate()
        }
    }

    private fun clearDecreaseCandidate() {
        decreaseStartedAtMs = null
        decreaseMinGrams = 0.0
    }

    internal companion object {
        val CONFIG = FilterConfig()
    }
}
