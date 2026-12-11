package dev.mateux.caparao.ui.screens
import org.junit.experimental.categories.Category
import dev.mateux.caparao.RobolectricTest
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.foundation.layout.size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.R
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.CoffeeBag
import androidx.compose.ui.test.onAllNodesWithText
import kotlinx.coroutines.runBlocking
import dev.mateux.caparao.ui.format.Format
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@Category(RobolectricTest::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenBrewsTests(lang: String, theme: String) : ScreenTestSupport(lang, theme) {
    @Test
    fun aLongListHidesTheBarAfterScrollingItsHeightAndADownwardDragBringsItBack() {
        val now = System.currentTimeMillis()
        runBlocking { CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag("robusta", "Robusta", weightGrams = 250.0, createdAt = now)) }
        repeat(20) { linkBrew("long-list-$it", "robusta", 18.0) }
        open("press-ramp", 38_300)
        val brewsTab = hasText(text(R.string.tab_brews)) and isSelectable()
        compose.onNode(brewsTab).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Robusta", substring = true), 5_000)
        compose.onAllNodesWithText("Robusta", substring = true)[2].performTouchInput { swipe(center, center - Offset(0f, 900f)) }
        compose.waitForIdle()
        compose.onNode(brewsTab).assertDoesNotExist()
        compose.onAllNodesWithText("Robusta", substring = true)[0].performTouchInput { swipe(center, center + Offset(0f, 300f)) }
        compose.waitForIdle()
        compose.onNode(brewsTab).assertIsDisplayed()
    }

    @Test
    fun longPressDoesNotSelectAndTapOpensDetail() {
        val saved = listOf(Triple(238.0, 185_000L, 4), Triple(245.0, 200_000L, 3), Triple(250.0, 178_000L, 5))
        runBlocking {
            saved.forEachIndexed { i, (water, duration, rating) ->
                val brew = Brew(
                    "saved-$i", BrewMode.FILTER, BREWED_AT - (2 - i) * 86_400_000L, duration, 15.0, water, null, water / (duration / 1000.0), 6.0,
                    interrupted = false, recipeId = "screen-test-v60", recipeName = "V60", rating = rating,
                )
                brews.save(brew, curve(water, duration))
            }
        }
        open("press-ramp", 0)
        click(R.string.tab_brews)
        val rowText = { water: Double ->
            "${Format.grams(15.0, locale)} ${text(R.string.unit_grams)} → ${Format.grams(water, locale)}"
        }
        val row = { water: Double ->
            compose.onNodeWithText(
                rowText(water),
                substring = true,
                useUnmergedTree = true,
            )
        }
        compose.waitUntilAtLeastOneExists(hasText(rowText(250.0), substring = true), 5_000)
        row(250.0).performTouchInput { longClick() }
        waitForBrewDetail()
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(rowText(250.0), substring = true), 5_000)
        row(250.0).performClick()
        waitForBrewDetail()
        compose.onNodeWithText(text(R.string.brew_notes)).assertExists()
        compose.waitForIdle()
    }

    private fun save(id: String, daysAgo: Int, bagId: String? = null, ratedAt: Long? = null, rating: Int? = null, recipe: String = "V60") = runBlocking {
        brews.save(
            Brew(
                id, BrewMode.FILTER, BREWED_AT - daysAgo * 86_400_000L, 185_000, 15.0, 240.0 + daysAgo, null, 1.3, 6.0, interrupted = false,
                recipeName = recipe, bagId = bagId, ratedAt = ratedAt, rating = rating, grind = "22",
                taste = if (ratedAt != null) dev.mateux.caparao.model.BrewTaste.BALANCED else null,
            ),
            curve(240.0, 185_000),
        )
    }

    @Test
    fun aBrewSentWhileTheListIsOpenSweepsOnceAndSaysSynced() {
        save("sent-before", 1, ratedAt = BREWED_AT, rating = 3)
        save("sent-now", 0, ratedAt = BREWED_AT, rating = 4)
        runBlocking { brews.markSynced("sent-before", BREWED_AT, 0) }
        open("press-ramp", 0)
        click(R.string.tab_brews)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.synced), substring = true), 5_000)
        compose.onNodeWithTag("send-sweep", useUnmergedTree = true).assertDoesNotExist()
        runBlocking { brews.markSynced("sent-now", BREWED_AT, 0) }
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.synced), substring = true, useUnmergedTree = true).fetchSemanticsNodes().size == 2 }
        compose.onAllNodesWithTag("send-sweep", useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun ratedBrewsHideTheToRateSection() {
        save("rated", 0, ratedAt = BREWED_AT, rating = 4)
        open("press-ramp", 0)
        click(R.string.tab_brews)
        compose.waitUntilAtLeastOneExists(hasText(context.getString(R.string.brew_row_grind, "22"), substring = true), 5_000)
        compose.onNodeWithText(text(R.string.brews_to_rate)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.brew_rate)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.brew_taste_balanced), substring = true, useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription(context.getString(R.string.rating_stars, 4), useUnmergedTree = true).assertExists()
        compose.onNodeWithText("${text(R.string.no_bag)} · V60", useUnmergedTree = true).assertExists()
    }

    @Test
    fun toRateSectionOpensTheRating() {
        save("rated", 1, ratedAt = BREWED_AT, rating = 5)
        save("pending", 0)
        open("press-ramp", 0)
        click(R.string.tab_brews)
        waitFor(R.string.brews_to_rate)
        compose.onNodeWithTag("brew-to-rate").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.brews_rated)).assertExists()
        compose.onAllNodesWithText(text(R.string.brew_rate)).assertCountEquals(1)
        click(R.string.brew_rate)
        waitFor(R.string.brew_taste_balanced)
    }

    @Test
    fun filtersTheListByCoffee() {
        seedCoffeeBags()
        val long = "Fazenda Santa Clara do Caparaó lote 12 catuaí amarelo fermentado"
        runBlocking { CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag("bag-3", long, weightGrams = 250.0, createdAt = 1)) }
        save("one", 0, bagId = "bag-1", recipe = "Melitta 102 da manhã com bloom longo e três despejos")
        save("two", 1, bagId = "bag-3")
        save("three", 2)
        open("press-ramp", 0)
        click(R.string.tab_brews)
        waitFor(R.string.filter_all)
        compose.onNode(hasText(text(R.string.filter_all)) and isSelected()).assertExists()
        compose.onNodeWithText("$long · V60", useUnmergedTree = true).assertIsDisplayed()
        compose.onAllNodesWithText(text(R.string.brew_rate)).assertCountEquals(3)
        compose.onNode(hasText("Caparaó natural") and isSelectable()).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.brew_rate)).fetchSemanticsNodes().size == 1 }
        compose.onNodeWithText("Caparaó natural · Melitta", substring = true, useUnmergedTree = true).assertIsDisplayed()
        compose.onNode(hasText("Mantiqueira") and isSelectable()).performClick()
        waitFor(R.string.brews_filter_empty)
        click(R.string.filter_all)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.brew_rate)).fetchSemanticsNodes().size == 3 }
    }
}

private const val BREWED_AT = 1_791_793_800_000L

@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class BrewsEnLightTest : ScreenBrewsTests("en", "light")

