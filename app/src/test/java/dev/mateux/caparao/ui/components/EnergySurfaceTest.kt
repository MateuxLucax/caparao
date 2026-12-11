package dev.mateux.caparao.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.mateux.caparao.brew.BrewReadingState
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewPhase
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.StepKind
import dev.mateux.caparao.ui.brew.BrewUiState
import dev.mateux.caparao.ui.home.HOME_HAZE_STRENGTH
import dev.mateux.caparao.ui.theme.Palette
import dev.mateux.caparao.ui.theme.colorScheme
import dev.mateux.caparao.ui.theme.energyHues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EnergySurfaceTest {
    @Test
    fun theLiquidRisesFromTheZeroLineToTheTargetLine() {
        val g = SurfaceGeometry(width = 400f, height = 1000f, target = 36.0, endMs = 30_000)
        assertEquals(g.zeroY, g.y(0.0), 0.01f)
        assertEquals(g.targetY, g.y(36.0), 0.01f)
        assertTrue(g.y(18.0) < g.zeroY && g.y(18.0) > g.targetY)
        assertTrue(g.y(500.0) > 0f)
    }

    @Test
    fun theHomeHazeIsFaintAndBreathesFasterWhileConnecting() {
        val times = (0..2_000).map { it / 100f }
        val thinkPeak = times.maxOf { hazeBreath(HazeState.THINK, it) }
        assertTrue(HOME_HAZE_STRENGTH * thinkPeak < thinkPeak / 2)
        fun peaks(state: HazeState) = times.windowed(3).count { (a, b, c) -> hazeBreath(state, b) > hazeBreath(state, a) && hazeBreath(state, b) >= hazeBreath(state, c) }
        assertTrue(peaks(HazeState.THINK) > peaks(HazeState.IDLE))
        assertEquals(hazeBreath(HazeState.DONE, 0f), hazeBreath(HazeState.DONE, 7f), 0f)
    }

    @Test
    fun aWaitingSurfaceFollowsTheWeightOnlyWhenAsked() {
        val g = SurfaceGeometry(width = 400f, height = 1000f, target = 250.0, endMs = 30_000)
        assertEquals(g.zeroY, surfaceLevel(SurfaceState.WAITING, 188.8, followWeight = false, geometry = g), 0.01f)
        assertEquals(g.zeroY, surfaceLevel(SurfaceState.WAITING, 0.0, followWeight = true, geometry = g), 0.01f)
        val level = surfaceLevel(SurfaceState.WAITING, 188.8, followWeight = true, geometry = g)
        assertEquals(0.755f, (g.zeroY - level) / (g.zeroY - g.targetY), 0.001f)
        assertEquals(g.y(120.0), surfaceLevel(SurfaceState.POURING, 120.0, followWeight = false, geometry = g), 0.01f)
    }

    @Test
    fun theTimeAxisLeavesRoomPastThePlanAndThePour() {
        val plan = listOf(PlanPoint(30_000, 320.0))
        assertTrue(SurfaceGeometry.of(400f, 1000f, 320.0, plan, 10_000).endMs > 30_000)
        assertTrue(SurfaceGeometry.of(400f, 1000f, 320.0, plan, 90_000).endMs > 90_000)
    }

    @Test
    fun aRecipePlanRampsToEachPourAndHoldsThroughWaits() {
        val steps = listOf(
            RecipeStep(StepKind.BLOOM, 40.0, 0),
            RecipeStep(StepKind.WAIT, null, 30_000),
            RecipeStep(StepKind.POUR, 300.0, 45_000),
        )
        val plan = planOf(steps)
        assertEquals(listOf(0L to 0.0, 30_000L to 40.0, 45_000L to 40.0), plan.take(3).map { it.atMs to it.grams })
        assertEquals(300.0, plan.last().grams, 0.0)
        assertTrue(plan.last().atMs > 45_000)
    }

    @Test
    fun theLiveCurveKeepsAboutFourPointsASecondAndClearsBeforeTheNextBrew() {
        var state = BrewUiState(BrewMode.FILTER)
        for (ms in 0L..2_000L step 50) state = state.withSessionState(reading(BrewPhase.BREWING, ms, ms / 10.0), emptyList())
        assertEquals(9, state.curve.size)
        assertEquals(2_000L, state.curve.last().atMs)
        state = state.withSessionState(reading(BrewPhase.READY, 0, 0.0), emptyList())
        assertTrue(state.curve.isEmpty())
    }

    @Test
    fun textReadsOverTheLiquidInEveryPalette() {
        for (palette in Palette.entries) for (dark in listOf(false, true)) {
            val liquid = energyHues(palette, dark).liquid
            val scheme = colorScheme(palette, dark)
            for (text in listOf(scheme.onSurface, scheme.onSurfaceVariant, scheme.primary)) {
                assertTrue("$palette $dark", contrast(text, liquid) >= 4.5)
            }
        }
    }

    private fun reading(phase: BrewPhase, ms: Long, grams: Double) =
        BrewReadingState(
            command = null, phase = phase, tareTimedOut = false, weightGrams = grams, flowGramsPerSecond = 1.0, elapsedMs = ms,
            pauseRemainingMs = null, guide = null, guideEvents = emptyList(), returnedToPreparation = false, filterLiftEndsBrew = false,
        )

    private fun contrast(a: Color, b: Color): Double {
        val hi = maxOf(a.luminance(), b.luminance()) + 0.05
        val lo = minOf(a.luminance(), b.luminance()) + 0.05
        return (hi / lo).toDouble()
    }
}
