package dev.mateux.caparao.ui.brew

import androidx.annotation.StringRes
import dev.mateux.caparao.R
import dev.mateux.caparao.model.BrewMode

/**
 * One screen of the preparation step (#567): what to do, and the instruction under it when the title alone doesn't
 * say enough. [tag] names the screen for tests.
 */
enum class PrepStep(@StringRes val title: Int, @StringRes val text: Int?, val tag: String) {
    RDT(R.string.prep_rdt_title, R.string.prep_rdt_text, "rdt"),
    GRIND(R.string.prep_grind_title, R.string.prep_grind_text, "grind"),
    WDT(R.string.prep_wdt_title, R.string.prep_wdt_text, "wdt"),
    TAMP(R.string.prep_tamp_title, R.string.prep_tamp_text, "tamp"),
    PUCK_SCREEN(R.string.prep_puck_screen_title, R.string.prep_puck_screen_text, "puck-screen"),
}

/**
 * The preparation screens of [mode], in order. Empty while the mode still prepares on one checklist screen (filter and
 * French press, until #569).
 */
fun prepSteps(mode: BrewMode): List<PrepStep> = when (mode) {
    BrewMode.ESPRESSO -> listOf(PrepStep.RDT, PrepStep.GRIND, PrepStep.WDT, PrepStep.TAMP, PrepStep.PUCK_SCREEN)
    BrewMode.FILTER, BrewMode.FRENCH_PRESS -> emptyList()
}
