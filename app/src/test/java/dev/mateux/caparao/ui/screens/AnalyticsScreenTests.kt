package dev.mateux.caparao.ui.screens

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import dev.mateux.caparao.R
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.ui.analytics.AnalyticsViewModel
import dev.mateux.caparao.data.local.CoffeeBagRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
class AnalyticsScreenTests : ScreenTestSupport("en", "light") {
    @Test fun weeklySummaryUsesPhoneZoneAndPerBagCaffeine() {
        val zone = ZoneId.of("America/Sao_Paulo")
        val monday = Instant.parse("2026-11-16T03:00:00Z")
        fun brew(id: String, at: Instant, dose: Double, bag: String?) = Brew(
            id, BrewMode.FILTER, at.toEpochMilli(), 60_000, dose, 250.0, null, 1.0, 2.0, false, bagId = bag,
        )
        val state = AnalyticsViewModel.summarize(
            listOf(
                brew("last-sunday", monday.minusSeconds(1), 20.0, "robusta"),
                brew("monday", monday, 18.0, "robusta"),
                brew("today", monday.plusSeconds(86_400), 15.0, null),
            ),
            listOf(CoffeeBag("robusta", "Blend", weightGrams = 250.0, createdAt = 0, caffeineMgPerGram = 20)),
            now = monday.plusSeconds(86_400), zone = zone,
        )
        assertEquals(2, state.thisWeek.brews)
        assertEquals(33.0, state.thisWeek.grams, 0.0)
        assertEquals(510, state.thisWeek.caffeineMg)
        assertEquals(1, state.lastWeek.brews)
        assertEquals(400, state.lastWeek.caffeineMg)
        assertEquals(150, state.todayCaffeineMg)
    }

