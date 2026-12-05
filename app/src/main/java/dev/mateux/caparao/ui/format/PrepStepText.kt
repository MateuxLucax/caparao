package dev.mateux.caparao.ui.format

import androidx.annotation.StringRes
import dev.mateux.caparao.R
import dev.mateux.caparao.brew.PrepStep

/** A preparation step's short name, as Settings lists it (#571). */
@get:StringRes
val PrepStep.label: Int
    get() = when (this) {
        PrepStep.RDT -> R.string.prep_rdt_label
        PrepStep.GRIND -> R.string.prep_grind_label
        PrepStep.WDT -> R.string.prep_wdt_label
        PrepStep.TAMP -> R.string.prep_tamp_label
        PrepStep.PUCK_SCREEN -> R.string.prep_puck_screen_label
        PrepStep.DRIPPER -> R.string.prep_dripper_label
        PrepStep.RINSE -> R.string.prep_rinse_label
        PrepStep.FILTER_GROUNDS, PrepStep.PRESS_GROUNDS -> R.string.prep_grounds_label
        PrepStep.PRESS_SCALE -> R.string.prep_press_scale_label
    }
