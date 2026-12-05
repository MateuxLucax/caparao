package dev.mateux.caparao.ui.screens
import android.content.Context
import android.os.Looper
import android.provider.Settings
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.luminance
import dev.mateux.caparao.ui.AppViewModels
import dev.mateux.caparao.ui.components.PressArt
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import android.widget.TextView
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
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
import dev.mateux.caparao.BuildConfig
import dev.mateux.caparao.R
import dev.mateux.caparao.data.diagnostics.CaptureWriter
import dev.mateux.caparao.data.local.BrewDatabase
import dev.mateux.caparao.data.local.BrewEntity
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.data.local.SeedBuiltInRecipes
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewSample
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.StepKind
import dev.mateux.caparao.ui.recipes.RecipeEditorViewModel
import dev.mateux.caparao.ui.coffees.CoffeeAdjustmentViewModel
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.ui.coffees.CoffeeBagDetailViewModel
import dev.mateux.caparao.ui.coffees.CoffeeBagsViewModel
import dev.mateux.caparao.ui.coffees.CoffeeEditorViewModel
import dev.mateux.caparao.ui.recipes.RecipesViewModel
import androidx.compose.ui.test.onAllNodesWithText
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
import dev.mateux.caparao.brew.StepState
import dev.mateux.caparao.model.BrewPhase
import dev.mateux.caparao.ui.brew.BrewStep
import dev.mateux.caparao.ui.brew.BrewUiState
import dev.mateux.caparao.ui.brew.BrewViewModel
import dev.mateux.caparao.ui.brew.GuidedStep
import dev.mateux.caparao.ui.brews.BrewDetailViewModel
import dev.mateux.caparao.ui.brews.BrewRatingViewModel
import dev.mateux.caparao.ui.brews.BrewSuggestionViewModel
import dev.mateux.caparao.brew.BrewSuggestions
import dev.mateux.caparao.ui.brews.BrewsViewModel
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.home.HomeViewModel
import dev.mateux.caparao.ui.onboarding.OnboardingViewModel
import dev.mateux.caparao.ui.settings.ScaleStatusViewModel
import dev.mateux.caparao.ui.server.ServerViewModel
import dev.mateux.caparao.ui.settings.CaptureViewModel
import dev.mateux.caparao.ui.settings.SettingsViewModel
import dev.mateux.caparao.ui.theme.AppTheme
import dev.mateux.caparao.ui.components.ringStroke
import dev.mateux.caparao.brew.ratioBand
import dev.mateux.caparao.brew.RatioBand
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
internal fun SemanticsNodeInteraction.captureFreshImage(): ImageBitmap {
    fun invalidate(view: View) {
        view.invalidate()
        if (view is ViewGroup) for (i in 0 until view.childCount) invalidate(view.getChildAt(i))
    }
    ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).forEach { invalidate(it.window.decorView) }
    shadowOf(Looper.getMainLooper()).idle()
    return captureToImage()
}

