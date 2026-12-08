package dev.mateux.caparao.ui.screens
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mateux.caparao.BuildConfig
import dev.mateux.caparao.R
import dev.mateux.caparao.model.ScaleError
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.model.SyncError
import dev.mateux.caparao.ui.format.message
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo
import kotlinx.coroutines.CompletableDeferred
import dev.mateux.caparao.ui.format.Format
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ScreenSettingsTests(lang: String, theme: String) : ScreenTestSupport(lang, theme) {
    @Test
    fun settingsKeepsSimpleControlsOnTheList() {
        open("idle-5min", 0)
        click(R.string.tab_settings)
        compose.onNodeWithTag("settings-scale").assert(hasText(text(R.string.scale_connected)))
        compose.onNodeWithText(text(R.string.local_only)).assertExists()
        compose.onNodeWithText(context.getString(R.string.settings_about, BuildConfig.VERSION_NAME)).assertExists()
        compose.onAllNodesWithText(text(R.string.tab_settings)).assertCountEquals(1)
        click(R.string.settings_sound_vibration)
        compose.onNodeWithText(text(R.string.guide_vibration)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.guide_sound)).assertIsDisplayed()
        assertTrue(compose.onNodeWithText(text(R.string.guide_sound)).fetchSemanticsNode().boundsInRoot.top <
            compose.onNodeWithText(text(R.string.guide_vibration)).fetchSemanticsNode().boundsInRoot.top)
        assertTrue(compose.onNodeWithText(text(R.string.guide_vibration)).fetchSemanticsNode().boundsInRoot.top <
            compose.onNodeWithText(text(R.string.vibrate_on_both)).fetchSemanticsNode().boundsInRoot.top)
    }

    @Test
    fun connectedScaleOpensWithReconnect() {
        open("idle-5min", 0)
        click(R.string.tab_settings)
        click(R.string.section_scale)
        compose.onNodeWithText(text(R.string.scale_connected)).assertExists()
        compose.onNodeWithText(text(R.string.reconnect)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.allow_bluetooth)).assertDoesNotExist()
    }

    @Test
    fun vibrationChoiceHidesWhenVibrationIsOff() {
        open("idle-5min", 0)
        click(R.string.tab_settings)
        click(R.string.settings_sound_vibration)
        compose.onNodeWithText(text(R.string.vibrate_on_both)).assertExists()
        click(R.string.guide_vibration)
        compose.onNodeWithText(text(R.string.vibrate_on_both)).assertDoesNotExist()
        assertFalse(settings.guide.guideVibration)
    }

    @Test
    fun bedtimeIsChosenInASheetWithStepsAndChoices() {
        open("idle-5min", 0)
        click(R.string.tab_settings)
        compose.onNodeWithTag("bedtime").performScrollTo().performClick()
        compose.onNodeWithText("22:00").performClick()
        compose.onNodeWithContentDescription(context.getString(R.string.adjustment_more, text(R.string.time_hour))).performClick()
        compose.onNodeWithContentDescription(context.getString(R.string.adjustment_less, text(R.string.time_minute))).performClick()
        compose.onNodeWithTag("bedtime-value").assert(hasText("22:55"))
        click(R.string.save)
        assertEquals(22 * 60 + 55, settings.analytics.bedtimeMinutes)
        compose.onNodeWithTag("bedtime").assert(hasText("22:55"))
    }

    @Test
    fun serverOpensAsADetailAndBackReturnsToSettings() {
        open("idle-5min", 0)
        click(R.string.tab_settings)
        click(R.string.section_server)
        compose.onNodeWithText(text(R.string.server_detail_text)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.server_url)).assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.onNodeWithText(text(R.string.settings_sound_vibration)).assertIsDisplayed()
    }

    @Test
    fun serverRowShowsLastUploadError() {
        settings.server.saveServer("https://coffee.example.com", "dev-token")
        settings.sync.setLastSyncError(SyncError(SyncError.Kind.UNAUTHORIZED, null), null)
        open("idle-5min", 0)
        click(R.string.tab_settings)
        compose.onNodeWithText(text(SyncError.Kind.UNAUTHORIZED.message)).assertExists()
    }

    @Test
    fun oldSyncStatusIncludesItsDateWithoutShowingCredentials() {
        val oldSync = 1_700_000_000_000L
        settings.server.saveServer("https://coffee.example.com", "dev-token")
        settings.sync.lastSyncMs = oldSync
        open("idle-5min", 0)
        click(R.string.tab_settings)
        compose.onNodeWithText(context.getString(R.string.last_sync, Format.dateTime(oldSync, locale))).assertIsDisplayed()
        compose.onNodeWithText("https://coffee.example.com").assertDoesNotExist()
        compose.onNodeWithText("dev-token").assertDoesNotExist()
    }

    @Test
    fun revokedBluetoothPermissionAppearsInScaleDetail() {
        bluetoothGranted = false
        open("idle-5min", 0)
        click(R.string.tab_settings)
        compose.onNodeWithText(text(R.string.settings_allow_nearby)).assertExists()
        click(R.string.section_scale)
        compose.onNodeWithText(text(R.string.allow_bluetooth)).assertIsDisplayed()
    }

    @Test
    fun scaleFailureShowsItsTitleAndPairingHintInDetail() {
        val scale = open("idle-5min", 0)
        click(R.string.tab_settings)
        scale.state.value = ScaleState.Failed(ScaleError.PAIRED_ELSEWHERE, retrying = false)
        compose.onNodeWithText(text(R.string.error_paired_elsewhere)).assertExists()
        click(R.string.section_scale)
        compose.onNodeWithText(text(R.string.hint_paired_elsewhere)).assertIsDisplayed()
    }

    @Test
    fun diagnosticsRowShowsCaptureStatusAfterReturning() {
        openDiagnosticsCard()
        diagnosticsAction(R.string.capture_start)
        waitFor(R.string.capture_running)
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.onNodeWithText(text(R.string.capture_running)).assertExists()
    }

    @Test
    fun openingDiagnosticsAgainDoesNotResendPendingCapture() {
        openDiagnosticsCard()
        diagnosticsAction(R.string.capture_start)
        waitFor(R.string.capture_running)
        diagnosticsAction(R.string.capture_stop)
        waitFor(R.string.capture_pending)
        assertEquals(1, diagnosticsSendAttempts.get())
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        click(R.string.section_diagnostics)
        compose.waitForIdle()
        assertEquals(1, diagnosticsSendAttempts.get())
    }

    @Test
    fun diagnosticsOptInControlsCaptureSection() {
        openDiagnosticsCard(optedIn = false)
        compose.onNodeWithTag("diagnostics-opt-in").performScrollTo().assert(isOn().not())
        compose.onNodeWithText(text(R.string.capture_start)).assertDoesNotExist()

        compose.onNodeWithTag("diagnostics-opt-in").performClick()
        compose.waitUntil(5_000) { settings.diagnostics.remoteDiagnostics }
        waitFor(R.string.capture_start)
        compose.onNodeWithTag("diagnostics-opt-in").assert(isOn())

        compose.onNodeWithTag("diagnostics-opt-in").performClick()
        compose.onNodeWithText(text(R.string.capture_start)).assertDoesNotExist()
    }

    @Test
    fun captureEveryBrewIsOffByDefaultAndTiedToDiagnosticsConsent() {
        openDiagnosticsCard(optedIn = false)
        compose.onNodeWithTag("diagnostics-opt-in").performClick()
        waitFor(R.string.capture_every_brew)
        compose.onNodeWithTag("capture-every-brew").assert(isOn().not())
        compose.onNodeWithText(text(R.string.capture_start)).assertIsDisplayed()

        compose.onNodeWithTag("capture-every-brew").performClick()
        assertTrue(settings.diagnostics.captureEveryBrew)
        assertTrue(settings.diagnostics.captureEveryBrewConsentMs > 0L)
        compose.onNodeWithText(text(R.string.capture_start)).assertDoesNotExist()

        compose.onNodeWithTag("diagnostics-opt-in").performClick()
        assertFalse(settings.diagnostics.captureEveryBrew)
        compose.onNodeWithText(text(R.string.capture_every_brew)).assertDoesNotExist()
    }

    @Test
    fun diagnosticsSectionIsHiddenWhenUnavailable() {
        openDiagnosticsCard(optedIn = true, available = false)
        compose.onNodeWithText(text(R.string.section_diagnostics)).assertDoesNotExist()
    }

    @Test
    fun diagnosticsCopyNamesUploadedData() {
        openDiagnosticsCard(optedIn = false)
        compose.onNodeWithText(text(R.string.diagnostics_text)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(text(R.string.diagnostics_off_text)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.section_diagnostics)).assertIsDisplayed()
        compose.onNodeWithTag("diagnostics-opt-in").performClick()
        waitFor(R.string.capture_start)
        compose.onNodeWithText(text(R.string.diagnostics_off_text)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.capture_start)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun diagnosticsIdle() {
        openDiagnosticsCard()
        compose.onNodeWithText(text(R.string.capture_start)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.capture_last_sent, text(R.string.capture_never_sent))).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.capture_pending_uploads, 0)).assertIsDisplayed()
    }

    @Test
    fun diagnosticsRecording() {
        openDiagnosticsCard()
        diagnosticsAction(R.string.capture_start)
        waitFor(R.string.capture_running)
        compose.onNodeWithContentDescription(context.getString(R.string.capture_elapsed, 0, 0)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(text(R.string.capture_stop)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun diagnosticsPendingUpload() {
        openDiagnosticsCard()
        diagnosticsAction(R.string.capture_start)
        waitFor(R.string.capture_running)
        diagnosticsAction(R.string.capture_stop)
        waitFor(R.string.capture_pending)
        compose.onNodeWithText(text(R.string.capture_start)).performScrollTo().assertIsEnabled().performClick()
        waitFor(R.string.capture_running)
    }

    @Test
    fun diagnosticsSent() {
        diagnosticsSendSucceeds = true
        openDiagnosticsCard()
        diagnosticsAction(R.string.capture_start)
        waitFor(R.string.capture_running)
        diagnosticsAction(R.string.capture_stop)
        waitFor(R.string.capture_sent)
    }

    @Test
    fun diagnosticsIncomplete() {
        openDiagnosticsCard()
        diagnosticsAction(R.string.capture_start)
        waitFor(R.string.capture_running)
        diagnostics.recordDisconnect()
        waitFor(R.string.diagnostics_incomplete)
        compose.onNodeWithText(text(R.string.diagnostics_reason_disconnected)).assertIsDisplayed()
    }

    @Test
    fun serverRefusesPublicHttp() {
        localServer = false
        open("idle-5min", 0)
        click(R.string.tab_settings)
        click(R.string.section_server)
        serverField(R.string.server_url, "http://coffee.example.com")
        serverField(R.string.server_token, "dev-token")
        compose.onNodeWithText(text(R.string.save)).performScrollTo().performClick()
        waitFor(R.string.url_http_not_local)
        compose.onNodeWithText(text(R.string.save)).assertIsNotEnabled()
        assertFalse(settings.server.serverConfigured)

        compose.onNodeWithText(text(R.string.test_connection)).performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue("the token is never sent to a refused http server", serverChecks.isEmpty())
        compose.onNodeWithText(text(R.string.url_http_not_local)).assertExists()

        serverField(R.string.server_url, "https://coffee.example.com")
        compose.onNodeWithText(text(R.string.url_http_not_local)).assertDoesNotExist()
    }

    @Test
    fun onboardingRefusesPublicHttp() {
        localServer = false
        open("press-ramp", 38_300, onboardingDone = false)
        waitFor(R.string.welcome_title)
        click(R.string.get_started)
        click(R.string.skip)
        compose.waitUntilAtLeastOneExists(hasText(text(R.string.scale_connected)), 5_000)
        click(R.string.next)
        waitFor(R.string.server_title)
        serverField(R.string.server_url, "http://coffee.example.com")
        serverField(R.string.server_token, "dev-token")
        compose.onNodeWithText(text(R.string.finish)).performClick()
        waitFor(R.string.url_http_not_local)
        compose.onNodeWithText(text(R.string.finish)).assertIsNotEnabled()
        assertFalse(settings.server.serverConfigured)
        assertTrue("the token is never sent to a refused http server", serverChecks.isEmpty())
    }

    @Test
    fun serverShowsCheckingWhileTheHostResolves() {
        localServer = true
        localServerGate = CompletableDeferred()
        open("idle-5min", 0)
        click(R.string.tab_settings)
        click(R.string.section_server)
        serverField(R.string.server_url, "http://nas:8080")
        serverField(R.string.server_token, "dev-token")
        compose.onNodeWithText(text(R.string.save)).performScrollTo().performClick()
        waitFor(R.string.server_checking)
        compose.onNodeWithText(text(R.string.server_checking)).assertIsNotEnabled()

        localServerGate!!.complete(Unit)
        compose.waitUntil(5_000) { settings.server.serverConfigured }
    }

    @Test
    fun serverSavesLocalHttpWithoutAWarning() {
        localServer = true
        open("idle-5min", 0)
        click(R.string.tab_settings)
        click(R.string.section_server)
        serverField(R.string.server_url, "http://nas.local:8080")
        serverField(R.string.server_token, "dev-token")
        compose.onNodeWithText(text(R.string.save)).performScrollTo().performClick()
        compose.waitUntil(5_000) { settings.server.serverConfigured }
        assertEquals("http://nas.local:8080", settings.server.serverUrl)
        compose.onNodeWithText(text(R.string.url_http_not_local)).assertDoesNotExist()
    }

    @Test
    fun settingsHasNoColorsOption() {
        open("idle-5min", 0)
        click(R.string.tab_settings)
        val removedColorLabels = if (lang == "pt-BR") listOf("Cores", "Sistema") else listOf("Colors", "System")
        removedColorLabels.forEach { compose.onNodeWithText(it).assertDoesNotExist() }
    }

}

@Config(qualifiers = "en-w411dp-h891dp-notnight-xxhdpi")
class SettingsEnLightTest : ScreenSettingsTests("en", "light")

@Config(qualifiers = "pt-rBR-w411dp-h891dp-night-xxhdpi")
class SettingsPtBrDarkTest : ScreenSettingsTests("pt-BR", "dark")

