package dev.mateux.caparao.ui.format

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class TranslationsTest {
    private val english = parse("values")
    private val portuguese = parse("values-pt-rBR")

    @Test
    fun everyTranslatableKeyExistsInBothLanguages() {
        assertEquals("missing in values-pt-rBR", emptySet<String>(), english.keys - portuguese.keys)
        assertEquals("missing in values (English)", emptySet<String>(), portuguese.keys - english.keys)
    }

    @Test
    fun translationsUseTheSameFormatArguments() {
        val mismatched = english.filter { (key, text) -> portuguese[key]?.let { arguments(it) != arguments(text) } == true }
        assertEquals(emptyMap<String, String>(), mismatched)
    }

    @Test
    fun portugueseIsActuallyTranslated() {
        // Units, mode names shared by both languages and the like may match; most strings must not.
        val same = english.filter { (key, text) -> portuguese[key] == text }.keys
        val allowed = setOf(
            "unit_grams", "unit_grams_per_second", "mode_espresso", "battery_percent", "permissions_title", "label_dose", "ratio_value",
            "recipe_dose", "adjustment_change_dose", "step_bloom", "mode_manual", "recipe_summary_espresso", "recipe_summary_espresso_no_window", "espresso_window", "unit_ml",
            "prepare_dose",
            // Preparation tool names Brazilian baristas use as they are (#571).
            "prep_rdt_label", "prep_wdt_label",
            "milestone_and_step",
            "settings_app", "settings_about",
            "tasting_chocolate", "tasting_floral",
            "rating_reminder_delay_value", "analytics_widget_value_mg", "analytics_widget_value_grams", "analytics_widget_delta_grams", "analytics_widget_clock",
            "widget_preview_coffee", "widget_preview_brew_details", "widget_brew_summary", "widget_brew_short_summary",
            // Weekday initials: Saturday/sábado and Tuesday/terça share a letter.
            "week_preview_day_3", "week_preview_day_6",
        )
        assertEquals(allowed, same)
    }

    /** Positional arguments such as `%1$s` and `%2$d`, sorted. */
    private fun arguments(text: String) = Regex("""%\d+\$[sdf]""").findAll(text).map { it.value }.sorted().toList()

    /** Translatable `string` name to text, from src/main/res/<folder>/strings.xml (tests run in the module directory). */
    private fun parse(folder: String): Map<String, String> {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/$folder/strings.xml")).documentElement
        return (0 until root.childNodes.length).map { root.childNodes.item(it) }.filterIsInstance<Element>()
            .filter { it.tagName == "string" && it.getAttribute("translatable") != "false" }
            .associate { it.getAttribute("name") to it.textContent }
    }
}
