package dev.mateux.caparao.data.reminder

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import androidx.work.WorkManager
import dev.mateux.caparao.data.local.RatingReminderPrefs

/**
 * One pending local rating reminder at a time; the newest saved brew replaces the older one (#465).
 *
 * The reminder is an inexact alarm that may fire in Doze (`setAndAllowWhileIdle`), not a WorkManager job: JobScheduler
 * gave no timing guarantee, so with the app in the background or swiped away it was postponed or dropped (#553). It
 * needs no exact-alarm permission. The pending reminder is kept in its own preferences file, outside `settings`, so a
 * reboot or an app update can schedule it again while it is still inside its delay.
 */
class RatingReminderScheduler(
    context: Context,
    private val receiver: Class<out BroadcastReceiver>,
    /** Wall-clock time; injected for tests. */
    private val now: () -> Long = System::currentTimeMillis,
    /** Cancels the WorkManager job older versions queued; injected for tests, which run without WorkManager. */
    private val cancelLegacyWork: (Context) -> Unit = { WorkManager.getInstance(it).cancelUniqueWork(LEGACY_WORK_NAME) },
) {
    private val applicationContext = context.applicationContext
    private val alarms = applicationContext.getSystemService(AlarmManager::class.java)
    private val pending = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun update(brewId: String, enabled: Boolean, delayMinutes: Int) {
        if (!enabled) {
            cancelPending()
            return
        }
        val delay = delayMinutes.coerceIn(RatingReminderPrefs.MIN_DELAY_MINUTES, RatingReminderPrefs.MAX_DELAY_MINUTES)
        val triggerAt = now() + delay * 60_000L
        pending.edit { putString(KEY_BREW_ID, brewId).putLong(KEY_TRIGGER_AT, triggerAt) }
        schedule(brewId, triggerAt)
    }

    /** Cancels this brew's pending reminder and any reminder already shown for it. */
    fun cancelForBrew(brewId: String) {
        if (pendingBrewId() == brewId) cancelPending()
        cancelPostedRatingReminder(applicationContext, brewId)
    }

    /**
     * After a reboot or an app update, which drop the app's alarms: schedules the pending reminder again while it is
     * still inside its delay, and forgets one whose time has passed. Also cancels the WorkManager job older versions
     * queued, so it never posts a second reminder.
     */
    fun restore() {
        cancelLegacyWork(applicationContext)
        val brewId = pendingBrewId() ?: return
        val triggerAt = pending.getLong(KEY_TRIGGER_AT, 0)
        if (triggerAt > now()) schedule(brewId, triggerAt) else forget()
    }

    /** The brew the pending reminder is for; null when none is pending. */
    fun pendingBrewId(): String? = pending.getString(KEY_BREW_ID, null)

    /** Forgets the pending reminder, as when its alarm fires. */
    internal fun forget() = pending.edit { remove(KEY_BREW_ID).remove(KEY_TRIGGER_AT) }

    private fun schedule(brewId: String, triggerAt: Long) {
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, alarmIntent(brewId))
    }

    private fun cancelPending() {
        alarms.cancel(alarmIntent(null))
        forget()
    }

    /** One request code and FLAG_UPDATE_CURRENT: a new reminder replaces the pending one, and cancel matches any. */
    private fun alarmIntent(brewId: String?): PendingIntent = PendingIntent.getBroadcast(
        applicationContext,
        NOTIFICATION_ID,
        Intent(applicationContext, receiver).apply {
            action = ACTION_REMIND
            brewId?.let { putExtra(EXTRA_BREW_ID, it) }
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        /** The reminder posts through this channel at default importance (#553); the old one was low and silent. */
        const val CHANNEL_ID = "rating-reminder"
        /** The channel before #553, deleted: an existing channel's importance cannot be raised from code. */
        const val LEGACY_CHANNEL_ID = "rating-reminders"
        /** The WorkManager job before #553, cancelled on restore. */
        const val LEGACY_WORK_NAME = "rating-reminder"
        const val NOTIFICATION_ID = 465
        const val EXTRA_NOTIFICATION_BREW_ID = "rating_reminder_notification_brew_id"
        const val ACTION_REMIND = "dev.mateux.caparao.action.RATING_REMINDER"
        const val EXTRA_BREW_ID = "rating_reminder_brew_id"
        private const val PREFS = "rating-reminder"
        private const val KEY_BREW_ID = "brew_id"
        private const val KEY_TRIGGER_AT = "trigger_at"
    }
}

/** Dismisses the posted reminder only when it belongs to [brewId]. */
internal fun cancelPostedRatingReminder(context: Context, brewId: String) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.activeNotifications
        .filter {
            it.id == RatingReminderScheduler.NOTIFICATION_ID &&
                it.notification.extras?.getString(RatingReminderScheduler.EXTRA_NOTIFICATION_BREW_ID) == brewId
        }
        .forEach { manager.cancel(it.tag, it.id) }
}
