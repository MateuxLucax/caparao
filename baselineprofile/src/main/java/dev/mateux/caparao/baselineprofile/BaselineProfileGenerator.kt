package dev.mateux.caparao.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import dev.mateux.caparao.journeys.EXTRA_BENCHMARK_ONBOARDED
import dev.mateux.caparao.journeys.EXTRA_BENCHMARK_SEED_BREWS
import dev.mateux.caparao.journeys.EXTRA_SCRIPTED_API
import dev.mateux.caparao.journeys.TARGET_PACKAGE
import dev.mateux.caparao.journeys.awaitText
import dev.mateux.caparao.journeys.openBrewsThenDetail
import dev.mateux.caparao.journeys.openFilterBrewToLive
import dev.mateux.caparao.journeys.pourToLive
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun startupToHome() = rule.collect(packageName = TARGET_PACKAGE, includeInStartupProfile = true) {
        launchApp(onboarded = true)
    }

    @Test
    fun filterBrewToLive() = rule.collect(packageName = TARGET_PACKAGE) {
        launchApp(onboarded = true, scriptedScale = true)
        openFilterBrewToLive()
        pourToLive()
        Thread.sleep(LIVE_PROFILE_MS)
    }

    @Test
    fun brewsListAndDetail() = rule.collect(packageName = TARGET_PACKAGE) {
        launchApp(onboarded = true, seededBrews = true)
        openBrewsThenDetail(swipes = 1)
    }
}

private const val LIVE_PROFILE_MS = 3_000L

private fun MacrobenchmarkScope.launchApp(
    onboarded: Boolean,
    scriptedScale: Boolean = false,
    seededBrews: Boolean = false,
) {
    pressHome()
    startActivityAndWait { intent ->
        if (onboarded) intent.putExtra(EXTRA_BENCHMARK_ONBOARDED, true)
        if (scriptedScale) intent.putExtra(EXTRA_SCRIPTED_API, true)
        if (seededBrews) intent.putExtra(EXTRA_BENCHMARK_SEED_BREWS, true)
    }
    device.awaitText("Home")
}
