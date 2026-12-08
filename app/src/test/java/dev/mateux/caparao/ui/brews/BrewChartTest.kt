package dev.mateux.caparao.ui.brews

import android.content.Context
import android.provider.Settings
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.R
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewSample
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.StepKind
import dev.mateux.caparao.ui.components.BrewTarget
import dev.mateux.caparao.ui.components.OverlapChart
import dev.mateux.caparao.ui.components.curvePath
import dev.mateux.caparao.ui.components.rememberDrawIn
import dev.mateux.caparao.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "en")
class BrewChartTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun thePathFollowsEverySample() {
        val path = curvePath(listOf(Offset(1f, 2f), Offset(30f, 40f), Offset(90f, 20f)))
        assertEquals(Rect(1f, 2f, 90f, 40f), path.getBounds())
    }

    @Test
    fun anEspressoIsComparedWithItsYieldAndWindow() {
        val target = BrewTarget.of(espresso)
        assertEquals(1.2, target.yieldDifference(brew(yieldGrams = 37.2, durationMs = 28_000))!!, 1e-9)
        assertEquals(0L, target.timeDifferenceMs(brew(durationMs = 28_000)))
        assertEquals(-3_000L, target.timeDifferenceMs(brew(durationMs = 22_000)))
        assertEquals(4_000L, target.timeDifferenceMs(brew(durationMs = 34_000)))
    }

    @Test
    fun aFilterRecipeTargetsItsLastPour() {
        val recipe = espresso.copy(
            mode = BrewMode.FILTER, targetMinMs = null, targetMaxMs = null,
            steps = listOf(RecipeStep(StepKind.BLOOM, 40.0, 0), RecipeStep(StepKind.POUR, 250.0, 45_000)),
        )
        val target = BrewTarget.of(recipe)
        assertEquals(250.0, target.yieldGrams!!, 0.0)
        assertEquals(target.plan.last().atMs, target.minMs)
    }

    @Test
    fun aManualBrewHasNothingToCompare() {
        val target = BrewTarget.of(null)
        assertNull(target.yieldDifference(brew()))
        assertNull(target.timeDifferenceMs(brew()))
        assertTrue(target.plan.isEmpty())
    }

    @Test
    fun theChartSaysHowFarTheBrewWasFromTheTarget() {
        compose.setContent { AppTheme { OverlapChart(samples, brew(yieldGrams = 37.2, durationMs = 34_000), BrewTarget.of(espresso)) } }
        compose.onNodeWithTag("brew-curve").assertContentDescriptionEquals(context.getString(R.string.brew_chart_target, "+1.2 g", "+4 s"))
    }

    @Test
    fun aManualBrewChartDescribesTheBrewAlone() {
        compose.setContent { AppTheme { OverlapChart(samples, brew(yieldGrams = 36.0, durationMs = 20_000), BrewTarget.of(null)) } }
        compose.onNodeWithTag("brew-curve").assertContentDescriptionEquals(context.getString(R.string.brew_chart_free, "36.0 g", "00:20"))
    }

    @Test
    fun animationsOffDrawTheWholeCurveAtOnce() {
        val resolver = context.contentResolver
        val before = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        try {
            var progress = 0f
            compose.setContent { AppTheme { progress = rememberDrawIn(Unit).value } }
            compose.waitForIdle()
            assertEquals(1f, progress, 0f)
        } finally {
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, before)
        }
    }

    private fun brew(yieldGrams: Double = 36.0, durationMs: Long = 28_000) = Brew(
        id = "b", mode = BrewMode.ESPRESSO, startedAt = 0, durationMs = durationMs, doseGrams = 18.0, yieldGrams = yieldGrams,
        timeToFirstDropMs = 5_000, flowAvgGramsPerSecond = 1.5, flowPeakGramsPerSecond = 2.0, interrupted = false,
    )

    private companion object {
        val espresso = Recipe(
            id = "e", name = "Espresso", mode = BrewMode.ESPRESSO, method = "Espresso", doseGrams = 18.0, targetRatio = 2.0,
            targetMinMs = 25_000, targetMaxMs = 30_000, steps = emptyList(), createdAt = 0, updatedAt = 0,
        )
        val samples = listOf(BrewSample(0, 0.0, 0.0), BrewSample(10_000, 18.0, 1.8), BrewSample(20_000, 36.0, 0.0))
    }
}
