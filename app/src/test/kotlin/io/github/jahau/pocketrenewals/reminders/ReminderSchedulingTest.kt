package io.github.jahau.pocketrenewals.reminders

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.jahau.pocketrenewals.AppContainer
import io.github.jahau.pocketrenewals.PocketRenewalsApp
import io.github.jahau.pocketrenewals.core.model.Subscription
import io.github.jahau.pocketrenewals.core.money.CurrencyCode
import io.github.jahau.pocketrenewals.core.money.Money
import io.github.jahau.pocketrenewals.core.recurrence.RenewalInterval
import io.github.jahau.pocketrenewals.data.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class ReminderSchedulingTest {
    private val app: PocketRenewalsApp = ApplicationProvider.getApplicationContext()
    private val zone = ZoneId.of("Europe/Helsinki")
    private lateinit var db: AppDatabase
    private var now: Instant = Instant.EPOCH

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            app,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
        val clock = object : Clock() {
            override fun getZone(): ZoneId = zone
            override fun withZone(zone: ZoneId?): Clock = this
            override fun instant(): Instant = now
        }
        // Scheduling is a no-op here; each test runs the worker explicitly.
        app.container = AppContainer(app, clock, { zone }, databaseOverride = db, schedulerOverride = {})
        app.container.settings.lastReminderCheck = null
        app.container.settings.setReminderTime(LocalTime.of(9, 0))
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @After
    fun tearDown() = db.close()

    private fun at(text: String): Instant = ZonedDateTime.of(java.time.LocalDateTime.parse(text), zone).toInstant()

    private fun save(name: String, first: String, daysBefore: Int?) = runBlocking {
        app.container.repository.save(
            Subscription(
                name = name, price = Money(1299, CurrencyCode.of("EUR")), interval = RenewalInterval.MONTHLY,
                firstRenewal = LocalDate.parse(first), reminderDaysBefore = daysBefore,
            ),
        )
    }

    private fun runWorker(): ListenableWorker.Result = runBlocking {
        TestListenableWorkerBuilder<ReminderWorker>(app).build().doWork()
    }

    private fun notifications() =
        shadowOf(app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).allNotifications

    private fun pendingWork(): List<WorkInfo> =
        WorkManager.getInstance(app).getWorkInfosForUniqueWork(WorkManagerReminderScheduler.WORK_NAME).get()
            .filter { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED }

    @Test
    fun `first run schedules the next reminder without replaying old ones`() {
        save("Video streaming", "2027-01-31", 2)
        now = at("2027-01-10T12:00")
        assertEquals(ListenableWorker.Result.success(), runWorker())
        assertEquals(0, notifications().size)

        val pending = pendingWork().single()
        val expected = Duration.between(now, at("2027-01-29T09:00")).toMillis()
        assertEquals(expected, pending.initialDelayMillis)
    }

    @Test
    fun `a run at the reminder time posts the notification and plans the next one`() {
        save("Video streaming", "2027-01-31", 2)
        now = at("2027-01-10T12:00")
        runWorker()
        now = at("2027-01-29T09:00:05")
        runWorker()

        val posted = notifications().single()
        assertEquals("Video streaming", posted.extras.getString("android.title"))
        val text = posted.extras.getCharSequence("android.text").toString()
        assertTrue(text.startsWith("Renews in 2 days"), text)
        assertTrue(text.contains("€12.99"), text)
        assertEquals(Notifications.CHANNEL_ID, posted.channelId)

        // Next renewal is 28 February 2027 (month-end rule), so the next reminder is 26 February.
        val expected = Duration.between(now, at("2027-02-26T09:00")).toMillis()
        assertTrue(pendingWork().any { it.initialDelayMillis == expected })
    }

    @Test
    fun `a late run still delivers reminders for renewals that are not past`() {
        save("Gym", "2027-01-20", 7)
        save("Old", "2027-01-12", 1)
        now = at("2027-01-05T08:00")
        runWorker()
        now = at("2027-01-15T18:00") // e.g. Doze or a powered-off phone delayed the work
        runWorker()
        assertEquals(listOf("Gym"), notifications().map { it.extras.getString("android.title") })
    }

    @Test
    fun `no notification without permission`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        save("Video streaming", "2027-01-31", 0)
        now = at("2027-01-31T08:00")
        runWorker()
        now = at("2027-01-31T09:30")
        runWorker()
        assertEquals(0, notifications().size)
    }

    @Test
    fun `nothing is scheduled when no record has a reminder`() {
        save("Video streaming", "2027-01-31", null)
        now = at("2027-01-10T12:00")
        runWorker()
        assertEquals(emptyList(), pendingWork())
    }

    @Test
    fun `reschedule enqueues an immediate check`() {
        WorkManagerReminderScheduler(app).reschedule()
        val infos = WorkManager.getInstance(app).getWorkInfosForUniqueWork(WorkManagerReminderScheduler.WORK_NAME).get()
        assertEquals(1, infos.size)
        assertEquals(0, infos.single().initialDelayMillis)
    }
}
