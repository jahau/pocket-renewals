package io.github.jahau.pocketrenewals.core.recurrence

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class IntervalUnit { DAYS, WEEKS, MONTHS, YEARS }

/** "Every [count] [unit]": monthly is `1 MONTHS`, yearly `1 YEARS`, anything else is custom. */
data class RenewalInterval(val count: Int, val unit: IntervalUnit) {
    init {
        require(count in 1..MAX_COUNT) { "Interval count must be 1..$MAX_COUNT, was $count" }
    }

    val isMonthly: Boolean get() = count == 1 && unit == IntervalUnit.MONTHS
    val isYearly: Boolean get() = count == 1 && unit == IntervalUnit.YEARS

    companion object {
        const val MAX_COUNT = 1000
        val MONTHLY = RenewalInterval(1, IntervalUnit.MONTHS)
        val YEARLY = RenewalInterval(1, IntervalUnit.YEARS)
    }
}

/**
 * Renewal dates of a recurring payment.
 *
 * Due dates are calendar dates ([LocalDate]) without a time or a time zone: a renewal "on the 31st"
 * stays on the 31st when the phone travels or the clocks change. Only reminders turn a date into an
 * instant, see [io.github.jahau.pocketrenewals.core.reminder.ReminderPlanner].
 *
 * Every occurrence is computed from the anchor (the first renewal date), never from the previous
 * occurrence. A subscription that starts on 31 January therefore renews on 28 February (29 in a leap
 * year) and on 31 March again, instead of drifting to the 28th for ever. A yearly renewal anchored
 * on 29 February falls on 28 February in common years and on 29 February in leap years.
 */
object Recurrence {

    /** Safety limit for [occurrencesBetween]; a daily interval over ~27 years. */
    const val MAX_OCCURRENCES = 10_000

    /** The [index]-th renewal (index 0 is the anchor itself). */
    fun occurrence(anchor: LocalDate, interval: RenewalInterval, index: Long): LocalDate {
        require(index >= 0) { "index must not be negative" }
        val steps = Math.multiplyExact(index, interval.count.toLong())
        return when (interval.unit) {
            IntervalUnit.DAYS -> anchor.plusDays(steps)
            IntervalUnit.WEEKS -> anchor.plusWeeks(steps)
            // plusMonths/plusYears clamp to the last valid day of the target month.
            IntervalUnit.MONTHS -> anchor.plusMonths(steps)
            IntervalUnit.YEARS -> anchor.plusYears(steps)
        }
    }

    /** Index of the first occurrence on or after [date] (0 when [date] is on or before the anchor). */
    fun firstIndexOnOrAfter(anchor: LocalDate, interval: RenewalInterval, date: LocalDate): Long {
        if (!date.isAfter(anchor)) return 0
        val count = interval.count.toLong()
        var index = when (interval.unit) {
            IntervalUnit.DAYS -> ceilDiv(ChronoUnit.DAYS.between(anchor, date), count)
            IntervalUnit.WEEKS -> ceilDiv(ChronoUnit.DAYS.between(anchor, date), count * 7)
            // Months/years: start from the last occurrence in an earlier or the same month/year
            // (never after the target), then step forward. At most two steps are needed.
            IntervalUnit.MONTHS ->
                ChronoUnit.MONTHS.between(YearMonth.from(anchor), YearMonth.from(date)) / count
            IntervalUnit.YEARS -> (date.year - anchor.year).toLong() / count
        }
        while (occurrence(anchor, interval, index).isBefore(date)) index++
        return index
    }

    /** First renewal on or after [date], or null when it would be after [endInclusive]. */
    fun nextOnOrAfter(
        anchor: LocalDate,
        interval: RenewalInterval,
        date: LocalDate,
        endInclusive: LocalDate? = null,
    ): LocalDate? {
        val next = occurrence(anchor, interval, firstIndexOnOrAfter(anchor, interval, date))
        return if (endInclusive != null && next.isAfter(endInclusive)) null else next
    }

    /** All renewals in `[from, to]` (both inclusive), in order, not after [endInclusive]. */
    fun occurrencesBetween(
        anchor: LocalDate,
        interval: RenewalInterval,
        from: LocalDate,
        to: LocalDate,
        endInclusive: LocalDate? = null,
    ): List<LocalDate> {
        if (to.isBefore(from)) return emptyList()
        val last = if (endInclusive != null && endInclusive.isBefore(to)) endInclusive else to
        val result = ArrayList<LocalDate>()
        var index = firstIndexOnOrAfter(anchor, interval, from)
        while (result.size < MAX_OCCURRENCES) {
            val date = occurrence(anchor, interval, index)
            if (date.isAfter(last)) break
            result += date
            index++
        }
        return result
    }

    private fun ceilDiv(a: Long, b: Long): Long = Math.floorDiv(a + b - 1, b)
}
