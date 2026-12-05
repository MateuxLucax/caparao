package dev.mateux.caparao.ui.brews

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.SyncStatus
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.CoffeeBag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BrewLine(val brew: Brew, val coffee: String?)

data class CoffeeFilter(val bagId: String, val name: String)

data class BrewsUiState(
    val toRate: List<BrewLine> = emptyList(),
    val rated: List<BrewLine> = emptyList(),
    val coffees: List<CoffeeFilter> = emptyList(),
    val coffee: String? = null,
    val empty: Boolean = true,
    val loading: Boolean = true,
    val sync: SyncStatus = SyncStatus(serverConfigured = false, lastSyncMs = 0, lastError = null),
)

class BrewsViewModel(
    repository: BrewRepository,
    bags: Flow<List<CoffeeBag>>,
    syncStatus: Flow<SyncStatus>,
    private val resendUnsynced: suspend () -> Unit,
) : ViewModel() {
    private val coffee = MutableStateFlow<String?>(null)

    val uiState: StateFlow<BrewsUiState> = combine(repository.brews, bags, coffee, syncStatus) { brews, bags, coffee, sync ->
        lines(brews, bags, coffee).copy(loading = false, sync = sync)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BrewsUiState())

    fun filter(bagId: String?) {
        coffee.value = bagId
    }

    fun retry() {
        viewModelScope.launch { resendUnsynced() }
    }

    companion object {
        fun lines(brews: List<Brew>, bags: List<CoffeeBag>, coffee: String?): BrewsUiState {
            val names = bags.associate { it.id to it.name }
            val filters = bags.filterNot { it.finished }.map { CoffeeFilter(it.id, it.name) }
            val selected = coffee?.takeIf { id -> filters.any { it.bagId == id } }
            val shown = brews
                .filter { selected == null || it.bagId == selected }
                .sortedByDescending { it.startedAt }
                .map { BrewLine(it, names[it.bagId] ?: it.coffee?.takeIf(String::isNotBlank)) }
            val (toRate, rated) = shown.partition { it.brew.ratedAt == null }
            return BrewsUiState(toRate, rated, filters, selected, empty = brews.isEmpty())
        }
    }
}
