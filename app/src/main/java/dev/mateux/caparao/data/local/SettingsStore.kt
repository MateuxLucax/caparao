package dev.mateux.caparao.data.local

import android.content.Context
import android.content.SharedPreferences
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.model.SyncError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** What the Brews tab shows about uploads: whether a server is set, the last upload and the last error. */
data class SyncStatus(
    val serverConfigured: Boolean,
    /** Epoch ms of the last brew the server confirmed; 0 if none yet. */
    val lastSyncMs: Long,
    val lastError: SyncError?,
)

/**
 * Small persisted settings in the `settings` SharedPreferences file. File name and keys must never change. The token
 * is a secret: never log it or put it in an error.
 *
 * The keys are frozen from the first Play upload (#396): `onboarding_done`; `last_dose_`, `last_recipe_` and
 * `target_ratio_` plus a lowercase mode name; `last_steep_ms`; `guide_vibration`, `guide_vibration_on` and
 * `guide_sound`; `remote_diagnostics` and `remote_diagnostics_consent_ms`; `server_url`, `server_token`,
 * `last_sync_ms`, `last_sync_error`, `last_sync_error_detail` and `last_sync_error_brew`.
 * Added after the first upload: `capture_every_brew`, `capture_every_brew_consent_ms` and `last_capture_sent_ms` (#472);
 * `remind_to_rate` (#464), `rating_reminder_delay_minutes` and `rating_notifications_permission_asked` (#465).
 * `bedtime_minutes` stores bedtime as minutes after midnight (#525).
 * `hidden_prep_steps_` plus a lowercase mode name holds the preparation screens turned off in that mode, as a set of
 * step names (#571).
 */
class SettingsStore(private val prefs: SharedPreferences) {
    var bedtimeMinutes: Int
        get() = prefs.getInt(KEY_BEDTIME, DEFAULT_BEDTIME_MINUTES).let { it.takeIf { value -> value in 0..1439 } ?: DEFAULT_BEDTIME_MINUTES }
        set(value) = prefs.edit().putInt(KEY_BEDTIME, value.coerceIn(0, 1439)).apply()

    /** The preparation screens turned off in [mode], by step name (#571); empty shows every one. */
    fun hiddenPrepSteps(mode: BrewMode): Set<String> =
        prefs.getStringSet(KEY_HIDDEN_PREP_STEPS + mode.name.lowercase(), null)?.toSet().orEmpty()

    fun setHiddenPrepSteps(mode: BrewMode, names: Set<String>) =
        prefs.edit().putStringSet(KEY_HIDDEN_PREP_STEPS + mode.name.lowercase(), names.toSet()).apply()

