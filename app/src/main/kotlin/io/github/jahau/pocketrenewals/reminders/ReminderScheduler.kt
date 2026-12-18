package io.github.jahau.pocketrenewals.reminders

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration

/** Recalculates and schedules the next reminder after data or settings changed. */
fun interface ReminderScheduler {
    fun reschedule()
}

/**
 * Reminder scheduling with WorkManager, without exact alarms.
 *
 * There is at most one pending piece of work, the unique work [WORK_NAME]:
 * - [reschedule] replaces it with an immediate run of [ReminderWorker];
 * - each run posts the reminders that became due since the previous run and appends one delayed
 *   run for the next reminder ([scheduleNext]).
 *
 * WorkManager keeps the work across reboots and app updates. The run can be late (Doze, battery
 * savers), never early; a late run still delivers reminders whose renewal is not yet in the past.
 */
class WorkManagerReminderScheduler(private val context: Context) : ReminderScheduler {

    override fun reschedule() {
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<ReminderWorker>().addTag(TAG).build(),
        )
    }

    companion object {
        const val WORK_NAME = "renewal-reminders"
        const val TAG = "renewal-reminder"

        /**
         * Called by the running worker. APPEND_OR_REPLACE adds the delayed run after the current one
         * instead of cancelling the worker that is enqueueing it (which REPLACE would do).
         */
        fun scheduleNext(context: Context, delay: Duration) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                OneTimeWorkRequestBuilder<ReminderWorker>()
                    .setInitialDelay(delay)
                    .addTag(TAG)
                    .build(),
            )
        }
    }
}
