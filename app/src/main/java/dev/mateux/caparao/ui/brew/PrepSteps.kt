package dev.mateux.caparao.ui.brew

import androidx.annotation.StringRes
import dev.mateux.caparao.R
import dev.mateux.caparao.brew.PrepStep
import dev.mateux.caparao.model.BrewMode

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

val PrepStep.tag: String
    get() = when (this) {
        PrepStep.FILTER_GROUNDS, PrepStep.PRESS_GROUNDS -> "grounds"
        else -> name.lowercase().replace('_', '-')
    }
