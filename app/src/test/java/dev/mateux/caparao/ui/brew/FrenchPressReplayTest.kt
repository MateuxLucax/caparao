package dev.mateux.caparao.ui.brew

import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.data.local.BrewPrefs
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.data.local.GuidePrefs
import dev.mateux.caparao.data.local.RatingReminderPrefs
import dev.mateux.caparao.model.BrewPhase
import dev.mateux.caparao.brew.FrenchPressWater
import dev.mateux.caparao.brew.TimedReading
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.data.scale.FrameDecoder
import dev.mateux.caparao.data.scale.ScaleMessage
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.model.StepKind
import dev.mateux.caparao.ui.FakeBagRecipeAdjustmentDao
import dev.mateux.caparao.ui.FakeBrewDao
import dev.mateux.caparao.ui.FakeCoffeeBagDao
import dev.mateux.caparao.ui.FakePreferences
import dev.mateux.caparao.ui.FakeRecipeDao
import dev.mateux.caparao.ui.FakeScaleSource
import dev.mateux.caparao.ui.MainDispatcherRule
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class FrenchPressReplayTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val scale = FakeScaleSource().apply { state.value = ScaleState.Connected(null) }
    private var now = 0L

    private val STOP_AT_MS = 583_321L

    private val REMOVED_AT_MS = 568_000L

    private val lidWeights = mutableListOf<Double>()

    private val spoonWeights = mutableListOf<Double>()

    private val spoonKinds = mutableListOf<StepKind?>()
    private val seenKinds = linkedSetOf<StepKind>()

    private fun savedYieldOf(lidAtMs: Long? = null, recipe: Recipe? = null): Double {
        lidWeights.clear()
        spoonWeights.clear()
        spoonKinds.clear()
        seenKinds.clear()
        val vm = BrewViewModel(
            BrewMode.FRENCH_PRESS, scale, BrewRepository(FakeBrewDao()), BrewPrefs(FakePreferences()), GuidePrefs(FakePreferences()), RatingReminderPrefs(FakePreferences()), RecipeRepository(FakeRecipeDao()),
            CoffeeBagRepository(FakeCoffeeBagDao()), BagRecipeAdjustmentRepository(FakeBagRecipeAdjustmentDao()),
            clock = { now }, wallClock = { 1_000_000 + now }, newId = { "brew-1" },
            onSaved = {}, onDiscarded = {},
        )
        val decoder = FrameDecoder()
        var armed = false
        val fed = mutableListOf<TimedReading>()
        var firstWaterAtMs: Long? = null
        File("src/test/resources/sessions/press-spoon-lift-removal.jsonl").readLines().drop(1).map(::JSONObject)
            .takeWhile { it.getLong("t_ms") <= STOP_AT_MS }
            .filter { it.getString("dir") == "rx" }
            .forEach { line ->
                now = line.getLong("t_ms")
                if (!armed && now >= 228_000) {
                    armed = true
                    vm.begin()
                    recipe?.let(vm::selectRecipe)
                    vm.setDose(20.0)
                    vm.ready()
                }
                val bytes = line.getString("hex").split(' ').map { it.toInt(16).toByte() }.toByteArray()
                decoder.feed(bytes).filterIsInstance<ScaleMessage.Weight>().forEach { weight ->
                    val reading = weight.reading
                    val onScale = reading.weightGrams > 5.0
                    val sent = when {
                        lidAtMs != null && now >= lidAtMs && onScale ->
                            reading.copy(weightGrams = reading.weightGrams + 189.0 + if (now < lidAtMs + 500) 40.0 else 0.0)
                        else -> reading
                    }
                    if (vm.uiState.value.phase == BrewPhase.READY) {
                        firstWaterAtMs = if (sent.weightGrams >= 1.0) firstWaterAtMs ?: now else null
                    }
                    scale.send(sent)
                    fed += TimedReading(now, sent)
                    if (vm.uiState.value.phase == BrewPhase.BREWING) {
                        val start = requireNotNull(firstWaterAtMs) { "the brew started without a first water at $now ms" }
                        val reference = requireNotNull(FrenchPressWater.of(fed, start, now)) { "no water at $now ms" }
                        assertEquals("the live water at $now ms", reference, vm.uiState.value.weightGrams, 0.0)
                    }
                    if (lidAtMs != null && now > lidAtMs + 600 && now < REMOVED_AT_MS) lidWeights += vm.uiState.value.weightGrams
                    val state = vm.uiState.value
                    val current = state.steps.getOrNull(state.guide?.index ?: -1)?.kind
                    if (current != null) seenKinds += current
                    if (now in 447_000..456_000) {
                        spoonWeights += state.weightGrams
                        spoonKinds += current
                    }
                }
            }
        now = STOP_AT_MS
        vm.stop()
        return vm.uiState.value.saved!!.yieldGrams
    }

    @Test
    fun theSettledWaterIsSavedNotTheRunningMaximum() {
        assertEquals(154.0, savedYieldOf(), 0.3)
    }

    @Test
    fun aLidSetOnAfterTheSteepStartsChangesNothing() {
        assertEquals(154.0, savedYieldOf(lidAtMs = 540_000), 0.3)
    }

    @Test
    fun theLiveWeightStaysWhereItWasWhileTheLidIsOn() {
        savedYieldOf(lidAtMs = 540_000)
        assertTrue("the screen read ${lidWeights.size} readings", lidWeights.size > 100)
        assertTrue(lidWeights.all { kotlin.math.abs(it - 154.0) <= 0.3 })
    }

    @Test
    fun theLiveWeightDoesNotFollowTheSpoonInTheBloom() {
        savedYieldOf()
        val spoon = spoonWeights
        assertTrue("the screen showed ${spoon.maxOrNull()} during the spoon", spoon.isNotEmpty() && spoon.max() <= 62.5)
    }

    @Test
    fun aStirRunsInOrderAndTheSpoonDoesNotCountAsWater() {
        val recipe = Recipe(
            id = "press-stir", name = "French press with a stir", mode = BrewMode.FRENCH_PRESS, method = "French press",
            doseGrams = 20.0, targetRatio = 15.0,
            steps = listOf(
                RecipeStep(StepKind.BLOOM, 62.0, 0),
                RecipeStep(StepKind.STIR, null, 5_000),
                RecipeStep(StepKind.POUR, 154.0, 70_000),
                RecipeStep(StepKind.PRESS, null, 240_000),
            ),
            createdAt = 0, updatedAt = 0,
        )

        assertEquals(154.0, savedYieldOf(recipe = recipe), 0.3)
        assertEquals(listOf(StepKind.BLOOM, StepKind.STIR, StepKind.POUR, StepKind.PRESS), seenKinds.toList())
        assertEquals(listOf(StepKind.STIR), spoonKinds.distinct())
        assertTrue("the spoon never reached the water level", spoonWeights.isNotEmpty() && spoonWeights.max() <= 62.5)
    }
}
