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

class RatingReminderScheduler(
    context: Context,
    private val receiver: Class<out BroadcastReceiver>,
    private val now: () -> Long = System::currentTimeMillis,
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

    fun cancelForBrew(brewId: String) {
        if (pendingBrewId() == brewId) cancelPending()
        cancelPostedRatingReminder(applicationContext, brewId)
    }

    fun restore() {
        cancelLegacyWork(applicationContext)
        val brewId = pendingBrewId() ?: return
        val triggerAt = pending.getLong(KEY_TRIGGER_AT, 0)
        if (triggerAt > now()) schedule(brewId, triggerAt) else forget()
    }

    fun pendingBrewId(): String? = pending.getString(KEY_BREW_ID, null)

    internal fun forget() = pending.edit { remove(KEY_BREW_ID).remove(KEY_TRIGGER_AT) }

    private fun schedule(brewId: String, triggerAt: Long) {
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, alarmIntent(brewId))
    }

    private fun cancelPending() {
        alarms.cancel(alarmIntent(null))
        forget()
    }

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
        const val CHANNEL_ID = "rating-reminder"
        const val LEGACY_CHANNEL_ID = "rating-reminders"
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

internal fun cancelPostedRatingReminder(context: Context, brewId: String) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.activeNotifications
        .filter {
            it.id == RatingReminderScheduler.NOTIFICATION_ID &&
                it.notification.extras?.getString(RatingReminderScheduler.EXTRA_NOTIFICATION_BREW_ID) == brewId
        }
        .forEach { manager.cancel(it.tag, it.id) }
}
