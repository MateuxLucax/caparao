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
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.toArgb
import dev.mateux.caparao.model.BrewMode
import dev.mateux.caparao.ui.theme.colorScheme
import dev.mateux.caparao.ui.theme.palette
import dev.mateux.caparao.ui.components.icon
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

internal fun ratingReminderEligible(brewId: String, unratedBrews: List<Brew>, notificationsAllowed: Boolean): Brew? =
    if (!notificationsAllowed) null else unratedBrews.firstOrNull { it.id == brewId }

internal fun notificationsAllowed(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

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
        .setSmallIcon(brew.mode.icon)
        .setColor(modeScheme(brew.mode).primary.toArgb())
        .setLargeIcon(modeLargeIcon(context, brew.mode))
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
    }
}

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

class RatingReminderReceiver internal constructor(
    private val unratedBrews: (Context) -> suspend () -> List<Brew>,
    private val schedulerFor: (Context) -> RatingReminderScheduler,
) : BroadcastReceiver() {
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

class RatingReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        NotificationManagerCompat.from(context).cancel(RatingReminderScheduler.NOTIFICATION_ID)
    }
}

private fun modeScheme(mode: BrewMode) = colorScheme(mode.palette(), dark = false)

internal fun modeLargeIcon(context: Context, mode: BrewMode, sizePx: Int = 128): Bitmap {
    val scheme = modeScheme(mode)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = scheme.primaryContainer.toArgb() })
    val icon = checkNotNull(context.getDrawable(mode.icon)).mutate()
    icon.setTint(scheme.onPrimaryContainer.toArgb())
    val inset = sizePx / 5
    icon.setBounds(inset, inset, sizePx - inset, sizePx - inset)
    icon.draw(canvas)
    return bitmap
}
