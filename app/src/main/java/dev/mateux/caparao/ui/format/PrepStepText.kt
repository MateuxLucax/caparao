package dev.mateux.caparao.ui.format

import androidx.annotation.StringRes
import dev.mateux.caparao.R
import dev.mateux.caparao.brew.PrepStep

private val PrepStep.strings: Pair<Int, Int>
    get() = when (this) {
        PrepStep.RDT -> R.string.prep_rdt_label to R.string.prep_rdt_title
        PrepStep.GRIND -> R.string.prep_grind_label to R.string.prep_grind_title
        PrepStep.WDT -> R.string.prep_wdt_label to R.string.prep_wdt_title
        PrepStep.TAMP -> R.string.prep_tamp_label to R.string.prep_tamp_title
        PrepStep.PUCK_SCREEN -> R.string.prep_puck_screen_label to R.string.prep_puck_screen_title
        PrepStep.DRIPPER -> R.string.prep_dripper_label to R.string.prep_dripper_title
        PrepStep.RINSE -> R.string.prep_rinse_label to R.string.prep_rinse_title
        PrepStep.FILTER_GROUNDS, PrepStep.PRESS_GROUNDS -> R.string.prep_grounds_label to R.string.prep_grounds_title
        PrepStep.PRESS_SCALE -> R.string.prep_press_scale_label to R.string.prep_press_scale_title
    }

@get:StringRes
val PrepStep.label: Int get() = strings.first

@get:StringRes
val PrepStep.title: Int get() = strings.second