class ScreenDatabase(
    configure: RoomDatabase.Builder<BrewDatabase>.() -> RoomDatabase.Builder<BrewDatabase> = { this },
) : ExternalResource() {
    private val queries = Executors.newCachedThreadPool() as ThreadPoolExecutor
    private val viewModels = ViewModelStore()
    private var kept = 0

    val db: BrewDatabase = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), BrewDatabase::class.java)
        .configure()
        .setQueryExecutor(queries)
        .build()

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

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenTestSupport(protected val lang: String, protected val theme: String) {
    @get:Rule(order = 0)
    val database = ScreenDatabase { addCallback(SeedBuiltInRecipes).allowMainThreadQueries() }

    @get:Rule(order = 1)
    val compose = createComposeRule()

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

    protected inline fun <reified T : ViewModel> keep(noinline create: () -> T): T = database.keep(T::class, create)

    protected val brews = BrewRepository(db.brews())
    protected val recipes = RecipeRepository(db.recipes())
    protected val brewSuggestions = BrewSuggestions(recipes, BagRecipeAdjustmentRepository(db.bagRecipeAdjustments()))
    protected val settings = SettingsStore(context.getSharedPreferences("screen-tests", Context.MODE_PRIVATE))
    protected var diagnosticsAvailable = true
    protected var diagnosticsSendSucceeds = false
    protected val diagnosticsSendAttempts = AtomicInteger()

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
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun tearDown() {
        runBlocking { diagnostics.stop() }
        diagnosticScope.cancel()
    }

    protected fun text(id: Int) = context.getString(id)

    protected fun text(id: Int, vararg args: Any) = context.getString(id, *args)

    protected fun widgetText(root: View, id: Int): String {
        val view = root.findViewById<TextView>(id)
        assertNotNull("missing TextView $id in the applied widget view tree", view)
        return view!!.text.toString()
    }

    protected fun assertWidgetText(root: View, id: Int, expected: String) {
        assertEquals(expected, widgetText(root, id))
    }

    protected fun assertWidgetVisibility(root: View, id: Int, visibility: Int) {
        val view = root.findViewById<View>(id)
        assertNotNull("missing view $id in the applied widget view tree", view)
        assertEquals(visibility, view!!.visibility)
    }

    protected fun waitFor(id: Int) {
        if (id == R.string.prepare_ready) walkPreparation()
        compose.waitUntilAtLeastOneExists(hasText(text(id)), 5_000)
    }

    protected fun click(id: Int) {
        if (id == R.string.prepare_ready) walkPreparation()
        if (id == R.string.tab_settings) {
            compose.onNodeWithContentDescription(text(id)).performClick()
        } else compose.onNodeWithText(text(id)).performClick()
    }

    protected fun waitForPreparation() = compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-rdt"), 5_000)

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

    protected fun textMatching(pattern: Regex) =
        SemanticsMatcher("text matching $pattern") { node -> node.config.getOrNull(SemanticsProperties.Text)?.any { pattern.matches(it.text) } == true }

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
        val factory = AppViewModels(
            factory = viewModelFactory {
                initializer { HomeViewModel(scale) }
                initializer { OnboardingViewModel(scale) {} }
                initializer { ScaleStatusViewModel(scale) }
                initializer { SettingsViewModel(settings.guide, settings.ratingReminder, settings.analytics, settings.brew) }
                initializer { CaptureViewModel(diagnostics, settings.diagnostics, available = diagnosticsAvailable) }
                initializer { RecipesViewModel(recipes) }
                initializer { AnalyticsViewModel(brews, CoffeeBagRepository(db.coffeeBags()).bags, settings.analytics) }
                initializer { CoffeeBagsViewModel(CoffeeBagRepository(db.coffeeBags()), adjustments = BagRecipeAdjustmentRepository(db.bagRecipeAdjustments())) }
                initializer { BrewsViewModel(brews, CoffeeBagRepository(db.coffeeBags()).bags, settings.sync.syncStatus) {} }
                initializer {
                    ServerViewModel(
                        settings.server,
                        settings.sync,
                        { url, token -> serverChecks += url to token; error("no server in screen tests") },
                        {}, {},
                        localNetwork = { localServerGate?.await(); localServer },
                    )
                }
            },
            brew = { mode -> BrewViewModel(
                    mode, scale, brews, settings.brew, settings.guide, settings.ratingReminder, recipes,
                    CoffeeBagRepository(db.coffeeBags()), BagRecipeAdjustmentRepository(db.bagRecipeAdjustments()),
                    clock = { scale.nowMs }, wallClock = { BREWED_AT + scale.nowMs },
                ) },
            brewDetail = { id -> BrewDetailViewModel(id, brews) },
            brewRating = { id -> BrewRatingViewModel(id, brews, CoffeeBagRepository(db.coffeeBags()), next = brewSuggestions::afterRating) },
            brewSuggestion = { id -> BrewSuggestionViewModel(id, brews, CoffeeBagRepository(db.coffeeBags()), brewSuggestions, BagRecipeAdjustmentRepository(db.bagRecipeAdjustments())) },
            coffeeBag = { id -> CoffeeBagDetailViewModel(id, CoffeeBagRepository(db.coffeeBags()), brews, recipes, BagRecipeAdjustmentRepository(db.bagRecipeAdjustments())) },
            coffeeEditor = { state, form -> CoffeeEditorViewModel(state, form) },
            coffeeAdjustment = { target -> CoffeeAdjustmentViewModel(target, CoffeeBagRepository(db.coffeeBags()), recipes, BagRecipeAdjustmentRepository(db.bagRecipeAdjustments())) },
            recipeEditor = { target -> RecipeEditorViewModel(target, recipes) },
        )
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

    protected fun play(scale: SessionScale, atMs: Long) = scale.playUntil(atMs) { shadowOf(Looper.getMainLooper()).idle() }

    protected fun playUntilShown(scale: SessionScale, id: Int, untilMs: Long) {
        while (compose.onAllNodes(hasText(text(id))).fetchSemanticsNodes().isEmpty()) {
            check(scale.nowMs < untilMs) { "\"${text(id)}\" never showed" }
            play(scale, scale.nowMs + 100)
            compose.waitForIdle()
        }
    }

    protected fun openDiagnosticsCard(optedIn: Boolean = true, available: Boolean = true) {
        settings.diagnostics.remoteDiagnostics = optedIn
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

    protected fun clickLast(id: Int) = compose.onAllNodesWithText(text(id)).onLast().performClick()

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

    protected fun tapBack() = compose.onNodeWithContentDescription(text(R.string.back)).performClick()

    protected fun tapCloseBrew() = compose.onNodeWithContentDescription(text(R.string.close_brew)).performClick()

    protected fun espressoDose() {
        open("synthetic-espresso", 0)
        click(R.string.mode_espresso)
        compose.waitForIdle()
    }

    protected fun waitForBrewClosed() {
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("brew-screen")).fetchSemanticsNodes().isEmpty() }
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_home)), 5_000)
    }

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

        fun pixelAt(tag: String, viewX: Float, viewY: Float, lift: Float, scaleRoom: Float = 0.12f): Int {
            val bitmap = compose.onNodeWithTag(tag).captureFreshImage().asAndroidBitmap()
            val size = bitmap.width.toFloat()
            val room = size * scaleRoom
            val rise = size * 0.16f * lift
            val boxHeight = size - room
            val scale = minOf(size / 80f, boxHeight / 90f)
            val x = size / 2f + (viewX - 36f) * scale
            val y = -rise + (boxHeight - 90f * scale) / 2f + viewY * scale
            return bitmap.getPixel(x.toInt(), y.toInt())
        }

        for ((weight, band) in listOf(60.0 to RatioBand.BELOW, 100.0 to RatioBand.AT, 120.0 to RatioBand.ABOVE)) {
            current = state(0, weight = weight)
            compose.waitForIdle()
            compose.onNodeWithTag("guided-server").assertIsDisplayed()
            assertEquals(band, ratioBand(weight, 100.0))
            assertTrue("the fill follows the band", hasColor("guided-cup", scheme.ringStroke(band, dark)))
            assertTrue("no lid before the steep", pixelAt("guided-cup", 24f, 19.5f, lift = 0f, scaleRoom = 0.12f) != scheme.outline.toArgb())
            compose.onNodeWithTag("guided-weight").assertIsDisplayed()
            compose.onNodeWithText("${Format.grams(weight, locale)} / ${Format.grams(100.0, locale)} g").assertIsDisplayed()
        }

        for ((elapsed, stepProgress) in listOf(100_000L to 0f, 230_000L to 0.93f)) {
            current = state(2, weight = 300.0, progress = stepProgress, elapsedMs = elapsed, dueInMs = 240_000 - elapsed)
            compose.waitForIdle()
            compose.onNodeWithTag("steep-shape").assertIsDisplayed()
            compose.onNodeWithTag("steep-press").assertIsDisplayed()
            assertTrue("steep at $elapsed", hasColor("steep-press", PressArt.steepColor(elapsed / 240_000f, scheme.primary)))
            assertEquals("the lid at $elapsed", scheme.outline.toArgb(), pixelAt("steep-press", 24f, 19.5f, lift = 0f, scaleRoom = 0f))
            compose.onNodeWithText(Format.timer(((240_000 - elapsed) / 1000).toInt())).assertIsDisplayed()
        }
        assertTrue(PressArt.steepColor(1f, scheme.primary).luminance() < PressArt.steepColor(0f, scheme.primary).luminance())

        current = state(3, weight = 300.0, elapsedMs = 255_000)
        compose.waitForIdle()
        compose.onNodeWithTag("press-deadline-art").assertIsDisplayed()
        assertTrue(hasColor("guided-cup", PressArt.steepColor(1f, scheme.primary)))
        compose.onNodeWithText(text(R.string.guide_remove_press)).assertIsDisplayed()
        compose.onNodeWithTag("press-delay").assertIsDisplayed()
        compose.onNodeWithText("+${Format.timer(15)}").assertIsDisplayed()

        current = state(3, weight = 0.0, elapsedMs = 270_000, removed = true)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.guide_press_serve)), 5_000)
        compose.waitForIdle()
        compose.onNodeWithTag("press-serve-shape").assertIsDisplayed()
        assertEquals("the plunger plate", scheme.outline.toArgb(), pixelAt("press-serve", 30f, 74f, lift = 0f, scaleRoom = 0f))
        compose.onNodeWithText(text(R.string.guide_press_serve_text)).assertIsDisplayed()
    }

    protected fun assertMilestone(name: Int) {
        compose.onNode(hasContentDescription(text(name), substring = true)).assertIsDisplayed()
    }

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

    protected fun curve(water: Double, durationMs: Long) = (0..durationMs / 1000).map { s ->
        val f = s * 1000.0 / durationMs
        val weight = water * f * f * (3 - 2 * f)
        BrewSample(s * 1000, weight, water * 6 * f * (1 - f) / (durationMs / 1000.0))
    }

    private companion object {
        const val BREWED_AT = 1_791_793_800_000L

    }
}
