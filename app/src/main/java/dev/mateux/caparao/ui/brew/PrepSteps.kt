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
    DRIPPER(R.string.prep_dripper_title, R.string.prep_dripper_text, "dripper"),
    /** Water on the paper, weighed from where the screen opened against a target (#569). */
    RINSE(R.string.prep_rinse_title, R.string.prep_rinse_text, "rinse"),
    FILTER_GROUNDS(R.string.prep_grounds_title, R.string.prep_filter_grounds_text, "grounds"),
    PRESS_GROUNDS(R.string.prep_grounds_title, R.string.prep_press_grounds_text, "grounds"),
    PRESS_SCALE(R.string.prep_press_scale_title, R.string.prep_press_scale_text, "press-scale"),
    ;

    /** The instruction in [mode]: only espresso has a basket to fill after grinding (#569). */
    @StringRes
    fun text(mode: BrewMode): Int? = if (this == GRIND && mode != BrewMode.ESPRESSO) R.string.prep_grind_brew_text else text
}

/** The preparation screens of [mode], in order (#567, #569); Ready is on the last one. */
fun prepSteps(mode: BrewMode): List<PrepStep> = when (mode) {
    BrewMode.ESPRESSO -> listOf(PrepStep.RDT, PrepStep.GRIND, PrepStep.WDT, PrepStep.TAMP, PrepStep.PUCK_SCREEN)
    BrewMode.FILTER -> listOf(PrepStep.RDT, PrepStep.GRIND, PrepStep.DRIPPER, PrepStep.RINSE, PrepStep.FILTER_GROUNDS)
    BrewMode.FRENCH_PRESS -> listOf(PrepStep.RDT, PrepStep.GRIND, PrepStep.PRESS_GROUNDS, PrepStep.PRESS_SCALE)
}
