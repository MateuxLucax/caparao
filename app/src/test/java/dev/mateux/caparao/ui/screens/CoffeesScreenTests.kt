package dev.mateux.caparao.ui.screens
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.R
import dev.mateux.caparao.data.local.BrewEntity
import dev.mateux.caparao.data.local.BuiltInRecipes
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewTaste
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.ui.coffees.estimatedDaysLeft
import dev.mateux.caparao.ui.coffees.CoffeeBagsViewModel
import dev.mateux.caparao.ui.coffees.CoffeeEditorViewModel
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.cancel
import dev.mateux.caparao.ui.theme.AppTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneId
import androidx.compose.ui.test.onRoot

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenCoffeesTests(lang: String, theme: String) : ScreenTestSupport(lang, theme) {
    @Test
    fun estimatedDaysLeftRequiresRecentUsesAndRemainingCoffee() {
        val day = 86_400_000L
        val now = 14 * day
        fun brew(id: String, daysAgo: Int, dose: Double = 10.0) = Brew(
            id = id, mode = BrewMode.FILTER, startedAt = now - daysAgo * day, durationMs = 60_000,
            doseGrams = dose, yieldGrams = 150.0, timeToFirstDropMs = null, flowAvgGramsPerSecond = 1.0,
            flowPeakGramsPerSecond = 2.0, interrupted = false,
        )
        assertNull(estimatedDaysLeft(100.0, listOf(brew("one", 1), brew("two", 2)), now))
        assertEquals(1, estimatedDaysLeft(30.0, listOf(brew("a", 1), brew("b", 1), brew("c", 1)), now))
        assertNull(estimatedDaysLeft(0.0, listOf(brew("a", 1), brew("b", 1), brew("c", 1)), now))
        assertNull(estimatedDaysLeft(100.0, listOf(brew("old-a", 16), brew("old-b", 17), brew("old-c", 18)), now))
        assertEquals(0, estimatedDaysLeft(1.0, listOf(brew("a", 1), brew("b", 1), brew("c", 1)), now))
        assertEquals(1, estimatedDaysLeft(30.0, emptyList(), now, listOf(10 to now - day, 10 to now - day, 10 to now)))
    }

    @Test
    fun coffeeBackRowsKeepThePickAndTheXClosesFromCoffee() {
        seedCoffeeBags()
        espressoDose()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.milestone_coffee)), 5_000)
        click(R.string.next)
        waitFor(R.string.coffee_step_title)
        compose.onNodeWithText("Mantiqueira").performClick()
        click(R.string.next)
        compose.waitUntilAtLeastOneExists(hasTestTag("weigh-step-next"), 5_000)
        tapBack()
        waitFor(R.string.coffee_step_title)
        compose.onNode(hasText("Mantiqueira") and isSelected()).assertExists()
        tapBack()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(text(R.string.coffee_step_title))).fetchSemanticsNodes().isEmpty() }
        compose.waitForIdle()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.free_brew)), 5_000)
        compose.onNodeWithText(text(R.string.next)).assertIsDisplayed()
        click(R.string.next)
        waitFor(R.string.coffee_step_title)
        compose.onNode(hasText("Mantiqueira") and isSelected()).assertExists()
        tapCloseBrew()
        waitForBrewClosed()
    }

    @Test
    fun coffeeStepBeforeTheBeansInEspresso() = coffeeStepBeforeTheBeans("synthetic-espresso") { click(R.string.mode_espresso) }

    @Test
    fun coffeeStepBeforeTheBeansInFilter() = coffeeStepBeforeTheBeans("synthetic-filter-lift") { click(R.string.mode_filter) }

    @Test
    fun coffeeStepBeforeTheBeansInFrenchPress() = coffeeStepBeforeTheBeans("synthetic-french-press") {
        compose.onNodeWithContentDescription(text(R.string.mode_french_press)).performClick()
    }

    @Test
    fun coffeeOriginFieldsSaveRenderAndRejectAltitudeOutsideRange() {
        val now = System.currentTimeMillis()
        runBlocking { CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag(
            "origin-coffee", "Origin coffee", country = "Brazil", region = "Alta Mogiana", farm = "Fazenda X",
            variety = "Topázio", process = "Natural", altitudeMeters = 1100, weightGrams = 250.0, createdAt = now,
        )) }
        open("press-ramp", 38_300)
        clickLast(R.string.tab_coffees)
        compose.waitUntilAtLeastOneExists(hasText("Origin coffee", substring = true), 5_000)
        compose.onNodeWithText("Origin coffee", substring = true).performClick()
        waitFor(R.string.coffee_open_another_bag)
        compose.onNodeWithText(text(R.string.coffee_country) + ":", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Fazenda X", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Fazenda X", substring = true).assertIsDisplayed()
        coffeeMenu(R.string.edit)
        waitFor(R.string.coffee_edit)
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_name))).assertIsDisplayed()
        compose.onNodeWithTag("coffee-segment-origin").performClick()
        waitFor(R.string.coffee_step_origin_title)
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_region))).performScrollTo().performTextReplacement("Alta")
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_region))).assertTextContains("Alta")
        compose.onNode(hasSetTextAction() and hasContentDescription(text(R.string.coffee_altitude))).performScrollTo().performTextReplacement("3001")
        compose.onNode(hasSetTextAction() and hasContentDescription(text(R.string.coffee_altitude))).assertTextContains("")
    }

    @Test
    fun coffeeBagAddScreen() {
        open("press-ramp", 38_300)
        clickLast(R.string.tab_coffees)
        waitFor(R.string.coffees_empty)
        compose.onNodeWithContentDescription(text(R.string.coffee_add)).performClick()
        waitFor(R.string.coffee_start_title)
        compose.onNodeWithTag("coffee-bag-editor").assertIsDisplayed()
        compose.onNodeWithTag("coffee-label-camera").assertIsDisplayed()
        compose.onNodeWithTag("coffee-step-progress").assertDoesNotExist()
        compose.onNodeWithText(text(R.string.tab_home)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.tab_brews)).assertDoesNotExist()
        compose.onNodeWithContentDescription(text(R.string.tab_settings)).assertDoesNotExist()
        click(R.string.coffee_fill_by_hand)
        waitFor(R.string.coffee_step_coffee_text)
        compose.onNodeWithTag("coffee-step-progress")
            .assert(hasContentDescription(context.getString(R.string.coffee_step_progress, 1, 5, text(R.string.coffee_section))))
        compose.onNodeWithTag("coffee-save-now").assertIsNotEnabled()
        compose.onNodeWithTag("coffee-next").assertIsNotEnabled()
        compose.onNodeWithTag("coffee-skip").assertDoesNotExist()
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_name))).performTextReplacement("Mantiqueira")
        compose.onNodeWithTag("coffee-next").assertIsNotEnabled()
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_roaster))).performTextReplacement("Torra Alta")
        compose.onNodeWithTag("coffee-save-now").assertIsEnabled()
        compose.onNodeWithTag("coffee-next").performClick()
        waitFor(R.string.coffee_step_origin_title)
        compose.onNodeWithTag("coffee-skip").performClick()
        waitFor(R.string.coffee_step_bag_title)
        compose.onNode(hasSetTextAction() and hasContentDescription(text(R.string.coffee_weight))).assertTextContains("250")
        compose.onNodeWithTag("coffee-weight-from").assertDoesNotExist()
        compose.onNodeWithTag("coffee-next").performClick()
        waitFor(R.string.coffee_step_tasting_title)
        compose.onNodeWithText(text(R.string.tasting_chocolate)).performClick()
        compose.onNodeWithTag("coffee-next").performClick()
        waitFor(R.string.coffee_step_review_title)
        compose.onNodeWithTag("coffee-save-now").assertDoesNotExist()
        compose.onNodeWithTag("coffee-review-coffee").assert(hasText("Mantiqueira", substring = true)).assert(hasText("Torra Alta", substring = true))
        compose.onNodeWithTag("coffee-review-origin").assert(hasText(text(R.string.coffee_step_empty), substring = true))
        compose.onNodeWithTag("coffee-review-bag").assert(hasText("250 g", substring = true))
        compose.onNodeWithTag("coffee-review-tasting").assert(hasText(text(R.string.tasting_chocolate), substring = true))
        compose.onNodeWithTag("coffee-save").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("coffee-bag-editor").fetchSemanticsNodes().isEmpty() }
        clickLast(R.string.tab_coffees)
        compose.waitUntilAtLeastOneExists(hasText("Mantiqueira", substring = true), 5_000)
        compose.onNodeWithText("Mantiqueira", substring = true).assertIsDisplayed()
    }

    @Test
    fun aCoffeeSavesFromItsFirstStep() {
        open("press-ramp", 38_300)
        clickLast(R.string.tab_coffees)
        waitFor(R.string.coffees_empty)
        compose.onNodeWithContentDescription(text(R.string.coffee_add)).performClick()
        click(R.string.coffee_fill_by_hand)
        waitFor(R.string.coffee_step_coffee_text)
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_name))).performTextReplacement("Quick coffee")
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_roaster))).performTextReplacement("Torra Alta")
        compose.onNodeWithTag("coffee-save-now").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("coffee-bag-editor").fetchSemanticsNodes().isEmpty() }
        compose.waitUntil(5_000) { runBlocking { CoffeeBagRepository(db.coffeeBags()).bags.first() }.any { it.name == "Quick coffee" } }
        val saved = runBlocking { CoffeeBagRepository(db.coffeeBags()).bags.first() }.single { it.name == "Quick coffee" }
        assertEquals("Torra Alta", saved.roaster)
        assertEquals(250.0, saved.weightGrams, 0.0)
    }

    @Test
    fun theBagStepStartsFromTheRoastersLastBag() {
        val now = System.currentTimeMillis()
        runBlocking {
            val bags = CoffeeBagRepository(db.coffeeBags())
            bags.save(CoffeeBag("aurora", "Aurora", roaster = "Café Aurora", weightGrams = 340.0, createdAt = now - 1_000))
            bags.save(CoffeeBag("other", "Other", roaster = "Torra Alta", weightGrams = 500.0, createdAt = now))
        }
        open("press-ramp", 38_300)
        clickLast(R.string.tab_coffees)
        compose.waitUntilAtLeastOneExists(hasText("Aurora", substring = true), 5_000)
        compose.onNodeWithContentDescription(text(R.string.coffee_add)).performClick()
        click(R.string.coffee_fill_by_hand)
        waitFor(R.string.coffee_step_coffee_text)
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_name))).performTextReplacement("Second Aurora")
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_roaster))).performTextReplacement("Café Aurora")
        compose.onNodeWithTag("coffee-segment-bag").performClick()
        waitFor(R.string.coffee_step_bag_title)
        compose.onNode(hasSetTextAction() and hasContentDescription(text(R.string.coffee_weight))).assertTextContains("340")
        compose.onNodeWithText(context.getString(R.string.coffee_weight_from_roaster, "Café Aurora")).assertIsDisplayed()
        compose.onNode(hasSetTextAction() and hasContentDescription(text(R.string.coffee_weight))).performTextReplacement("1000")
        compose.onNodeWithTag("coffee-weight-from").assertDoesNotExist()
    }

    @Test
    fun recognizedLabelTextFillsOnlyMissingSupportedFields() {
        val today = LocalDate.of(2026, 11, 16)
        val lines = listOf(
            dev.mateux.caparao.model.LabelLine("Torra Alta", 40f),
            dev.mateux.caparao.model.LabelLine("Torrado em 12/11/2026", 30f),
            dev.mateux.caparao.model.LabelLine("250 g", 28f),
            dev.mateux.caparao.model.LabelLine("Chocolate", 18f),
            dev.mateux.caparao.model.LabelLine("Validade 12/11/2027", 12f),
        )
        val editor = keep {
            CoffeeEditorViewModel(
                androidx.lifecycle.SavedStateHandle(),
                dev.mateux.caparao.ui.coffees.BagForm(name = "Typed name", weight = "340"),
                dev.mateux.caparao.data.label.LabelRecognizer { lines },
            )
        }
        runBlocking { editor.readLabel(java.io.File("fake.jpg"), listOf("Torra Alta"), listOf("Chocolate"), today) }
        assertEquals("Typed name", editor.form.value.name)
        assertEquals("340", editor.form.value.weight)
        assertEquals("Torra Alta", editor.form.value.roaster)
        assertEquals(today.minusDays(4).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli(), editor.form.value.roastedAt)
        assertEquals(listOf("Chocolate"), editor.form.value.tastingNotes)
    }

    @Test
    fun unrecognizedTorraLineAppearsAsAChip() {
        val lines = listOf(
            dev.mateux.caparao.model.LabelLine("Torra Alta", 40f),
            dev.mateux.caparao.model.LabelLine("250 g", 36f),
            dev.mateux.caparao.model.LabelLine("Torrado em 10/11/2026", 32f),
            dev.mateux.caparao.model.LabelLine("Caparaó natural", 28f),
            dev.mateux.caparao.model.LabelLine("Jasmim", 24f),
        )
        val editor = keep {
            CoffeeEditorViewModel(
                androidx.lifecycle.SavedStateHandle(),
                dev.mateux.caparao.ui.coffees.BagForm(),
                dev.mateux.caparao.data.label.LabelRecognizer { lines },
            )
        }
        val bags = keep { CoffeeBagsViewModel(CoffeeBagRepository(db.coffeeBags())) }
        compose.setContent { AppTheme { dev.mateux.caparao.ui.coffees.CoffeeEditorScreen(editor, bags) {} } }
        val photo = java.io.File.createTempFile("label", ".jpg")
        try {
            runBlocking { editor.readLabel(photo, emptyList(), emptyList(), LocalDate.of(2026, 11, 16)) }
            assertEquals("", editor.form.value.roaster)
            compose.onNodeWithTag("coffee-label-Torra Alta").assertIsDisplayed()
        } finally { photo.delete() }
    }

    @Test
    fun readingTheLabelSaysHowManyFieldsItFilled() {
        val editor = keep {
            CoffeeEditorViewModel(
                androidx.lifecycle.SavedStateHandle(),
                dev.mateux.caparao.ui.coffees.BagForm(),
                dev.mateux.caparao.data.label.LabelRecognizer { listOf(dev.mateux.caparao.model.LabelLine("Torra Alta", 40f)) },
            )
        }
        val bags = keep { CoffeeBagsViewModel(CoffeeBagRepository(db.coffeeBags())) }
        compose.setContent { AppTheme { dev.mateux.caparao.ui.coffees.CoffeeEditorScreen(editor, bags) {} } }
        waitFor(R.string.coffee_start_title)
        val photo = java.io.File.createTempFile("label", ".jpg")
        try {
            runBlocking { editor.readLabel(photo, listOf("Torra Alta"), emptyList(), LocalDate.of(2026, 11, 16)) }
        } finally { photo.delete() }
        assertEquals("Torra Alta", editor.form.value.roaster)
        val filled = context.resources.getQuantityString(R.plurals.coffee_label_filled, 1, 1)
        compose.waitUntilAtLeastOneExists(hasText(filled), 5_000)
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText(filled).assertIsDisplayed()
        waitFor(R.string.coffee_step_coffee_text)
    }

    @Test
    fun labelReadingKeepsExistingValuesAndAssignedChipsDoNotReturn() {
        var lines = listOf(
            dev.mateux.caparao.model.LabelLine("250 g", 20f),
            dev.mateux.caparao.model.LabelLine("Blueberry", 10f),
        )
        val editor = keep {
            CoffeeEditorViewModel(
                androidx.lifecycle.SavedStateHandle(),
                dev.mateux.caparao.ui.coffees.BagForm(id = "typed", name = "Typed coffee", roaster = "Torra Alta", weight = "340"),
                dev.mateux.caparao.data.label.LabelRecognizer { lines },
            )
        }
        val bags = keep { CoffeeBagsViewModel(CoffeeBagRepository(db.coffeeBags())) }
        compose.setContent { AppTheme { dev.mateux.caparao.ui.coffees.CoffeeEditorScreen(editor, bags) {} } }
        val photo = java.io.File.createTempFile("label", ".jpg")
        try {
            runBlocking { editor.readLabel(photo, emptyList(), emptyList(), LocalDate.of(2026, 11, 16)) }
            compose.onNodeWithTag("coffee-label-Blueberry").assertDoesNotExist()
            compose.onNodeWithTag("coffee-segment-origin").performClick()
            waitFor(R.string.coffee_step_origin_title)
            compose.onNodeWithText(text(R.string.coffee_label_review)).assertIsDisplayed()
            compose.onNodeWithTag("coffee-label-Blueberry").performClick()
            compose.onAllNodes(hasText(text(R.string.coffee_region)) and hasClickAction()).onLast().performClick()
            compose.onNodeWithTag("coffee-label-Blueberry").assertDoesNotExist()
            assertEquals("Typed coffee", editor.form.value.name)
            assertEquals("340", editor.form.value.weight)
            assertEquals("Blueberry", editor.form.value.region)
            lines = listOf(
                dev.mateux.caparao.model.LabelLine("100 g", 20f),
                dev.mateux.caparao.model.LabelLine("Blueberry", 10f),
                dev.mateux.caparao.model.LabelLine("Cherry", 8f),
            )
            runBlocking { editor.readLabel(photo, emptyList(), emptyList(), LocalDate.of(2026, 11, 16)) }
            compose.onNodeWithTag("coffee-label-Blueberry").assertDoesNotExist()
            compose.onNodeWithTag("coffee-label-Cherry").assertIsDisplayed()
            assertEquals("340", editor.form.value.weight)
            assertEquals("Blueberry", editor.form.value.region)
            runBlocking { editor.readLabel(photo, emptyList(), emptyList(), LocalDate.of(2026, 11, 16)) }
            assertEquals(dev.mateux.caparao.ui.coffees.LabelMessage.NOTHING_NEW, editor.labelDraft.value.message)
        } finally { photo.delete() }
    }

    @Test
    fun emptyOrFailedLabelRecognitionLeavesTheFormUnchanged() {
        var fail = false
        var modelUnavailable = false
        val editor = keep {
            CoffeeEditorViewModel(
                androidx.lifecycle.SavedStateHandle(),
                dev.mateux.caparao.ui.coffees.BagForm(name = "Typed coffee", weight = "340"),
                dev.mateux.caparao.data.label.LabelRecognizer {
                    when {
                        modelUnavailable -> throw dev.mateux.caparao.data.label.LabelModelUnavailableException(IllegalStateException())
                        fail -> error("recognition failed")
                        else -> emptyList()
                    }
                },
            )
        }
        val bags = keep { CoffeeBagsViewModel(CoffeeBagRepository(db.coffeeBags())) }
        compose.setContent { AppTheme { dev.mateux.caparao.ui.coffees.CoffeeEditorScreen(editor, bags) {} } }
        val photo = java.io.File.createTempFile("label", ".jpg")
        try {
            runBlocking { editor.readLabel(photo, emptyList(), emptyList()) }
            assertEquals(dev.mateux.caparao.ui.coffees.LabelMessage.COULD_NOT_READ, editor.labelDraft.value.message)
            compose.onNodeWithText(text(R.string.coffee_label_could_not_read)).assertIsDisplayed()
            fail = true
            runBlocking { editor.readLabel(photo, emptyList(), emptyList()) }
            assertEquals(dev.mateux.caparao.ui.coffees.LabelMessage.COULD_NOT_READ, editor.labelDraft.value.message)
            assertEquals("Typed coffee", editor.form.value.name)
            assertEquals("340", editor.form.value.weight)
            modelUnavailable = true
            runBlocking { editor.readLabel(photo, emptyList(), emptyList()) }
            assertEquals(dev.mateux.caparao.ui.coffees.LabelMessage.MODEL_UNAVAILABLE, editor.labelDraft.value.message)
            compose.onNodeWithText(text(R.string.coffee_label_model_unavailable)).assertIsDisplayed()
            assertEquals("Typed coffee", editor.form.value.name)
            assertEquals("340", editor.form.value.weight)
        } finally { photo.delete() }
    }

    @Test
    fun lastCoffeeRowScrollsAboveAddButton() {
        val now = System.currentTimeMillis()
        runBlocking {
            val bags = CoffeeBagRepository(db.coffeeBags())
            repeat(12) { index ->
                val last = index == 11
                bags.save(
                    CoffeeBag(
                        id = "scroll-coffee-$index",
                        name = if (last) "Last coffee" else "Scrollable coffee $index",
                        weightGrams = 250.0,
                        createdAt = if (last) now - 86_400_000 else now + index,
                    ),
                )
            }
        }
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        compose.onNodeWithTag("coffees-list").performScrollToIndex(11)
        val lastCoffee = compose.onNodeWithTag("coffee-row-scroll-coffee-11")
        lastCoffee.assert(hasText("Last coffee"))
        lastCoffee.assertIsDisplayed()
        val fabTop = compose.onNodeWithContentDescription(text(R.string.coffee_add)).getUnclippedBoundsInRoot().top
        assertTrue("Last coffee row overlaps the add button", lastCoffee.getUnclippedBoundsInRoot().bottom <= fabTop)
    }

    @Test
    fun aCustomTastingNoteCanBeAddedRemovedAndSavedFromTheDraft() {
        openCoffeeBag(withBrew = false)
        coffeeMenu(R.string.edit)
        waitFor(R.string.coffee_edit)
        compose.onNodeWithTag("coffee-segment-tasting").performClick()
        waitFor(R.string.coffee_step_tasting_title)

        compose.onNodeWithText(text(R.string.coffee_add_other_note)).performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_tasting_notes)))
            .performScrollTo().performTextReplacement("Blueberry")
        compose.onNodeWithContentDescription(text(R.string.coffee_add_tasting_note)).performScrollTo().performClick()
        compose.onNodeWithText("Blueberry").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Blueberry").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Blueberry").fetchSemanticsNodes().isEmpty() }

        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_tasting_notes)))
            .performScrollTo().performTextReplacement("Peach")
        click(R.string.save)
        val profile = "${context.getString(R.string.coffee_tasting_profile)}: Peach"
        compose.waitUntilAtLeastOneExists(hasText(profile), 5_000)
        compose.onNodeWithText(profile).assertIsDisplayed()
    }

    @Test
    fun coffeeBagSuggestsUsedRoasterAndTastingNote() {
        val now = System.currentTimeMillis()
        runBlocking {
            val bags = CoffeeBagRepository(db.coffeeBags())
            bags.save(CoffeeBag("used", "Old coffee", roaster = "Café Aurora", variety = "Catuaí", process = "Natural", weightGrams = 250.0, finished = true, createdAt = now, tastingNotes = listOf("Jasmim")))
        }
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        compose.onNodeWithContentDescription(text(R.string.coffee_add)).performClick()
        click(R.string.coffee_fill_by_hand)
        waitFor(R.string.coffee_step_coffee_text)
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_name))).performTextReplacement("New coffee")
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_roaster))).performScrollTo().performTextReplacement("cafe")
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_roaster))).assertIsFocused()
        compose.onNode(hasText("Café Aurora") and isSelectable()).performScrollTo().assertIsDisplayed().performClick()
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_roaster))).assertTextContains("Café Aurora")
        compose.onNode(hasText("Café Aurora") and isSelectable()).assertDoesNotExist()
        compose.onNodeWithTag("coffee-next").performClick()
        waitFor(R.string.coffee_step_origin_title)
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_variety))).performScrollTo().performTextReplacement("catuai")
        compose.onNode(hasText("Catuaí") and isSelectable()).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.coffee_variety_topazio)).performClick()
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_variety))).assertTextContains(text(R.string.coffee_variety_topazio))
        compose.onNodeWithTag("coffee-segment-tasting").performClick()
        waitFor(R.string.coffee_step_tasting_title)
        compose.onNodeWithText("Jasmim").assertIsDisplayed()
        compose.onNodeWithText("Floral").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("coffee-save-now").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("coffee-bag-editor").fetchSemanticsNodes().isEmpty() }
        compose.waitUntil(5_000) { runBlocking { CoffeeBagRepository(db.coffeeBags()).bags.first() }.any { it.name == "New coffee" } }
        val saved = runBlocking { CoffeeBagRepository(db.coffeeBags()).bags.first() }.single { it.name == "New coffee" }
        assertEquals("Café Aurora", saved.roaster)
        assertEquals(text(R.string.coffee_variety_topazio), saved.variety)
        assertEquals(listOf("Floral"), saved.tastingNotes)
    }

    
    @Test
    fun coffeeBagSummary() {
        val now = System.currentTimeMillis()
        fun tasted(id: String, vararg found: String) = runBlocking {
            brews.save(
                Brew(
                    id, BrewMode.FILTER, now - 1_000, 185_000, 20.0, 300.0, null, 1.6, 4.0, interrupted = false, recipeName = "Melitta 102",
                    bagId = "bag-1", rating = 4, taste = BrewTaste.BITTER, tastingNotesFound = found.toList(), ratedAt = now,
                ),
                emptyList(),
            )
        }
        runBlocking {
            CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag("bag-1", "Caparaó natural", weightGrams = 250.0, createdAt = now, tastingNotes = listOf("Caramel", "Orange")))
        }
        tasted("t1", "Caramel")
        tasted("t2", "Caramel", "Orange")
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        compose.waitUntilAtLeastOneExists(hasText("Caparaó natural", substring = true), 5_000)
        compose.onNodeWithText("Caparaó natural", substring = true).performClick()
        waitFor(R.string.coffee_summary_rating)
        val notes = { of: Int ->
            listOf(context.getString(R.string.coffee_note_count, "Caramel", of, of), context.getString(R.string.coffee_note_count, "Orange", 1, of))
        }
        notes(2).forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText(text(R.string.coffee_tends_bitter)).assertDoesNotExist()
        compose.onAllNodesWithText("Melitta 102", substring = true).assertCountEquals(2)
        tasted("t3", "Caramel")
        waitFor(R.string.coffee_tends_bitter)
        notes(3).forEach { compose.onNodeWithText(it).assertExists() }
    }

    @Test
    fun coffeeBagDetail() {
        openCoffeeBag()
        compose.onNodeWithText(context.resources.getQuantityString(R.plurals.coffee_roasted_days, 12, 12), substring = true).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.rating_stars, 4)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.mode_filter), substring = true).performClick()
        waitForBrewDetail()
        compose.onAllNodes(hasContentDescription(text(R.string.back))).onLast().performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription(context.getString(R.string.coffee_left, "232", "250")), 5_000)
        coffeeMenu(R.string.coffee_mark_finished)
        waitFor(R.string.coffee_finished)
        compose.onNodeWithText(text(R.string.coffee_finished)).assertIsDisplayed()
        coffeeMenu(R.string.coffee_mark_open)
        compose.waitUntilAtLeastOneExists(hasContentDescription(context.getString(R.string.coffee_left, "232", "250")), 5_000)
        coffeeMenu(R.string.edit)
        waitFor(R.string.coffee_edit)
        compose.onNode(hasSetTextAction() and hasText("Caparaó natural")).assertIsDisplayed()
    }

    @Test
    fun coffeeBagDetailShowsEstimateOnlyWithEnoughRecentUse() {
        val now = System.currentTimeMillis()
        runBlocking {
            CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag("estimate-bag", "Estimate coffee", weightGrams = 250.0, createdAt = now))
        }
        repeat(3) { index ->
            runBlocking {
                db.brews().insertWithSamples(
                    BrewEntity(
                        id = "estimate-$index", mode = "FILTER", startedAt = now - (13 - index * 6) * 86_400_000L,
                        durationMs = 60_000, doseGrams = 10.0, yieldGrams = 150.0, timeToFirstDropMs = null,
                        flowAvg = 1.0, flowPeak = 2.0, interrupted = false, syncedAt = null, coffee = null,
                        rating = null, bagId = "estimate-bag",
                    ), emptyList(),
                )
            }
        }
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        compose.waitUntilAtLeastOneExists(hasText("Estimate coffee", substring = true), 5_000)
        compose.onNodeWithText("Estimate coffee", substring = true).performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription(context.getString(R.string.coffee_left, "220", "250")), 5_000)
        val estimateText = context.resources.getQuantityString(R.plurals.coffee_days_left, 1, 1)
        compose.waitUntilAtLeastOneExists(hasText(estimateText.substringBefore("1"), substring = true), 5_000)
        compose.onNodeWithText(estimateText.substringBefore("1"), substring = true).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.coffee_ends_today)).assertDoesNotExist()
    }

    @Test
    fun coffeeUsedOutsideAppCanBeLoggedRemovedAndUndoneWithinRemainingWeight() {
        openCoffeeBag()
        compose.onNodeWithText(text(R.string.coffee_log_used)).performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("18")
        compose.onNodeWithText(text(R.string.save)).performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription(context.getString(R.string.coffee_left, "214", "250")), 5_000)
        compose.onNodeWithText(text(R.string.coffee_used_outside_app)).performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText(text(R.string.coffee_remove_use)).onLast().performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.coffee_remove_use_title)).assertIsDisplayed()
        compose.onAllNodesWithText(text(R.string.coffee_remove_use)).onLast().performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription(context.getString(R.string.coffee_left, "232", "250")), 5_000)
        compose.onNodeWithText(text(R.string.coffee_use_undo)).performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription(context.getString(R.string.coffee_left, "214", "250")), 5_000)
        compose.onNodeWithText(text(R.string.coffee_log_used)).performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("233")
        compose.onNodeWithText(text(R.string.save)).assertIsNotEnabled()
    }

    @Test
    fun coffeeBagAdjustmentIsEditedListedAndCleared() {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        runBlocking {
            CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag("bag-1", "Caparaó natural", roastedAt = now - 12 * day, weightGrams = 250.0, createdAt = now))
        }
        runBlocking {
            recipes.get(BuiltInRecipes.ESPRESSO_ID)?.let { recipes.save(it.copy(grind = 10)) }
        }
        linkBrew("brew-1", "bag-1", 19.0, recipeId = BuiltInRecipes.ESPRESSO_ID)
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        compose.waitUntilAtLeastOneExists(hasText("Caparaó natural", substring = true), 5_000)
        compose.onNodeWithText("Caparaó natural", substring = true).performClick()
        waitFor(R.string.adjustments_title)
        compose.onNodeWithText(text(R.string.adjustment_none)).assertIsDisplayed()

        compose.onNodeWithText("Espresso Oster").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("adjustment-grind"), 5_000)
        val finer = text(R.string.adjustment_less, text(R.string.recipe_grind))
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription(finer), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(text(R.string.save)).assertIsNotEnabled()
        compose.onNodeWithText(text(R.string.adjustment_history)).assertDoesNotExist()
        compose.onNodeWithContentDescription(text(R.string.adjustment_less, text(R.string.recipe_grind)), useUnmergedTree = true).performClick()
        compose.onNodeWithContentDescription(text(R.string.adjustment_less, text(R.string.recipe_temp_short)), useUnmergedTree = true).performClick()
        click(R.string.save)

        waitFor(R.string.adjustments_title)
        val celsius = text(R.string.unit_celsius)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.adjustment_grind_recipe, "9", "10") + " · 91 $celsius"), 5_000)

        compose.onNodeWithText("Espresso Oster").performClick()
        waitFor(R.string.adjustment_history)
        compose.onNodeWithText(text(R.string.adjustment_manual)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.adjustment_change_grind, text(R.string.adjustment_as_recipe), "9"), substring = true).assertIsDisplayed()
        click(R.string.adjustment_reset)
        waitFor(R.string.adjustment_reset_title)
        compose.onAllNodesWithText(text(R.string.adjustment_reset)).onLast().performClick()
        click(R.string.save)
        waitFor(R.string.adjustments_title)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.adjustment_none)), 5_000)
    }

    @Test
    fun coffeeBagAdjustmentGrindIsTyped() {
        runBlocking {
            CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag("bag-1", "Caparaó natural", weightGrams = 250.0, createdAt = System.currentTimeMillis()))
            recipes.get(BuiltInRecipes.ESPRESSO_ID)?.let { recipes.save(it.copy(grind = 10)) }
        }
        linkBrew("brew-1", "bag-1", 19.0, recipeId = BuiltInRecipes.ESPRESSO_ID)
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        compose.waitUntilAtLeastOneExists(hasText("Caparaó natural", substring = true), 5_000)
        compose.onNodeWithText("Caparaó natural", substring = true).performClick()
        waitFor(R.string.adjustments_title)
        compose.onNodeWithText("Espresso Oster").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("adjustment-grind"), 5_000)
        compose.onNodeWithTag("adjustment-grind").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("grind-input"), 5_000)
        compose.onNodeWithTag("grind-input").performTextReplacement("80")
        compose.onNodeWithTag("grind-input-done").performClick()
        compose.onNodeWithTag("adjustment-grind").assertTextContains("80")
        click(R.string.save)
        waitFor(R.string.adjustments_title)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.adjustment_grind_recipe, "80", "10"), substring = true), 5_000)
    }

    @Test
    fun coffeeBagDetailWithoutBrews() {
        openCoffeeBag(withBrew = false)
        compose.onNodeWithText(text(R.string.coffee_no_brews)).assertIsDisplayed()
        click(R.string.coffee_open_another_bag)
        waitFor(R.string.coffee_new_bag)
        compose.onNodeWithText(if (context.resources.configuration.locales[0].language == "pt") "ajuste" else "adjustment", substring = true).assertDoesNotExist()
    }

    @Test
    fun openingAnotherBagCopiesAdjustmentsAndShowsThemBeforeFirstBrew() {
        openCoffeeBag(withBrew = false)
        val recipe = BuiltInRecipes.all(System.currentTimeMillis()).first()
        runBlocking {
            recipes.save(recipe)
            BagRecipeAdjustmentRepository(db.bagRecipeAdjustments()).save(
                dev.mateux.caparao.model.BagRecipeAdjustment("bag-1", recipe.id, grind = 18, tuned = true), 100,
            )
        }
        click(R.string.coffee_open_another_bag)
        waitFor(R.string.coffee_new_bag)
        compose.onNodeWithText(context.resources.getQuantityString(R.plurals.coffee_adjustments_copied, 1, 1)).performScrollTo().assertIsDisplayed()
        clickLast(R.string.save)
        waitFor(R.string.coffee_open_another_bag)
        val newBag = runBlocking { CoffeeBagRepository(db.coffeeBags()).bags.first().single { it.id != "bag-1" } }
        val copied = runBlocking { BagRecipeAdjustmentRepository(db.bagRecipeAdjustments()).get(newBag.id, recipe.id) }
        assertEquals(18, copied?.grind)
        assertFalse(copied?.tuned ?: true)
        assertEquals(true, runBlocking { BagRecipeAdjustmentRepository(db.bagRecipeAdjustments()).get("bag-1", recipe.id) }?.tuned)
        compose.onAllNodes(hasContentDescription(text(R.string.back))).onLast().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Caparaó natural", substring = true), 5_000)
        compose.onAllNodesWithText("Caparaó natural", substring = true).onFirst().performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.adjustment_grind, "18")), 5_000)
    }

    @Test
    fun coffeeBagDeleteAsksFirst() {
        openCoffeeBag()
        coffeeMenu(R.string.delete)
        waitFor(R.string.delete_coffee_title)
        compose.onNodeWithText(text(R.string.delete_coffee_text)).assertIsDisplayed()
        clickLast(R.string.cancel)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.delete_coffee_title)).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("coffee-detail").assertIsDisplayed()
        coffeeMenu(R.string.delete)
        waitFor(R.string.delete_coffee_title)
        clickLast(R.string.delete)
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Caparaó natural", substring = true).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun coffeeEditorAsksBeforeDiscarding() {
        openCoffeeBag()
        coffeeMenu(R.string.edit)
        waitFor(R.string.coffee_edit)
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_roaster))).performTextReplacement("Outra torra")
        Espresso.pressBack()
        waitFor(R.string.discard_changes_title)
        clickLast(R.string.cancel)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.discard_changes_title)).fetchSemanticsNodes().isEmpty() }
        compose.onNode(hasSetTextAction() and hasText("Outra torra")).assertIsDisplayed()
        compose.onAllNodes(hasContentDescription(text(R.string.close))).onLast().performClick()
        waitFor(R.string.discard_changes_title)
        clickLast(R.string.discard)
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("coffee-bag-editor").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("coffee-detail").assertIsDisplayed()
    }

    @Test
    fun coffeeEditorBackAsksOnlyWithEdits() {
        openCoffeeBag()
        coffeeMenu(R.string.edit)
        waitFor(R.string.coffee_edit)
        compose.onAllNodes(hasContentDescription(text(R.string.close))).onLast().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("coffee-bag-editor").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("coffee-detail").assertIsDisplayed()
        coffeeMenu(R.string.edit)
        waitFor(R.string.coffee_edit)
        compose.onNode(hasSetTextAction() and hasText(text(R.string.coffee_roaster))).performTextReplacement("Outra torra")
        compose.onAllNodes(hasContentDescription(text(R.string.close))).onLast().performClick()
        waitFor(R.string.discard_changes_title)
    }

    @Test
    fun coffeesTabCollapsesFinishedBags() {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        runBlocking {
            CoffeeBagRepository(db.coffeeBags()).apply {
                save(CoffeeBag("bag-open", "Caparaó natural", roaster = "Torra Alta", roastedAt = now - 12 * day, weightGrams = 250.0, createdAt = now))
                save(CoffeeBag("bag-low", "Mantiqueira", weightGrams = 250.0, createdAt = now - 1_000))
                save(CoffeeBag("bag-done", "Bourbon amarelo", weightGrams = 250.0, finished = true, createdAt = now - 2_000))
            }
        }
        linkBrew("brew-open", "bag-open", 18.0, rating = 4)
        linkBrew("brew-low", "bag-low", 238.0)
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        compose.waitUntilAtLeastOneExists(hasText("Caparaó natural", substring = true), 5_000)
        compose.onNodeWithContentDescription(context.getString(R.string.coffee_left, "232", "250")).assertIsDisplayed()
        compose.onNodeWithContentDescription(context.getString(R.string.coffee_left, "12", "250")).assertIsDisplayed()
        compose.onAllNodesWithText(context.resources.getQuantityString(R.plurals.coffee_brew_count, 1, 1), substring = true).assertCountEquals(2)
        compose.onNodeWithText("Bourbon amarelo", substring = true).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.coffees_finished_count, 1)).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Bourbon amarelo", substring = true), 5_000)
        compose.onNodeWithText("Bourbon amarelo", substring = true).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.coffees_finished_count, 1)).performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Bourbon amarelo", substring = true).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun halfUsedCoffeeBarAppearsOnListAndDetail() {
        val now = System.currentTimeMillis()
        runBlocking {
            CoffeeBagRepository(db.coffeeBags()).save(
                CoffeeBag("half-used", "Half-used coffee", weightGrams = 250.0, createdAt = now),
            )
        }
        linkBrew("half-used-brew", "half-used", 125.0)
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        compose.waitUntilAtLeastOneExists(hasText("Half-used coffee"), 5_000)
        compose.onNodeWithContentDescription(context.getString(R.string.coffee_left, "125", "250")).assertIsDisplayed()
        compose.onNodeWithTag("coffee-bag-level", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Half-used coffee").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription(context.getString(R.string.coffee_left, "125", "250")), 5_000)
        compose.onNodeWithTag("coffee-bag-level").assertIsDisplayed()
    }

    @Test
    fun coffees() {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        kotlinx.coroutines.runBlocking {
            val bags = CoffeeBagRepository(db.coffeeBags())
            bags.save(CoffeeBag("bag-1", "Caparaó natural", roaster = "Torra Alta", region = "Sul de Minas", variety = "Catuaí amarelo", process = "Natural", roastedAt = now - 12 * day, weightGrams = 250.0, createdAt = now))
            bags.save(CoffeeBag("bag-2", "Mantiqueira", roaster = "Sul de Minas", roastedAt = now - 40 * day, weightGrams = 500.0, finished = true, createdAt = now - 30 * day))
        }
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        compose.waitUntilAtLeastOneExists(hasText("Caparaó natural", substring = true), 5_000)
        compose.onNodeWithText("Caparaó natural", substring = true).assertIsDisplayed()
    }


    @Test
    fun aNearlyEmptyBagSaysHowLongItLasts() {
        runBlocking { CoffeeBagRepository(db.coffeeBags()).save(CoffeeBag("nearly-empty", "Nearly empty", weightGrams = 250.0, createdAt = System.currentTimeMillis())) }
        repeat(3) { linkBrew("nearly-empty-$it", "nearly-empty", 80.0, rating = 4) }
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("coffee-running-low"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("coffee-running-low", useUnmergedTree = true).assertTextEquals(text(R.string.coffee_ends_today))
        compose.onNodeWithContentDescription(context.getString(R.string.coffee_left, "10", "250")).assertIsDisplayed()
    }
}

