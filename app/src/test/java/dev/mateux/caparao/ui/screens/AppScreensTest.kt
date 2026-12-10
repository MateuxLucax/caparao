package dev.mateux.caparao.ui.screens

import org.junit.experimental.categories.Category
import dev.mateux.caparao.RobolectricTest
import dev.mateux.caparao.model.ScaleReading
import org.junit.Assert.assertFalse
import androidx.compose.ui.test.assertTextContains
import dev.mateux.caparao.model.ScaleError
import org.junit.Assert.assertNull
import android.content.Context
import android.os.SystemClock
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.viewmodel.ViewModelStoreProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.ui.App
import dev.mateux.caparao.ui.AppViewModels
import dev.mateux.caparao.ui.components.AppActions
import dev.mateux.caparao.ui.FakeScaleSource
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.model.ScaleBattery
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import dev.mateux.caparao.R
import dev.mateux.caparao.data.diagnostics.CaptureWriter
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.data.local.SettingsStore
import dev.mateux.caparao.data.scale.ReplayScaleSource
import dev.mateux.caparao.data.scale.ScaleSource
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewSample
import dev.mateux.caparao.model.CoffeeBag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import dev.mateux.caparao.ui.components.LauncherShortcut
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.AppTheme
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
@Category(RobolectricTest::class)
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
abstract class AppScreensTest {
    @get:Rule(order = 0)
    val database = ScreenDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = MainScope()
    private val actions = AppActions(requestBluetoothPermissions = { true }, bluetoothPermissionGranted = { true }, enableBluetooth = {}, openAppSettings = {}, requestLocalNetwork = { true })

    private val scale = ReplayScaleSource(
        scope,
        context.assets.open("sessions/press-ramp.jsonl").bufferedReader().use { it.readLines() },
        startAtMs = 38_300,
    )

    private fun text(id: Int) = context.getString(id)

    private val db = database.db
    private val brews = BrewRepository(db.brews())
    private val recipes = RecipeRepository(db.recipes())
    private val coffeeBags = CoffeeBagRepository(db.coffeeBags())
    private val settings = SettingsStore(context.getSharedPreferences("app-test", Context.MODE_PRIVATE))

    private var localServer = false
    private var localServerGate: CompletableDeferred<Unit>? = null
    private val checked = mutableListOf<Pair<String, String>>()
    private val diagnostics = CaptureWriter(context.cacheDir.resolve("app-screen-tests-${System.nanoTime()}"), scope)
    private var now = 0L

    private fun factory(
        scale: ScaleSource,
        clock: () -> Long = SystemClock::elapsedRealtime,
        onboardingDone: () -> Unit = {},
    ): AppViewModels {
        scale.start()
        return testViewModels(
            scale, db, settings, diagnostics,
            checkServer = { url, token -> checked += url to token; error("no server in tests") },
            localNetwork = { localServerGate?.await(); localServer },
            brews = brews, recipes = recipes, onboardingDone = onboardingDone, clock = clock,
        )
    }