    @Test fun analyticsTabShowsWeeklySummaryAndFifthDestination() {
        val now = System.currentTimeMillis()
        runBlocking { CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag("robusta", "Robusta", weightGrams = 250.0, createdAt = now, caffeineMgPerGram = 20)) }
        linkBrew("analytics-brew", "robusta", 18.0)
        open("press-ramp", 38_300)
        compose.onNode(hasText(text(R.string.tab_analytics)) and isSelectable()).performClick()
        compose.onNodeWithText(text(R.string.analytics_this_week)).assertExists()
        compose.waitUntilAtLeastOneExists(hasText("360 ${text(R.string.unit_mg)}"), 5_000)
        compose.onNode(hasText(text(R.string.tab_analytics)) and isSelectable()).assertIsDisplayed()
    }

    @Test fun aDayWithoutCoffeeSaysSoAndStartsABrewFromHome() {
        open("press-ramp", 38_300)
        compose.onNode(hasText(text(R.string.tab_analytics)) and isSelectable()).performClick()
        compose.onNodeWithText(text(R.string.analytics_nothing_today)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.analytics_empty_line)).assertIsDisplayed()
        compose.onNodeWithTag("caffeine-now").assertTextContains("0", substring = true)
        compose.onAllNodes(hasContentDescription(text(R.string.analytics_over_50), substring = true)).assertCountEquals(0)
        compose.onNodeWithText(text(R.string.analytics_widget_start_brew)).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("live-weight"), 5_000)
    }

    @Test fun aDayWithCoffeeSummarisesTheChartAndCountsTheWeek() {
        val now = System.currentTimeMillis()
        runBlocking { CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag("robusta", "Robusta", weightGrams = 250.0, createdAt = now, caffeineMgPerGram = 20)) }
        linkBrew("analytics-brew", "robusta", 18.0)
        open("press-ramp", 38_300)
        compose.onNode(hasText(text(R.string.tab_analytics)) and isSelectable()).performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.analytics_caffeine_now)), 5_000)
        val bedtime = text(R.string.analytics_chart_summary).substringBefore("%1")
        compose.onNode(hasContentDescription(bedtime, substring = true)).assertExists()
        val today = java.time.LocalDate.now().dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, context.resources.configuration.locales[0])
        compose.onNodeWithTag("week-days").assert(hasContentDescription("$today 1", substring = true))
        compose.onNodeWithText(context.resources.getQuantityString(R.plurals.week_brews, 1, 1)).assertExists()
    }

    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    @Test fun navigationBarStaysWhenAnalyticsHasNothingToScroll() {
        open("press-ramp", 38_300)
        val analyticsTab = hasText(text(R.string.tab_analytics)) and isSelectable()
        compose.onNode(analyticsTab).performClick()
        compose.onNodeWithText(text(R.string.analytics_nothing_today)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.analytics_this_week)).performTouchInput { swipe(center, center - Offset(0f, 600f)) }
        compose.waitForIdle()
        compose.onNode(analyticsTab).assertIsDisplayed()
    }

    @Config(qualifiers = "w411dp-h1500dp-xxhdpi")
    @Test fun navigationBarStaysWhenTheChartLeavesLessThanTheBarToScroll() {
        val now = System.currentTimeMillis()
        runBlocking { CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag("robusta", "Robusta", weightGrams = 250.0, createdAt = now, caffeineMgPerGram = 20)) }
        linkBrew("analytics-brew", "robusta", 18.0)
        open("press-ramp", 38_300)
        val analyticsTab = hasText(text(R.string.tab_analytics)) and isSelectable()
        compose.onNode(analyticsTab).performClick()
        compose.waitUntilAtLeastOneExists(hasText("360 ${text(R.string.unit_mg)}"), 5_000)
        repeat(3) {
            compose.onNodeWithText(text(R.string.analytics_this_week)).performTouchInput { swipe(center, center - Offset(0f, 600f)) }
            compose.waitForIdle()
        }
        compose.onNode(analyticsTab).assertIsDisplayed()
    }

    @Test fun bedtimeSettingUsesTimePickerAndPersistsChoice() {
        open("press-ramp", 38_300)
        click(R.string.tab_settings)
        compose.onNodeWithText(text(R.string.settings_brewing)).assertExists()
        compose.onNodeWithText(text(R.string.settings_analytics)).assertExists()
        compose.onNodeWithText(text(R.string.settings_your_data)).assertExists()
        compose.onNodeWithText(text(R.string.rating_reminder_settings)).assertExists()
        compose.onNodeWithText(text(R.string.analytics_bedtime)).performScrollTo().performClick()
        assertEquals(23 * 60, settings.analytics.bedtimeMinutes)
    }

    @Test fun bedtimeModelIncludesYesterdayAndFindsPeakAndLastCoffeeTime() {
        val zone = ZoneId.of("UTC")
        val today = Instant.parse("2026-11-16T12:00:00Z")
        fun brew(id: String, at: Instant, dose: Double) = Brew(id, BrewMode.FILTER, at.toEpochMilli(), 60_000, dose, 250.0, null, 1.0, 2.0, false)
        val state = AnalyticsViewModel.summarize(
            listOf(brew("yesterday", today.minusSeconds(20 * 3600), 10.0), brew("today", today.minusSeconds(3600), 10.0)),
            emptyList(), today, zone, 23 * 60,
        ).caffeine
        assertEquals(1, state.todayBrews)
        assertTrue(state.nowMg > 0)
        assertTrue(state.bedtimeMg > 0)
        assertTrue(state.points.maxOf { it.mg } > state.points.first().mg)
        assertTrue(state.lastCoffeeByMinutes != null)
    }

    @Test fun bedtimeOver50IsReportedForLargeDose() {
        val now = Instant.parse("2026-11-16T12:00:00Z")
        val brew = Brew("today", BrewMode.FILTER, now.minusSeconds(3600).toEpochMilli(), 60_000, 100.0, 250.0, null, 1.0, 2.0, false)
        val state = AnalyticsViewModel.summarize(listOf(brew), emptyList(), now, ZoneId.of("UTC"), 23 * 60).caffeine
        assertTrue(state.bedtimeMg > 50)
    }

    @Test fun bedtimeOver50ShowsWarningOnceAndKeepsEstimateVisible() {
        val now = System.currentTimeMillis()
        runBlocking { CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag("robusta", "Robusta", weightGrams = 250.0, createdAt = now, caffeineMgPerGram = 20)) }
        linkBrew("large-caffeine-brew", "robusta", 20.0)
        open("press-ramp", 38_300)
        compose.onNode(hasText(text(R.string.tab_analytics)) and isSelectable()).performClick()
        val warning = text(R.string.analytics_over_50)
        compose.waitUntilAtLeastOneExists(hasText(warning), 5_000)
        compose.onAllNodesWithText(warning).assertCountEquals(1)
        compose.onNode(hasText("At bedtime: about", substring = true)).assertIsDisplayed()
    }

    @Test fun editingCoffeeCaffeineStoresTheChosenRate() {
        val now = System.currentTimeMillis()
        runBlocking { CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag("robusta", "Robusta", weightGrams = 250.0, createdAt = now)) }
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        compose.onNodeWithText("Robusta").performClick()
        coffeeMenu(R.string.edit)
        compose.waitUntilAtLeastOneExists(hasTestTag("coffee-segment-bag"), 5_000)
        compose.onNodeWithTag("coffee-segment-bag").performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.coffee_robusta)) and isToggleable(), 5_000)
        compose.onNode(hasText(text(R.string.coffee_robusta)) and isToggleable()).performScrollTo().performClick()
        click(R.string.save)
        compose.waitUntil(5_000) { runBlocking { CoffeeBagRepository(db.coffeeBags()).get("robusta")?.caffeineMgPerGram } == 20 }
        assertEquals(20, runBlocking { CoffeeBagRepository(db.coffeeBags()).get("robusta")!!.caffeineMgPerGram })
    }
}
