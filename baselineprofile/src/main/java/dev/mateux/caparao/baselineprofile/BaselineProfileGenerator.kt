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

/**
 * The three critical journeys of #312, collected into app/src/release/generated/baselineProfiles by
 * `./gradlew :app:generateReleaseBaselineProfile`.
 *
 * The generator runs against the app's nonMinifiedRelease variant, which carries the debug source set and
 * `SCRIPTED_SCALE` (see app/build.gradle.kts): the scripted scale stands in for the Dot, as on the emulator.
 * The UI labels are the English defaults; run the generator on an English-locale device or emulator.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    /** Cold start to Home, with onboarding already done. */
    @Test
    fun startupToHome() = rule.collect(packageName = TARGET_PACKAGE, includeInStartupProfile = true) {
        launchApp(onboarded = true)
    }

    /** A filter free brew with the scripted scale, through the dose and prepare steps to the live screen. */
    @Test
    fun filterBrewToLive() = rule.collect(packageName = TARGET_PACKAGE) {
        launchApp(onboarded = true, scriptedScale = true)
        openFilterBrewToLive()
        // The screen tares on Ready; the scripted pour resumes the scale and walks Taring through Brewing.
        pourToLive()
        Thread.sleep(LIVE_PROFILE_MS)
    }

    /** The Brews tab scrolled, then a brew detail with its chart. */
    @Test
    fun brewsListAndDetail() = rule.collect(packageName = TARGET_PACKAGE) {
        launchApp(onboarded = true, seededBrews = true)
        openBrewsThenDetail(swipes = 1)
    }
}

private const val LIVE_PROFILE_MS = 3_000L

/** Launches the app and waits for the Home tab, failing with the screen name when a step is missing. */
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
