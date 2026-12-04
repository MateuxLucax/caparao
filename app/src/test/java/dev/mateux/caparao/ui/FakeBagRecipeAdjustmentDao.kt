package dev.mateux.caparao.ui

import dev.mateux.caparao.data.local.BagRecipeAdjustmentDao
import dev.mateux.caparao.data.local.BagRecipeAdjustmentEntity
import dev.mateux.caparao.data.local.BagRecipeAdjustmentHistoryEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** The adjustment DAO's behaviour in memory; the real queries are tested in BagRecipeAdjustmentRepositoryTest. */
class FakeBagRecipeAdjustmentDao : BagRecipeAdjustmentDao {
    val adjustments = MutableStateFlow<List<BagRecipeAdjustmentEntity>>(emptyList())
    val history = MutableStateFlow<List<BagRecipeAdjustmentHistoryEntity>>(emptyList())

    override suspend fun get(bagId: String, recipeId: String) = adjustments.value.find { it.bagId == bagId && it.recipeId == recipeId }
    override fun observe(bagId: String, recipeId: String) = adjustments.map { list -> list.find { it.bagId == bagId && it.recipeId == recipeId } }
    override fun observeForBag(bagId: String) = adjustments.map { list -> list.filter { it.bagId == bagId } }

    override suspend fun upsert(adjustment: BagRecipeAdjustmentEntity) {
        adjustments.value = adjustments.value.filterNot { it.bagId == adjustment.bagId && it.recipeId == adjustment.recipeId } + adjustment
    }

    override suspend fun insertHistory(history: BagRecipeAdjustmentHistoryEntity) {
        this.history.value += history.copy(id = this.history.value.size + 1L)
    }

    override fun observeHistory(bagId: String, recipeId: String) =
        history.map { list -> list.filter { it.bagId == bagId && it.recipeId == recipeId }.sortedByDescending { it.changedAt } }
}
