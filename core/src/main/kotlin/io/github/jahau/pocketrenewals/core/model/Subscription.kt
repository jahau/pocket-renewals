package io.github.jahau.pocketrenewals.core.model

import io.github.jahau.pocketrenewals.core.money.Money
import io.github.jahau.pocketrenewals.core.recurrence.Recurrence
import io.github.jahau.pocketrenewals.core.recurrence.RenewalInterval
import java.time.LocalDate

enum class RecordKind { SUBSCRIPTION, MEMBERSHIP }

data class Category(val id: Long = 0, val name: String)

/**
 * A recurring payment. [firstRenewal] is the anchor of the schedule (see [Recurrence]); [endDate],
 * when set, is the last day on which a renewal can fall (for example a cancelled subscription that
 * runs until the end of its term). Inactive (paused) records keep their data but produce no
 * renewals, totals or reminders.
 */
data class Subscription(
    val id: Long = 0,
    val name: String,
    val kind: RecordKind = RecordKind.SUBSCRIPTION,
    val price: Money,
    val interval: RenewalInterval,
    val firstRenewal: LocalDate,
    val endDate: LocalDate? = null,
    val categoryId: Long? = null,
    val notes: String = "",
    /** Days before a renewal to remind, or null for no reminder. 0 means on the renewal day. */
    val reminderDaysBefore: Int? = null,
    val active: Boolean = true,
) {
    fun nextRenewal(onOrAfter: LocalDate): LocalDate? =
        if (!active) null else Recurrence.nextOnOrAfter(firstRenewal, interval, onOrAfter, endDate)

    fun renewalsBetween(from: LocalDate, to: LocalDate): List<LocalDate> =
        if (!active) emptyList() else Recurrence.occurrencesBetween(firstRenewal, interval, from, to, endDate)

    /** True when no renewal can happen on or after [today]. */
    fun hasEnded(today: LocalDate): Boolean = endDate != null && nextRenewal(today) == null
}

/** One renewal of one subscription. */
data class Renewal(val subscription: Subscription, val date: LocalDate)

enum class ValidationProblem {
    NAME_EMPTY,
    NAME_TOO_LONG,
    NOTES_TOO_LONG,
    AMOUNT_TOO_LARGE,
    AMOUNT_NEGATIVE,
    DATE_OUT_OF_RANGE,
    END_BEFORE_FIRST_RENEWAL,
    REMINDER_OUT_OF_RANGE,
}

object Limits {
    const val NAME_MAX = 100
    const val NOTES_MAX = 1000
    const val CATEGORY_NAME_MAX = 50
    const val REMINDER_DAYS_MAX = 60
    val MIN_DATE: LocalDate = LocalDate.of(1900, 1, 1)
    val MAX_DATE: LocalDate = LocalDate.of(2199, 12, 31)
}

fun Subscription.validate(): Set<ValidationProblem> = buildSet {
    if (name.isBlank()) add(ValidationProblem.NAME_EMPTY)
    if (name.length > Limits.NAME_MAX) add(ValidationProblem.NAME_TOO_LONG)
    if (notes.length > Limits.NOTES_MAX) add(ValidationProblem.NOTES_TOO_LONG)
    if (price.minorUnits < 0) add(ValidationProblem.AMOUNT_NEGATIVE)
    if (price.minorUnits > Money.MAX_MINOR_UNITS) add(ValidationProblem.AMOUNT_TOO_LARGE)
    val dates = listOfNotNull(firstRenewal, endDate)
    if (dates.any { it.isBefore(Limits.MIN_DATE) || it.isAfter(Limits.MAX_DATE) }) {
        add(ValidationProblem.DATE_OUT_OF_RANGE)
    }
    if (endDate != null && endDate.isBefore(firstRenewal)) add(ValidationProblem.END_BEFORE_FIRST_RENEWAL)
    if (reminderDaysBefore != null && reminderDaysBefore !in 0..Limits.REMINDER_DAYS_MAX) {
        add(ValidationProblem.REMINDER_OUT_OF_RANGE)
    }
}