    private fun manualBrew(scale: FakeScaleSource, grams: Double, seconds: Int) {
        compose.onNodeWithContentDescription(text(R.string.timer_start)).performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription(text(R.string.timer_pause)), 5_000)
        (1..10).forEach { step ->
            now += 300
            scale.send(ScaleReading(grams * step / 10, 2.0, seconds * step / 10, overload = false))
            compose.waitForIdle()
        }
        compose.onNodeWithContentDescription(text(R.string.timer_pause)).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("home-save"), 5_000)
    }

    @Test
    fun manualHomeFollowsTheScaleFromSearchingToDisconnected() {
        val scale = FakeScaleSource().apply { state.value = ScaleState.Searching }
        compose.setContent { AppTheme { App(factory(scale, clock = { now }), scale, onboardingDone = true, actions, "1.0-test") } }
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.home_scale_searching)), 5_000)
        compose.onNodeWithText(text(R.string.home_scale_searching_hint)).assertIsDisplayed()

        scale.state.value = ScaleState.Connecting
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.home_scale_connecting)), 5_000)

        scale.state.value = ScaleState.Connected(battery = null)
        scale.send(ScaleReading(0.0, 0.0, 0, overload = false))
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.home_scale_connected)), 5_000)
        compose.onNodeWithTag("energy-surface").assertExists()

        manualBrew(scale, 180.0, 150)
        compose.onNodeWithTag("live-weight").assertTextContains(Format.grams(180.0, context.resources.configuration.locales[0]), substring = true)
        compose.onNodeWithTag("live-timer").assertTextContains(Format.timer(150))

        compose.onNodeWithContentDescription(text(R.string.timer_reset)).performClick()
        scale.send(ScaleReading(180.0, 0.0, 0, overload = false))
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("home-save")).fetchSemanticsNodes().isEmpty() }

        scale.state.value = ScaleState.Failed(ScaleError.CONNECTION_LOST, retrying = false)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.home_scale_disconnected)), 5_000)
        compose.onNodeWithText(text(R.string.home_scale_lost)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.home_reconnect)).performClick()
        assertEquals(listOf("stop", "start"), scale.commands.takeLast(2))
    }

    @Test
    fun aPausedManualBrewSavesAsAFreeBrewAndCanBeRated() {
        runBlocking { coffeeBags.save(CoffeeBag("bag-free", "Mantiqueira", weightGrams = 250.0, createdAt = 0)) }
        val scale = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        compose.setContent { AppTheme { App(factory(scale, clock = { now }), scale, onboardingDone = true, actions, "1.0-test") } }
        scale.send(ScaleReading(0.0, 0.0, 0, overload = false))
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.home_scale_connected)), 5_000)
        manualBrew(scale, 182.4, 166)
        scale.send(ScaleReading(0.0, 0.0, 166, overload = false))
        compose.waitForIdle()

        compose.onNodeWithTag("home-save").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("free-save-confirm"), 5_000)
        compose.onNodeWithText(text(R.string.discard)).performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("free-save-confirm")).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("home-save").assertIsDisplayed()
        assertFalse("timer reset" in scale.commands)

        compose.onNodeWithTag("home-save").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("free-save-confirm"), 5_000)
        compose.onAllNodes(hasText(text(R.string.mode_filter)) and isSelectable()).onLast().performClick()
        compose.onNodeWithText(text(R.string.free_no_coffee)).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Mantiqueira"), 5_000)
        compose.onNodeWithText("Mantiqueira").performClick()
        compose.onNodeWithContentDescription(context.getString(R.string.adjustment_more, text(R.string.recipe_dose))).performClick()
        compose.onNodeWithTag("free-save-confirm").performClick()

        compose.waitUntilAtLeastOneExists(hasTestTag("free-saved"), 5_000)
        compose.waitUntil(5_000) { runBlocking { brews.latest() } != null }
        val brew = runBlocking { brews.latest()!! }
        assertEquals(BrewMode.FILTER, brew.mode)
        assertEquals(182.4, brew.yieldGrams, 1e-9)
        assertEquals(166_000L, brew.durationMs)
        assertEquals(12.0, brew.doseGrams, 1e-9)
        assertEquals("bag-free", brew.bagId)
        assertNull(brew.recipeId)
        assertTrue(runBlocking { brews.samples(brew.id) }.size > 1)

        compose.onNodeWithText(text(R.string.brew_rate_now)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.brew_how_was_it)), 5_000)
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun FakeScaleSource.play(steps: FakeScaleSource.() -> Unit) {
        steps()
        compose.waitForIdle()
    }

    private fun showApp(
        scale: ScaleSource,
        shortcut: () -> LauncherShortcut?,
        viewModels: () -> AppViewModels = { factory(scale) },
        onboardingDone: Boolean = true,
        onConsumed: () -> Unit = {},
    ) {
        compose.setContent {
            AppTheme { App(viewModels(), scale, onboardingDone, actions, "1.0-test", shortcut = shortcut(), onShortcutConsumed = onConsumed) }
        }
    }

    private fun readyEspresso() {
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.mode_espresso)), 5_000)
        compose.onNodeWithText(text(R.string.mode_espresso)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.ratio_caption)), 5_000)
        compose.onNodeWithText(text(R.string.next)).performClick()
        compose.onNodeWithText(text(R.string.next)).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-rdt"), 5_000)
        walkPreparationToReady()
        compose.onNodeWithText(text(R.string.prepare_ready)).performClick()
    }

    private fun runEspressoToTheFirstDrops(scale: FakeScaleSource) {
        scale.play { pour(0.0, 150.0, 0.5) }
        scale.play { hold(150.0, 1.5) }
        scale.play { hold(0.0, 1.0) }
        scale.play { hold(0.0, 3.0) }
        scale.play { pour(0.0, 36.0, 5.0) }
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.stop)), 5_000)
    }

    @Test
    fun onboardingConnectsToTheScaleAndOpensHome() {
        var done = false
        compose.setContent { AppTheme { App(factory(scale) { done = true }, scale, onboardingDone = false, actions, "1.0-test") } }

        compose.onNodeWithText(text(R.string.welcome_title)).assertExists()
        compose.onNodeWithText(text(R.string.get_started)).performClick()
        compose.onNodeWithText(text(R.string.permissions_title)).assertExists()
        compose.onNodeWithText(text(R.string.allow_bluetooth)).performClick()
        compose.onNodeWithText(text(R.string.connect_scale_title)).assertExists()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.scale_connected)), 5_000)
        compose.onNodeWithText(text(R.string.next)).performClick()
        compose.onNodeWithText(text(R.string.server_title)).assertExists()
        compose.onNodeWithText(text(R.string.skip)).performClick()

        assertTrue(done)
        compose.onNodeWithText(text(R.string.tab_home)).assertExists()
    }

    @Test
    fun tabsSwitchScreensAndHomeIsLive() {
        compose.setContent { AppTheme { App(factory(scale), scale, onboardingDone = true, actions, "1.0-test") } }

        compose.waitUntilAtLeastOneExists(hasContentDescription(text(R.string.scale_connected)), 5_000)
        compose.onNodeWithContentDescription(text(R.string.tare)).assertIsEnabled()
        compose.onNodeWithText(text(R.string.mode_manual)).assertIsSelected()
        compose.onNodeWithText(text(R.string.mode_espresso)).assertIsEnabled()
        compose.onNodeWithText(text(R.string.app_name), useUnmergedTree = true).assertExists()

        compose.onNode(hasText(text(R.string.tab_brews)) and isSelectable()).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.brews_empty_title)), 5_000)
        compose.onAllNodesWithText(text(R.string.tab_brews), useUnmergedTree = true).assertCountEquals(2)

        compose.onNodeWithContentDescription(text(R.string.tab_settings)).performClick()
        compose.onNodeWithContentDescription(text(R.string.back)).assertExists()
        compose.onNodeWithText(text(R.string.section_scale)).assertExists()
        compose.onNodeWithText(text(R.string.section_server)).assertExists()
        compose.onNodeWithText("1.0-test", substring = true).assertExists()

        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.onNodeWithText(text(R.string.tab_home)).performClick()
        compose.onNodeWithText(text(R.string.app_name), useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription(text(R.string.timer_start)).performClick()
        compose.onNodeWithContentDescription(text(R.string.timer_pause)).assertExists()
    }

    @Test
    fun topBarShowsScaleBatteryOnlyAfterAnswerAndMarksLowBattery() {
        val scale = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        compose.setContent { AppTheme { App(factory(scale), scale, onboardingDone = true, actions, "1.0-test") } }

        compose.onNodeWithTag("scale-battery-normal").assertDoesNotExist()
        scale.state.value = ScaleState.Connected(ScaleBattery(percent = 82, bars = 4))
        compose.onNodeWithContentDescription(context.getString(R.string.scale_battery_accessibility, 82))
            .assertIsDisplayed()
        compose.onNodeWithTag("scale-battery-normal").assertIsDisplayed()
        compose.onAllNodes(hasContentDescription(context.getString(R.string.scale_battery_accessibility, 82)))
            .assertCountEquals(1)

        scale.state.value = ScaleState.Connected(ScaleBattery(percent = 20, bars = 1))
        compose.onNodeWithContentDescription(context.getString(R.string.scale_battery_accessibility, 20))
            .assertIsDisplayed()
        compose.onNodeWithTag("scale-battery-low").assertIsDisplayed()
        compose.onAllNodes(hasContentDescription(context.getString(R.string.scale_battery_accessibility, 20)))
            .assertCountEquals(1)

        scale.state.value = ScaleState.Idle
        compose.onNodeWithTag("scale-battery-low").assertDoesNotExist()
    }

    @Test
    fun espressoOpensTheDoseStepAndBackCloses() {
        val idle = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        compose.setContent { AppTheme { App(factory(idle), idle, onboardingDone = true, actions, "1.0-test") } }
        compose.waitUntilAtLeastOneExists(hasContentDescription(text(R.string.scale_connected)), 5_000)

        compose.onNodeWithText(text(R.string.mode_espresso)).performClick()
        compose.onNodeWithText(text(R.string.ratio_caption)).assertExists()
        compose.onNodeWithText(text(R.string.next)).performClick()
        compose.onNodeWithTag("weigh-step-next").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-rdt"), 5_000)
        compose.onNodeWithTag("prep-next").assertIsEnabled()
        compose.onNodeWithContentDescription(text(R.string.close_brew)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_home)), 5_000)
    }

    @Test
    fun systemBackReturnsFromBrewToTheTabs() {
        val idle = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        compose.setContent { AppTheme { App(factory(idle), idle, onboardingDone = true, actions, "1.0-test") } }
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.mode_espresso)), 5_000)
        compose.onNodeWithText(text(R.string.mode_espresso)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.ratio_caption)), 5_000)

        androidx.test.espresso.Espresso.pressBack()

        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_home)), 5_000)
        compose.onNodeWithText(text(R.string.ratio_caption)).assertDoesNotExist()
    }

    @Test
    fun aPausedEspressoReplayCanAdvanceFromWeighToLive() {
        val replay = ReplayScaleSource(
            scope,
            context.assets.open("sessions/synthetic-espresso.jsonl").bufferedReader().use { it.readLines() },
            startPaused = true,
        )
        compose.setContent { AppTheme { App(factory(replay), replay, onboardingDone = true, actions, "1.0-test") } }

        compose.waitUntilAtLeastOneExists(hasContentDescription(text(R.string.scale_connected)), 5_000)
        compose.onNodeWithText(text(R.string.mode_espresso)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.ratio_caption)), 5_000)
        compose.onNodeWithText(text(R.string.next)).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
        compose.onNodeWithTag("weigh-step-next").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-rdt"), 5_000)
        walkPreparationToReady()
        compose.onNodeWithText(text(R.string.prepare_ready)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.espresso_place_cup)), 5_000)

        assertEquals(null, replay.reading.value)
        replay.resume()
        replay.stop()
    }

    private val brewRow get() = "${text(R.string.no_bag)} · ${text(R.string.mode_espresso)}"

    @Test
    fun aSavedBrewOpensFromTheListAndDeleteRemovesIt() {
        val brew = Brew("b1", BrewMode.ESPRESSO, 1_000, 28_000, 18.0, 36.0, 4_000, 1.3, 2.0, interrupted = false)
        runBlocking { brews.save(brew, listOf(BrewSample(0, 0.0, 0.0), BrewSample(100, 0.4, 4.0))) }
        compose.setContent { AppTheme { App(factory(scale), scale, onboardingDone = true, actions, "1.0-test") } }

        compose.onNode(hasText(text(R.string.tab_brews)) and isSelectable()).performClick()
        compose.waitUntilAtLeastOneExists(hasText(brewRow), 5_000)
        compose.onNodeWithText(text(R.string.local_only), substring = true).assertExists()
        compose.onNodeWithText(brewRow).performClick()

        compose.waitUntilAtLeastOneExists(hasTestTag("brew-detail"), 5_000)
        compose.onNodeWithContentDescription(text(R.string.more_options)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.delete)), 5_000)
        compose.onNodeWithText(text(R.string.delete)).performClick()
        compose.onNodeWithText(text(R.string.delete_brew_title)).assertExists()
        compose.onAllNodesWithText(text(R.string.delete)).onLast().performClick()

        compose.waitUntilAtLeastOneExists(hasText(text(R.string.brews_empty_title)), 5_000)
        assertTrue(runBlocking { brews.get("b1") } == null)
    }

    @Test
    fun aClosedBrewDetailIsClearedAndReopeningShowsFreshState() {
        val brew = Brew("b1", BrewMode.ESPRESSO, 1_000, 28_000, 18.0, 36.0, 4_000, 1.3, 2.0, interrupted = false)
        runBlocking { brews.save(brew, listOf(BrewSample(0, 0.0, 0.0), BrewSample(100, 0.4, 4.0))) }
        val idle = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        compose.setContent { AppTheme { App(factory(idle), idle, onboardingDone = true, actions, "1.0-test") } }

        compose.onNode(hasText(text(R.string.tab_brews)) and isSelectable()).performClick()
        compose.waitUntilAtLeastOneExists(hasText(brewRow), 5_000)
        compose.onNodeWithText(brewRow).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.edit_notes)), 5_000)
        compose.onNodeWithText(text(R.string.edit_notes)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.save)), 5_000)
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()

        compose.waitForIdle()
        compose.onNodeWithText(brewRow).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.edit_notes)), 5_000)
        compose.onNodeWithText(text(R.string.save)).assertDoesNotExist()
    }

    @Test
    fun aBrewOpenedFromACoffeeBagComesBackToTheSameBag() {
        runBlocking {
            coffeeBags.save(CoffeeBag(id = "bag1", name = "Ethiopia", weightGrams = 250.0, createdAt = 0))
            brews.save(
                Brew("b1", BrewMode.ESPRESSO, 1_000, 28_000, 18.0, 36.0, 4_000, 1.3, 2.0, interrupted = false, bagId = "bag1"),
                emptyList(),
            )
        }
        val idle = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        compose.setContent { AppTheme { App(factory(idle), idle, onboardingDone = true, actions, "1.0-test") } }

        compose.onNode(hasText(text(R.string.tab_coffees)) and isSelectable()).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Ethiopia"), 5_000)
        compose.onNodeWithText("Ethiopia").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("coffee-detail"), 5_000)
        compose.onNode(hasText(text(R.string.mode_espresso), substring = true) and hasClickAction()).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.edit_notes)), 5_000)
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.onNodeWithTag("coffee-detail").assertExists()

        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.onNode(hasText(text(R.string.tab_coffees)) and isSelectable() and isSelected()).assertExists()
    }

    @Test
    fun aStateRestorationKeepsTheRunningBrewAndItsViewModel() {
        val scale = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val parentOwner = checkNotNull(LocalViewModelStoreOwner.current)
            val entryStores = remember(parentOwner) { ViewModelStoreProvider(parentOwner, "navigation-entries") }
            AppTheme {
                App(factory(scale, clock = { scale.nowMs }), scale, onboardingDone = true, actions, "1.0-test", entryStoreProvider = entryStores)
            }
        }

        readyEspresso()
        runEspressoToTheFirstDrops(scale)
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        compose.onNodeWithText(text(R.string.stop)).assertExists()

        scale.play { pour(36.0, 36.5, 0.5) }
        compose.onNodeWithText(text(R.string.stop)).assertExists()
    }

    @Test
    fun aStateRestorationKeepsAMultiEntryStackAndItsDetailViewModel() {
        runBlocking {
            coffeeBags.save(CoffeeBag(id = "bag1", name = "Ethiopia", weightGrams = 250.0, createdAt = 0))
            brews.save(
                Brew("b1", BrewMode.ESPRESSO, 1_000, 28_000, 18.0, 36.0, 4_000, 1.3, 2.0, interrupted = false, bagId = "bag1"),
                listOf(BrewSample(0, 0.0, 0.0), BrewSample(100, 0.4, 4.0)),
            )
        }
        val idle = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val parentOwner = checkNotNull(LocalViewModelStoreOwner.current)
            val entryStores = remember(parentOwner) { ViewModelStoreProvider(parentOwner, "navigation-entries") }
            AppTheme {
                App(factory(idle), idle, onboardingDone = true, actions, "1.0-test", entryStoreProvider = entryStores)
            }
        }

        compose.onNodeWithText(text(R.string.tab_coffees)).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Ethiopia"), 5_000)
        compose.onNodeWithText("Ethiopia").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("coffee-detail"), 5_000)
        val dose = "${Format.grams(18.0, context.resources.configuration.locales[0])} ${text(R.string.unit_grams)}"
        compose.onNodeWithText(dose, substring = true).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.edit_notes)), 5_000)
        compose.onNodeWithText(text(R.string.edit_notes)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.save)), 5_000)

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        compose.onNodeWithText(text(R.string.save)).assertExists()
        androidx.test.espresso.Espresso.pressBack()
        compose.waitUntilAtLeastOneExists(hasTestTag("coffee-detail"), 5_000)
        androidx.test.espresso.Espresso.pressBack()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText(text(R.string.tab_coffees)) and isSelectable() and isSelected()).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun aRecipeEditorSurvivesStateRestorationWithItsTypedKey() {
        val idle = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val parentOwner = checkNotNull(LocalViewModelStoreOwner.current)
            val entryStores = remember(parentOwner) { ViewModelStoreProvider(parentOwner, "navigation-entries") }
            AppTheme {
                App(factory(idle), idle, onboardingDone = true, actions, "1.0-test", entryStoreProvider = entryStores)
            }
        }

        compose.onNodeWithText(text(R.string.tab_recipes)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.no_recipes_title)), 5_000)
        compose.onNodeWithText(text(R.string.mode_espresso)).performClick()
        compose.onNodeWithContentDescription(text(R.string.new_recipe)).performClick()
        compose.onNode(hasSetTextAction() and hasContentDescription(text(R.string.recipe_name))).assertExists()

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        compose.onNode(hasSetTextAction() and hasContentDescription(text(R.string.recipe_name))).assertExists()
        compose.onNodeWithText(text(R.string.no_recipes_title)).assertDoesNotExist()
    }

    @Test
    fun anEspressoShortcutOpensTheDoseAndIsConsumedOnce() {
        val idle = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        val shortcut = mutableStateOf<LauncherShortcut?>(LauncherShortcut.ESPRESSO)
        var consumed = 0
        showApp(idle, { shortcut.value }, onConsumed = { consumed++; shortcut.value = null })

        compose.waitUntilAtLeastOneExists(hasText(text(R.string.ratio_caption)), 5_000)
        compose.onNodeWithText(text(R.string.next)).assertExists()
        assertEquals(1, consumed)

        compose.onNodeWithContentDescription(text(R.string.close_brew)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_home)), 5_000)
        compose.onNodeWithText(text(R.string.ratio_caption)).assertDoesNotExist()
    }

    @Test
    fun aSuggestedModeShortcutDuringARunningBrewKeepsItAndItsReadings() {
        val scale = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        val shortcut = mutableStateOf<LauncherShortcut?>(null)
        showApp(scale, { shortcut.value }, viewModels = { factory(scale, clock = { scale.nowMs }) }, onConsumed = { shortcut.value = null })
        readyEspresso()
        runEspressoToTheFirstDrops(scale)

        shortcut.value = LauncherShortcut.FILTER
        compose.waitForIdle()

        compose.onNodeWithText(text(R.string.tab_brews)).assertDoesNotExist()
        compose.onNodeWithContentDescription(text(R.string.close_brew)).performClick()
        compose.onNodeWithText(text(R.string.stop_brew_title)).assertExists()
        compose.onNodeWithText(text(R.string.keep_brewing)).performClick()

        scale.play { hold(36.0, 6.0) }
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.brew_saved)), 5_000)
        compose.onNode(hasText(text(R.string.done)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_brews)), 5_000)
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.tab_brews)).performClick()
        compose.waitUntilDoesNotExist(hasText(text(R.string.brews_empty_title)), 5_000)
    }

    @Test
    fun aShortcutForAnotherModeEndsTheDoseAndBrewsLeavesOneThatHasNotStarted() {
        val scale = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        val shortcut = mutableStateOf<LauncherShortcut?>(null)
        showApp(scale, { shortcut.value }, viewModels = { factory(scale, clock = { scale.nowMs }) }, onConsumed = { shortcut.value = null })
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.mode_espresso)), 5_000)
        compose.onNodeWithText(text(R.string.mode_espresso)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.ratio_caption)), 5_000)

        shortcut.value = LauncherShortcut.FILTER
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.mode_filter)), 5_000)
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.ratio_caption)).assertExists()

        shortcut.value = LauncherShortcut.BREWS
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.brews_empty_title)), 5_000)
        compose.waitForIdle()
        compose.onNode(hasText(text(R.string.tab_brews)) and isSelectable()).assertIsSelected()
    }

    @Test
    fun aRecipeCreatedInTheRecipesTabIsPickedForTheNextBrew() {
        val idle = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        compose.setContent { AppTheme { App(factory(idle), idle, onboardingDone = true, actions, "1.0-test") } }

        compose.onNodeWithText(text(R.string.tab_recipes)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.no_recipes_title)), 5_000)
        compose.onNodeWithText(text(R.string.mode_espresso)).performClick()
        compose.onNodeWithContentDescription(text(R.string.new_recipe)).performClick()
        compose.onNodeWithText(text(R.string.recipe_save)).performClick()
        compose.onAllNodesWithText(text(R.string.required)).onFirst().assertExists()

        compose.onNode(hasSetTextAction() and hasContentDescription(text(R.string.recipe_name))).performTextReplacement("Morning shot")
        compose.onNode(hasSetTextAction() and hasContentDescription(text(R.string.recipe_dose))).performTextReplacement("18")
        compose.onNode(hasSetTextAction() and hasContentDescription(text(R.string.recipe_ratio))).performTextReplacement("2,4")
        compose.onNodeWithText(text(R.string.recipe_save)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_home)), 5_000)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Morning shot", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Morning shot", useUnmergedTree = true).assertExists()

        compose.onNodeWithText(text(R.string.tab_home)).performClick()
        compose.onNodeWithText(text(R.string.mode_espresso)).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Morning shot"), 5_000)
        compose.onNode(hasText("Morning shot") and isSelectable()).assertIsSelected()
        compose.onNodeWithText("${Format.grams(18.0, context.resources.configuration.locales[0])} ${text(R.string.unit_grams)}").assertExists()
    }

    private fun walkPreparationToReady() {
        while (compose.onAllNodes(hasTestTag("prep-next")).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("prep-next").performClick()
            compose.waitForIdle()
        }
    }
}

@Category(RobolectricTest::class)

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class AppScreenTitlesEnTest : AppScreensTest()
