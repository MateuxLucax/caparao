package dev.mateux.caparao.ui.screens

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.viewmodel.ViewModelStoreProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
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
import dev.mateux.caparao.ui.brew.BrewViewModel
import dev.mateux.caparao.ui.brews.BrewDetailViewModel
import dev.mateux.caparao.ui.brews.BrewRatingViewModel
import dev.mateux.caparao.ui.brews.BrewSuggestionViewModel
import dev.mateux.caparao.ui.brews.BrewSuggestions
import dev.mateux.caparao.ui.brews.BrewsViewModel
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewSample
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.model.ScaleReading
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.performScrollTo
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import dev.mateux.caparao.ui.home.HomeViewModel
import dev.mateux.caparao.ui.components.LauncherShortcut
import dev.mateux.caparao.ui.onboarding.OnboardingViewModel
import dev.mateux.caparao.ui.recipes.RecipeEditorViewModel
import dev.mateux.caparao.ui.coffees.CoffeeAdjustmentViewModel
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.ui.coffees.CoffeeBagDetailViewModel
import dev.mateux.caparao.ui.coffees.CoffeeBagsViewModel
import dev.mateux.caparao.ui.coffees.CoffeeEditorViewModel
import dev.mateux.caparao.ui.recipes.RecipesViewModel
import dev.mateux.caparao.ui.settings.ScaleStatusViewModel
import dev.mateux.caparao.ui.server.ServerViewModel
import dev.mateux.caparao.ui.settings.CaptureViewModel
import dev.mateux.caparao.ui.settings.SettingsViewModel
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.AppTheme
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The app on the JVM (Robolectric) with a recorded session standing in for the scale: onboarding, then the tabs. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
// A phone-sized screen: Robolectric's default (320x470 px) leaves the guide's buttons off screen.
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
abstract class AppScreensTest {
    /** Outermost, so the database closes after the activity and its ViewModels are gone (#581). */
    @get:Rule(order = 0)
    val database = ScreenDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = MainScope()
    private val actions = AppActions(requestBluetoothPermissions = { true }, bluetoothPermissionGranted = { true }, enableBluetooth = {}, openAppSettings = {}, requestLocalNetwork = { true })

    /** The press-ramp recording from the moment there is weight on the scale. */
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

    /** Whether the fake resolver treats the server as local, and an optional gate for the checking state. */
    private var localServer = false
    private var localServerGate: CompletableDeferred<Unit>? = null
    private val checked = mutableListOf<Pair<String, String>>()
    private val diagnostics = CaptureWriter(context.cacheDir.resolve("app-screen-tests-${System.nanoTime()}"), scope)

    /** The brew screen's clock, moved by [pour] and [hold] so a whole shot runs without waiting in real time. */
    private var now = 0L

