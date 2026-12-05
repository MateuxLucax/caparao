package dev.mateux.caparao.macrobenchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import dev.mateux.caparao.journeys.EXTRA_BENCHMARK_ONBOARDED
import dev.mateux.caparao.journeys.EXTRA_BENCHMARK_SEED_BREWS
import dev.mateux.caparao.journeys.EXTRA_SCRIPTED_API
import dev.mateux.caparao.journeys.TARGET_PACKAGE
import dev.mateux.caparao.journeys.openBrewsThenDetail
import dev.mateux.caparao.journeys.openFilterBrewToLive
import dev.mateux.caparao.journeys.pourToLive
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class BrewBenchmarks {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun brewsListAndDetailWithoutProfile() = brewsListAndDetail(CompilationMode.None())

    @Test
    fun brewsListAndDetailWithProfile() = brewsListAndDetail(baselineProfile())

    @Test
    fun filterBrewLiveWithoutProfile() = filterBrewLive(CompilationMode.None())

    @Test
    fun filterBrewLiveWithProfile() = filterBrewLive(baselineProfile())

    private fun baselineProfile() = CompilationMode.Partial(BaselineProfileMode.Require, warmupIterations = WARMUP_ITERATIONS)

    private fun brewsListAndDetail(compilationMode: CompilationMode) = rule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = compilationMode,
        startupMode = StartupMode.WARM,
        iterations = ITERATIONS,
    ) {
        startActivityAndWait { intent ->
            intent.putExtra(EXTRA_BENCHMARK_ONBOARDED, true)
            intent.putExtra(EXTRA_BENCHMARK_SEED_BREWS, true)
        }
        openBrewsThenDetail(swipes = 3)
    }

    private fun filterBrewLive(compilationMode: CompilationMode) = rule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = compilationMode,
        startupMode = StartupMode.COLD,
        iterations = ITERATIONS,
    ) {
        startActivityAndWait { intent ->
            intent.putExtra(EXTRA_BENCHMARK_ONBOARDED, true)
            intent.putExtra(EXTRA_SCRIPTED_API, true)
        }
        openFilterBrewToLive()
        pourToLive()
        Thread.sleep(LIVE_MEASURE_MS)
    }
}
