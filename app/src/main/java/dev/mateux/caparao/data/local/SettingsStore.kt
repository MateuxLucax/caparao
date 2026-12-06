package dev.mateux.caparao.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.SyncError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

data class SyncStatus(
    val serverConfigured: Boolean,
    val lastSyncMs: Long,
    val lastError: SyncError?,
)

class SettingsStore(prefs: SharedPreferences) {
    val onboarding = OnboardingPrefs(prefs)
    val brew = BrewPrefs(prefs)
    val guide = GuidePrefs(prefs)
    val ratingReminder = RatingReminderPrefs(prefs)
    val analytics = AnalyticsPrefs(prefs)
    val diagnostics = DiagnosticsPrefs(prefs)
    val server = ServerConfig(prefs)
    val sync = SyncStatusStore(prefs)

    companion object {
        private const val FILE = "settings"

        fun open(context: Context): SharedPreferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }
}

internal object SettingsKeys {
    const val ONBOARDING_DONE = "onboarding_done"
    const val LAST_DOSE = "last_dose_"
    const val LAST_RECIPE = "last_recipe_"
    const val TARGET_RATIO = "target_ratio_"
    const val LAST_STEEP = "last_steep_ms"
    const val HIDDEN_PREP_STEPS = "hidden_prep_steps_"
    const val GUIDE_VIBRATION = "guide_vibration"
    const val GUIDE_VIBRATION_ON = "guide_vibration_on"
    const val GUIDE_SOUND = "guide_sound"
    const val REMIND_TO_RATE = "remind_to_rate"
    const val RATING_REMINDER_DELAY = "rating_reminder_delay_minutes"
    const val RATING_NOTIFICATIONS_PERMISSION_ASKED = "rating_notifications_permission_asked"
    const val BEDTIME = "bedtime_minutes"
    const val REMOTE_DIAGNOSTICS = "remote_diagnostics"
    const val REMOTE_DIAGNOSTICS_CONSENT = "remote_diagnostics_consent_ms"
    const val CAPTURE_EVERY_BREW = "capture_every_brew"
    const val CAPTURE_EVERY_BREW_CONSENT = "capture_every_brew_consent_ms"
    const val LAST_CAPTURE_SENT = "last_capture_sent_ms"
    const val SERVER_URL = "server_url"
    const val TOKEN = "server_token"
    const val LAST_SYNC = "last_sync_ms"
    const val LAST_ERROR = "last_sync_error"
    const val LAST_ERROR_DETAIL = "last_sync_error_detail"
    const val LAST_ERROR_BREW = "last_sync_error_brew"

    fun SharedPreferences.Editor.putSyncError(error: SyncError?, brewId: String?): SharedPreferences.Editor = this
        .putString(LAST_ERROR, error?.kind?.name)
        .putString(LAST_ERROR_DETAIL, error?.detail)
        .putString(LAST_ERROR_BREW, error?.let { brewId })
}

private fun <T> SharedPreferences.pref(key: String, default: T, read: SharedPreferences.(String, T) -> T, write: SharedPreferences.Editor.(String, T) -> Any?) =
    object : ReadWriteProperty<Any, T> {
        override fun getValue(thisRef: Any, property: KProperty<*>) = read(key, default)
        override fun setValue(thisRef: Any, property: KProperty<*>, value: T) = edit { write(key, value) }
    }

private fun SharedPreferences.boolean(key: String, default: Boolean) = pref(key, default, SharedPreferences::getBoolean, SharedPreferences.Editor::putBoolean)

private fun SharedPreferences.long(key: String, default: Long) = pref(key, default, SharedPreferences::getLong, SharedPreferences.Editor::putLong)

class OnboardingPrefs(private val prefs: SharedPreferences) {
    var onboardingDone by prefs.boolean(SettingsKeys.ONBOARDING_DONE, false)
}

class BrewPrefs(private val prefs: SharedPreferences) {
    fun lastRecipeId(mode: BrewMode): String? = prefs.getString(SettingsKeys.LAST_RECIPE + mode.key, null)

    fun setLastRecipeId(mode: BrewMode, id: String) = prefs.edit { putString(SettingsKeys.LAST_RECIPE + mode.key, id) }

