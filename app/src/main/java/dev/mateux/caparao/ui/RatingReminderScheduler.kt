package dev.mateux.caparao.ui

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.work.WorkManager
import dev.mateux.caparao.CaparaoApplication
import dev.mateux.caparao.R
import dev.mateux.caparao.data.local.SettingsStore
import dev.mateux.caparao.model.Brew
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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
        val delay = delayMinutes.coerceIn(SettingsStore.MIN_RATING_REMINDER_DELAY_MINUTES, SettingsStore.MAX_RATING_REMINDER_DELAY_MINUTES)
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
        Intent(applicationContext, RatingReminderReceiver::class.java).apply {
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

/**
 * Whether the reminder may post for [brewId] right now: the brew still exists unrated and the app may still post
 * notifications. A discarded brew is gone from the database and a rated one is gone from [unratedBrews], so neither is
 * in the list; the reminder for a brew that no longer qualifies is silently dropped.
 */
internal fun ratingReminderEligible(brewId: String, unratedBrews: List<Brew>, notificationsAllowed: Boolean): Brew? =
    if (!notificationsAllowed) null else unratedBrews.firstOrNull { it.id == brewId }

/**
 * Whether Android's Notifications permission is granted. On Android 12, which has no such permission, `ContextCompat`
 * answers whether notifications are on, so keep it instead of `Context.checkSelfPermission`.
 */
internal fun notificationsAllowed(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

/**
 * Posts "How was the coffee?" for [brewId] when the alarm fires, after rechecking the phone's source of truth: the brew
 * still exists unrated and the app still may post notifications.
 */
internal suspend fun postRatingReminder(context: Context, brewId: String, unratedBrews: suspend () -> List<Brew>) {
    val brew = ratingReminderEligible(brewId, unratedBrews(), notificationsAllowed(context)) ?: return
    createRatingReminderChannel(context)
    val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()
    val time = DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(Date(brew.startedAt))
    val details = listOfNotNull(brew.coffee, brew.recipeName, time).joinToString(" · ")
    val rateIntent = Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_RATE_BREW
        putExtra(MainActivity.EXTRA_RATING_BREW_ID, brew.id)
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
    }
    val ratePendingIntent = PendingIntent.getActivity(
        context, RatingReminderScheduler.NOTIFICATION_ID, rateIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val laterPendingIntent = PendingIntent.getBroadcast(
        context, RatingReminderScheduler.NOTIFICATION_ID, Intent(context, RatingReminderActionReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val notification = NotificationCompat.Builder(context, RatingReminderScheduler.CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_coffee)
        .setContentTitle(context.getString(R.string.rating_reminder_title))
        .setContentText(details)
        .setStyle(NotificationCompat.BigTextStyle().bigText(details))
        .setContentIntent(ratePendingIntent)
        .setAutoCancel(true)
        .setCategory(Notification.CATEGORY_REMINDER)
        .addAction(0, context.getString(R.string.rating_reminder_rate), ratePendingIntent)
        .addAction(0, context.getString(R.string.rating_reminder_later), laterPendingIntent)
        .build()
    notification.extras.putString(RatingReminderScheduler.EXTRA_NOTIFICATION_BREW_ID, brew.id)
    try {
        NotificationManagerCompat.from(context).notify(RatingReminderScheduler.NOTIFICATION_ID, notification)
    } catch (_: SecurityException) {
        // Permission can be revoked between the check above and notify.
    }
}

/** A normal notification, shown in the main list with sound (#553); the low, silent channel before it is deleted. */
private fun createRatingReminderChannel(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.deleteNotificationChannel(RatingReminderScheduler.LEGACY_CHANNEL_ID)
    manager.createNotificationChannel(
        NotificationChannel(
            RatingReminderScheduler.CHANNEL_ID,
            context.getString(R.string.rating_reminder_channel),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = context.getString(R.string.rating_reminder_channel_description) },
    )
}

/**
 * The reminder alarm firing, and the reboot and app update that drop alarms: the first posts the reminder, the others
 * schedule the pending one again (#553).
 */
class RatingReminderReceiver internal constructor(
    /** The brews not rated yet; injected so the eligibility check runs against a test database. */
    private val unratedBrews: (Context) -> suspend () -> List<Brew>,
    /** The scheduler; injected for tests. */
    private val schedulerFor: (Context) -> RatingReminderScheduler,
) : BroadcastReceiver() {
    /** Android creates the receiver through this constructor, by reflection on its name. */
    constructor() : this(
        { context -> { (context.applicationContext as CaparaoApplication).container.brews.notRatedYet().first() } },
        { context -> RatingReminderScheduler(context) },
    )

    override fun onReceive(context: Context, intent: Intent?) {
        val scheduler = schedulerFor(context)
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> scheduler.restore()
            RatingReminderScheduler.ACTION_REMIND -> {
                val brewId = intent.getStringExtra(RatingReminderScheduler.EXTRA_BREW_ID) ?: return
                if (scheduler.pendingBrewId() == brewId) scheduler.forget()
                val result = goAsync()
                val lookup = unratedBrews(context)
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        postRatingReminder(context, brewId, lookup)
                    } finally {
                        result.finish()
                    }
                }
            }
        }
    }
}

/** The notification's Later action dismisses this single reminder. */
class RatingReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        NotificationManagerCompat.from(context).cancel(RatingReminderScheduler.NOTIFICATION_ID)
    }
}
