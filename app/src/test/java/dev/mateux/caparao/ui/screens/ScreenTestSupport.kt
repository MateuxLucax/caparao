package dev.mateux.caparao.ui.screens
import android.content.Context
import android.os.Looper
import android.provider.Settings
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.luminance
import dev.mateux.caparao.ui.components.PressArt
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.assertAll
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.room.RoomDatabase
import org.junit.rules.ExternalResource
import java.util.concurrent.Executors
import java.util.concurrent.ThreadPoolExecutor
import kotlin.reflect.KClass
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.BrewWidgetProvider
import dev.mateux.caparao.BuildConfig
import dev.mateux.caparao.R
import dev.mateux.caparao.data.diagnostics.CaptureWriter
import dev.mateux.caparao.data.local.BrewDatabase
import dev.mateux.caparao.data.local.BrewEntity
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.BuiltInRecipes
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.data.local.SeedBuiltInRecipes
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewSample
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.ScaleError
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.model.StepKind
import dev.mateux.caparao.ui.recipes.RecipeEditorViewModel
import dev.mateux.caparao.ui.coffees.CoffeeAdjustmentViewModel
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.ui.coffees.CoffeeBagDetailViewModel
import dev.mateux.caparao.ui.coffees.CoffeeBagsViewModel
import dev.mateux.caparao.ui.coffees.CoffeeEditorViewModel
import dev.mateux.caparao.ui.recipes.RecipesViewModel
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import dev.mateux.caparao.data.local.SettingsStore
import dev.mateux.caparao.ui.App
import dev.mateux.caparao.ui.analytics.AnalyticsViewModel
import dev.mateux.caparao.ui.components.AppActions
import dev.mateux.caparao.ui.Tab
import dev.mateux.caparao.brew.StepState
import dev.mateux.caparao.brew.Pace
import dev.mateux.caparao.brew.BrewPhase
import dev.mateux.caparao.ui.components.BrewNumbers
import dev.mateux.caparao.ui.brew.BrewStep
import dev.mateux.caparao.ui.brew.BrewUiState
import dev.mateux.caparao.ui.brew.BrewViewModel
import dev.mateux.caparao.ui.brew.FlowChart
import dev.mateux.caparao.ui.brew.FlowPoint
import dev.mateux.caparao.ui.brew.GuidedStep
import dev.mateux.caparao.ui.brews.BrewDetailViewModel
import dev.mateux.caparao.ui.brews.BrewRatingViewModel
import dev.mateux.caparao.ui.brews.BrewSuggestionViewModel
import dev.mateux.caparao.ui.brews.BrewSuggestions
import dev.mateux.caparao.ui.brews.BrewsViewModel
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.home.HomeViewModel
import dev.mateux.caparao.ui.onboarding.OnboardingViewModel
import dev.mateux.caparao.ui.settings.ScaleStatusViewModel
import dev.mateux.caparao.ui.server.ServerViewModel
import dev.mateux.caparao.ui.settings.CaptureViewModel
import dev.mateux.caparao.ui.settings.TargetRatioViewModel
import dev.mateux.caparao.ui.theme.AppTheme
import dev.mateux.caparao.ui.theme.AppTypography
import dev.mateux.caparao.ui.theme.RobotoFlex
import dev.mateux.caparao.ui.components.ScaleReadout
import dev.mateux.caparao.ui.components.readableOn
import dev.mateux.caparao.ui.components.ringStroke
import dev.mateux.caparao.brew.ratioBand
import dev.mateux.caparao.brew.RatioBand
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TestName
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger
/**
 * [captureToImage] of what is composed now (#576). On Robolectric, Compose skips the redraw it forces on a device and
 * copies the window's last rendered frame, which can predate the content once an earlier test ran in the same sandbox.
 * Invalidating every view and running the pending frame first gives the capture a fresh frame, as on a device.
 */
internal fun SemanticsNodeInteraction.captureFreshImage(): ImageBitmap {
    fun invalidate(view: View) {
        view.invalidate()
        if (view is ViewGroup) for (i in 0 until view.childCount) invalidate(view.getChildAt(i))
    }
    ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).forEach { invalidate(it.window.decorView) }
    shadowOf(Looper.getMainLooper()).idle()
    return captureToImage()
}