    fun lastDose(mode: BrewMode): Double =
        prefs.getFloat(SettingsKeys.LAST_DOSE + mode.key, -1f).takeIf { it > 0 }?.toDouble() ?: defaultDose(mode)

    fun setLastDose(mode: BrewMode, grams: Double) = prefs.edit { putFloat(SettingsKeys.LAST_DOSE + mode.key, grams.toFloat()) }

    fun targetRatio(mode: BrewMode): Double =
        prefs.getFloat(SettingsKeys.TARGET_RATIO + mode.key, -1f).takeIf { it > 0 }?.toDouble() ?: defaultTargetRatio(mode)

    fun setTargetRatio(mode: BrewMode, ratio: Double) = prefs.edit { putFloat(SettingsKeys.TARGET_RATIO + mode.key, ratio.toFloat()) }

    fun lastSteepMs(): Long = prefs.getLong(SettingsKeys.LAST_STEEP, DEFAULT_STEEP_MS)

    fun setLastSteepMs(ms: Long) = prefs.edit { putLong(SettingsKeys.LAST_STEEP, ms) }

    fun hiddenPrepSteps(mode: BrewMode): Set<String> =
        prefs.getStringSet(SettingsKeys.HIDDEN_PREP_STEPS + mode.key, null)?.toSet().orEmpty()

    fun setHiddenPrepSteps(mode: BrewMode, names: Set<String>) =
        prefs.edit { putStringSet(SettingsKeys.HIDDEN_PREP_STEPS + mode.key, names.toSet()) }

    private val BrewMode.key: String get() = name.lowercase()

    companion object {
        const val FREE_BREW = ""
        const val DEFAULT_STEEP_MS = 4 * 60 * 1000L

        fun defaultTargetRatio(mode: BrewMode): Double = when (mode) {
            BrewMode.ESPRESSO -> 2.0
            BrewMode.FILTER -> 16.0
            BrewMode.FRENCH_PRESS -> 15.0
        }

        fun defaultDose(mode: BrewMode): Double = when (mode) {
            BrewMode.ESPRESSO -> 18.0
            BrewMode.FILTER -> 20.0
            BrewMode.FRENCH_PRESS -> 20.0
        }
    }
}

class GuidePrefs(private val prefs: SharedPreferences) {
    var guideVibration by prefs.boolean(SettingsKeys.GUIDE_VIBRATION, true)

    var guideVibrationOn: VibrationTarget
        get() = prefs.getString(SettingsKeys.GUIDE_VIBRATION_ON, null)?.let { name -> VibrationTarget.entries.find { it.name == name } }
            ?: VibrationTarget.BOTH
        set(value) = prefs.edit { putString(SettingsKeys.GUIDE_VIBRATION_ON, value.name) }

    var guideSound by prefs.boolean(SettingsKeys.GUIDE_SOUND, false)
}

class RatingReminderPrefs(private val prefs: SharedPreferences) {
    var remindToRate by prefs.boolean(SettingsKeys.REMIND_TO_RATE, true)

    var ratingReminderDelayMinutes: Int
        get() = prefs.getInt(SettingsKeys.RATING_REMINDER_DELAY, DEFAULT_DELAY_MINUTES).coerceIn(MIN_DELAY_MINUTES, MAX_DELAY_MINUTES)
        set(value) = prefs.edit { putInt(SettingsKeys.RATING_REMINDER_DELAY, value.coerceIn(MIN_DELAY_MINUTES, MAX_DELAY_MINUTES)) }

    var ratingNotificationsPermissionAsked by prefs.boolean(SettingsKeys.RATING_NOTIFICATIONS_PERMISSION_ASKED, false)

    companion object {
        const val DEFAULT_DELAY_MINUTES = 10
        const val MIN_DELAY_MINUTES = 5
        const val MAX_DELAY_MINUTES = 15
    }
}

class AnalyticsPrefs(private val prefs: SharedPreferences) {
    var bedtimeMinutes: Int
        get() = prefs.getInt(SettingsKeys.BEDTIME, DEFAULT_BEDTIME_MINUTES).takeIf { it in 0..1439 } ?: DEFAULT_BEDTIME_MINUTES
        set(value) = prefs.edit { putInt(SettingsKeys.BEDTIME, value.coerceIn(0, 1439)) }