@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class CoffeesEnLightTest : ScreenCoffeesTests("en", "light")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-night-xxhdpi")
class CoffeesPtBrDarkTest : ScreenCoffeesTests("pt-BR", "dark")

@OptIn(ExperimentalTestApi::class)
@Config(qualifiers = "pt-rBR-w320dp-h640dp-night-xxhdpi")
class CoffeesSmallScreenTest : ScreenTestSupport("pt-BR", "dark") {
    @Test
    fun coffeeSummaryFits() {
        val now = System.currentTimeMillis()
        runBlocking {
            CoffeeBagRepository(db.coffeeBags()).save(
                CoffeeBag("bag-1", "Caparaó natural", weightGrams = 250.0, createdAt = now, tastingNotes = listOf("Caramel")),
            )
            repeat(3) { index ->
                brews.save(
                    Brew(
                        "t$index", BrewMode.FILTER, now - (index + 1) * 1_000, 185_000, 20.0, 300.0, null, 1.6, 4.0,
                        interrupted = false, recipeName = "Melitta 102", bagId = "bag-1", rating = 4,
                        taste = BrewTaste.BALANCED, tastingNotesFound = listOf("Caramel"), ratedAt = now,
                    ),
                    emptyList(),
                )
            }
        }
        open("press-ramp", 38_300)
        click(R.string.tab_coffees)
        compose.waitUntilAtLeastOneExists(hasText("Caparaó natural", substring = true), 5_000)
        compose.onNodeWithText("Caparaó natural", substring = true).performClick()
        waitFor(R.string.coffee_summary_rating)
        val tendency = compose.onNodeWithText(text(R.string.coffee_tends_balanced))
        tendency.assertIsDisplayed()
        compose.waitForIdle()
        val rootWidth = compose.onRoot().fetchSemanticsNode().boundsInRoot.width
        val bounds = tendency.fetchSemanticsNode().boundsInRoot
        assertTrue("tendency clipped at 320dp: right=${bounds.right} > $rootWidth", bounds.right <= rootWidth + 0.5f)
        compose.onNodeWithText(text(R.string.coffee_summary_rating)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.coffee_note_count, "Caramel", 3, 3)).performScrollTo().assertIsDisplayed()
    }
}
