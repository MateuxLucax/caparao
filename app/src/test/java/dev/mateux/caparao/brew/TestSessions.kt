package dev.mateux.caparao.brew

import dev.mateux.caparao.model.BrewLimits
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.RecipeStep

internal fun testSession(
    mode: BrewMode,
    doseGrams: Double,
    targetRatio: Double,
    steps: List<RecipeStep> = emptyList(),
    targetMinMs: Long? = null,
    targetMaxMs: Long? = null,
    freeSteepMs: Long = BrewLimits.DEFAULT_STEEP_MS,
): BrewSession {
    val recipe = if (steps.isEmpty() && targetMinMs == null && targetMaxMs == null) null else Recipe(
        id = "test",
        name = "Test",
        mode = mode,
        method = "Test",
        doseGrams = doseGrams,
        targetRatio = targetRatio,
        targetMinMs = targetMinMs,
        targetMaxMs = targetMaxMs,
        steps = steps,
        createdAt = 0L,
        updatedAt = 0L,
    )
    return BrewPlan.create(mode, recipe, doseGrams, targetRatio, freeSteepMs).createSession()
}