    companion object {
        const val DEFAULT_BEDTIME_MINUTES = 23 * 60
    }
}

class DiagnosticsPrefs(private val prefs: SharedPreferences) {
    var remoteDiagnostics: Boolean
        get() = prefs.getBoolean(SettingsKeys.REMOTE_DIAGNOSTICS, false)
        set(value) = prefs.edit {
            putBoolean(SettingsKeys.REMOTE_DIAGNOSTICS, value)
            if (value) putLong(SettingsKeys.REMOTE_DIAGNOSTICS_CONSENT, System.currentTimeMillis())
            else putBoolean(SettingsKeys.CAPTURE_EVERY_BREW, false)
        }

    val remoteDiagnosticsConsentMs: Long
        get() = prefs.getLong(SettingsKeys.REMOTE_DIAGNOSTICS_CONSENT, 0L)

    var captureEveryBrew: Boolean
        get() = remoteDiagnostics && prefs.getBoolean(SettingsKeys.CAPTURE_EVERY_BREW, false)
        set(value) {
            val enabled = value && remoteDiagnostics
            prefs.edit {
                putBoolean(SettingsKeys.CAPTURE_EVERY_BREW, enabled)
                if (enabled) putLong(SettingsKeys.CAPTURE_EVERY_BREW_CONSENT, System.currentTimeMillis())
            }
        }

    val captureEveryBrewConsentMs: Long
        get() = prefs.getLong(SettingsKeys.CAPTURE_EVERY_BREW_CONSENT, 0L)

    var lastCaptureSentMs by prefs.long(SettingsKeys.LAST_CAPTURE_SENT, 0L)

    val remoteDiagnosticsChanges: Flow<Boolean>
        get() = prefs.changes(setOf(SettingsKeys.REMOTE_DIAGNOSTICS)).map { remoteDiagnostics }.distinctUntilChanged()
}

class ServerConfig(private val prefs: SharedPreferences) {
    val serverUrl: String get() = prefs.getString(SettingsKeys.SERVER_URL, "").orEmpty()

    val token: String get() = prefs.getString(SettingsKeys.TOKEN, "").orEmpty()

    val serverConfigured: Boolean get() = serverUrl.isNotBlank() && token.isNotBlank()

    fun saveServer(url: String, token: String) = prefs.edit {
        putString(SettingsKeys.SERVER_URL, url.trim())
        putString(SettingsKeys.TOKEN, token.trim())
        with(SettingsKeys) { putSyncError(null, null) }
    }

    fun removeServer() = prefs.edit {
        remove(SettingsKeys.SERVER_URL).remove(SettingsKeys.TOKEN)
        with(SettingsKeys) { putSyncError(null, null) }
    }
}

class SyncStatusStore(private val prefs: SharedPreferences) {
    private val server = ServerConfig(prefs)

    var lastSyncMs by prefs.long(SettingsKeys.LAST_SYNC, 0L)

    val lastSyncError: SyncError?
        get() {
            val name = prefs.getString(SettingsKeys.LAST_ERROR, null) ?: return null
            val kind = SyncError.Kind.entries.find { it.name == name } ?: return null
            return SyncError(kind, prefs.getString(SettingsKeys.LAST_ERROR_DETAIL, null))
        }

    val lastSyncErrorBrewId: String? get() = prefs.getString(SettingsKeys.LAST_ERROR_BREW, null)

    fun setLastSyncError(error: SyncError?, brewId: String?) = prefs.edit { with(SettingsKeys) { putSyncError(error, brewId) } }

    fun currentSyncStatus() = SyncStatus(server.serverConfigured, lastSyncMs, lastSyncError)

    val syncStatus: Flow<SyncStatus>
        get() = prefs.changes(SYNC_KEYS).map { currentSyncStatus() }.distinctUntilChanged()

    private companion object {
        val SYNC_KEYS = setOf(
            SettingsKeys.SERVER_URL, SettingsKeys.TOKEN, SettingsKeys.LAST_SYNC, SettingsKeys.LAST_ERROR, SettingsKeys.LAST_ERROR_DETAIL,
        )
    }
}

enum class VibrationTarget(val phone: Boolean, val watch: Boolean) {
    PHONE(phone = true, watch = false),
    WATCH(phone = false, watch = true),
    BOTH(phone = true, watch = true),
}
