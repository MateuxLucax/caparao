package dev.mateux.caparao.ui.brew

import dev.mateux.caparao.brew.SavePrompt
import dev.mateux.caparao.brew.prepSteps
import dev.mateux.caparao.brew.PrepStep
import dev.mateux.caparao.model.BrewPhase
import dev.mateux.caparao.brew.BrewReadingState
import dev.mateux.caparao.brew.BrewClockState
import dev.mateux.caparao.brew.BrewTweak
import dev.mateux.caparao.brew.DrainWindow
import dev.mateux.caparao.data.local.BrewPrefs
import dev.mateux.caparao.model.BagRecipeAdjustment
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewSample
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.StepKind
import dev.mateux.caparao.brew.StepState
import dev.mateux.caparao.ui.components.PlanPoint

const val DEFAULT_RINSE_GRAMS = 50.0

const val CURVE_STEP_MS = 250L

private const val DEFAULT_POUR_GRAMS_PER_SECOND = 5.0

internal fun planOf(steps: List<RecipeStep>): List<PlanPoint> {
    var grams = 0.0
    val points = mutableListOf<PlanPoint>()
    steps.forEachIndexed { i, step ->
        val target = step.targetWeightGrams?.takeIf { step.kind.pours && it > grams } ?: return@forEachIndexed
        val flow = step.targetFlowGramsPerSecond?.takeIf { it > 0 } ?: DEFAULT_POUR_GRAMS_PER_SECOND
        val end = steps.getOrNull(i + 1)?.targetAtMs?.takeIf { it > step.targetAtMs }
            ?: (step.targetAtMs + ((target - grams) / flow * 1000).toLong())
        points += PlanPoint(step.targetAtMs, grams)
        points += PlanPoint(end, target)
        grams = target
    }
    return points
}

val RINSE_GRAMS = 10.0..300.0

enum class BrewStep { DOSE, COFFEE, WEIGH, PREPARE_PORTAFILTER, LIVE, SUMMARY }

