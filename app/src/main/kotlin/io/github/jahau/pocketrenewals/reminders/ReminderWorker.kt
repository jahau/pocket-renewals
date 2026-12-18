package io.github.jahau.pocketrenewals.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.github.jahau.pocketrenewals.PocketRenewalsApp
import io.github.jahau.pocketrenewals.core.reminder.ReminderPlanner
import java.time.Duration

/**
 * Posts the reminders that became due since the previous run, then schedules the next run.
 * Runs entirely on the device and needs no network.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as PocketRenewalsApp).container
        val now = container.clock.instant()
        val zone = container.zone()
        val time = container.settings.settings.value.reminderTime
        val subscriptions = container.repository.allSubscriptions()

        // First run, or the clock was moved backwards: do not replay old reminders.
        val since = container.settings.lastReminderCheck?.takeIf { !it.isAfter(now) } ?: now
        val due = ReminderPlanner.due(subscriptions, since, now, time, zone)
        val today = now.atZone(zone).toLocalDate()
        due.forEach { Notifications.showReminder(applicationContext, it, today) }
        container.settings.lastReminderCheck = now

        val next = ReminderPlanner.next(subscriptions, now, time, zone)
        if (next != null) {
            WorkManagerReminderScheduler.scheduleNext(applicationContext, Duration.between(now, next.triggerAt))
        }
        return Result.success()
    }
}