/**
 * A screen test's in-memory database, closed only once nothing can query it any more (#581).
 *
 * Make it the outermost rule. JUnit runs `@After` inside every rule, so a database closed there closes while the
 * compose rule's activity is still alive and its ViewModels still collect Room flows. A query running at that moment
 * fails with "connection pool has been closed", on whichever test is tearing down. By the time this rule closes the
 * database, the compose rule has destroyed the activity and cleared its ViewModels. This rule then clears the
 * ViewModels a test built itself ([keep]) and waits for the queries already running to finish.
 */
class ScreenDatabase(
    configure: RoomDatabase.Builder<BrewDatabase>.() -> RoomDatabase.Builder<BrewDatabase> = { this },
) : ExternalResource() {
    /** Room's query and transaction executor, so teardown can see when the last query has finished. */
    private val queries = Executors.newCachedThreadPool() as ThreadPoolExecutor
    private val viewModels = ViewModelStore()
    private var kept = 0

    val db: BrewDatabase = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), BrewDatabase::class.java)
        .configure()
        .setQueryExecutor(queries)
        .build()

    /** A ViewModel built by the test rather than by a screen, cleared before the database closes. */
    fun <T : ViewModel> keep(type: KClass<T>, create: () -> T): T =
        ViewModelProvider.create(viewModels, viewModelFactory { addInitializer(type) { create() } })["kept-${kept++}", type]

    override fun after() {
        viewModels.clear()
        val main = shadowOf(Looper.getMainLooper())
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (true) {
            main.idle()
            if (queries.activeCount == 0 && main.isIdle) break
            check(System.nanoTime() < deadline) { "Room queries still running 5 s after the test" }
            Thread.sleep(10)
        }
        db.close()
        queries.shutdown()
    }
}

