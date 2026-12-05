package dev.mateux.caparao.brew

import dev.mateux.caparao.model.BrewMode

/**
 * One screen of the preparation step (#567, #569). The names are stored in the `settings` file for the steps turned
 * off (#571), so they must not change.
 */
enum class PrepStep {
    RDT,
    GRIND,
    WDT,
    TAMP,
    PUCK_SCREEN,
    DRIPPER,
    /** Water on the paper, weighed from where the screen opened against a target (#569). */
    RINSE,
    FILTER_GROUNDS,
    PRESS_GROUNDS,
    PRESS_SCALE,
    ;

    /** Grind always stays: the grind setting and its in-place changes live there (#568, #571). */
    val optional: Boolean get() = this != GRIND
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
