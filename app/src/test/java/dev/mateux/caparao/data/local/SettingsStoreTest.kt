package dev.mateux.caparao.data.local

import androidx.core.content.edit
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.SyncError
import dev.mateux.caparao.ui.FakePreferences
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsStoreTest {
    @Test
    fun valuesWrittenUnderTheFrozenKeysReadBackThroughEachGroup() {
        val preferences = FakePreferences()
        preferences.edit {
            putBoolean("onboarding_done", true)
            putFloat("last_dose_espresso", 17.5f)
            putString("last_recipe_filter", "v60")
            putFloat("target_ratio_french_press", 14f)
            putLong("last_steep_ms", 300_000L)
            putStringSet("hidden_prep_steps_espresso", setOf("WDT"))
            putBoolean("guide_vibration", false)
            putString("guide_vibration_on", "WATCH")
            putBoolean("guide_sound", true)
            putBoolean("remind_to_rate", false)
            putInt("rating_reminder_delay_minutes", 7)
            putBoolean("rating_notifications_permission_asked", true)
            putInt("bedtime_minutes", 22 * 60)
            putBoolean("remote_diagnostics", true)
            putLong("remote_diagnostics_consent_ms", 11L)
            putBoolean("capture_every_brew", true)
            putLong("capture_every_brew_consent_ms", 12L)
            putLong("last_capture_sent_ms", 13L)
            putString("server_url", "https://coffee.example.com")
            putString("server_token", "dev-token")
            putLong("last_sync_ms", 14L)
            putString("last_sync_error", "UNAUTHORIZED")
            putString("last_sync_error_detail", "401")
            putString("last_sync_error_brew", "b1")
        }
        val settings = SettingsStore(preferences)

        assertTrue(settings.onboarding.onboardingDone)
        assertEquals(17.5, settings.brew.lastDose(BrewMode.ESPRESSO), 0.0)
        assertEquals("v60", settings.brew.lastRecipeId(BrewMode.FILTER))
        assertEquals(14.0, settings.brew.targetRatio(BrewMode.FRENCH_PRESS), 0.0)
        assertEquals(300_000L, settings.brew.lastSteepMs())
        assertEquals(setOf("WDT"), settings.brew.hiddenPrepSteps(BrewMode.ESPRESSO))
        assertFalse(settings.guide.guideVibration)
        assertEquals(VibrationTarget.WATCH, settings.guide.guideVibrationOn)
        assertTrue(settings.guide.guideSound)
        assertFalse(settings.ratingReminder.remindToRate)
        assertEquals(7, settings.ratingReminder.ratingReminderDelayMinutes)
        assertTrue(settings.ratingReminder.ratingNotificationsPermissionAsked)
        assertEquals(22 * 60, settings.analytics.bedtimeMinutes)
        assertTrue(settings.diagnostics.remoteDiagnostics)
        assertEquals(11L, settings.diagnostics.remoteDiagnosticsConsentMs)
        assertTrue(settings.diagnostics.captureEveryBrew)
        assertEquals(12L, settings.diagnostics.captureEveryBrewConsentMs)
        assertEquals(13L, settings.diagnostics.lastCaptureSentMs)
        assertEquals("https://coffee.example.com", settings.server.serverUrl)
        assertEquals("dev-token", settings.server.token)
        assertTrue(settings.server.serverConfigured)
        assertEquals(14L, settings.sync.lastSyncMs)
        assertEquals(SyncError(SyncError.Kind.UNAUTHORIZED, "401"), settings.sync.lastSyncError)
        assertEquals("b1", settings.sync.lastSyncErrorBrewId)
    }

    @Test
    fun savingAServerClearsTheLastSyncError() {
        val settings = SettingsStore(FakePreferences())
        settings.sync.setLastSyncError(SyncError(SyncError.Kind.UNAUTHORIZED), "b1")
        settings.server.saveServer(" https://coffee.example.com ", "dev-token")
        assertEquals(null, settings.sync.lastSyncError)
        assertEquals("https://coffee.example.com", settings.server.serverUrl)
        assertTrue(settings.sync.currentSyncStatus().serverConfigured)
    }

    @Test
    fun remindToRateDefaultsOnAndPersistsChanges() {
        val preferences = FakePreferences()
        val settings = SettingsStore(preferences)

        assertTrue(settings.ratingReminder.remindToRate)
        settings.ratingReminder.remindToRate = false
        assertFalse(SettingsStore(preferences).ratingReminder.remindToRate)
    }

    @Test
    fun ratingReminderDelayDefaultsToTenAndStaysBetweenFiveAndFifteenMinutes() {
        val preferences = FakePreferences()
        val settings = SettingsStore(preferences)

        assertEquals(10, settings.ratingReminder.ratingReminderDelayMinutes)
        settings.ratingReminder.ratingReminderDelayMinutes = 4
        assertEquals(5, SettingsStore(preferences).ratingReminder.ratingReminderDelayMinutes)
        settings.ratingReminder.ratingReminderDelayMinutes = 16
        assertEquals(15, SettingsStore(preferences).ratingReminder.ratingReminderDelayMinutes)
        settings.ratingReminder.ratingReminderDelayMinutes = 12
        assertEquals(12, SettingsStore(preferences).ratingReminder.ratingReminderDelayMinutes)
    }

    @Test
    fun notificationPermissionPromptStateDefaultsToNotAskedAndPersists() {
        val preferences = FakePreferences()
        val settings = SettingsStore(preferences)

        assertFalse(settings.ratingReminder.ratingNotificationsPermissionAsked)
        settings.ratingReminder.ratingNotificationsPermissionAsked = true
        assertTrue(SettingsStore(preferences).ratingReminder.ratingNotificationsPermissionAsked)
    }

    @Test
    fun bedtimeDefaultsToElevenAndPersistsValidMinutes() {
        val preferences = FakePreferences()
        val settings = SettingsStore(preferences)
        assertEquals(23 * 60, settings.analytics.bedtimeMinutes)
        settings.analytics.bedtimeMinutes = 21 * 60 + 30
        assertEquals(21 * 60 + 30, SettingsStore(preferences).analytics.bedtimeMinutes)
    }
}
