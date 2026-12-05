package dev.mateux.caparao.ui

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
import dev.mateux.caparao.CaparaoApplication
import dev.mateux.caparao.R
import dev.mateux.caparao.data.reminder.RatingReminderScheduler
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
        { context -> RatingReminderScheduler(context, RatingReminderReceiver::class.java) },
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
