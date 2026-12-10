package dev.mateux.caparao

import org.junit.experimental.categories.Category
import android.content.Context
import android.util.SizeF
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.analytics.AnalyticsViewModel
import dev.mateux.caparao.ui.analytics.CoffeeSummary
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@Category(RobolectricTest::class)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AnalyticsWidgetLayoutTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val now = Instant.parse("2026-11-16T15:00:00Z")
    private val brew = Brew("widget", BrewMode.FILTER, now.minusSeconds(7200).toEpochMilli(), 180_000, 18.0, 300.0, null, 1.5, 2.0, false)
    private val state by lazy { AnalyticsViewModel.summarize(listOf(brew), emptyList(), now, ZoneId.of("UTC")) }
    private val provider = AnalyticsWidgetProvider()

    @Test
    fun sizeBucketsSelectWideExpandedAndSquareLayouts() {
        assertEquals(R.layout.widget_analytics_wide, provider.layoutForSize(SizeF(340f, 110f)))
        assertEquals(R.layout.widget_analytics_wide, provider.layoutForSize(SizeF(396f, 254f)))
        assertEquals(R.layout.widget_analytics_expanded, provider.layoutForSize(SizeF(396f, 381f)))
        assertEquals(R.layout.widget_analytics_square, provider.layoutForSize(SizeF(220f, 220f)))
        assertEquals(R.layout.widget_analytics_square, provider.layoutForSize(SizeF(230f, 110f)))
        assertEquals(R.layout.widget_analytics_square, provider.layoutForSize(SizeF(200f, 254f)))
    }

    @Test
    fun emptyStateShowsTheStartBrewActionAtEverySize() {
        for (size in listOf(SizeF(340f, 110f), SizeF(340f, 165f), SizeF(220f, 220f))) {
            val root = provider.viewsForSize(context, 1, emptyList(), AnalyticsViewModel.summarize(emptyList(), emptyList(), now), size).apply(context, null)
            assertEquals(View.VISIBLE, root.findViewById<View>(R.id.analytics_widget_empty).visibility)
            assertEquals(View.GONE, root.findViewById<View>(R.id.analytics_widget_content).visibility)
            assertTrue(root.findViewById<View>(R.id.analytics_widget_start_brew).hasOnClickListeners())
        }
    }

    @Test
    fun bedtimeOverTargetHasAnAccessibleExplanation() {
        val highState = state.copy(caffeine = state.caffeine.copy(bedtimeMg = 51))
        val root = provider.viewsForSize(context, 1, listOf(brew), highState, SizeF(340f, 110f)).apply(context, null)
        val bedtime = root.findViewById<TextView>(R.id.analytics_widget_bedtime)
        assertEquals(context.getString(R.string.analytics_widget_bedtime_high_description, 51), bedtime.contentDescription)
    }

    @Test
    fun deltaUsesThisWeekMinusLastWeekAndArrowMatchesItsSign() {
        val sample = state.copy(thisWeek = CoffeeSummary(grams = 38.0), lastWeek = CoffeeSummary(grams = 266.0))
        val root = provider.viewsForSize(context, 1, listOf(brew), sample, SizeF(340f, 110f)).apply(context, null)
        assertEquals("38 g", root.findViewById<TextView>(R.id.analytics_widget_week).text)
        assertEquals("↓ 228 g", root.findViewById<TextView>(R.id.analytics_widget_delta).text)

        val previous = sample.copy(thisWeek = CoffeeSummary(grams = 266.0), lastWeek = CoffeeSummary(grams = 38.0))
        val reversed = provider.viewsForSize(context, 1, listOf(brew), previous, SizeF(340f, 110f)).apply(context, null)
        assertEquals("↑ 228 g", reversed.findViewById<TextView>(R.id.analytics_widget_delta).text)
    }

    @Test
    fun chartWindowRunsFromTheFirstBrewPastNowToBedtime() {
        val chartNow = Instant.parse("2026-11-17T15:00:00Z")
        val morning = brew.copy(id = "morning", startedAt = chartNow.minusSeconds(6 * 3600L).toEpochMilli())
        val afternoon = brew.copy(id = "afternoon", startedAt = chartNow.minusSeconds(2 * 3600L).toEpochMilli())
        val chartState = AnalyticsViewModel.summarize(listOf(morning, afternoon), emptyList(), chartNow, ZoneId.of("UTC"))
        val nowMinutes = 15 * 60
        val (startHour, bedtimeHour) = AnalyticsWidgetProvider.chartWindowHours(chartState, nowMinutes, 23 * 60)
        assertTrue(startHour < nowMinutes / 60.0)
        assertTrue(nowMinutes / 60.0 < bedtimeHour)
        assertEquals(23.0, bedtimeHour, 0.0)
    }
}
