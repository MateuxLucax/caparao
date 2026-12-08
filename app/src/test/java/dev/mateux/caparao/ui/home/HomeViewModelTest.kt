package dev.mateux.caparao.ui.home

import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.ScaleBattery
import dev.mateux.caparao.model.ScaleError
import dev.mateux.caparao.model.ScaleReading
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.ui.FakeScaleSource
import dev.mateux.caparao.ui.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val scale = FakeScaleSource()
    private var now = 0L
    private val viewModel by lazy { HomeViewModel(scale, clock = { now }) }

    @Test
    fun followsTheScale() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        val reading = ScaleReading(18.2, 1.5, 7, overload = false)
        scale.state.value = ScaleState.Connected(ScaleBattery(percent = 80, bars = 3))
        scale.reading.value = reading
        val state = viewModel.uiState.first { it.reading != null }
        assertEquals(ScaleState.Connected(ScaleBattery(80, 3)), state.scale)
        assertEquals(reading, state.reading)
    }

    @Test
    fun timerTogglesBetweenStartAndPauseAndResetStopsIt() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        scale.state.value = ScaleState.Connected(null)
        viewModel.toggleTimer()
        assertTrue(viewModel.uiState.value.timerRunning)
        viewModel.toggleTimer()
        assertFalse(viewModel.uiState.value.timerRunning)
        viewModel.toggleTimer()
        viewModel.resetTimer()
        assertFalse(viewModel.uiState.value.timerRunning)
        viewModel.tare()
        assertEquals(listOf("timer start", "timer pause", "timer start", "timer reset", "tare"), scale.commands)
    }

    @Test
    fun aLostConnectionStopsShowingTheTimerAsRunning() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        scale.state.value = ScaleState.Connected(null)
        viewModel.toggleTimer()
        scale.state.value = ScaleState.Failed(ScaleError.CONNECTION_LOST, retrying = true)
        assertFalse(viewModel.uiState.value.timerRunning)
    }

    @Test
    fun retryRestartsTheConnection() {
        viewModel.retry()
        assertEquals(listOf("stop", "start"), scale.commands)
    }

    @Test
    fun theCurveFollowsTheRunningTimerAndClearsOnReset() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        scale.state.value = ScaleState.Connected(null)
        scale.send(ScaleReading(5.0, 0.0, 0, overload = false))
        assertTrue(viewModel.uiState.value.curve.isEmpty())
        viewModel.toggleTimer()
        listOf(100L to 10.0, 250L to 20.0, 500L to 40.0).forEach { (at, grams) ->
            now = at
            scale.send(ScaleReading(grams, 2.0, 1, overload = false))
        }
        assertEquals(listOf(100L, 500L), viewModel.uiState.value.curve.map { it.atMs })
        viewModel.toggleTimer()
        now = 5_000
        scale.send(ScaleReading(40.0, 0.0, 1, overload = false))
        assertTrue(viewModel.uiState.value.canSave)
        assertEquals(2, viewModel.uiState.value.curve.size)
        viewModel.resetTimer()
        assertTrue(viewModel.uiState.value.curve.isEmpty())
        assertFalse(viewModel.uiState.value.canSave)
    }

    @Test
    fun theLiquidScaleGrowsInStepsOf250Grams() {
        assertEquals(250.0, autoScale(0.0), 0.0)
        assertEquals(250.0, autoScale(240.0), 0.0)
        assertEquals(500.0, autoScale(251.0), 0.0)
        assertEquals(12.0, suggestedDose(BrewMode.FILTER, 190.0), 0.0)
        assertEquals(18.0, suggestedDose(BrewMode.ESPRESSO, 36.0), 0.0)
    }
}
