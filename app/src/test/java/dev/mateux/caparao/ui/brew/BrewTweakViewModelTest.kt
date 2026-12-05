package dev.mateux.caparao.ui.brew

import dev.mateux.caparao.data.local.BagRecipeAdjustmentEntity
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.CoffeeBagEntity
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.data.local.CoffeeBagUsage
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.data.local.SettingsStore
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.ScaleReading
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.ui.FakeBagRecipeAdjustmentDao
import dev.mateux.caparao.ui.FakeBrewDao
import dev.mateux.caparao.ui.FakeCoffeeBagDao
import dev.mateux.caparao.ui.FakePreferences
import dev.mateux.caparao.ui.FakeRecipeDao
import dev.mateux.caparao.ui.FakeScaleSource
import dev.mateux.caparao.ui.MainDispatcherRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Grind, temperature and dose changed on the preparation screens, and the question to save them (#568). */
class BrewTweakViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val scale = FakeScaleSource().apply { state.value = ScaleState.Connected(null) }
    private val dao = FakeBrewDao()
    private val bagDao = FakeCoffeeBagDao()
    private val adjustmentDao = FakeBagRecipeAdjustmentDao()
    private val recipes = RecipeRepository(FakeRecipeDao())
    private var now = 0L

    private val espresso = Recipe(
        id = "esp", name = "Espresso", mode = BrewMode.ESPRESSO, method = "Espresso", doseGrams = 18.0, targetRatio = 2.0,
        grind = 12, waterTempCelsius = 93, createdAt = 0, updatedAt = 0,
    )

    private fun viewModel(mode: BrewMode = BrewMode.ESPRESSO) = BrewViewModel(
        mode, scale, BrewRepository(dao), SettingsStore(FakePreferences()), recipes, clock = { now }, wallClock = { 1_000_000 + now },
        newId = { "brew-1" }, coffeeBags = CoffeeBagRepository(bagDao), adjustments = BagRecipeAdjustmentRepository(adjustmentDao),
    )

    private fun bag(id: String) = CoffeeBagUsage(
        CoffeeBagEntity(id, "Bag $id", roaster = null, roastedAt = null, weightGrams = 250.0, notes = null, finished = false, createdAt = 0),
        usedGrams = 0.0, brewCount = 0, lastBrewAt = null, averageRating = null,
    )

    private fun adjust(grind: Int? = null, temp: Int? = null, dose: Double? = null) = runBlocking {
        adjustmentDao.upsert(BagRecipeAdjustmentEntity("a", "esp", grind, temp, dose, tuned = true))
    }

    /** On the first preparation screen of an espresso with the recipe and bag "a". */
    private fun preparing(followRecipe: Boolean = false): BrewViewModel {
        runBlocking { recipes.save(espresso) }
        bagDao.usages.value = listOf(bag("a"))
        val vm = viewModel()
        vm.begin()
        vm.selectRecipe(espresso)
        vm.weigh()
        if (followRecipe) vm.setFollowRecipe(true)
        vm.continueToBeans()
        vm.setDose(vm.uiState.value.dose!!)
        assertEquals(BrewStep.PREPARE_PORTAFILTER, vm.uiState.value.step)
        return vm
    }

    @Test
    fun aGrindChangedForThisBrewSurvivesTheAdjustmentBeingSaved() {
        adjust(grind = 12)
        val vm = preparing()
        vm.stepGrind(-1)
        assertEquals(11, vm.uiState.value.recipe?.grind)
        adjust(grind = 12, temp = 94)
        assertEquals("the edit re-applies the plan, but this brew keeps its grind", 11, vm.uiState.value.recipe?.grind)
        assertEquals(94, vm.uiState.value.recipe?.waterTempCelsius)
        vm.end()
    }

    @Test
    fun typedGrindIsKeptWithinTheGrinderLimits() {
        val vm = preparing()
        vm.setGrind(80)
        assertEquals(80, vm.uiState.value.recipe?.grind)
        vm.setGrind(0)
        assertEquals(1, vm.uiState.value.recipe?.grind)
        vm.setGrind(12)
        assertTrue("back at the recipe's number, nothing is changed", vm.uiState.value.tweak.isEmpty)
        vm.end()
    }

    @Test
    fun justThisOnceBrewsTheChangeAndLeavesTheAdjustmentAlone() {
        val vm = preparing()
        vm.stepGrind(-1)
        vm.nextPrep()
        assertEquals(SavePrompt.Change(12, 11), vm.uiState.value.savePrompt?.grind)
        assertEquals("the question holds the screen", 0, vm.uiState.value.prepIndex)
        vm.answerSave(save = false)
        assertNull(vm.uiState.value.savePrompt)
        assertEquals(1, vm.uiState.value.prepIndex)
        vm.nextPrep()
        assertNull("the same change is not asked about again", vm.uiState.value.savePrompt)
        assertEquals(2, vm.uiState.value.prepIndex)
        assertTrue(adjustmentDao.adjustments.value.isEmpty())
        assertTrue(adjustmentDao.history.value.isEmpty())
        vm.end()
    }

    @Test
    fun saveStoresAManualChangeOverTheBagsAdjustment() {
        adjust(temp = 94, dose = 18.0)
        val vm = preparing()
        vm.stepGrind(-1)
        vm.nextPrep()
        vm.answerSave(save = true)
        val stored = adjustmentDao.adjustments.value.single()
        assertEquals(11, stored.grind)
        assertEquals("the bag's temperature stays", 94, stored.waterTempCelsius)
        assertNull("a dose equal to the recipe's follows it", stored.doseGrams)
        assertFalse("a value changed by hand is no longer the tuned one", stored.tuned)
        val row = adjustmentDao.history.value.single()
        assertEquals("manual", row.reason)
        assertNull(row.brewId)
        assertEquals(1, vm.uiState.value.prepIndex)
        vm.nextPrep()
        assertNull("saved changes are not asked about again", vm.uiState.value.savePrompt)
        assertEquals(11, vm.uiState.value.recipe?.grind)
        vm.end()
    }

    @Test
    fun savingWhileFollowingTheRecipeKeepsTheRecipeForThisBrew() {
        adjust(grind = 14, temp = 90)
        val vm = preparing(followRecipe = true)
        assertEquals(12, vm.uiState.value.recipe?.grind)
        vm.stepGrind(-1)
        vm.nextPrep()
        assertEquals("compared with the recipe this brew follows", SavePrompt.Change(12, 11), vm.uiState.value.savePrompt?.grind)
        vm.answerSave(save = true)
        assertEquals(11, adjustmentDao.adjustments.value.single().grind)
        assertEquals(90, adjustmentDao.adjustments.value.single().waterTempCelsius)
        assertEquals(11, vm.uiState.value.recipe?.grind)
        assertEquals("the adjustment's temperature does not come in", 93, vm.uiState.value.recipe?.waterTempCelsius)
        vm.nextPrep()
        assertNull(vm.uiState.value.savePrompt)
        vm.end()
    }

    @Test
    fun aLowerDoseWaitsForTheBeansThenBrewsAndSavesIt() {
        val vm = preparing()
        vm.changeDose(17.0)
        assertEquals(17.0, vm.uiState.value.trimTo)
        assertEquals("the dose is the weighed one until the beans weigh the new one", 18.0, vm.uiState.value.dose!!, 0.0)
        vm.nextPrep()
        assertEquals("Next waits on the new dose", 0, vm.uiState.value.prepIndex)
        vm.backOneStep()
        assertNull("Back leaves the new dose", vm.uiState.value.trimTo)
        assertEquals(BrewStep.PREPARE_PORTAFILTER, vm.uiState.value.step)
        vm.changeDose(17.0)
        vm.confirmDose(17.1)
        assertEquals("the brew keeps what the beans weighed", 17.1, vm.uiState.value.dose!!, 0.0)
        assertNull(vm.uiState.value.trimTo)
        vm.nextPrep()
        assertEquals(SavePrompt.Change(18.0, 17.0), vm.uiState.value.savePrompt?.dose)
        vm.answerSave(save = true)
        assertEquals("the coffee keeps the dose chosen", 17.0, adjustmentDao.adjustments.value.single().doseGrams)
        assertEquals(17.1, vm.uiState.value.dose!!, 0.0)
        vm.end()
    }

    @Test
    fun aChangeOnTheLastScreenAsksBeforeArming() {
        val vm = preparing()
        repeat(4) { vm.nextPrep() }
        vm.stepTemp(1)
        vm.ready()
        assertEquals(BrewStep.PREPARE_PORTAFILTER, vm.uiState.value.step)
        assertEquals(SavePrompt.Change(93, 94), vm.uiState.value.savePrompt?.temp)
        vm.answerSave(save = false)
        assertEquals(BrewStep.LIVE, vm.uiState.value.step)
        vm.end()
    }

    @Test
    fun theBrewRecordsTheValuesItWasMadeWith() {
        val vm = preparing()
        vm.setGrind(9)
        vm.stepTemp(-2)
        repeat(4) { vm.nextPrep() }
        vm.answerSave(save = false)
        repeat(3) { vm.nextPrep() }
        shot(vm)
        val brew = dao.brews.value.single()
        assertEquals("9", brew.grind)
        assertEquals(91, brew.waterTempCelsius)
        vm.end()
    }

    @Test
    fun withoutABagNothingIsAsked() {
        runBlocking { recipes.save(espresso) }
        val vm = viewModel()
        vm.begin()
        vm.selectRecipe(espresso)
        vm.weigh()
        vm.setDose(18.0)
        vm.stepGrind(1)
        vm.nextPrep()
        assertNull(vm.uiState.value.savePrompt)
        assertEquals(1, vm.uiState.value.prepIndex)
        assertEquals(13, vm.uiState.value.recipe?.grind)
        vm.end()
    }

    @Test
    fun goingBackPastTheBeansDropsThisBrewsChanges() {
        val vm = preparing()
        vm.stepGrind(-1)
        vm.backOneStep()
        assertEquals(BrewStep.WEIGH, vm.uiState.value.step)
        assertEquals("back to the beans keeps the grind", 11, vm.uiState.value.recipe?.grind)
        vm.backOneStep()
        assertEquals(BrewStep.COFFEE, vm.uiState.value.step)
        assertEquals(12, vm.uiState.value.recipe?.grind)
        assertTrue(vm.uiState.value.tweak.isEmpty)
        vm.end()
    }

    /** An espresso from the portafilter going on the scale to the shot's end, as BrewViewModelTest pulls one. */
    private fun shot(vm: BrewViewModel) {
        pour(0.0, 320.0, 0.5)
        hold(320.0, 1.5)
        vm.ready()
        assertEquals(BrewStep.LIVE, vm.uiState.value.step)
        hold(320.0, 1.5)
        pour(320.0, 350.0, 0.5)
        hold(350.0, 1.5)
        hold(0.0, 1.0)
        hold(0.0, 3.0)
        pour(0.0, 36.0, 25.0)
        hold(36.0, 6.0)
        main.dispatcher.scheduler.advanceUntilIdle()
    }

    private fun pour(from: Double, to: Double, seconds: Double) {
        val steps = (seconds * 10).toInt()
        repeat(steps) { i ->
            now += 100
            scale.send(ScaleReading(Math.round((from + (to - from) * (i + 1) / steps) * 10) / 10.0, 0.0, 0, overload = false))
        }
    }

    private fun hold(weight: Double, seconds: Double) = pour(weight, weight, seconds)
}