    private fun factory(
        scale: ScaleSource,
        clock: () -> Long = SystemClock::elapsedRealtime,
        onboardingDone: () -> Unit = {},
    ): AppViewModels {
        // These Compose tests host App directly, so mirror MainActivity.onResume().
        scale.start()
        return AppViewModels(
            factory = viewModelFactory {
                initializer { HomeViewModel(scale) }
                initializer { OnboardingViewModel(scale, onboardingDone) }
                initializer { ScaleStatusViewModel(scale) }
                initializer { SettingsViewModel(settings.guide, settings.ratingReminder, settings.analytics, settings.brew) }
                initializer { CaptureViewModel(diagnostics, settings.diagnostics, available = true) }
                initializer { RecipesViewModel(recipes) }
                initializer { CoffeeBagsViewModel(coffeeBags, adjustments = BagRecipeAdjustmentRepository(db.bagRecipeAdjustments())) }
                initializer { BrewsViewModel(brews, coffeeBags.bags, settings.sync.syncStatus) {} }
                // No server is reached: Test connection fails, saving enqueues nothing.
                initializer {
                    ServerViewModel(
                        settings.server,
                        settings.sync,
                        { url, token -> checked += url to token; error("no server in tests") },
                        {}, {},
                        localNetwork = { localServerGate?.await(); localServer },
                    )
                }
            },
            brew = { mode -> BrewViewModel(mode, scale, brews, settings.brew, settings.guide, settings.ratingReminder, recipes, coffeeBags, BagRecipeAdjustmentRepository(db.bagRecipeAdjustments()), clock = clock) },
            brewDetail = { id -> BrewDetailViewModel(id, brews) },
            brewRating = { id -> BrewRatingViewModel(id, brews, coffeeBags) },
            brewSuggestion = { id -> BrewSuggestionViewModel(id, brews, coffeeBags, BrewSuggestions(recipes, BagRecipeAdjustmentRepository(db.bagRecipeAdjustments())), BagRecipeAdjustmentRepository(db.bagRecipeAdjustments())) },
            coffeeBag = { id -> CoffeeBagDetailViewModel(id, coffeeBags, brews, recipes, BagRecipeAdjustmentRepository(db.bagRecipeAdjustments())) },
            coffeeEditor = { state, form -> CoffeeEditorViewModel(state, form) },
            coffeeAdjustment = { target -> CoffeeAdjustmentViewModel(target, coffeeBags, recipes, BagRecipeAdjustmentRepository(db.bagRecipeAdjustments())) },
            recipeEditor = { target -> RecipeEditorViewModel(target, recipes) },
        )
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    /** [seconds] of readings at 10 Hz moving from [from] to [to] grams; the brew clock moves with them. */
    private fun pour(scale: FakeScaleSource, from: Double, to: Double, seconds: Double) {
        val steps = (seconds * 10).toInt()
        repeat(steps) { i ->
            now += 100
            val weight = Math.round((from + (to - from) * (i + 1) / steps) * 10) / 10.0
            scale.send(ScaleReading(weight, 0.0, 0, overload = false))
        }
        compose.waitForIdle()
    }

    private fun hold(scale: FakeScaleSource, weight: Double, seconds: Double) = pour(scale, weight, weight, seconds)

    /** The cup, the tare, the first drops: an espresso running with [scale] driven by hand. */
    private fun runEspressoToTheFirstDrops(scale: FakeScaleSource) {
        pour(scale, 0.0, 150.0, 0.5) // the cup goes on
        hold(scale, 150.0, 1.5) // it settles, the app tares
        hold(scale, 0.0, 1.0) // the scale zeroed
        hold(scale, 0.0, 3.0) // pump on, no drops yet
        pour(scale, 0.0, 36.0, 5.0)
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
    fun tabTitlesMatchNavigationLabels() {
        compose.setContent { AppTheme { App(factory(scale), scale, onboardingDone = true, actions, "1.0-test") } }
        compose.waitUntilAtLeastOneExists(hasContentDescription(text(R.string.scale_connected)), 5_000)
        compose.onNodeWithText(text(R.string.app_name), useUnmergedTree = true)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))

        listOf(R.string.tab_recipes, R.string.tab_coffees, R.string.tab_brews).forEach { title ->
            val label = text(title)
            compose.onNodeWithText(label).performClick()
            compose.onAllNodesWithText(label, useUnmergedTree = true).assertCountEquals(2)
            compose.onAllNodesWithText(label, useUnmergedTree = true).onFirst()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        }
    }

