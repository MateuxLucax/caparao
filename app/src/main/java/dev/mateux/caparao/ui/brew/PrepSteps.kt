package dev.mateux.caparao.ui.brew

import androidx.annotation.StringRes
import dev.mateux.caparao.R
import dev.mateux.caparao.brew.PrepStep
import dev.mateux.caparao.model.BrewMode

/** What a preparation screen asks for (#567). */
@get:StringRes
val PrepStep.title: Int
    get() = when (this) {
        PrepStep.RDT -> R.string.prep_rdt_title
        PrepStep.GRIND -> R.string.prep_grind_title
        PrepStep.WDT -> R.string.prep_wdt_title
        PrepStep.TAMP -> R.string.prep_tamp_title
        PrepStep.PUCK_SCREEN -> R.string.prep_puck_screen_title
        PrepStep.DRIPPER -> R.string.prep_dripper_title
        PrepStep.RINSE -> R.string.prep_rinse_title
        PrepStep.FILTER_GROUNDS, PrepStep.PRESS_GROUNDS -> R.string.prep_grounds_title
        PrepStep.PRESS_SCALE -> R.string.prep_press_scale_title
    }

/**
 * The instruction under the title in [mode], when the title alone doesn't say enough: only espresso has a basket to
 * fill after grinding (#569).
 */
@StringRes
fun PrepStep.text(mode: BrewMode): Int? = when (this) {
    PrepStep.RDT -> R.string.prep_rdt_text
    PrepStep.GRIND -> if (mode == BrewMode.ESPRESSO) R.string.prep_grind_text else R.string.prep_grind_brew_text
    PrepStep.WDT -> R.string.prep_wdt_text
    PrepStep.TAMP -> R.string.prep_tamp_text
    PrepStep.PUCK_SCREEN -> R.string.prep_puck_screen_text
    PrepStep.DRIPPER -> R.string.prep_dripper_text
    PrepStep.RINSE -> R.string.prep_rinse_text
    PrepStep.FILTER_GROUNDS -> R.string.prep_filter_grounds_text
    PrepStep.PRESS_GROUNDS -> R.string.prep_press_grounds_text
    PrepStep.PRESS_SCALE -> R.string.prep_press_scale_text
}

/** Names the screen for tests. */
val PrepStep.tag: String
    get() = when (this) {
        PrepStep.FILTER_GROUNDS, PrepStep.PRESS_GROUNDS -> "grounds"
        else -> name.lowercase().replace('_', '-')
    }
