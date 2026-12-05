package dev.mateux.caparao.ui

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.mateux.caparao.R
import dev.mateux.caparao.data.local.BrewDatabase
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.SeedBuiltInRecipes
import dev.mateux.caparao.data.reminder.RatingReminderScheduler
import dev.mateux.caparao.data.reminder.cancelPostedRatingReminder
import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.BrewMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The rating reminder on the JVM (Robolectric): one inexact alarm allowed in Doze, replaced by the newest brew,
 * cancelled on rate and discard and scheduled again after a reboot while still inside its delay (#553); and the
 * eligibility recheck when it fires, which posts nothing for a brew rated or discarded since, nor without Android's
 * Notifications permission (#465).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RatingReminderTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, BrewDatabase::class.java)
        .addCallback(SeedBuiltInRecipes)
        .allowMainThreadQueries()
        .build()
    private val brews = BrewRepository(db.brews())
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private val notifications = shadowOf(notificationManager)
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val alarms = shadowOf(alarmManager)
    private var now = System.currentTimeMillis()
    private val scheduler = scheduler()

    @Before
    fun grantNotificationsPermission() {
        shadowOf(context.applicationContext as android.app.Application)
            .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    @After
    fun closeDatabase() = db.close()

    @Test
    fun savingABrewSchedulesOneInexactAlarmAllowedWhileIdle() {
        scheduler.update("fresh", enabled = true, delayMinutes = 10)

        val alarm = alarms.scheduledAlarms.single()
        assertEquals(AlarmManager.RTC_WAKEUP, alarm.type)
        assertEquals(now + 10 * 60_000L, alarm.triggerAtMs)
        assertTrue("fires in Doze", alarm.isAllowWhileIdle)
        assertEquals("fresh", shadowOf(alarm.operation).savedIntent.getStringExtra(RatingReminderScheduler.EXTRA_BREW_ID))
        assertEquals("fresh", scheduler.pendingBrewId())
    }

    @Test
    fun theDelayStaysWithinFiveToFifteenMinutes() {
        scheduler.update("fresh", enabled = true, delayMinutes = 60)
        assertEquals(now + 15 * 60_000L, alarms.scheduledAlarms.single().triggerAtMs)
    }

    @Test
    fun theNewestBrewReplacesThePendingReminder() {
        scheduler.update("first", enabled = true, delayMinutes = 10)
        now += 60_000
        scheduler.update("second", enabled = true, delayMinutes = 10)

        val alarm = alarms.scheduledAlarms.single()
        assertEquals("second", shadowOf(alarm.operation).savedIntent.getStringExtra(RatingReminderScheduler.EXTRA_BREW_ID))
        assertEquals(now + 10 * 60_000L, alarm.triggerAtMs)
    }

    @Test
    fun ratingOrDiscardingCancelsOnlyThatBrewsReminder() {
        scheduler.update("fresh", enabled = true, delayMinutes = 10)

        scheduler.cancelForBrew("another-brew")
        assertEquals(1, alarms.scheduledAlarms.size)

        scheduler.cancelForBrew("fresh")
        assertTrue(alarms.scheduledAlarms.isEmpty())
        assertNull(scheduler.pendingBrewId())
    }

    @Test
    fun turningTheReminderOffCancelsIt() {
        scheduler.update("fresh", enabled = true, delayMinutes = 10)
        scheduler.update("fresh", enabled = false, delayMinutes = 10)

        assertTrue(alarms.scheduledAlarms.isEmpty())
        assertNull(scheduler.pendingBrewId())
    }

    @Test
    fun aRebootSchedulesThePendingReminderAgainAtItsTime() {
        scheduler.update("fresh", enabled = true, delayMinutes = 10)
        val triggerAt = alarms.scheduledAlarms.single().triggerAtMs
        rebootDropsTheAlarms()
        now += 3 * 60_000

        scheduler().restore()

        val alarm = alarms.scheduledAlarms.single()
        assertEquals(triggerAt, alarm.triggerAtMs)
        assertTrue(alarm.isAllowWhileIdle)
    }

    @Test
    fun theBootBroadcastReachesTheReceiver() {
        scheduler.update("fresh", enabled = true, delayMinutes = 10)
        rebootDropsTheAlarms()

        RatingReminderReceiver({ { emptyList() } }, { scheduler() }).onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))

        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test
    fun aReminderWhoseTimePassedDuringTheRebootIsDropped() {
        scheduler.update("fresh", enabled = true, delayMinutes = 10)
        rebootDropsTheAlarms()
        now += 11 * 60_000

        scheduler().restore()

        assertTrue(alarms.scheduledAlarms.isEmpty())
        assertNull(scheduler.pendingBrewId())
    }

    @Test
    fun unratedBrewWithPermissionPostsTheReminderOnADefaultChannel() = runBlocking {
        brews.save(brew("fresh", 1_000), emptyList())

        post("fresh")

        val posted = notifications.allNotifications.single()
        assertEquals(context.getString(R.string.rating_reminder_title), posted.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(Notification.CATEGORY_REMINDER, posted.category)
        val channel = notificationManager.getNotificationChannel(RatingReminderScheduler.CHANNEL_ID)
        assertEquals("a normal notification, not a silent one", NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
        assertNull("the old low channel is gone", notificationManager.getNotificationChannel(RatingReminderScheduler.LEGACY_CHANNEL_ID))
    }

    @Test
    fun cancelingARatedBrewReminderDismissesOnlyItsPostedNotification() = runBlocking {
        brews.save(brew("fresh", 1_000), emptyList())
        post("fresh")

        val posted = notifications.allNotifications.single()
        assertEquals("fresh", posted.extras.getString(RatingReminderScheduler.EXTRA_NOTIFICATION_BREW_ID))
        cancelPostedRatingReminder(context, "another-brew")
        assertEquals(1, notifications.allNotifications.size)

        cancelPostedRatingReminder(context, "fresh")

        assertTrue(notifications.allNotifications.isEmpty())
    }

    @Test
    fun ratedBrewPostsNothing() = runBlocking {
        val saved = brew("rated", 1_000)
        brews.save(saved, emptyList())
        brews.saveRating(saved.copy(rating = 4), ratedAt = 2_000)

        post("rated")

        assertTrue(notifications.allNotifications.isEmpty())
    }

    @Test
    fun discardedBrewPostsNothing() = runBlocking {
        brews.save(brew("discarded", 1_000), emptyList())
        brews.delete("discarded")

        post("discarded")

        assertTrue(notifications.allNotifications.isEmpty())
    }

    /** Android 12 has no Notifications permission to grant, so the reminder posts without it (`ContextCompat` handles it). */
    @Test
    @Config(sdk = [32])
    fun androidTwelvePostsWithoutTheNotificationsPermission() = runBlocking {
        brews.save(brew("fresh", 1_000), emptyList())
        shadowOf(context.applicationContext as android.app.Application)
            .denyPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        post("fresh")

        assertEquals(1, notifications.allNotifications.size)
    }

    @Test
    fun missingNotificationsPermissionPostsNothing() = runBlocking {
        brews.save(brew("denied", 1_000), emptyList())
        shadowOf(context.applicationContext as android.app.Application)
            .denyPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        post("denied")

        assertTrue(notifications.allNotifications.isEmpty())
    }

    @Test
    fun eligibilityNeedsAnUnratedBrewAndThePermission() {
        val unrated = brew("unrated", 1_000)
        // A rated brew and a discarded one are both gone from notRatedYet(): the list names them by omission.
        assertNull(ratingReminderEligible("rated", listOf(unrated), notificationsAllowed = true))
        assertNull(ratingReminderEligible("discarded", listOf(unrated), notificationsAllowed = true))
        assertNull(ratingReminderEligible("unrated", listOf(unrated), notificationsAllowed = false))
        assertEquals(unrated, ratingReminderEligible("unrated", listOf(unrated), notificationsAllowed = true))
    }

    /** A scheduler on the test clock, run without WorkManager: there is no old job to cancel here. */
    private fun scheduler() = RatingReminderScheduler(context, RatingReminderReceiver::class.java, now = { now }, cancelLegacyWork = {})

    /** What the receiver does when the alarm fires, with the brew lookup bound to the test database. */
    private suspend fun post(brewId: String) = postRatingReminder(context, brewId) { brews.notRatedYet().first() }

    /** A reboot or an app update drops the app's alarms; the pending reminder stays in its own preferences. */
    private fun rebootDropsTheAlarms() {
        alarms.scheduledAlarms.forEach { alarmManager.cancel(it.operation!!) }
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    private fun brew(id: String, startedAt: Long) = Brew(
        id = id, mode = BrewMode.FILTER, startedAt = startedAt, durationMs = 60_000, doseGrams = 15.0,
        yieldGrams = 250.0, timeToFirstDropMs = null, flowAvgGramsPerSecond = 1.0, flowPeakGramsPerSecond = 2.0,
        interrupted = false,
    )
}
