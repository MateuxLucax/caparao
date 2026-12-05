package dev.mateux.caparao.data.local

import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.Recipe
import dev.mateux.caparao.model.RecipeStep
import dev.mateux.caparao.model.StepKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class RecipeRepository(private val dao: RecipeDao) {
    val recipes: Flow<List<Recipe>> = combine(dao.observeAll(), dao.observeAllSteps()) { rows, steps ->
        val byRecipe = steps.groupBy { it.recipeId }
        rows.map { it.toModel(byRecipe[it.id].orEmpty()) }
    }

    suspend fun get(id: String): Recipe? = dao.get(id)?.toModel(dao.steps(id))

    suspend fun save(recipe: Recipe) = dao.save(recipe.toEntity(), recipe.stepEntities())

    suspend fun delete(id: String) = dao.delete(id)
}

internal fun Recipe.toEntity() = RecipeEntity(
    id = id,
    name = name,
    mode = mode.name,
    method = method,
    doseGrams = doseGrams,
    targetRatio = targetRatio,
    grind = grind,
    waterTempCelsius = waterTempCelsius,
    notes = notes,
    targetMinMs = targetMinMs,
    targetMaxMs = targetMaxMs,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

internal fun Recipe.stepEntities() = steps.mapIndexed { i, step ->
    RecipeStepEntity(id, i, step.kind.name, step.targetWeightGrams, step.targetAtMs, step.targetFlowGramsPerSecond)
}

internal fun RecipeEntity.toModel(steps: List<RecipeStepEntity>) = Recipe(
    id = id,
    name = name,
    mode = BrewMode.valueOf(mode),
    method = method,
    doseGrams = doseGrams,
    targetRatio = targetRatio,
    grind = grind,
    waterTempCelsius = waterTempCelsius,
    notes = notes,
    targetMinMs = targetMinMs,
    targetMaxMs = targetMaxMs,
    steps = steps.sortedBy { it.position }.map {
        RecipeStep(StepKind.valueOf(it.kind), it.targetWeightGrams, it.targetAtMs, it.targetFlowGramsPerSecond)
    },
    createdAt = createdAt,
    updatedAt = updatedAt,
)
