package io.github.jahau.pocketrenewals.core.reminder

import io.github.jahau.pocketrenewals.core.model.Subscription
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** A reminder for the renewal of [subscription] on [renewalDate], due at [triggerAt]. */
data class ReminderEvent(val subscription: Subscription, val renewalDate: LocalDate, val triggerAt: Instant) {
    val daysBefore: Int get() = subscription.reminderDaysBefore ?: 0
}

/**
 * Turns renewal dates into reminder instants.
 *
 * A reminder fires at [LocalTime] `time` in the device's current time zone, `daysBefore` days before
 * the renewal date. The instant is derived again whenever the plan is recalculated, so after a
 * time-zone change reminders follow the new local time while renewal dates stay on their calendar
 * day. On a daylight-saving gap (a local time that does not exist) the reminder moves forward by the
 * length of the gap; on an overlap (a local time that occurs twice) the earlier instant is used.
 */
object ReminderPlanner {

    fun triggerAt(renewalDate: LocalDate, daysBefore: Int, time: LocalTime, zone: ZoneId): Instant =
        renewalDate.minusDays(daysBefore.toLong()).atTime(time).atZone(zone).toInstant()

    /**
     * Reminders whose trigger instant is in `(after, until]`, oldest first. Reminders for renewals
     * that are already in the past at [until] are skipped: a late run (Doze, a phone that was off)
     * still delivers reminders for upcoming renewals, but not for ones that have already happened.
     */
    fun due(
        subscriptions: List<Subscription>,
        after: Instant,
        until: Instant,
        time: LocalTime,
        zone: ZoneId,
    ): List<ReminderEvent> {
        if (!until.isAfter(after)) return emptyList()
        val today = LocalDate.ofInstant(until, zone)
        val afterDate = LocalDate.ofInstant(after, zone)
        return subscriptions
            .filter { it.active && it.reminderDaysBefore != null }
            .flatMap { sub ->
                val days = sub.reminderDaysBefore!!.toLong()
                // A day of margin on both sides covers time-zone offsets and DST shifts.
                val from = maxOf(afterDate.plusDays(days - 1), today)
                sub.renewalsBetween(from, today.plusDays(days + 1))
                    .map { ReminderEvent(sub, it, triggerAt(it, days.toInt(), time, zone)) }
            }
            .filter { it.triggerAt.isAfter(after) && !it.triggerAt.isAfter(until) }
            .sortedWith(compareBy({ it.triggerAt }, { it.subscription.id }))
    }

    /** The earliest reminder that triggers strictly after [after], or null if there is none. */
    fun next(subscriptions: List<Subscription>, after: Instant, time: LocalTime, zone: ZoneId): ReminderEvent? {
        val afterDate = LocalDate.ofInstant(after, zone)
        return subscriptions
            .filter { it.active && it.reminderDaysBefore != null }
            .mapNotNull { sub ->
                val days = sub.reminderDaysBefore!!
                // Look at the first few renewals from the day before the earliest candidate.
                var date = afterDate.plusDays(days.toLong() - 1)
                for (attempt in 0 until 3) {
                    val renewal = sub.nextRenewal(date) ?: break
                    val trigger = triggerAt(renewal, days, time, zone)
                    if (trigger.isAfter(after)) return@mapNotNull ReminderEvent(sub, renewal, trigger)
                    date = renewal.plusDays(1)
                }
                null
            }
            .minWithOrNull(compareBy({ it.triggerAt }, { it.subscription.id }))
    }
}