    var onboardingDone: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_DONE, value).apply()

    /**
     * The recipe chosen last time in [mode], preselected on the next brew (#102): null when none was
     * ever chosen, [FREE_BREW] when the last brew had no recipe.
     */
    fun lastRecipeId(mode: BrewMode): String? = prefs.getString(KEY_LAST_RECIPE + mode.name.lowercase(), null)

    fun setLastRecipeId(mode: BrewMode, id: String) = prefs.edit().putString(KEY_LAST_RECIPE + mode.name.lowercase(), id).apply()

    /** The dose of the last free brew (no recipe) in [mode], to start the next one from. */
    fun lastDose(mode: BrewMode): Double =
        prefs.getFloat(KEY_LAST_DOSE + mode.name.lowercase(), -1f).takeIf { it > 0 }?.toDouble() ?: defaultDose(mode)

    fun setLastDose(mode: BrewMode, grams: Double) =
        prefs.edit().putFloat(KEY_LAST_DOSE + mode.name.lowercase(), grams.toFloat()).apply()

    /** The X of the 1:X ratio a free brew (no recipe) in [mode] aims for; a recipe carries its own. */
    fun targetRatio(mode: BrewMode): Double =
        prefs.getFloat(KEY_TARGET_RATIO + mode.name.lowercase(), -1f).takeIf { it > 0 }?.toDouble() ?: defaultTargetRatio(mode)

    fun setTargetRatio(mode: BrewMode, ratio: Double) =
        prefs.edit().putFloat(KEY_TARGET_RATIO + mode.name.lowercase(), ratio.toFloat()).apply()

    /** The steep of the last free French press, to start the next one from (#218). */
    fun lastSteepMs(): Long = prefs.getLong(KEY_LAST_STEEP, DEFAULT_STEEP_MS)

    fun setLastSteepMs(ms: Long) = prefs.edit().putLong(KEY_LAST_STEEP, ms).apply()

    /** Whether the Saved screen should show its local rating reminder switch (#464); on by default. */
    var remindToRate: Boolean
        get() = prefs.getBoolean(KEY_REMIND_TO_RATE, true)
        set(value) = prefs.edit().putBoolean(KEY_REMIND_TO_RATE, value).apply()

    /** Minutes after a saved brew before its rating reminder, from 5 through 15; defaults to 10 (#465). */
    var ratingReminderDelayMinutes: Int
        get() = prefs.getInt(KEY_RATING_REMINDER_DELAY, DEFAULT_RATING_REMINDER_DELAY_MINUTES)
            .coerceIn(MIN_RATING_REMINDER_DELAY_MINUTES, MAX_RATING_REMINDER_DELAY_MINUTES)
        set(value) = prefs.edit().putInt(
            KEY_RATING_REMINDER_DELAY,
            value.coerceIn(MIN_RATING_REMINDER_DELAY_MINUTES, MAX_RATING_REMINDER_DELAY_MINUTES),
        ).apply()

    /** Whether the app has already asked once for Android's Notifications permission (#465). */
    var ratingNotificationsPermissionAsked: Boolean
        get() = prefs.getBoolean(KEY_RATING_NOTIFICATIONS_PERMISSION_ASKED, false)
        set(value) = prefs.edit().putBoolean(KEY_RATING_NOTIFICATIONS_PERMISSION_ASKED, value).apply()

    /** Guided brew alerts (#103): vibration on by default, sound off. */
    var guideVibration: Boolean
        get() = prefs.getBoolean(KEY_GUIDE_VIBRATION, true)
        set(value) = prefs.edit().putBoolean(KEY_GUIDE_VIBRATION, value).apply()

    /** Where the guide vibrates when [guideVibration] is on: the phone, a paired watch, or both (the default). */
    var guideVibrationOn: VibrationTarget
        get() = prefs.getString(KEY_GUIDE_VIBRATION_ON, null)?.let { name -> VibrationTarget.entries.find { it.name == name } }
            ?: VibrationTarget.BOTH
        set(value) = prefs.edit().putString(KEY_GUIDE_VIBRATION_ON, value.name).apply()

    var guideSound: Boolean
        get() = prefs.getBoolean(KEY_GUIDE_SOUND, false)
        set(value) = prefs.edit().putBoolean(KEY_GUIDE_SOUND, value).apply()

    /**
     * Opt-in remote diagnostics (#333), off by default and independent of the upload server. The Settings UI is #334;
     * until then only tests flip it. Turning it on records [remoteDiagnosticsConsentMs].
     */
    var remoteDiagnostics: Boolean
        get() = prefs.getBoolean(KEY_REMOTE_DIAGNOSTICS, false)
        set(value) = prefs.edit()
            .putBoolean(KEY_REMOTE_DIAGNOSTICS, value)
            .also {
                if (value) it.putLong(KEY_REMOTE_DIAGNOSTICS_CONSENT, System.currentTimeMillis())
                else it.putBoolean(KEY_CAPTURE_EVERY_BREW, false)
            }
            .apply()

    /** When remote diagnostics was last turned on, epoch ms; 0 when never. Older crashes and ANRs are not sent. */
    val remoteDiagnosticsConsentMs: Long
        get() = prefs.getLong(KEY_REMOTE_DIAGNOSTICS_CONSENT, 0L)

    /** Send a bounded Sentry capture for every brew, only while diagnostics are enabled. */
    var captureEveryBrew: Boolean
        get() = remoteDiagnostics && prefs.getBoolean(KEY_CAPTURE_EVERY_BREW, false)
        set(value) {
            val enabled = value && remoteDiagnostics
            prefs.edit().putBoolean(KEY_CAPTURE_EVERY_BREW, enabled)
                .also { if (enabled) it.putLong(KEY_CAPTURE_EVERY_BREW_CONSENT, System.currentTimeMillis()) }
                .apply()
        }

    /** When the user last enabled automatic brew captures; 0 when never. */
    val captureEveryBrewConsentMs: Long
        get() = prefs.getLong(KEY_CAPTURE_EVERY_BREW_CONSENT, 0L)

    /** Epoch ms of the most recent capture confirmed by Sentry; 0 when none. */
    var lastCaptureSentMs: Long
        get() = prefs.getLong(KEY_LAST_CAPTURE_SENT, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_CAPTURE_SENT, value).apply()

    /** [remoteDiagnostics] now and after every change, so the SDK starts or stops with the toggle (#334). */
    val remoteDiagnosticsChanges: Flow<Boolean>
        get() = prefs.changes(setOf(KEY_REMOTE_DIAGNOSTICS)).map { remoteDiagnostics }.distinctUntilChanged()

    /** The upload server's base URL, empty when none is set. */
    val serverUrl: String get() = prefs.getString(KEY_SERVER_URL, "").orEmpty()

    val token: String get() = prefs.getString(KEY_TOKEN, "").orEmpty()

    /** True when uploads are on: a URL and a token are saved. */
    val serverConfigured: Boolean get() = serverUrl.isNotBlank() && token.isNotBlank()

    /** Saves the server (trimmed) and forgets the last error, which was about the previous one. */
    fun saveServer(url: String, token: String) = prefs.edit()
        .putString(KEY_SERVER_URL, url.trim())
        .putString(KEY_TOKEN, token.trim())
        .putError(null, null)
        .apply()

    /** Turns uploads off; brews already sent stay marked synced. */
    fun removeServer() = prefs.edit().remove(KEY_SERVER_URL).remove(KEY_TOKEN).putError(null, null).apply()

    var lastSyncMs: Long
        get() = prefs.getLong(KEY_LAST_SYNC, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_SYNC, value).apply()

    /** The last upload error, null once cleared (sync/UploadRunner decides when). */
    val lastSyncError: SyncError?
        get() {
            val name = prefs.getString(KEY_LAST_ERROR, null) ?: return null
            val kind = SyncError.Kind.entries.find { it.name == name } ?: return null
            return SyncError(kind, prefs.getString(KEY_LAST_ERROR_DETAIL, null))
        }

    /** The brew whose upload set [lastSyncError]. */
    val lastSyncErrorBrewId: String? get() = prefs.getString(KEY_LAST_ERROR_BREW, null)

    fun setLastSyncError(error: SyncError?, brewId: String?) = prefs.edit().putError(error, brewId).apply()

    fun currentSyncStatus() = SyncStatus(serverConfigured, lastSyncMs, lastSyncError)

    /** [currentSyncStatus] now and after every change to it. */
    val syncStatus: Flow<SyncStatus>
        get() = prefs.changes(SYNC_KEYS).map { currentSyncStatus() }.distinctUntilChanged()

    private fun SharedPreferences.Editor.putError(error: SyncError?, brewId: String?) = this
        .putString(KEY_LAST_ERROR, error?.kind?.name)
        .putString(KEY_LAST_ERROR_DETAIL, error?.detail)
        .putString(KEY_LAST_ERROR_BREW, error?.let { brewId })

    companion object {
        private const val FILE = "settings"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_LAST_DOSE = "last_dose_"
        private const val KEY_LAST_RECIPE = "last_recipe_"
        private const val KEY_GUIDE_VIBRATION = "guide_vibration"
        private const val KEY_GUIDE_VIBRATION_ON = "guide_vibration_on"
        private const val KEY_GUIDE_SOUND = "guide_sound"
        private const val KEY_REMOTE_DIAGNOSTICS = "remote_diagnostics"
        private const val KEY_REMOTE_DIAGNOSTICS_CONSENT = "remote_diagnostics_consent_ms"
        private const val KEY_CAPTURE_EVERY_BREW = "capture_every_brew"
        private const val KEY_CAPTURE_EVERY_BREW_CONSENT = "capture_every_brew_consent_ms"
        private const val KEY_LAST_CAPTURE_SENT = "last_capture_sent_ms"
        private const val KEY_TARGET_RATIO = "target_ratio_"
        private const val KEY_LAST_STEEP = "last_steep_ms"
        private const val KEY_REMIND_TO_RATE = "remind_to_rate"
        private const val KEY_RATING_REMINDER_DELAY = "rating_reminder_delay_minutes"
        private const val KEY_RATING_NOTIFICATIONS_PERMISSION_ASKED = "rating_notifications_permission_asked"
        private const val KEY_BEDTIME = "bedtime_minutes"
        private const val KEY_HIDDEN_PREP_STEPS = "hidden_prep_steps_"
        const val DEFAULT_RATING_REMINDER_DELAY_MINUTES = 10
        const val MIN_RATING_REMINDER_DELAY_MINUTES = 5
        const val MAX_RATING_REMINDER_DELAY_MINUTES = 15
        const val DEFAULT_STEEP_MS = 4 * 60 * 1000L
        const val DEFAULT_BEDTIME_MINUTES = 23 * 60
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_TOKEN = "server_token"
        private const val KEY_LAST_SYNC = "last_sync_ms"
        private const val KEY_LAST_ERROR = "last_sync_error"
        private const val KEY_LAST_ERROR_DETAIL = "last_sync_error_detail"
        private const val KEY_LAST_ERROR_BREW = "last_sync_error_brew"

        private val SYNC_KEYS = setOf(KEY_SERVER_URL, KEY_TOKEN, KEY_LAST_SYNC, KEY_LAST_ERROR, KEY_LAST_ERROR_DETAIL)

        /** [lastRecipeId] after a brew without a recipe. */
        const val FREE_BREW = ""

        /** 1:2 for espresso, 1:16 for filter and 1:15 for French press: common starting points at the bar. */
        fun defaultTargetRatio(mode: BrewMode): Double = when (mode) {
            BrewMode.ESPRESSO -> 2.0
            BrewMode.FILTER -> 16.0
            BrewMode.FRENCH_PRESS -> 15.0
        }

        /** 18 g for espresso, 20 g for filter or French press, until a free brew sets its own. */
        fun defaultDose(mode: BrewMode): Double = when (mode) {
            BrewMode.ESPRESSO -> 18.0
            BrewMode.FILTER -> 20.0
            BrewMode.FRENCH_PRESS -> 20.0
        }

        fun open(context: Context): SharedPreferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }
}

/** Where the guided brew vibrates (#107). */
enum class VibrationTarget(val phone: Boolean, val watch: Boolean) {
    PHONE(phone = true, watch = false),
    WATCH(phone = false, watch = true),
    BOTH(phone = true, watch = true),
}
