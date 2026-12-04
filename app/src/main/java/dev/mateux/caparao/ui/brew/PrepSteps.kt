package dev.mateux.caparao.ui.brew

import androidx.annotation.StringRes
import dev.mateux.caparao.R
import dev.mateux.caparao.model.BrewMode

/**
 * One screen of the preparation step (#567): what to do, and the instruction under it when the title alone doesn't
 * say enough. [label] names the step in Settings (#571); [tag] names the screen for tests. The enum names are stored
 * in the `settings` file for the steps turned off, so they must not change.
 */
enum class PrepStep(@StringRes val title: Int, @StringRes val text: Int?, val tag: String, @StringRes val label: Int) {
    RDT(R.string.prep_rdt_title, R.string.prep_rdt_text, "rdt", R.string.prep_rdt_label),
    GRIND(R.string.prep_grind_title, R.string.prep_grind_text, "grind", R.string.prep_grind_label),
    WDT(R.string.prep_wdt_title, R.string.prep_wdt_text, "wdt", R.string.prep_wdt_label),
    TAMP(R.string.prep_tamp_title, R.string.prep_tamp_text, "tamp", R.string.prep_tamp_label),
    PUCK_SCREEN(R.string.prep_puck_screen_title, R.string.prep_puck_screen_text, "puck-screen", R.string.prep_puck_screen_label),
    DRIPPER(R.string.prep_dripper_title, R.string.prep_dripper_text, "dripper", R.string.prep_dripper_label),
    /** Water on the paper, weighed from where the screen opened against a target (#569). */
    RINSE(R.string.prep_rinse_title, R.string.prep_rinse_text, "rinse", R.string.prep_rinse_label),
    FILTER_GROUNDS(R.string.prep_grounds_title, R.string.prep_filter_grounds_text, "grounds", R.string.prep_grounds_label),
    PRESS_GROUNDS(R.string.prep_grounds_title, R.string.prep_press_grounds_text, "grounds", R.string.prep_grounds_label),
    PRESS_SCALE(R.string.prep_press_scale_title, R.string.prep_press_scale_text, "press-scale", R.string.prep_press_scale_label),
    ;

    /** Grind always stays: the grind setting and its in-place changes live there (#568, #571). */
    val optional: Boolean get() = this != GRIND

    /** The instruction in [mode]: only espresso has a basket to fill after grinding (#569). */
    @StringRes
    fun text(mode: BrewMode): Int? = if (this == GRIND && mode != BrewMode.ESPRESSO) R.string.prep_grind_brew_text else text
}

/**
 * The preparation screens of [mode], in order (#567, #569), without those named in [hidden] (#571); Grind always
 * stays, so the list is never empty. Ready is on the last one.
 */
fun prepSteps(mode: BrewMode, hidden: Set<String> = emptySet()): List<PrepStep> =
    allPrepSteps(mode).filter { !it.optional || it.name !in hidden }

/** Every preparation screen [mode] has, as Settings lists them. */
fun allPrepSteps(mode: BrewMode): List<PrepStep> = when (mode) {
    BrewMode.ESPRESSO -> listOf(PrepStep.RDT, PrepStep.GRIND, PrepStep.WDT, PrepStep.TAMP, PrepStep.PUCK_SCREEN)
    BrewMode.FILTER -> listOf(PrepStep.RDT, PrepStep.GRIND, PrepStep.DRIPPER, PrepStep.RINSE, PrepStep.FILTER_GROUNDS)
    BrewMode.FRENCH_PRESS -> listOf(PrepStep.RDT, PrepStep.GRIND, PrepStep.PRESS_GROUNDS, PrepStep.PRESS_SCALE)
}
