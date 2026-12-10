package dev.mateux.caparao.brew

import dev.mateux.caparao.model.BrewMode

enum class PrepStep {
    RDT,
    GRIND,
    WDT,
    TAMP,
    PUCK_SCREEN,
    DRIPPER,
    RINSE,
    FILTER_GROUNDS,
    PRESS_GROUNDS,
    PRESS_SCALE,
    ;

    val optional: Boolean get() = this != GRIND
}

fun prepSteps(mode: BrewMode, hidden: Set<String> = emptySet()): List<PrepStep> =
    allPrepSteps(mode).filter { !it.optional || it.name !in hidden }

fun allPrepSteps(mode: BrewMode): List<PrepStep> = when (mode) {
    BrewMode.ESPRESSO -> listOf(PrepStep.RDT, PrepStep.GRIND, PrepStep.WDT, PrepStep.TAMP, PrepStep.PUCK_SCREEN)
    BrewMode.FILTER -> listOf(PrepStep.RDT, PrepStep.GRIND, PrepStep.DRIPPER, PrepStep.RINSE, PrepStep.FILTER_GROUNDS)
    BrewMode.FRENCH_PRESS -> listOf(PrepStep.RDT, PrepStep.GRIND, PrepStep.PRESS_GROUNDS, PrepStep.PRESS_SCALE)
}
