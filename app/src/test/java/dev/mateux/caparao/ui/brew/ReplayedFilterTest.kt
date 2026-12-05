package dev.mateux.caparao.ui.brew

import dev.mateux.caparao.brew.prepSteps
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.data.local.BrewPrefs
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.data.local.GuidePrefs
import dev.mateux.caparao.data.local.RatingReminderPrefs
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.data.scale.ReplayScaleSource
import dev.mateux.caparao.model.BrewPhase
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.StepKind
import dev.mateux.caparao.ui.FakeBagRecipeAdjustmentDao
import dev.mateux.caparao.ui.FakeBrewDao
import dev.mateux.caparao.ui.FakeCoffeeBagDao
import dev.mateux.caparao.ui.FakePreferences
import dev.mateux.caparao.ui.FakeRecipeDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ReplayedFilterTest {
    private val dispatcher = StandardTestDispatcher()

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun theServerLiftedBeforeDoneKeepsTheWaterAndTheFrozenTime() = TestScope(dispatcher).runTest {
        Dispatchers.setMain(dispatcher)
        val lines = File("src/test/resources/sessions/synthetic-filter-lift.jsonl").readLines()
        val scale = ReplayScaleSource(backgroundScope, lines)
        val dao = FakeBrewDao()
        val vm = BrewViewModel(BrewMode.FILTER, scale, BrewRepository(dao), BrewPrefs(FakePreferences()), GuidePrefs(FakePreferences()), RatingReminderPrefs(FakePreferences()), RecipeRepository(FakeRecipeDao()), CoffeeBagRepository(FakeCoffeeBagDao()), BagRecipeAdjustmentRepository(FakeBagRecipeAdjustmentDao()), clock = { currentTime })
        scale.start()
        vm.begin()
        vm.setDose(20.0)
        vm.ready()
        advanceTimeBy(92_000)
        assertEquals(BrewPhase.PAUSED, vm.uiState.value.phase)
        assertTrue(kotlin.math.abs(70_000L - vm.uiState.value.elapsedMs) <= 500L)
        vm.stop()

        val brew = vm.uiState.value.saved!!
        assertEquals(255.0, brew.yieldGrams, 0.5)
        assertEquals(70.0, brew.durationMs / 1000.0, 1.0)
        vm.end()
    }

    @Test
    fun negativeWeightReturnsToPrepareBeforeWaterAndPausesDuringPour() = TestScope(dispatcher).runTest {
        Dispatchers.setMain(dispatcher)
        val lines = File("src/test/resources/sessions/synthetic-filter-prepare-return.jsonl").readLines()
        val scale = ReplayScaleSource(backgroundScope, lines, startPaused = true, repeat = false)
        val vm = BrewViewModel(BrewMode.FILTER, scale, BrewRepository(FakeBrewDao()), BrewPrefs(FakePreferences()), GuidePrefs(FakePreferences()), RatingReminderPrefs(FakePreferences()), RecipeRepository(FakeRecipeDao()), CoffeeBagRepository(FakeCoffeeBagDao()), BagRecipeAdjustmentRepository(FakeBagRecipeAdjustmentDao()), clock = { currentTime })
        scale.start()
        vm.begin()
        runCurrent()
        vm.setDose(15.0)
        repeat(4) { vm.nextPrep() }
        vm.ready()
        scale.resume()

        advanceTimeBy(3_100)
        runCurrent()
        assertEquals("lifting the dripper during preparation returns to it", BrewStep.PREPARE_PORTAFILTER, vm.uiState.value.step)
        assertEquals("on its last screen, never the rinse (#569)", prepSteps(BrewMode.FILTER).lastIndex, vm.uiState.value.prepIndex)
        assertNull(vm.uiState.value.rinseFromGrams)

        advanceTimeBy(200)
        runCurrent()
        vm.ready()
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals("the scale starts pouring after Ready tares again", BrewPhase.BREWING, vm.uiState.value.phase)

        advanceTimeBy(2_100)
        runCurrent()
        assertEquals("a negative weight held during Pour pauses the brew", BrewPhase.PAUSED, vm.uiState.value.phase)
        assertEquals("and does not return to preparation", BrewStep.LIVE, vm.uiState.value.step)
        vm.end()
    }

    @Test
    fun aFilterLiftAfterWaterPausesAndResumesWithoutReturningToPrepare() = TestScope(dispatcher).runTest {
        Dispatchers.setMain(dispatcher)
        val lines = File("src/test/resources/sessions/real-filter-free-lift-hand.jsonl").readLines()
        val scale = ReplayScaleSource(backgroundScope, lines, repeat = false)
        val vm = BrewViewModel(BrewMode.FILTER, scale, BrewRepository(FakeBrewDao()), BrewPrefs(FakePreferences()), GuidePrefs(FakePreferences()), RatingReminderPrefs(FakePreferences()), RecipeRepository(FakeRecipeDao()), CoffeeBagRepository(FakeCoffeeBagDao()), BagRecipeAdjustmentRepository(FakeBagRecipeAdjustmentDao()), clock = { currentTime })
        scale.start()
        vm.begin()
        vm.setDose(15.0)
        vm.ready()

        advanceTimeBy(45_700)
        runCurrent()
        assertEquals("the lift pauses the brew at once", BrewPhase.PAUSED, vm.uiState.value.phase)
        assertEquals("the lift after water does not return to preparation", BrewStep.LIVE, vm.uiState.value.step)
        assertEquals("the paused scale shows the 74 g of water", 74.2, vm.uiState.value.weightGrams, 0.5)

        advanceTimeBy(4_300)
        runCurrent()
        assertEquals("the hand on the dripper does not resume the brew at ~50.0 s", BrewPhase.PAUSED, vm.uiState.value.phase)
        assertEquals(BrewStep.LIVE, vm.uiState.value.step)
        advanceTimeBy(200)
        runCurrent()
        assertEquals("nor by ~50.2 s, the end of the hand window", BrewPhase.PAUSED, vm.uiState.value.phase)

        advanceTimeBy(300)
        runCurrent()
        assertEquals("the dripper back on the scale is still held before it resumes", BrewPhase.PAUSED, vm.uiState.value.phase)

        advanceTimeBy(1_000)
        runCurrent()
        assertEquals("the dripper back on the scale resumes the brew", BrewPhase.BREWING, vm.uiState.value.phase)
        assertEquals(BrewStep.LIVE, vm.uiState.value.step)

        vm.stop()
        val brew = vm.uiState.value.saved!!
        assertEquals("the saved water is the 74 g kept at the lift, not the hand's 353 g", 74.3, brew.yieldGrams, 0.5)
        vm.end()
    }

    @Test
    fun aGuidedFilterLiftAfterItsLastPourEndsTheBrewWithoutDone() = TestScope(dispatcher).runTest {
        Dispatchers.setMain(dispatcher)
        val guided = Recipe(
            id = "guided", name = "Guided", mode = BrewMode.FILTER, method = "V60", doseGrams = 15.0, targetRatio = 10.0,
            createdAt = 0, updatedAt = 0,
            steps = listOf(
                RecipeStep(StepKind.BLOOM, 35.0, 0),
                RecipeStep(StepKind.POUR, 74.0, 20_000),
                RecipeStep(StepKind.POUR, 149.0, 40_000),
            ),
        )
        val lines = File("src/test/resources/sessions/real-filter-guided-lift-end.jsonl").readLines()
        val scale = ReplayScaleSource(backgroundScope, lines, repeat = false)
        val dao = FakeBrewDao()
        val vm = BrewViewModel(BrewMode.FILTER, scale, BrewRepository(dao), BrewPrefs(FakePreferences()), GuidePrefs(FakePreferences()), RatingReminderPrefs(FakePreferences()), RecipeRepository(FakeRecipeDao()), CoffeeBagRepository(FakeCoffeeBagDao()), BagRecipeAdjustmentRepository(FakeBagRecipeAdjustmentDao()), clock = { currentTime })
        scale.start()
        vm.begin()
        vm.selectRecipe(guided)
        vm.setDose(15.0)
        vm.ready()

        advanceTimeBy(120_000)
        runCurrent()
        assertEquals("the water is still in the dripper before the lift", BrewPhase.BREWING, vm.uiState.value.phase)
        assertEquals("the guide has moved past the last pour", 3, vm.uiState.value.guide!!.index)

        advanceTimeBy(8_000)
        runCurrent()
        val state = vm.uiState.value
        assertEquals("the lift after the last pour opens the summary with no Done tapped", BrewStep.SUMMARY, state.step)
        assertEquals(BrewPhase.DONE, state.phase)
        val brew = state.saved!!
        assertEquals("the saved water is the 148.4 g at the lift, not the 2.3 g left on the scale", 148.4, brew.yieldGrams, 0.3)
        assertEquals("the brew ends at the lift, about 119.6 s after first water", 119.6, brew.durationMs / 1000.0, 0.5)
        val curve = dao.samples.getValue(brew.id)
        assertEquals("the curve ends at the saved duration", brew.durationMs, curve.last().atMs)
        assertEquals("the curve ends at the saved yield", brew.yieldGrams, curve.last().weightGrams, 0.3)
        vm.end()
    }
}
