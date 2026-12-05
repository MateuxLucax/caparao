package dev.mateux.caparao.ui.brew

import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.data.local.BrewPrefs
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.data.local.GuidePrefs
import dev.mateux.caparao.data.local.RatingReminderPrefs
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.data.scale.ReplayScaleSource
import dev.mateux.caparao.model.BrewMode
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
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * The whole chain on the JVM: the synthetic espresso session replayed by [ReplayScaleSource] (frames, decoder, tare)
 * into [BrewViewModel] and its detector, out to a saved brew. Virtual time, so the 52 s session runs instantly.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ReplayedEspressoTest {
    private val dispatcher = StandardTestDispatcher()

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun theSyntheticShotIsSavedWithItsNumbers() = TestScope(dispatcher).runTest {
        Dispatchers.setMain(dispatcher)
        val lines = File("src/test/resources/sessions/synthetic-espresso.jsonl").readLines()
        val scale = ReplayScaleSource(backgroundScope, lines)
        val dao = FakeBrewDao()
        val vm = BrewViewModel(BrewMode.ESPRESSO, scale, BrewRepository(dao), BrewPrefs(FakePreferences()), GuidePrefs(FakePreferences()), RatingReminderPrefs(FakePreferences()), RecipeRepository(FakeRecipeDao()), CoffeeBagRepository(FakeCoffeeBagDao()), BagRecipeAdjustmentRepository(FakeBagRecipeAdjustmentDao()), clock = { currentTime })
        scale.start()
        vm.begin()
        vm.setDose(18.0)
        vm.ready()
        advanceTimeBy(48_000)

        val brew = vm.uiState.value.saved!!
        // The script pours 36 g over 26 s, but its first and last second add only a few tenths: the shot as the
        // detector sees it (first 0.3 g to the last real rise) is about 24.5 s.
        assertEquals(36.0, brew.yieldGrams, 0.5)
        assertEquals(24.5, brew.durationMs / 1000.0, 1.0)
        assertEquals(2.0, brew.ratio, 0.05)
        assertEquals(1, dao.brews.value.size)
        vm.end()
    }
}
