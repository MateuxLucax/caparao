package dev.mateux.caparao.ui.screens
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.R
import dev.mateux.caparao.data.local.BuiltInRecipes
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.StepKind
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performScrollTo
import kotlinx.coroutines.runBlocking
import dev.mateux.caparao.brew.StepState
import dev.mateux.caparao.brew.Pace
import dev.mateux.caparao.model.BrewPhase
import dev.mateux.caparao.ui.brew.BrewStep
import dev.mateux.caparao.ui.brew.BrewUiState
import dev.mateux.caparao.ui.components.FlowChart
import dev.mateux.caparao.ui.components.FlowPoint
import dev.mateux.caparao.ui.brew.GuidedStep
import dev.mateux.caparao.ui.brew.DEFAULT_RINSE_GRAMS
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.AppTheme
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
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenFilterTests(lang: String, theme: String) : ScreenTestSupport(lang, theme) {
    @Test
    fun filterPreparationStartsOverAfterAStepBack() {
        settings.brew.setLastRecipeId(BrewMode.FILTER, BuiltInRecipes.V60_ID)
        open("synthetic-filter-lift", 0)
        click(R.string.mode_filter)
        compose.waitUntilAtLeastOneExists(hasText("V60 One and Done") and isSelectable(), 5_000)
        compose.onNode(hasText("V60 One and Done") and isSelectable()).performScrollTo().performClick()
        click(R.string.next)
        click(R.string.next)
        waitForPreparation()
        compose.onNodeWithTag("prep-next").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-grind"), 5_000)
        tapBack()
        compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-rdt"), 5_000)
        tapBack()
        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
        compose.onNodeWithTag("weigh-step-next").performClick()
        waitForPreparation()
        compose.onNodeWithTag("prep-step-rdt").assertIsDisplayed()
    }

    @Test
    fun filter() {
        val scale = open("synthetic-filter-lift", 0)
        click(R.string.mode_filter)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.free_brew)), 5_000)
        compose.waitForIdle()
        click(R.string.free_brew)
        click(R.string.next)
        click(R.string.next)
        click(R.string.prepare_ready)
        playUntilShown(scale, R.string.taring, 2_000)
        compose.waitForIdle()
        playUntilShown(scale, R.string.filter_ready, 7_000)
        compose.waitForIdle()
        play(scale, 60_000)
        compose.waitForIdle()
        play(scale, 90_000)
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.filter_paused)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.filter_paused_hint)).assertIsDisplayed()
        compose.onNode(hasText(text(R.string.done)) and hasClickAction()).assertIsDisplayed()
        compose.onNode(hasText(text(R.string.done)) and hasClickAction()).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.brew_saved)), 5_000)
        compose.waitForIdle()
        compose.onNode(hasText(text(R.string.done)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_brews)), 5_000)
        compose.onNodeWithText(text(R.string.tab_brews)).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntilAtLeastOneExists(hasText(" ${text(R.string.unit_grams)} →", substring = true), 5_000)
        compose.onAllNodes(hasText(" ${text(R.string.unit_grams)} →", substring = true))[0].performSemanticsAction(SemanticsActions.OnClick)
        waitFor(R.string.delete)
        compose.waitForIdle()
    }

    @Test
    fun filterPrepareStepWaitsForReady() {
        settings.brew.setLastRecipeId(BrewMode.FILTER, BuiltInRecipes.V60_ID)
        val scale = open("synthetic-filter-lift", 0)
        click(R.string.mode_filter)
        compose.waitUntilAtLeastOneExists(hasText("V60 One and Done") and isSelectable(), 5_000)
        compose.onNode(hasText("V60 One and Done") and isSelectable()).performScrollTo().performClick()
        compose.waitForIdle()
        click(R.string.next)
        val beanWeighTares = scale.tareCommands
        click(R.string.next)

        waitForPreparation()
        assertEquals("the filter is not tared during preparation", beanWeighTares, scale.tareCommands)
        compose.onNodeWithContentDescription(
            context.getString(R.string.milestone_and_step, text(R.string.milestone_prepare), text(R.string.prep_rdt_title)),
        ).assertIsDisplayed()
        compose.onNodeWithTag("filter-picture").assertIsDisplayed()
        compose.onNodeWithTag("prep-dose").assertIsDisplayed()
        listOf("rdt", "grind", "dripper", "rinse", "grounds").forEachIndexed { index, tag ->
            compose.waitUntilAtLeastOneExists(hasTestTag("prep-step-$tag"), 5_000)
            if (tag == "rinse") {
                compose.onNodeWithTag("rinse-ring").assertIsDisplayed()
                    .assertContentDescriptionEquals(context.getString(R.string.prep_rinse_poured, "0", "50"))
                compose.onNodeWithTag("rinse-target").assertTextContains(DEFAULT_RINSE_GRAMS.toInt().toString(), substring = true)
            }
            if (index < 4) compose.onNodeWithTag("prep-next").performClick()
            compose.waitForIdle()
        }
        assertEquals("the screens and the rinse never tare", beanWeighTares, scale.tareCommands)
        compose.onNodeWithTag("prep-ready").assertIsDisplayed().assertIsEnabled()

        click(R.string.prepare_ready)
        compose.waitForIdle()
        assertTrue("Ready starts the tare", scale.tareCommands > 0)
        playUntilShown(scale, R.string.taring, 2_000)
    }

    @Test
    fun filterFreeBrewKeepsItsManualControls() {
        settings.brew.setLastRecipeId(BrewMode.FILTER, BuiltInRecipes.V60_ID)
        open("idle-5min", 0)
        click(R.string.mode_filter)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.free_brew)), 5_000)
        compose.waitForIdle()

        compose.onNodeWithText(text(R.string.ratio_caption)).assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.ratio_less)).assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.ratio_more)).assertIsDisplayed()
    }

    @Test
    fun filterGuide() {
        val recipe = Recipe(
            id = "screen-test-guide", name = "V60 · 15 g", mode = BrewMode.FILTER, method = "V60", doseGrams = 15.0, targetRatio = 17.0,
            steps = listOf(
                RecipeStep(StepKind.BLOOM, 50.0, 0),
                RecipeStep(StepKind.WAIT, null, 10_000),
                RecipeStep(StepKind.SWIRL, null, 30_000),
                RecipeStep(StepKind.POUR, 100.0, 35_000),
                RecipeStep(StepKind.POUR, 150.0, 50_000),
                RecipeStep(StepKind.POUR, 200.0, 60_000),
            ),
            createdAt = 0, updatedAt = 0,
        )
        runBlocking { recipes.save(recipe) }
        settings.brew.setLastRecipeId(BrewMode.FILTER, recipe.id)
        val scale = open("synthetic-filter-lift", 0)
        click(R.string.mode_filter)
        compose.waitUntilAtLeastOneExists(hasText(recipe.name), 5_000)
        compose.onNode(hasText(recipe.name) and isSelectable()).performScrollTo().performClick()
        compose.waitForIdle()
        click(R.string.next)
        click(R.string.next)
        click(R.string.prepare_ready)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(text(R.string.ratio_caption))).fetchSemanticsNodes().isEmpty() }
        play(scale, 24_000)
        compose.waitUntilAtLeastOneExists(hasText(context.getString(R.string.guide_bloom, Format.grams(50.0, locale))), 5_000)
        compose.waitForIdle()
        val counterPrefix = context.getString(R.string.step_of_named, 1, recipe.steps.size, "").substringBefore("1")
        compose.onAllNodes(hasText(counterPrefix, substring = true)).assertCountEquals(0)
        compose.onNodeWithContentDescription(
            context.getString(R.string.milestone_and_step, text(R.string.milestone_brew), text(R.string.step_bloom)),
        ).assertIsDisplayed()
        compose.onNodeWithTag("milestone-fill-6", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("milestone-fill-7", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("milestone-fill-8", useUnmergedTree = true).assertDoesNotExist()
        play(scale, 45_000)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.guide_wait)), 5_000)
        compose.onNodeWithTag("countdown-ring").assertIsDisplayed()
        compose.waitForIdle()
        play(scale, 52_000)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.guide_swirl)), 5_000)
        compose.onNodeWithTag("countdown-ring").assertIsDisplayed()
        compose.waitForIdle()
        compose.onNodeWithContentDescription(
            context.getString(R.string.milestone_and_step, text(R.string.milestone_brew), text(R.string.step_swirl)),
        ).assertIsDisplayed()
        compose.onNodeWithTag("milestone-fill-8", useUnmergedTree = true).assertExists()
        play(scale, 59_000)
        compose.waitUntilAtLeastOneExists(hasText(context.getString(R.string.guide_pour, Format.grams(100.0, locale))), 5_000)
        compose.waitForIdle()
        play(scale, 69_000)
        compose.waitUntilAtLeastOneExists(hasText(context.getString(R.string.guide_pour, Format.grams(150.0, locale))), 5_000)
        compose.waitForIdle()
        play(scale, 89_500)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.guide_drawdown)), 5_000)
        compose.waitForIdle()
        play(scale, 90_000)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.brew_saved)), 5_000)
        compose.waitForIdle()
        compose.onNode(hasText(text(R.string.done)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.tab_brews)), 5_000)
        compose.onNodeWithText(text(R.string.tab_brews)).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntilAtLeastOneExists(hasText(" ${text(R.string.unit_grams)} →", substring = true), 5_000)
    }

    @Test
    fun guidedCupAndWeightFollowStepRatioBandsInBothModes() {
        val target = 100.0
        val cases = listOf(
            94.9 to RatioBand.BELOW,
            95.0 to RatioBand.AT,
            105.0 to RatioBand.AT,
            105.1 to RatioBand.ABOVE,
        )
        fun state(mode: BrewMode, weight: Double) = BrewUiState(
            mode = mode,
            step = BrewStep.LIVE,
            phase = BrewPhase.BREWING,
            weightGrams = weight,
            recipe = Recipe(
                id = "guided-cup-${mode.name}", name = "Cup color", mode = mode,
                method = if (mode == BrewMode.FRENCH_PRESS) "French press" else "V60",
                doseGrams = 15.0, targetRatio = 16.0,
                steps = listOf(RecipeStep(StepKind.POUR, target, 0)), createdAt = 0, updatedAt = 0,
            ),
            guide = StepState(0, (weight / target).toFloat(), null, Pace.BEHIND, 11_000, null),
        )

        var current by mutableStateOf(state(BrewMode.FILTER, 94.9))
        var expectedCup = Color.Unspecified
        var expectedWeight = Color.Unspecified
        var expectedPace = Color.Unspecified
        var expectedServerBody = Color.Unspecified
        compose.setContent {
            AppTheme {
                val scheme = MaterialTheme.colorScheme
                expectedCup = scheme.ringStroke(ratioBand(current.weightGrams, target), isSystemInDarkTheme())
                expectedWeight = expectedCup.readableOn(scheme.surface)
                expectedPace = scheme.onSurfaceVariant
                expectedServerBody = scheme.surfaceContainerHighest
                GuidedStep(current) {}
            }
        }

        fun assertContainsColor(tag: String, color: Color) {
            val bitmap = compose.onNodeWithTag(tag).captureFreshImage().asAndroidBitmap()
            val expected = color.toArgb()
            val found = (0 until bitmap.height).any { y -> (0 until bitmap.width).any { x -> bitmap.getPixel(x, y) == expected } }
            assertTrue("$tag should render $color", found)
        }

        fun assertServerHasNoTargetMark() {
            val bitmap = compose.onNodeWithTag("guided-cup").captureFreshImage().asAndroidBitmap()
            val scale = bitmap.width / 80f
            val x = ((65f - 26f) * scale).toInt()
            val y = ((bitmap.height - 52f * scale) / 2f + (69.875f - 50f) * scale).toInt()
            assertEquals(expectedServerBody.toArgb(), bitmap.getPixel(x, y))
        }

        listOf(BrewMode.FILTER, BrewMode.FRENCH_PRESS).forEach { mode ->
            cases.forEach { (weight, band) ->
                current = state(mode, weight)
                compose.waitForIdle()
                assertEquals(band, ratioBand(weight, target))
                compose.onNodeWithTag("guided-server").assertIsDisplayed()
                compose.onNodeWithTag("guided-cup").assertIsDisplayed()
                assertContainsColor("guided-cup", expectedCup)
                if (mode == BrewMode.FILTER && weight == 94.9) assertServerHasNoTargetMark()
                assertContainsColor("guided-weight", expectedWeight)
                assertContainsColor("guide-pace", expectedPace)
                compose.onNodeWithText(context.getString(R.string.guide_behind, 11, text(R.string.unit_seconds))).assertIsDisplayed()
            }
        }
    }

    @Test
    fun filterDrawdownShowsThreeDrainTimeStatesAndOmitsTheBarWithoutARange() {
        val recipe = Recipe(
            id = "drain-time-screen", name = "Drain time", mode = BrewMode.FILTER, method = "V60",
            doseGrams = 15.0, targetRatio = 16.0,
            targetMinMs = 120_000, targetMaxMs = 150_000,
            steps = listOf(RecipeStep(StepKind.POUR, 240.0, 0)), createdAt = 0, updatedAt = 0,
        )
        val pouringRecipe = recipe.copy(
            steps = listOf(RecipeStep(StepKind.BLOOM, 40.0, 0), RecipeStep(StepKind.POUR, 240.0, 30_000)),
        )
        fun state(elapsedMs: Long, shownRecipe: Recipe = recipe, phase: BrewPhase = BrewPhase.BREWING): BrewUiState {
            val guidedSteps = if (shownRecipe == pouringRecipe) 2 else 1
            val drainWindow = when {
                shownRecipe.mode != BrewMode.FILTER || shownRecipe.targetMinMs == null || shownRecipe.targetMaxMs == null ||
                    shownRecipe.steps.size != guidedSteps -> null
                elapsedMs < shownRecipe.targetMinMs -> BrewUiState.Window.BEFORE
                elapsedMs <= shownRecipe.targetMaxMs -> BrewUiState.Window.INSIDE
                else -> BrewUiState.Window.PAST
            }
            return BrewUiState(
                mode = shownRecipe.mode,
                step = BrewStep.LIVE,
                phase = phase,
                elapsedMs = elapsedMs,
                drainWindow = drainWindow,
                recipe = shownRecipe,
                guide = StepState(1, 1f, null, null, null, null),
            )
        }

        var current by mutableStateOf(state(100_000, pouringRecipe))
        compose.setContent { AppTheme { GuidedStep(current) {} } }
        compose.onNodeWithTag("drain-time-progress").assertDoesNotExist()

        current = state(100_000)
        compose.waitForIdle()
        compose.onNodeWithTag("drain-time-before").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.drain_time_ideal_range, "02:00", "02:30")).assertIsDisplayed()

        current = state(132_000)
        compose.waitForIdle()
        compose.onNodeWithTag("drain-time-inside").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.drain_time_in_range)).assertIsDisplayed()

        current = state(132_000, phase = BrewPhase.PAUSED)
        compose.waitForIdle()
        compose.onNodeWithTag("drain-time-inside").assertIsDisplayed()
        compose.onNodeWithTag("drain-time-progress").assertIsDisplayed()

        current = state(161_000)
        compose.waitForIdle()
        compose.onNodeWithTag("drain-time-past").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.drain_time_past_range, 11, text(R.string.unit_seconds))).assertIsDisplayed()

        current = state(132_000, recipe.copy(targetMinMs = null, targetMaxMs = null))
        compose.waitForIdle()
        compose.onNodeWithTag("drain-time-progress").assertDoesNotExist()

        current = state(132_000, recipe.copy(mode = BrewMode.FRENCH_PRESS, method = "French press"))
        compose.waitForIdle()
        compose.onNodeWithTag("drain-time-progress").assertDoesNotExist()
        current = state(132_000, recipe.copy(mode = BrewMode.ESPRESSO, method = "Espresso"))
        compose.waitForIdle()
        compose.onNodeWithTag("drain-time-progress").assertDoesNotExist()
    }

    @Test
    fun scaleReadoutResumesFromPauseWithItsNumbers() {
        var paused by mutableStateOf(true)
        compose.setContent {
            AppTheme {
                ScaleReadout(
                    weightGrams = 142.0, flowGramsPerSecond = 0.0, timerSeconds = 74, timerRunning = !paused,
                    started = true, ringAlpha = if (paused) 0.45f else 1f, initialRingAlpha = 0.45f,
                )
            }
        }
        compose.onNodeWithText("01:14").assertIsDisplayed()
        paused = false
        compose.waitForIdle()
        compose.onNodeWithText("01:14").assertIsDisplayed()
        compose.onNodeWithText(Format.grams(142.0, locale), substring = true).assertIsDisplayed()
    }

    @Test
    fun guidedFlowChartHasAnOptionalTargetAndUpdatesLive() {
        fun state(mode: BrewMode, target: Double?, flow: Double) = BrewUiState(
            mode = mode,
            step = BrewStep.LIVE,
            flowGramsPerSecond = flow,
            recipe = Recipe(
                id = "flow-chart-${mode.name}", name = "Flow chart", mode = mode,
                method = if (mode == BrewMode.FRENCH_PRESS) "French press" else "V60",
                doseGrams = 15.0, targetRatio = 16.0,
                steps = listOf(RecipeStep(StepKind.BLOOM, 45.0, 0, targetFlowGramsPerSecond = target)),
                createdAt = 0, updatedAt = 0,
            ),
            guide = StepState(index = 0, progress = 0.5f, dueInMs = null, pace = Pace.ON_TIME, paceMs = 0, overshootGrams = null),
        )

        var current by mutableStateOf(state(BrewMode.FILTER, 5.0, 2.0))
        compose.setContent { AppTheme { GuidedStep(current) {} } }
        compose.onNodeWithTag("flow-chart-target").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.guide_flow, Format.flow(2.0, locale))).assertIsDisplayed()

        current = state(BrewMode.FILTER, null, 3.0)
        compose.waitForIdle()
        compose.onNodeWithTag("flow-chart-no-target").assertIsDisplayed()
        compose.onAllNodes(hasTestTag("flow-chart-target")).assertCountEquals(0)
        compose.onNodeWithText(context.getString(R.string.guide_flow, Format.flow(3.0, locale))).assertIsDisplayed()

        current = state(BrewMode.FRENCH_PRESS, null, 4.0)
        compose.waitForIdle()
        compose.onNodeWithTag("flow-chart-no-target").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.guide_flow, Format.flow(4.0, locale))).assertIsDisplayed()
    }

    @Test
    fun guidedFlowChartDrawsItsCurveAndFollowsTheFlow() {
        val flow = mutableStateOf(2f)
        var stroke = Color.Unspecified
        compose.setContent {
            AppTheme {
                stroke = MaterialTheme.colorScheme.primary
                FlowChart(
                    liveFlow = 5.0,
                    animatedFlow = flow,
                    history = listOf(FlowPoint(0, 1.0), FlowPoint(2_000, 2.0), FlowPoint(4_000, 5.0)),
                    target = 5.0,
                    locale = locale,
                )
            }
        }
        fun chartPixels() = compose.onNodeWithTag("flow-chart-target").captureFreshImage().asAndroidBitmap().let { bitmap ->
            IntArray(bitmap.width * bitmap.height) { i -> bitmap.getPixel(i % bitmap.width, i / bitmap.width) }
        }
        val painted = chartPixels()
        assertTrue("the chart should draw its curve", painted.any { it == stroke.toArgb() })
        flow.value = 0f
        compose.waitForIdle()
        assertTrue("the moving last point should follow the flow", !painted.contentEquals(chartPixels()))
    }

}

@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class FilterEnLightTest : ScreenFilterTests("en", "light")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-night-xxhdpi")
class FilterPtBrDarkTest : ScreenFilterTests("pt-BR", "dark")

