package dev.mateux.caparao.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.scale.ScaleSource
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.BrewSample
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.model.ScaleReading
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.watch.ScaleTimer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class HomeUiState(
    val scale: ScaleState = ScaleState.Idle,
    val reading: ScaleReading? = null,
    val timerRunning: Boolean = false,
    val curve: List<BrewSample> = emptyList(),
    val bags: List<CoffeeBag> = emptyList(),
    val saved: Brew? = null,
) {
    val paused: Boolean get() = !timerRunning && curve.isNotEmpty() && (reading?.timerSeconds ?: 0) > 0
    val brewedGrams: Double get() = curve.lastOrNull()?.weightGrams ?: 0.0
    val canSave: Boolean get() = paused && brewedGrams > 0.0 && scale is ScaleState.Connected
}

data class FreeBrew(val mode: BrewMode, val bag: CoffeeBag?, val doseGrams: Double, val yieldGrams: Double, val timerSeconds: Int)

internal const val CURVE_STEP_MS = 200L

internal fun MutableList<BrewSample>.record(sample: BrewSample) {
    val last = lastOrNull()
    if (last == null || sample.atMs - last.atMs >= CURVE_STEP_MS) add(sample)
}

class HomeViewModel(
    private val scale: ScaleSource,
    private val timer: ScaleTimer = ScaleTimer(scale),
    private val brews: BrewRepository? = null,
    bags: Flow<List<CoffeeBag>> = flowOf(emptyList()),
    private val onSaved: (String) -> Unit = {},
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
    private val wallClock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {
    private val curve = MutableStateFlow<List<BrewSample>>(emptyList())
    private val saved = MutableStateFlow<Brew?>(null)
    private var runningSince: Long? = null
    private var elapsedBefore = 0L

    val uiState: StateFlow<HomeUiState> = combine(
        combine(scale.state, scale.reading, timer.running, ::Triple),
        curve,
        bags.onStart { emit(emptyList()) },
        saved,
    ) { (state, reading, running), samples, open, brew ->
        HomeUiState(state, reading, running && state is ScaleState.Connected, samples, open.filterNot { it.finished }, brew)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState(scale.state.value, scale.reading.value))

    init {
        viewModelScope.launch {
            timer.running.collect { running ->
                if (running) runningSince = clock() else runningSince?.let { elapsedBefore += clock() - it; runningSince = null }
            }
        }
        viewModelScope.launch {
            scale.readings.collect { reading ->
                val since = runningSince
                when {
                    since != null -> {
                        val at = elapsedBefore + clock() - since
                        curve.update { samples -> samples.toMutableList().apply { record(BrewSample(at, reading.weightGrams, reading.flowGramsPerSecond)) } }
                    }
                    reading.timerSeconds == 0 && curve.value.isNotEmpty() -> clearCurve()
                }
            }
        }
    }

    fun tare() = scale.tare()

    fun toggleTimer() = timer.toggle()

    fun resetTimer() {
        timer.reset()
        clearCurve()
    }

    fun retry() {
        scale.stop()
        scale.start()
    }

    fun save(free: FreeBrew) {
        val repository = brews ?: return
        val samples = curve.value
        val durationMs = (free.timerSeconds * 1000L).takeIf { it > 0 } ?: samples.lastOrNull()?.atMs ?: return
        val yield = free.yieldGrams.takeIf { it > 0 } ?: return
        val brew = Brew(
            id = newId(),
            mode = free.mode,
            startedAt = wallClock() - durationMs,
            durationMs = durationMs,
            doseGrams = free.doseGrams,
            yieldGrams = yield,
            timeToFirstDropMs = null,
            flowAvgGramsPerSecond = yield / (durationMs / 1000.0),
            flowPeakGramsPerSecond = samples.maxOfOrNull { it.flowGramsPerSecond } ?: 0.0,
            interrupted = false,
            coffee = free.bag?.name,
            bagId = free.bag?.id,
        )
        saved.value = brew
        viewModelScope.launch {
            repository.save(brew, samples)
            onSaved(brew.id)
        }
    }

    fun closeSaved() {
        saved.value = null
        resetTimer()
    }

    private fun clearCurve() {
        curve.value = emptyList()
        elapsedBefore = 0L
        runningSince = if (timer.running.value) clock() else null
    }
}