/**
 * The app's screens on the JVM (Robolectric) instead of an emulator: onboarding, every tab, espresso and filter
 * brews, the guided flows and both home-screen widget sizes. The recorded sessions are played frame by frame
 * ([SessionScale]), so every flow is deterministic.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenTestSupport(protected val lang: String, protected val theme: String, protected val compactOnly: Boolean = false) {

    @Test
    fun appTypographyUsesRobotoFlexForEveryStyle() {
        listOf(
            AppTypography.displayLarge, AppTypography.displayMedium, AppTypography.displaySmall,
            AppTypography.headlineLarge, AppTypography.headlineMedium, AppTypography.headlineSmall,
            AppTypography.titleLarge, AppTypography.titleMedium, AppTypography.titleSmall,
            AppTypography.bodyLarge, AppTypography.bodyMedium, AppTypography.bodySmall,
            AppTypography.labelLarge, AppTypography.labelMedium, AppTypography.labelSmall,
            AppTypography.titleLargeEmphasized, AppTypography.titleMediumEmphasized, AppTypography.titleSmallEmphasized,
            AppTypography.labelLargeEmphasized, AppTypography.labelMediumEmphasized, AppTypography.labelSmallEmphasized,
        ).forEach { assertEquals(RobotoFlex, it.fontFamily) }
    }
    /** Outermost, so the database closes after the activity and its ViewModels are gone (#581). */
    @get:Rule(order = 0)
    val database = ScreenDatabase { addCallback(SeedBuiltInRecipes).allowMainThreadQueries() }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @get:Rule(order = 2)
    val testName = TestName()

    protected val context = ApplicationProvider.getApplicationContext<Context>()
    protected var bluetoothGranted = true
    protected var notificationsGranted = true
    protected var notificationPermissionRequestResult = true
    protected var notificationPermissionRequests = 0
    protected var launchRatingBrewId: String? = null
    protected var ratingRequestConsumed = false
    protected val actions = AppActions(
        requestBluetoothPermissions = { bluetoothGranted = true; true },
        bluetoothPermissionGranted = { bluetoothGranted },
        enableBluetooth = {},
        openAppSettings = {},
        requestLocalNetwork = { true },
        requestNotificationsPermission = { notificationPermissionRequests++; notificationsGranted = notificationPermissionRequestResult; notificationsGranted },
        notificationsPermissionGranted = { notificationsGranted },
    )
    protected val db = database.db

    /** A ViewModel the test builds itself instead of a screen, cleared before the database closes (#581). */
    protected inline fun <reified T : ViewModel> keep(noinline create: () -> T): T = database.keep(T::class, create)

    protected val brews = BrewRepository(db.brews())
    protected val recipes = RecipeRepository(db.recipes())
    protected val brewSuggestions = BrewSuggestions(recipes, BagRecipeAdjustmentRepository(db.bagRecipeAdjustments()))
    protected val settings = SettingsStore(context.getSharedPreferences("screen-tests", Context.MODE_PRIVATE))
    protected var diagnosticsAvailable = true
    protected var diagnosticsSendSucceeds = false
    protected val diagnosticsSendAttempts = AtomicInteger()

    /** The server form's fake host check: whether the host is local, gated to inspect the checking state. */
    protected var localServer = false
    protected var localServerGate: CompletableDeferred<Unit>? = null
    protected val serverChecks = mutableListOf<Pair<String, String>>()
    protected val diagnosticScope = MainScope()
    protected val diagnostics = CaptureWriter(
        context.cacheDir.resolve("diagnostic-screen-tests/$lang-$theme-${System.nanoTime()}"),
        diagnosticScope,
        send = { _, _, _ -> diagnosticsSendAttempts.incrementAndGet(); diagnosticsSendSucceeds },
    )
    protected val locale get() = context.resources.configuration.locales[0]

    @Before
    fun setUp() {
        notificationsGranted = true
        notificationPermissionRequestResult = true
        notificationPermissionRequests = 0
        launchRatingBrewId = null
        ratingRequestConsumed = false
        if (compactOnly) assumeTrue("compact screen variant only", testName.methodName in setOf("smallScreenWeigh", "smallScreenHome", "smallScreenPortafilter", "smallScreenFilterPrepare", "smallScreenCoffeeSummary"))
        // The animations' still frames (the full cup, the guide's pictures), as on an emulator with animations off.
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        // Brew dates and times read the same wherever this runs.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun tearDown() {
        runBlocking { diagnostics.stop() }
        diagnosticScope.cancel()
    }

    protected fun text(id: Int) = context.getString(id)

    protected fun text(id: Int, vararg args: Any) = context.getString(id, *args)

    /** The rendered text of a TextView [id] in an applied widget's view tree. */
    protected fun widgetText(root: View, id: Int): String {
        val view = root.findViewById<TextView>(id)
        assertNotNull("missing TextView $id in the applied widget view tree", view)
        return view!!.text.toString()
    }

    /** Asserts the rendered text of a TextView [id], so a blank or missing widget fails. */
    protected fun assertWidgetText(root: View, id: Int, expected: String) {
        assertEquals(expected, widgetText(root, id))
    }

    /** Asserts a view [id]'s visibility in an applied widget's view tree. */
    protected fun assertWidgetVisibility(root: View, id: Int, visibility: Int) {
        val view = root.findViewById<View>(id)
        assertNotNull("missing view $id in the applied widget view tree", view)
        assertEquals(visibility, view!!.visibility)
    }

    /** Waits for [id]'s text; Ready walks the preparation screens first, as it sits on the last one (#567, #569). */
    protected fun waitFor(id: Int) {
        if (id == R.string.prepare_ready) walkPreparation()
        compose.waitUntilAtLeastOneExists(hasText(text(id)), 5_000)
    }

    /** Clicks [id]'s text; Ready walks the preparation screens first, as it sits on the last one (#567, #569). */
    protected fun click(id: Int) {
        if (id == R.string.prepare_ready) walkPreparation()
        if (id == R.string.tab_settings) {
            compose.onNodeWithContentDescription(text(id)).performClick()
        } else compose.onNodeWithText(text(id)).performClick()
    }

    /** Waits for the preparation's first screen, in any mode (#567, #569). */
    protected fun waitForPreparation() = compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-rdt"), 5_000)

    /**
     * Once a preparation is on screen, Next through its screens to the last one, where Ready is (#567, #569).
     */
    protected fun walkPreparation() {
        compose.waitUntil(5_000) {
            listOf(hasTestTag("prep-next"), hasTestTag("prep-ready"), hasText(text(R.string.prepare_ready)))
                .any { compose.onAllNodes(it).fetchSemanticsNodes().isNotEmpty() }
        }
        while (compose.onAllNodes(hasTestTag("prep-next")).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("prep-next").performClick()
            compose.waitForIdle()
        }
    }

    /** A node whose whole text matches [pattern]: the readout's weight (a decimal) and timer (mm:ss). */
    protected fun textMatching(pattern: Regex) =
        SemanticsMatcher("text matching $pattern") { node -> node.config.getOrNull(SemanticsProperties.Text)?.any { pattern.matches(it.text) } == true }

    /** The live readout's weight and timer, which stay on screen through the shot. */
    protected fun assertWeightAndTimerShown() {
        compose.onNode(textMatching(Regex("\\d+[.,]\\d"))).assertIsDisplayed()
        compose.onNode(textMatching(Regex("\\d\\d:\\d\\d"))).assertIsDisplayed()
    }

    protected fun open(
        session: String,
        atMs: Long,
        onboardingDone: Boolean = true,
    ): SessionScale {
        val scale = SessionScale(context.assets.open("sessions/$session.jsonl").bufferedReader().use { it.readLines() })
        val factory = viewModelFactory {
            initializer { HomeViewModel(scale) }
            initializer { OnboardingViewModel(scale) {} }
            initializer { ScaleStatusViewModel(scale) }
            initializer { TargetRatioViewModel(settings) }
            initializer { CaptureViewModel(diagnostics, settings, available = diagnosticsAvailable) }
            initializer { RecipesViewModel(recipes) }
            initializer { AnalyticsViewModel(brews, CoffeeBagRepository(db.coffeeBags()).bags, settings) }
            initializer { CoffeeBagsViewModel(CoffeeBagRepository(db.coffeeBags()), adjustments = BagRecipeAdjustmentRepository(db.bagRecipeAdjustments())) }
            initializer { CoffeeEditorViewModel(SavedStateHandle(), requireNotNull(this[CoffeeEditorViewModel.TARGET])) }
                initializer { CoffeeBagDetailViewModel(requireNotNull(this[CoffeeBagDetailViewModel.BAG_ID]), CoffeeBagRepository(db.coffeeBags()), brews, recipes, BagRecipeAdjustmentRepository(db.bagRecipeAdjustments())) }
            initializer { CoffeeAdjustmentViewModel(requireNotNull(this[CoffeeAdjustmentViewModel.TARGET]), CoffeeBagRepository(db.coffeeBags()), recipes, BagRecipeAdjustmentRepository(db.bagRecipeAdjustments())) }
            initializer { RecipeEditorViewModel(requireNotNull(this[RecipeEditorViewModel.TARGET]), recipes) }
            initializer { BrewsViewModel(brews, CoffeeBagRepository(db.coffeeBags()).bags, settings.syncStatus) {} }
            initializer {
                ServerViewModel(
                    settings,
                    { url, token -> serverChecks += url to token; error("no server in screen tests") },
                    {}, {},
                    localNetwork = { localServerGate?.await(); localServer },
                )
            }
            initializer {
                BrewViewModel(
                    requireNotNull(this[BrewViewModel.MODE]), scale, brews, settings, recipes,
                    clock = { scale.nowMs }, wallClock = { BREWED_AT + scale.nowMs }, coffeeBags = CoffeeBagRepository(db.coffeeBags()),
                    adjustments = BagRecipeAdjustmentRepository(db.bagRecipeAdjustments()),
                )
            }
            initializer { BrewDetailViewModel(requireNotNull(this[BrewDetailViewModel.BREW_ID]), brews) }
            initializer { BrewRatingViewModel(requireNotNull(this[BrewRatingViewModel.BREW_ID]), brews, CoffeeBagRepository(db.coffeeBags()), next = brewSuggestions::afterRating) }
            initializer { BrewSuggestionViewModel(requireNotNull(this[BrewSuggestionViewModel.BREW_ID]), brews, CoffeeBagRepository(db.coffeeBags()), brewSuggestions, BagRecipeAdjustmentRepository(db.bagRecipeAdjustments())) }
        }
        scale.start()
        compose.setContent {
            AppTheme {
                App(
                    factory, scale, onboardingDone, actions, BuildConfig.VERSION_NAME,
                    ratingBrewId = launchRatingBrewId,
                    onRatingConsumed = { ratingRequestConsumed = true; launchRatingBrewId = null },
                )
            }
        }
        play(scale, atMs)
        return scale
    }

    /** Plays [scale] up to [atMs], letting the brew detector see each frame. */
    protected fun play(scale: SessionScale, atMs: Long) = scale.playUntil(atMs) { shadowOf(Looper.getMainLooper()).idle() }

    /** Plays [scale] in 100 ms steps until [id]'s text shows, at most until [untilMs]. */
    protected fun playUntilShown(scale: SessionScale, id: Int, untilMs: Long) {
        while (compose.onAllNodes(hasText(text(id))).fetchSemanticsNodes().isEmpty()) {
            check(scale.nowMs < untilMs) { "\"${text(id)}\" never showed" }
            play(scale, scale.nowMs + 100)
            compose.waitForIdle()
        }
    }

    protected fun openDiagnosticsCard(optedIn: Boolean = true, available: Boolean = true) {
        settings.remoteDiagnostics = optedIn
        diagnosticsAvailable = available
        open("idle-5min", 0)
        click(R.string.tab_settings)
        if (available) compose.onNodeWithText(text(R.string.section_diagnostics)).performScrollTo().performClick()
        compose.waitForIdle()
    }

    protected fun diagnosticsAction(id: Int) {
        compose.onNodeWithText(text(id)).performScrollTo().performClick()
    }

    protected fun openV60Editor() {
        open("press-ramp", 38_300)
        click(R.string.tab_recipes)
        compose.waitUntilAtLeastOneExists(hasText("V60 One and Done"), 5_000)
        compose.onNodeWithText("V60 One and Done").performClick()
        waitFor(R.string.recipe_name)
    }

    /** Back in an untouched recipe editor closes at once (#181, B1). */
    protected fun seedCoffeeBags() {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        runBlocking {
            CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag("bag-1", "Caparaó natural", roastedAt = now - 12 * day, weightGrams = 250.0, createdAt = now, tastingNotes = listOf("Chocolate", "Red fruit")))
            CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag("bag-2", "Mantiqueira", weightGrams = 10.0, createdAt = now - day))
        }
    }

    protected fun coffeeStepBeforeTheBeans(session: String, pickMode: () -> Unit) {
        seedCoffeeBags()
        open(session, 0)
        pickMode()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.milestone_coffee)), 5_000)
        click(R.string.next)
        waitFor(R.string.coffee_step_title)
        compose.onNode(hasText("Caparaó natural") and isSelected()).assertExists()
        compose.onNodeWithText("Chocolate · Red fruit").assertIsDisplayed()
        compose.onNode(hasText("Mantiqueira") and isNotSelected()).assertExists()
        compose.onNodeWithText(text(R.string.coffee_below_dose)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.no_bag)).performClick()
        compose.onNode(hasText(text(R.string.no_bag)) and isSelected()).assertExists()
        compose.onNodeWithText("Mantiqueira").performClick()
        compose.onNode(hasText("Mantiqueira") and isSelected()).assertExists()
        compose.onNode(hasTestTag("coffee-step-next")).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
    }

    protected fun openCoffeeBag(withBrew: Boolean = true) {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        runBlocking {
            CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag("bag-1", "Caparaó natural", roaster = "Torra Alta", roastedAt = now - 12 * day, weightGrams = 250.0, createdAt = now))
        }
        if (withBrew) linkBrew("brew-1", "bag-1", 18.0, rating = 4)
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        compose.waitUntilAtLeastOneExists(hasText("Caparaó natural", substring = true), 5_000)
        compose.onNodeWithText("Caparaó natural", substring = true).performClick()
        val left = if (withBrew) "232" else "250"
        compose.waitUntilAtLeastOneExists(hasText(context.getString(R.string.coffee_left, left, "250")), 5_000)
    }

    /** The last node with [id]: a dialog's button sits above the screen's, which stays in the tree. */
    protected fun clickLast(id: Int) = compose.onAllNodesWithText(text(id)).onLast().performClick()

    /** The Coffees tab's add screen: Save waits for a name and a weight. */
    protected fun linkBrew(id: String, bagId: String, dose: Double, rating: Int? = null, recipeId: String? = null) = runBlocking {
        db.brews().insertWithSamples(
            BrewEntity(
                id = id, mode = "FILTER", startedAt = System.currentTimeMillis(), durationMs = 60_000, doseGrams = dose,
                yieldGrams = 250.0, timeToFirstDropMs = null, flowAvg = 1.0, flowPeak = 2.0, interrupted = false,
                syncedAt = null, coffee = null, rating = rating, bagId = bagId, recipeId = recipeId,
            ),
            emptyList(),
        )
    }

    protected fun serverField(label: Int, value: String) {
        compose.onNode(hasSetTextAction() and hasText(text(label))).performScrollTo().performTextReplacement(value)
    }

    protected fun espressoSummary() {
        val scale = open("synthetic-espresso", 0)
        click(R.string.mode_espresso)
        compose.waitForIdle()
        click(R.string.next)
        compose.waitForIdle()
        click(R.string.next)
        click(R.string.prepare_ready)
        play(scale, 21_000)
        compose.waitForIdle()
        playUntilShown(scale, R.string.brew_saved, 60_000)
        compose.waitForIdle()
    }

    /** The top bar's arrow, which runs the same action as Back. */
    protected fun tapBack() = compose.onNodeWithContentDescription(text(R.string.back)).performClick()

    /** The recipe editor's arrow, which is still labelled Close. */
    protected fun tapEditorClose() = compose.onNodeWithContentDescription(text(R.string.close)).performClick()

    /** The top bar's X, which closes the whole brew from the dose, beans and preparation steps (#185). */
    protected fun tapCloseBrew() = compose.onNodeWithContentDescription(text(R.string.close_brew)).performClick()

    /** Starts an espresso flow before it reaches the saved summary. */
    protected fun espressoDose() {
        open("synthetic-espresso", 0)
        click(R.string.mode_espresso)
        compose.waitForIdle()
    }

    /** Waits until the brew has closed and the tabs are back. */
    protected fun waitForBrewClosed() {
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("brew-screen")).fetchSemanticsNodes().isEmpty() }
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_home)), 5_000)
    }

    /** On the dose step, Back and the X both close the brew (#185, Dose row). */
    protected fun espressoLive() {
        val scale = open("synthetic-espresso-guide", 0)
        click(R.string.mode_espresso)
        compose.waitUntilAtLeastOneExists(hasText("Espresso Oster") and isSelectable(), 5_000)
        compose.onNode(hasText("Espresso Oster") and isSelectable()).performClick()
        click(R.string.next)
        click(R.string.next)
        click(R.string.prepare_ready)
        compose.waitForIdle()
        playUntilShown(scale, R.string.brewing_espresso, 60_000)
        compose.waitForIdle()
    }

    /** Back in Live asks to restart the brew, and Cancel keeps the shot running (#287). */
    protected fun pressArtStages(animated: Boolean) {
        val recipe = Recipe(
            id = "press-art-$animated", name = "Press art", mode = BrewMode.FRENCH_PRESS, method = "French press",
            doseGrams = 20.0, targetRatio = 15.0,
            steps = listOf(
                RecipeStep(StepKind.BLOOM, 100.0, 0),
                RecipeStep(StepKind.POUR, 300.0, 60_000),
                RecipeStep(StepKind.PRESS, null, 240_000),
            ),
            createdAt = 0, updatedAt = 0,
        )
        fun state(
            index: Int,
            weight: Double = 0.0,
            progress: Float = 0f,
            elapsedMs: Long = 0,
            removed: Boolean = false,
            dueInMs: Long? = null,
        ) = BrewUiState(
            mode = BrewMode.FRENCH_PRESS, step = BrewStep.LIVE, phase = BrewPhase.BREWING, connected = true,
            weightGrams = weight, elapsedMs = elapsedMs, recipe = recipe, frenchPressRemoved = removed,
            guide = StepState(index, progress, dueInMs, null, null, null),
        )

        var current by mutableStateOf(state(0, weight = 100.0))
        var scheme = lightColorScheme()
        var dark = false
        compose.setContent {
            AppTheme {
                scheme = MaterialTheme.colorScheme
                dark = isSystemInDarkTheme()
                GuidedStep(current) {}
            }
        }

        fun hasColor(tag: String, color: Color): Boolean {
            val bitmap = compose.onNodeWithTag(tag).captureFreshImage().asAndroidBitmap()
            val expected = color.toArgb()
            return (0 until bitmap.height).any { y -> (0 until bitmap.width).any { x -> bitmap.getPixel(x, y) == expected } }
        }

        /**
         * The pixel of a point in the press's 80 × 90 box (PressArt.drawPress), drawn under a [lift] of the scene and a
         * [scaleRoom] under it (0 without the scale, see PressOnScale).
         */
        fun pixelAt(tag: String, viewX: Float, viewY: Float, lift: Float, scaleRoom: Float = 0.12f): Int {
            val bitmap = compose.onNodeWithTag(tag).captureFreshImage().asAndroidBitmap()
            val size = bitmap.width.toFloat()
            val room = size * scaleRoom
            val rise = size * 0.16f * lift
            val boxHeight = size - room
            val scale = minOf(size / 80f, boxHeight / 90f)
            // The beaker's center line (x = 36 in the box) sits on the canvas center, over the scale.
            val x = size / 2f + (viewX - 36f) * scale
            val y = -rise + (boxHeight - 90f * scale) / 2f + viewY * scale
            return bitmap.getPixel(x.toInt(), y.toInt())
        }

        // Fill: the carafe takes the band color of the weight against the target, with no target line.
        for ((weight, band) in listOf(60.0 to RatioBand.BELOW, 100.0 to RatioBand.AT, 120.0 to RatioBand.ABOVE)) {
            current = state(0, weight = weight)
            compose.waitForIdle()
            compose.onNodeWithTag("guided-server").assertIsDisplayed()
            assertEquals(band, ratioBand(weight, 100.0))
            assertTrue("the fill follows the band", hasColor("guided-cup", scheme.ringStroke(band, dark)))
            // The lid is not on yet: the spot where it sits in the steep is empty.
            assertTrue("no lid before the steep", pixelAt("guided-cup", 24f, 19.5f, lift = 0f, scaleRoom = 0.12f) != scheme.outline.toArgb())
            compose.onNodeWithTag("guided-weight").assertIsDisplayed()
            compose.onNodeWithText("${Format.grams(weight, locale)} / ${Format.grams(100.0, locale)} g").assertIsDisplayed()
        }

        // Steep: the coffee darkens on the shape with the brew toward the deadline, as the bar fills, and the countdown
        // is the time left to it. The states are the ones StepTracker produces: dueInMs = deadline - elapsed.
        for ((elapsed, stepProgress) in listOf(100_000L to 0f, 230_000L to 0.93f)) {
            current = state(2, weight = 300.0, progress = stepProgress, elapsedMs = elapsed, dueInMs = 240_000 - elapsed)
            compose.waitForIdle()
            compose.onNodeWithTag("steep-shape").assertIsDisplayed()
            compose.onNodeWithTag("steep-press").assertIsDisplayed()
            assertTrue("steep at $elapsed", hasColor("steep-press", PressArt.steepColor(elapsed / 240_000f, scheme.primary)))
            // The lid is on from the steep on: its bar sits above the frame.
            assertEquals("the lid at $elapsed", scheme.outline.toArgb(), pixelAt("steep-press", 24f, 19.5f, lift = 0f, scaleRoom = 0f))
            compose.onNodeWithText(Format.timer(((240_000 - elapsed) / 1000).toInt())).assertIsDisplayed()
        }
        assertTrue(PressArt.steepColor(1f, scheme.primary).luminance() < PressArt.steepColor(0f, scheme.primary).luminance())

        // Deadline: the carafe at its darkest, the delay in view.
        current = state(3, weight = 300.0, elapsedMs = 255_000)
        compose.waitForIdle()
        compose.onNodeWithTag("press-deadline-art").assertIsDisplayed()
        assertTrue(hasColor("guided-cup", PressArt.steepColor(1f, scheme.primary)))
        compose.onNodeWithText(text(R.string.guide_remove_press)).assertIsDisplayed()
        compose.onNodeWithTag("press-delay").assertIsDisplayed()
        compose.onNodeWithText("+${Format.timer(15)}").assertIsDisplayed()

        // Removal: the press on its shape with the plunger in the coffee, in both settings (#302).
        current = state(3, weight = 0.0, elapsedMs = 270_000, removed = true)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.guide_press_serve)), 5_000)
        compose.waitForIdle()
        compose.onNodeWithTag("press-serve-shape").assertIsDisplayed()
        assertEquals("the plunger plate", scheme.outline.toArgb(), pixelAt("press-serve", 30f, 74f, lift = 0f, scaleRoom = 0f))
        compose.onNodeWithText(text(R.string.guide_press_serve_text)).assertIsDisplayed()
    }

    /** Filter waits and swirls count down on the smooth ring; the French press steep has its own clock (#302). */
    protected fun assertMilestone(name: Int) {
        compose.onNode(hasContentDescription(text(name), substring = true)).assertIsDisplayed()
    }

    /** Water is the French press recipe's control: 400 ml scales the dose and weights, and the steep stays at 4:00 (#215). */
    protected fun openFreePress(steep: String? = null, waterMl: String? = null): SessionScale {
        val scale = open("synthetic-french-press", 0)
        compose.onNodeWithContentDescription(text(R.string.mode_french_press)).performClick()
        compose.waitUntilAtLeastOneExists(hasText("French press") and isSelectable(), 5_000)
        click(R.string.free_brew)
        compose.waitUntilAtLeastOneExists(hasTestTag("press-steep-field"), 5_000)
        val confirm = hasText(text(R.string.done)) and hasClickAction()
        steep?.let {
            compose.onNodeWithTag("press-steep-field").performClick()
            compose.onNodeWithTag("press-steep-input").performTextReplacement(it)
            compose.onNode(confirm).performClick()
        }
        waterMl?.let {
            compose.onNodeWithText("${Format.grams(300.0, locale)} ${text(R.string.unit_ml)}").performClick()
            compose.onNode(hasSetTextAction()).performTextReplacement(it)
            compose.onNode(confirm).performClick()
        }
        click(R.string.next)
        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
        compose.onNodeWithTag("weigh-step-next").performClick()
        waitForPreparation()
        click(R.string.prepare_ready)
        return scale
    }

    /** Reaching the target water starts the steep at once (#218). */
    protected fun frenchPressSteep(session: String = "synthetic-french-press"): SessionScale {
        val scale = open(session, 0)
        compose.onNodeWithContentDescription(text(R.string.mode_french_press)).performClick()
        compose.waitUntilAtLeastOneExists(hasText("French press") and isSelectable(), 5_000)
        click(R.string.next)
        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
        compose.onNodeWithTag("weigh-step-next").performClick()
        waitForPreparation()
        click(R.string.prepare_ready)
        return scale
    }

    /** Before the deadline Done asks first (#222). */
    protected fun curve(water: Double, durationMs: Long) = (0..durationMs / 1000).map { s ->
        val f = s * 1000.0 / durationMs
        val weight = water * f * f * (3 - 2 * f)
        BrewSample(s * 1000, weight, water * 6 * f * (1 - f) / (durationMs / 1000.0))
    }

    private companion object {
        /** 12 October 2026, 08:30 UTC: the saved brews' date. */
        const val BREWED_AT = 1_791_793_800_000L

    }
}
