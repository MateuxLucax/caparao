package dev.mateux.caparao.brew

import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.StepKind
import kotlin.math.abs
import kotlin.math.ceil

enum class Pace { AHEAD, ON_TIME, BEHIND }

sealed interface StepEvent {
    data class Started(val index: Int) : StepEvent

    data class NearTarget(val index: Int) : StepEvent

    data class Reached(val index: Int) : StepEvent

    data class Countdown(val index: Int, val secondsLeft: Int) : StepEvent

    data object AllDone : StepEvent

    data object CupDetected : StepEvent

    data object TareConfirmed : StepEvent

    data object FirstDrop : StepEvent

    data object FirstWater : StepEvent

    data object InTargetBand : StepEvent

    data object PastTargetBand : StepEvent

    data object Paused : StepEvent

    data object Resumed : StepEvent

    data object DrainTimeEntered : StepEvent

    data object DrainTimePassed : StepEvent

    data object FrenchPressReminder : StepEvent

    data object FrenchPressDeadline : StepEvent
}

data class StepState(
    val index: Int,
    val progress: Float,
    val dueInMs: Long?,
    val pace: Pace?,
    val paceMs: Long?,
    val overshootGrams: Double?,
) {
    fun allDone(stepCount: Int) = index >= stepCount
}

class StepTracker(
    private val steps: List<RecipeStep>,
    private val targetHoldMs: Long = 0L,
) {
    init {
        require(steps.dropLast(1).none { it.kind == StepKind.PRESS }) { "PRESS must be the last recipe step" }
    }

    private var index = 0
    private var lastTarget = 0.0
    private var stepSinceMs = 0L
    private var pourBeganAtMs: Long? = null
    private var rested = true
    private var nearSent = false
    private var targetReachedSinceMs: Long? = null
    private val countdownSent = HashSet<Int>()

    val stepCount: Int get() = steps.size

    var state = StepState(0, 0f, null, null, null, null)
        private set

    fun update(elapsedMs: Long, weightGrams: Double, flowGramsPerSecond: Double): List<StepEvent> {
        val events = mutableListOf<StepEvent>()
        val terminalPress = steps.lastOrNull()?.takeIf { it.kind == StepKind.PRESS }
        if (terminalPress != null && index < steps.size && elapsedMs >= terminalPress.targetAtMs) {
            index = steps.lastIndex
            advance(elapsedMs, events)
        }
        while (index < steps.size) {
            val step = steps[index]
            val target = step.targetWeightGrams
            if (step.kind == StepKind.PRESS) {
                if (elapsedMs < step.targetAtMs) break
                advance(elapsedMs, events)
                continue
            } else if (step.kind.pours && target != null) {
                markPourBegan(step, elapsedMs, weightGrams, flowGramsPerSecond)
                if (!nearSent && weightGrams >= target - NEAR_GRAMS && weightGrams < target - TOLERANCE_GRAMS) {
                    nearSent = true
                    events += StepEvent.NearTarget(index)
                }
                if (weightGrams < target - TOLERANCE_GRAMS) {
                    targetReachedSinceMs = null
                    if (weightGrams < target - NEAR_GRAMS) nearSent = false
                    break
                }
                if (targetHoldMs > 0) {
                    val reachedSince = targetReachedSinceMs
                    if (reachedSince == null) {
                        targetReachedSinceMs = elapsedMs
                        break
                    }
                    if (elapsedMs - reachedSince < targetHoldMs) break
                }
                events += StepEvent.Reached(index)
                lastTarget = target
            } else {
                val end = steps.getOrNull(index + 1)?.targetAtMs ?: break
                if (elapsedMs < end) break
            }
            advance(elapsedMs, events)
        }
        if (flowGramsPerSecond < POUR_FLOW) rested = true
        state = stateAt(elapsedMs, weightGrams)
        state.dueInMs?.let { due ->
            val seconds = ceil(due / 1000.0).toInt()
            if (seconds in 1..COUNTDOWN_SECONDS && countdownSent.add(seconds)) events += StepEvent.Countdown(index, seconds)
        }
        return events
    }

    private fun markPourBegan(step: RecipeStep, elapsedMs: Long, weightGrams: Double, flow: Double) {
        if (pourBeganAtMs != null) return
        val pouring = flow > POUR_FLOW && (rested || weightGrams > lastTarget + CONTINUE_GRAMS)
        if (pouring || (index == 0 && step.targetAtMs == 0L)) pourBeganAtMs = elapsedMs
    }

    private fun advance(elapsedMs: Long, events: MutableList<StepEvent>) {
        index++
        stepSinceMs = elapsedMs
        pourBeganAtMs = null
        targetReachedSinceMs = null
        rested = false
        nearSent = false
        countdownSent.clear()
        when {
            index >= steps.size -> events += StepEvent.AllDone
            steps[index].kind == StepKind.PRESS -> Unit
            else -> events += StepEvent.Started(index)
        }
    }

    private fun stateAt(elapsedMs: Long, weightGrams: Double): StepState {
        val step = steps.getOrNull(index) ?: return StepState(index, 1f, null, null, null, null)
        if (step.kind == StepKind.PRESS) {
            val dueInMs = (step.targetAtMs - elapsedMs).takeIf { it > 0 }
            val duration = step.targetAtMs - stepSinceMs
            val progress = if (duration <= 0) 1f else ((elapsedMs - stepSinceMs).toFloat() / duration).coerceIn(0f, 1f)
            return StepState(index, progress, dueInMs, null, null, null)
        }
        val began = pourBeganAtMs
        val overshoot = (weightGrams - lastTarget).takeIf { lastTarget > 0 && it > TOLERANCE_GRAMS && (!step.kind.pours || began == null) }
        val target = step.targetWeightGrams
        if (step.kind.pours && target != null) {
            val progress = ((weightGrams - lastTarget) / (target - lastTarget)).coerceIn(0.0, 1.0).toFloat()
            val paceMs = began?.let { it - step.targetAtMs }
            return StepState(
                index = index,
                progress = progress,
                dueInMs = if (began == null) (step.targetAtMs - elapsedMs).takeIf { it > 0 } else null,
                pace = paceMs?.let(::pace),
                paceMs = paceMs,
                overshootGrams = overshoot,
            )
        }
        val end = steps.getOrNull(index + 1)?.targetAtMs
        val start = maxOf(step.targetAtMs, stepSinceMs)
        val progress = if (end == null || end <= start) 0f else ((elapsedMs - start).toFloat() / (end - start)).coerceIn(0f, 1f)
        return StepState(index, progress, end?.let { (it - elapsedMs).takeIf { d -> d > 0 } }, null, null, overshoot)
    }

    private fun pace(deltaMs: Long) = when {
        abs(deltaMs) <= ON_TIME_MS -> Pace.ON_TIME
        deltaMs < 0 -> Pace.AHEAD
        else -> Pace.BEHIND
    }

    companion object {
        const val TOLERANCE_GRAMS = 3.0
        const val NEAR_GRAMS = 5.0
        const val POUR_FLOW = 1.0
        const val ON_TIME_MS = 5_000L
        const val CONTINUE_GRAMS = 10.0
        const val COUNTDOWN_SECONDS = 5
    }
}