data class BrewUiState(
    val mode: BrewMode,
    val step: BrewStep = BrewStep.DOSE,
    val dose: Double? = null,
    val phase: BrewPhase = BrewPhase.WAITING_FOR_CUP,
    val tareTimedOut: Boolean = false,
    val connected: Boolean = false,
    val waitingForScale: Boolean = false,
    val scaleTimedOut: Boolean = false,
    val weightGrams: Double = 0.0,
    val flowGramsPerSecond: Double = 0.0,
    val elapsedMs: Long = 0,
    val rollToMs: Long? = null,
    val drainWindow: Window? = null,
    val pauseRemainingMs: Long? = null,
    val saved: Brew? = null,
    val curve: List<BrewSample> = emptyList(),
    val targetRatio: Double = BrewPrefs.defaultTargetRatio(mode),
    val recipes: List<Recipe> = emptyList(),
    val recipe: Recipe? = null,
    val prepSteps: List<PrepStep> = prepSteps(mode),
    val prepIndex: Int = 0,
    val rinseFromGrams: Double? = null,
    val rinseTargetGrams: Double = DEFAULT_RINSE_GRAMS,
    val tweak: BrewTweak = BrewTweak(),
    val trimTo: Double? = null,
    val savePrompt: SavePrompt? = null,
    val guide: StepState? = null,
    val frenchPressRemoved: Boolean = false,
    val frenchPressRemovalPending: Boolean = false,
    val steepMs: Long = BrewPrefs.DEFAULT_STEEP_MS,
    val freeSteps: List<RecipeStep> = emptyList(),
    val bags: List<CoffeeBag> = emptyList(),
    val bagId: String? = null,
    val adjustedBagIds: Set<String> = emptySet(),
    val adjustment: BagRecipeAdjustment? = null,
    val followRecipe: Boolean = false,
    val adjustedDose: Boolean = false,
) {
    val rinsePoured: Double get() = rinseFromGrams?.let { (weightGrams - it).coerceAtLeast(0.0) } ?: 0.0

    val activeAdjustment: BagRecipeAdjustment? get() = adjustment?.takeIf { !followRecipe }

    fun withSessionState(state: BrewReadingState, steps: List<RecipeStep>): BrewUiState = copy(
        phase = state.phase,
        tareTimedOut = state.tareTimedOut,
        weightGrams = state.weightGrams,
        flowGramsPerSecond = state.flowGramsPerSecond,
        elapsedMs = state.elapsedMs,
        drainWindow = state.drainWindow?.toWindow(),
        pauseRemainingMs = state.pauseRemainingMs,
        curve = liveCurve(state),
        guide = state.guide?.takeIf { recipe != null || it.index >= 1 } ?: guide,
        freeSteps = if (recipe == null && state.guide != null) steps else freeSteps,
        frenchPressRemoved = state.frenchPressRemoved || frenchPressRemoved,
        frenchPressRemovalPending = state.frenchPressRemovalPending,
    )

    fun withSessionClock(state: BrewClockState): BrewUiState = copy(
        elapsedMs = state.elapsedMs,
        drainWindow = state.drainWindow?.toWindow(),
        guide = state.guide?.takeIf { recipe != null || it.index >= 1 } ?: guide,
        frenchPressRemoved = state.frenchPressRemoved || frenchPressRemoved,
        frenchPressRemovalPending = state.frenchPressRemovalPending,
    )

    private fun liveCurve(state: BrewReadingState): List<BrewSample> = when (state.phase) {
        BrewPhase.BREWING, BrewPhase.PAUSED -> {
            val last = curve.lastOrNull()
            if (last != null && state.elapsedMs - last.atMs < CURVE_STEP_MS && state.elapsedMs >= last.atMs) {
                curve
            } else {
                curve.filter { it.atMs < state.elapsedMs } + BrewSample(state.elapsedMs, state.weightGrams, state.flowGramsPerSecond)
            }
        }
        BrewPhase.DONE -> curve
        else -> emptyList()
    }

    val plan: List<PlanPoint>
        get() {
            val guided = recipe?.steps?.takeIf { it.isNotEmpty() } ?: freeSteps
            if (guided.isNotEmpty()) return planOf(guided)
            val yieldGrams = recipe?.targetYieldGrams ?: return emptyList()
            val min = recipe.targetMinMs ?: return emptyList()
            val max = recipe.targetMaxMs ?: min
            return listOf(PlanPoint((min + max) / 2, yieldGrams))
        }

    val surfaceTarget: Double
        get() = plan.maxOfOrNull { it.grams } ?: recipe?.targetYieldGrams ?: plannedWater ?: 0.0

    fun clearSessionMarkers(): BrewUiState = copy(frenchPressRemoved = false, frenchPressRemovalPending = false)

    val steps: List<RecipeStep> get() = if (guide != null) recipe?.steps ?: freeSteps else emptyList()

    val frenchPressDeadlineReached: Boolean
        get() {
            val guided = steps
            return mode == BrewMode.FRENCH_PRESS && guided.lastOrNull()?.kind == StepKind.PRESS &&
                guide?.allDone(guided.size) == true
        }

    val pressDeadline: Boolean
        get() = frenchPressDeadlineReached && !frenchPressRemoved && !frenchPressRemovalPending

    val window: Window?
        get() {
            val min = recipe?.targetMinMs ?: return null
            val max = recipe.targetMaxMs ?: return null
            return when (mode) {
                BrewMode.ESPRESSO -> if (phase != BrewPhase.BREWING && phase != BrewPhase.DONE) {
                    null
                } else {
                    when {
                        elapsedMs < min -> Window.BEFORE
                        elapsedMs <= max -> Window.INSIDE
                        else -> Window.PAST
                    }
                }
                BrewMode.FILTER, BrewMode.FRENCH_PRESS -> null
            }
        }

    enum class Window { BEFORE, INSIDE, PAST }

    private fun DrainWindow.toWindow() = when (this) {
        DrainWindow.BEFORE -> Window.BEFORE
        DrainWindow.INSIDE -> Window.INSIDE
        DrainWindow.PAST -> Window.PAST
    }

    val ratio: Double?
        get() = dose?.takeIf { it > 0 && weightGrams > 0 && (phase == BrewPhase.BREWING || phase == BrewPhase.PAUSED || phase == BrewPhase.DONE) }?.let { weightGrams / it }

    val ratioProgress: Float get() = ((ratio ?: 0.0) / targetRatio).coerceIn(0.0, 1.0).toFloat()

    val plannedWater: Double? get() = dose?.let { it * targetRatio }

    val onTarget: Boolean get() = ratio?.let { Math.round(it * 10) >= Math.round(targetRatio * 10) } ?: false
}
