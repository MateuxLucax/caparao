package dev.mateux.caparao.watch

import dev.mateux.caparao.model.BrewPhase
import dev.mateux.caparao.brew.StepState
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.RecipeStep

data class WatchBrewState(
    val beforeBrew: Boolean,
    val mode: BrewMode,
    val phase: BrewPhase,
    val weightGrams: Double,
    val flowGramsPerSecond: Double,
    val elapsedMs: Long,
    val guide: StepState?,
    val steps: List<RecipeStep>,
    val frenchPressRemoved: Boolean,
)