    @Test
    fun diagnosticsCaptureIsOptInAndRetainsFailedUploads() {
        settings.diagnostics.remoteDiagnostics = true
        val idle = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        compose.setContent { AppTheme { App(factory(idle), idle, onboardingDone = true, actions, "1.0-test") } }
        compose.waitUntilAtLeastOneExists(hasContentDescription(text(R.string.scale_connected)), 5_000)
        compose.onNodeWithContentDescription(text(R.string.tab_settings)).performClick()
        compose.onNodeWithText(text(R.string.section_diagnostics)).performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithText(text(R.string.capture_start)).performScrollTo().assertExists().assertIsEnabled().performClick()
        compose.waitUntil(5_000) { diagnostics.state.value is dev.mateux.caparao.data.diagnostics.CaptureWriterState.Recording }
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.capture_running)), 5_000)

        compose.onNodeWithText(text(R.string.capture_stop)).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.capture_pending)), 5_000)
        compose.onNodeWithText(text(R.string.capture_start)).assertExists()
    }

    @Test
    fun espressoOpensTheDoseStepAndBackCloses() {
        // A connected scale that sends nothing: the replay would brew and save before Close on the JVM's fast clock.
        val idle = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        compose.setContent { AppTheme { App(factory(idle), idle, onboardingDone = true, actions, "1.0-test") } }
        compose.waitUntilAtLeastOneExists(hasContentDescription(text(R.string.scale_connected)), 5_000)

        compose.onNodeWithText(text(R.string.mode_espresso)).performClick()
        compose.onNodeWithText(text(R.string.ratio_caption)).assertExists()
        compose.onNodeWithText(text(R.string.next)).performClick()
        // Weigh the beans: the scale shows nothing yet, so Next keeps the planned dose.
        compose.onNodeWithTag("weigh-step-next").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-rdt"), 5_000)
        compose.onNodeWithTag("prep-next").assertIsEnabled()
        // Closed before the cup went on: nothing started, so straight back home without a summary.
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

    /** The first line of an espresso brew without a bag or a recipe on the Brews tab. */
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

        compose.waitUntilAtLeastOneExists(hasText(text(R.string.delete)), 5_000)
        compose.onNodeWithText(text(R.string.delete)).performClick()
        compose.onNodeWithText(text(R.string.delete_brew_title)).assertExists()
        // The dialog's Delete, after the top bar's.
        compose.onAllNodesWithText(text(R.string.delete)).onLast().performClick()

        // Back on the Brews tab it was opened from, now empty.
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
        // Edit the notes, then leave: the ViewModel must not outlive the screen with the form still open.
        compose.onNodeWithText(text(R.string.edit_notes)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.save)), 5_000)
        compose.onNodeWithContentDescription(text(R.string.close)).performClick()

        // Opened again: a fresh entry ViewModel, so the notes form is closed.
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
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.coffee_mark_finished)), 5_000)
        // A brew over the bag: the bag waits behind it and keeps its ViewModel.
        compose.onNode(hasText(text(R.string.mode_espresso), substring = true) and hasClickAction()).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.edit_notes)), 5_000)
        compose.onNodeWithContentDescription(text(R.string.close)).performClick()
        compose.onNodeWithText(text(R.string.coffee_mark_finished)).assertExists()

        compose.onNodeWithContentDescription(text(R.string.close)).performClick()
        compose.onNode(hasText(text(R.string.tab_coffees)) and isSelectable() and isSelected()).assertExists()
    }

    /**
     * A rotation disposes and rebuilds the content while the activity keeps its ViewModels; the restoration tester does
     * the same, so a brew in progress must come back on the same ViewModel, still listening to the scale.
     */
    @Test
    fun aStateRestorationKeepsTheRunningBrewAndItsViewModel() {
        val scale = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val parentOwner = checkNotNull(LocalViewModelStoreOwner.current)
            val entryStores = remember(parentOwner) { ViewModelStoreProvider(parentOwner, "navigation-entries") }
            AppTheme {
                App(factory(scale, clock = { now }), scale, onboardingDone = true, actions, "1.0-test", entryStoreProvider = entryStores)
            }
        }

        compose.waitUntilAtLeastOneExists(hasText(text(R.string.mode_espresso)), 5_000)
        compose.onNodeWithText(text(R.string.mode_espresso)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.ratio_caption)), 5_000)
        compose.onNodeWithText(text(R.string.next)).performClick()
        compose.onNodeWithText(text(R.string.next)).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-rdt"), 5_000)
        walkPreparationToReady()
        compose.onNodeWithText(text(R.string.prepare_ready)).performClick()
        runEspressoToTheFirstDrops(scale)
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        // Still brewing on the same ViewModel, not a fresh dose step.
        compose.onNodeWithText(text(R.string.stop)).assertExists()

        // Still listening: a reading after the restore reaches the detector.
        pour(scale, 36.0, 36.5, 0.5)
        compose.onNodeWithText(text(R.string.stop)).assertExists()
    }

    /**
     * Rotation and process death restore the whole typed stack: a coffee bag with a saved brew's detail on top keeps
     * both entries and the detail's ViewModel state, and back walks the stack one entry at a time (#352).
     */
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
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.coffee_mark_finished)), 5_000)
        val dose = "${Format.grams(18.0, context.resources.configuration.locales[0])} ${text(R.string.unit_grams)}"
        compose.onNodeWithText(dose, substring = true).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.edit_notes)), 5_000)
        // Leave the notes form open: it lives in the detail's entry ViewModel, so only a retained store restores it.
        compose.onNodeWithText(text(R.string.edit_notes)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.save)), 5_000)

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        compose.onNodeWithText(text(R.string.save)).assertExists()
        // Back pops only the detail, revealing the bag it was opened from, then the tabs.
        androidx.test.espresso.Espresso.pressBack()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.coffee_mark_finished)), 5_000)
        androidx.test.espresso.Espresso.pressBack()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText(text(R.string.tab_coffees)) and isSelectable() and isSelected()).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** The riskiest typed key survives restore: [RecipeEditorViewModel.Target] is a nested sealed type (#352). */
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
        compose.onNode(hasSetTextAction() and hasText(text(R.string.recipe_name))).assertExists()

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        // Still the new-espresso editor, not the recipe list.
        compose.onNode(hasSetTextAction() and hasText(text(R.string.recipe_name))).assertExists()
        compose.onNodeWithText(text(R.string.no_recipes_title)).assertDoesNotExist()
    }

    @Test
    fun settingsRefusesPublicHttpAndSavesALocalServer() {
        compose.setContent { AppTheme { App(factory(scale), scale, onboardingDone = true, actions, "1.0-test") } }
        compose.onNodeWithContentDescription(text(R.string.tab_settings)).performClick()
        compose.onNodeWithText(text(R.string.section_server)).performClick()

        compose.onNode(hasSetTextAction() and hasText(text(R.string.server_url))).performScrollTo().performTextReplacement("http://coffee.example.com")
        compose.onNode(hasSetTextAction() and hasText(text(R.string.server_token))).performScrollTo().performTextReplacement("dev-token")
        compose.onNodeWithText(text(R.string.save)).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.url_http_not_local)), 5_000)
        compose.onNodeWithText(text(R.string.save)).assertIsNotEnabled()
        compose.onNodeWithText(text(R.string.test_connection)).performClick()
        compose.waitForIdle()
        assertTrue(checked.isEmpty())
        assertFalse(settings.server.serverConfigured)

        // A local name saves, with no warning.
        localServer = true
        compose.onNode(hasSetTextAction() and hasText(text(R.string.server_url))).performScrollTo().performTextReplacement("http://nas:8080")
        compose.onNodeWithText(text(R.string.url_http_not_local)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.save)).performScrollTo().performClick()
        compose.waitUntil(5_000) { settings.server.serverConfigured }
        assertEquals("http://nas:8080", settings.server.serverUrl)
    }

    @Test
    fun anEspressoShortcutOpensTheDoseAndIsConsumedOnce() {
        val idle = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        val shortcut = mutableStateOf<LauncherShortcut?>(LauncherShortcut.ESPRESSO)
        var consumed = 0
        compose.setContent {
            AppTheme {
                App(
                    factory(idle), idle, onboardingDone = true, actions, "1.0-test",
                    shortcut = shortcut.value,
                    onShortcutConsumed = { consumed++; shortcut.value = null },
                )
            }
        }

        // The dose step of a free brew, before anything is weighed or started.
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.ratio_caption)), 5_000)
        compose.onNodeWithText(text(R.string.next)).assertExists()
        assertEquals(1, consumed)

        // Closed: back on the tabs, and the consumed shortcut does not open the brew again.
        compose.onNodeWithContentDescription(text(R.string.close_brew)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_home)), 5_000)
        compose.onNodeWithText(text(R.string.ratio_caption)).assertDoesNotExist()
    }

    @Test
    fun aFilterShortcutWaitsForOnboardingAndThenOpensItsDose() {
        var done = false
        compose.setContent {
            AppTheme {
                App(
                    factory(scale) { done = true }, scale, onboardingDone = false, actions, "1.0-test",
                    shortcut = LauncherShortcut.FILTER,
                    onShortcutConsumed = {},
                )
            }
        }

        compose.onNodeWithText(text(R.string.welcome_title)).assertExists()
        compose.onNodeWithText(text(R.string.get_started)).performClick()
        compose.onNodeWithText(text(R.string.permissions_title)).assertExists()
        compose.onNodeWithText(text(R.string.allow_bluetooth)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.scale_connected)), 5_000)
        compose.onNodeWithText(text(R.string.next)).performClick()
        compose.onNodeWithText(text(R.string.server_title)).assertExists()
        compose.onNodeWithText(text(R.string.skip)).performClick()

        assertTrue(done)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.ratio_caption)), 5_000)
        compose.onNodeWithText(text(R.string.mode_filter)).assertExists()
    }

    @Test
    fun aFrenchPressShortcutOpensItsPreselectedRecipeAtTheDoseStep() {
        runBlocking { recipes.save(dev.mateux.caparao.data.local.BuiltInRecipes.frenchPress(0)) }
        val idle = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        val shortcut = mutableStateOf<LauncherShortcut?>(LauncherShortcut.FRENCH_PRESS)
        var consumed = 0
        compose.setContent {
            AppTheme {
                App(
                    factory(idle), idle, onboardingDone = true, actions, "1.0-test",
                    shortcut = shortcut.value,
                    onShortcutConsumed = { consumed++; shortcut.value = null },
                )
            }
        }

        // Room emits the recipe list before the view model applies its preselected recipe.
        val selectedFrenchPressRecipe = hasText("French press") and isSelectable() and isSelected()
        compose.waitUntilAtLeastOneExists(selectedFrenchPressRecipe, 5_000)
        compose.onNode(selectedFrenchPressRecipe).assertIsSelected()
        compose.onNodeWithText(text(R.string.next)).assertExists()
        assertEquals(1, consumed)
    }

    @Test
    fun aBrewsShortcutOpensTheSavedBrewsTab() {
        val shortcut = mutableStateOf<LauncherShortcut?>(LauncherShortcut.BREWS)
        compose.setContent {
            AppTheme {
                App(
                    factory(scale), scale, onboardingDone = true, actions, "1.0-test",
                    shortcut = shortcut.value,
                    onShortcutConsumed = { shortcut.value = null },
                )
            }
        }

        compose.waitUntilAtLeastOneExists(hasText(text(R.string.brews_empty_title)), 5_000)
        compose.onNode(hasText(text(R.string.tab_brews)) and isSelectable()).assertIsSelected()
    }

    @Test
    fun aHomeShortcutOpensTheHomeTabFromAnotherTab() {
        val shortcut = mutableStateOf<LauncherShortcut?>(null)
        var consumed = 0
        compose.setContent {
            AppTheme {
                App(
                    factory(scale), scale, onboardingDone = true, actions, "1.0-test",
                    shortcut = shortcut.value,
                    onShortcutConsumed = { consumed++; shortcut.value = null },
                )
            }
        }
        compose.onNode(hasText(text(R.string.tab_brews)) and isSelectable()).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.brews_empty_title)), 5_000)

        shortcut.value = LauncherShortcut.WIDGET_HOME
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.mode_espresso)), 5_000)
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.tab_home)).assertIsSelected()
        assertEquals(1, consumed)
    }

    @Test
    fun aSuggestedModeShortcutDuringARunningBrewKeepsItAndItsReadings() {
        val scale = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        val shortcut = mutableStateOf<LauncherShortcut?>(null)
        compose.setContent {
            AppTheme {
                App(
                    factory(scale, clock = { now }), scale, onboardingDone = true, actions, "1.0-test",
                    shortcut = shortcut.value,
                    onShortcutConsumed = { shortcut.value = null },
                )
            }
        }
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.mode_espresso)), 5_000)
        compose.onNodeWithText(text(R.string.mode_espresso)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.ratio_caption)), 5_000)
        compose.onNodeWithText(text(R.string.next)).performClick()
        compose.onNodeWithText(text(R.string.next)).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-rdt"), 5_000)
        walkPreparationToReady()
        compose.onNodeWithText(text(R.string.prepare_ready)).performClick()
        runEspressoToTheFirstDrops(scale)

        // The widget suggests Filter after this Espresso, but a running brew is never interrupted.
        shortcut.value = LauncherShortcut.FILTER
        compose.waitForIdle()

        compose.onNodeWithText(text(R.string.tab_brews)).assertDoesNotExist()
        // The X keeps the stop dialog; Back in Live asks to restart instead (#287).
        compose.onNodeWithContentDescription(text(R.string.close_brew)).performClick()
        compose.onNodeWithText(text(R.string.stop_brew_title)).assertExists()
        compose.onNodeWithText(text(R.string.keep_brewing)).performClick()

        // The readings after the shortcut still reach the detector: the shot is saved and listed.
        hold(scale, 36.0, 6.0)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.brew_saved)), 5_000)
        // The curve on the Done screen pushes Done below the fold.
        // By action, not touch: the saved summary can still shift while the flow transition settles.
        compose.onNode(hasText(text(R.string.done)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_brews)), 5_000)
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.tab_brews)).performClick()
        compose.waitUntilDoesNotExist(hasText(text(R.string.brews_empty_title)), 5_000)
    }

    /** A shot's Done screen with animations on: the numbers count up to their saved values and the curve is drawn (#198). */
    @Test
    fun theDoneScreenCountsTheShotUpAndDrawsItsCurve() {
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        try {
            val scale = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
            compose.setContent { AppTheme { App(factory(scale, clock = { now }), scale, onboardingDone = true, actions, "1.0-test") } }
            compose.waitUntilAtLeastOneExists(hasText(text(R.string.mode_espresso)), 5_000)
            compose.onNodeWithText(text(R.string.mode_espresso)).performClick()
            compose.waitUntilAtLeastOneExists(hasText(text(R.string.ratio_caption)), 5_000)
            compose.onNodeWithText(text(R.string.next)).performClick()
            compose.onNodeWithText(text(R.string.next)).performClick()
            compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-rdt"), 5_000)
            walkPreparationToReady()
        compose.onNodeWithText(text(R.string.prepare_ready)).performClick()
            runEspressoToTheFirstDrops(scale)
            hold(scale, 36.0, 6.0)
            compose.waitUntilAtLeastOneExists(hasText(text(R.string.brew_saved)), 5_000)
            val yieldText = "${Format.grams(36.0, context.resources.configuration.locales[0])} ${text(R.string.unit_grams)}"
            compose.waitUntilAtLeastOneExists(hasText(yieldText), 5_000)
            compose.waitForIdle()
            compose.onNodeWithText(yieldText).assertExists()
            compose.onNodeWithTag("brew-curve").performScrollTo().assertExists()
        } finally {
            Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }
    }

    @Test
    fun aShortcutForTheOpenModeKeepsTheWeighStepAndTheScaleListener() {
        val scale = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        val shortcut = mutableStateOf<LauncherShortcut?>(null)
        compose.setContent {
            AppTheme {
                App(
                    factory(scale, clock = { now }), scale, onboardingDone = true, actions, "1.0-test",
                    shortcut = shortcut.value,
                    onShortcutConsumed = { shortcut.value = null },
                )
            }
        }
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.mode_espresso)), 5_000)
        compose.onNodeWithText(text(R.string.mode_espresso)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.ratio_caption)), 5_000)
        compose.onNodeWithText(text(R.string.next)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.weigh_beans_title)), 5_000)

        shortcut.value = LauncherShortcut.ESPRESSO
        compose.waitForIdle()

        // Same screen and state, not reset to the dose.
        compose.onNodeWithText(text(R.string.weigh_beans_title)).assertExists()
        compose.onNodeWithText(text(R.string.ratio_caption)).assertDoesNotExist()

        // The same ViewModel still listens: the rest of the flow runs to the first drops.
        compose.onNodeWithText(text(R.string.next)).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-rdt"), 5_000)
        walkPreparationToReady()
        compose.onNodeWithText(text(R.string.prepare_ready)).performClick()
        runEspressoToTheFirstDrops(scale)
    }

    @Test
    fun aShortcutForTheOpenModeOnTheDoseKeepsItListening() {
        val scale = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        val shortcut = mutableStateOf<LauncherShortcut?>(null)
        compose.setContent {
            AppTheme {
                App(
                    factory(scale, clock = { now }), scale, onboardingDone = true, actions, "1.0-test",
                    shortcut = shortcut.value,
                    onShortcutConsumed = { shortcut.value = null },
                )
            }
        }
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.mode_espresso)), 5_000)
        compose.onNodeWithText(text(R.string.mode_espresso)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.ratio_caption)), 5_000)

        shortcut.value = LauncherShortcut.ESPRESSO
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.ratio_caption)).assertExists()

        // The ViewModel was not ended: the shot still runs from the dose to the first drops.
        compose.onNodeWithText(text(R.string.next)).performClick()
        compose.onNodeWithText(text(R.string.next)).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-rdt"), 5_000)
        walkPreparationToReady()
        compose.onNodeWithText(text(R.string.prepare_ready)).performClick()
        runEspressoToTheFirstDrops(scale)
    }

    @Test
    fun aShortcutForAnotherModeEndsTheDoseAndBrewsLeavesOneThatHasNotStarted() {
        val scale = FakeScaleSource().apply { state.value = ScaleState.Connected(battery = null) }
        val shortcut = mutableStateOf<LauncherShortcut?>(null)
        compose.setContent {
            AppTheme {
                App(
                    factory(scale, clock = { now }), scale, onboardingDone = true, actions, "1.0-test",
                    shortcut = shortcut.value,
                    onShortcutConsumed = { shortcut.value = null },
                )
            }
        }
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.mode_espresso)), 5_000)
        compose.onNodeWithText(text(R.string.mode_espresso)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.ratio_caption)), 5_000)

        shortcut.value = LauncherShortcut.FILTER
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.mode_filter)), 5_000)
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.ratio_caption)).assertExists()

        // Nothing had started, so Brews leaves the open Filter dose.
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
        compose.onNodeWithText(text(R.string.save)).performClick()
        compose.onAllNodesWithText(text(R.string.required)).onFirst().assertExists()

        compose.onNode(hasSetTextAction() and hasText(text(R.string.recipe_name))).performTextReplacement("Morning shot")
        compose.onNode(hasSetTextAction() and hasText(text(R.string.recipe_dose))).performTextReplacement("18")
        compose.onNode(hasSetTextAction() and hasText(text(R.string.recipe_ratio))).performTextReplacement("2,4")
        compose.onNodeWithText(text(R.string.save)).performClick()
        // Back on the list, which now shows it.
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

    /** Next through the espresso preparation screens to Ready on the last one (#567); nothing to walk on a checklist. */
    private fun walkPreparationToReady() {
        while (compose.onAllNodes(hasTestTag("prep-next")).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("prep-next").performClick()
            compose.waitForIdle()
        }
    }
}

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class AppScreenTitlesEnTest : AppScreensTest()

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "pt-rBR-w411dp-h891dp-notnight-xxhdpi")
class AppScreenTitlesPtBrTest : AppScreensTest()
