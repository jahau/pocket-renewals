package io.github.jahau.pocketrenewals.ui.edit

import io.github.jahau.pocketrenewals.core.model.Limits
import io.github.jahau.pocketrenewals.core.model.RecordKind
import io.github.jahau.pocketrenewals.core.model.Subscription
import io.github.jahau.pocketrenewals.core.model.ValidationProblem
import io.github.jahau.pocketrenewals.core.model.validate
import io.github.jahau.pocketrenewals.core.money.AmountError
import io.github.jahau.pocketrenewals.core.money.AmountFormatException
import io.github.jahau.pocketrenewals.core.money.AmountParser
import io.github.jahau.pocketrenewals.core.money.CurrencyCode
import io.github.jahau.pocketrenewals.core.recurrence.IntervalUnit
import io.github.jahau.pocketrenewals.core.recurrence.RenewalInterval
import java.time.LocalDate

enum class IntervalChoice { MONTHLY, YEARLY, CUSTOM }

enum class FormError {
    NAME_EMPTY, NAME_TOO_LONG,
    AMOUNT_EMPTY, AMOUNT_INVALID, AMOUNT_TOO_MANY_DECIMALS, AMOUNT_TOO_LARGE,
    CURRENCY_INVALID,
    INTERVAL_INVALID,
    DATE_OUT_OF_RANGE, END_BEFORE_FIRST,
    REMINDER_INVALID,
    NOTES_TOO_LONG,
}

/** Text-field state of the edit screen; converted to a [Subscription] only when it is valid. */
data class EditForm(
    val id: Long = 0,
    val name: String = "",
    val kind: RecordKind = RecordKind.SUBSCRIPTION,
    val amount: String = "",
    val currency: String = "EUR",
    val intervalChoice: IntervalChoice = IntervalChoice.MONTHLY,
    val customCount: String = "1",
    val customUnit: IntervalUnit = IntervalUnit.MONTHS,
    val firstRenewal: LocalDate,
    val endDate: LocalDate? = null,
    val categoryId: Long? = null,
    val notes: String = "",
    val reminderEnabled: Boolean = false,
    val reminderDays: String = "1",
    val active: Boolean = true,
) {
    sealed interface Result {
        data class Valid(val subscription: Subscription) : Result
        data class Invalid(val errors: Set<FormError>) : Result
    }

    fun toSubscription(): Result {
        val errors = mutableSetOf<FormError>()
        if (name.isBlank()) errors += FormError.NAME_EMPTY
        if (name.trim().length > Limits.NAME_MAX) errors += FormError.NAME_TOO_LONG
        if (notes.length > Limits.NOTES_MAX) errors += FormError.NOTES_TOO_LONG

        val currencyCode = CurrencyCode.parseOrNull(currency)
        if (currencyCode == null) errors += FormError.CURRENCY_INVALID
        val price = currencyCode?.let {
            try {
                AmountParser.parse(amount, it)
            } catch (e: AmountFormatException) {
                errors += when (e.error) {
                    AmountError.EMPTY -> FormError.AMOUNT_EMPTY
                    AmountError.TOO_MANY_DECIMALS -> FormError.AMOUNT_TOO_MANY_DECIMALS
                    AmountError.TOO_LARGE -> FormError.AMOUNT_TOO_LARGE
                    AmountError.NEGATIVE, AmountError.INVALID -> FormError.AMOUNT_INVALID
                }
                null
            }
        }

        val interval = when (intervalChoice) {
            IntervalChoice.MONTHLY -> RenewalInterval.MONTHLY
            IntervalChoice.YEARLY -> RenewalInterval.YEARLY
            IntervalChoice.CUSTOM -> customCount.trim().toIntOrNull()
                ?.takeIf { it in 1..RenewalInterval.MAX_COUNT }
                ?.let { RenewalInterval(it, customUnit) }
        }
        if (interval == null) errors += FormError.INTERVAL_INVALID

        val reminder = if (reminderEnabled) {
            reminderDays.trim().toIntOrNull()?.takeIf { it in 0..Limits.REMINDER_DAYS_MAX }
                .also { if (it == null) errors += FormError.REMINDER_INVALID }
        } else {
            null
        }

        if (errors.isNotEmpty() || price == null || interval == null) return Result.Invalid(errors)
        val subscription = Subscription(
            id = id,
            name = name.trim(),
            kind = kind,
            price = price,
            interval = interval,
            firstRenewal = firstRenewal,
            endDate = endDate,
            categoryId = categoryId,
            notes = notes.trim(),
            reminderDaysBefore = reminder,
            active = active,
        )
        val problems = subscription.validate().mapNotNull {
            when (it) {
                ValidationProblem.DATE_OUT_OF_RANGE -> FormError.DATE_OUT_OF_RANGE
                ValidationProblem.END_BEFORE_FIRST_RENEWAL -> FormError.END_BEFORE_FIRST
                ValidationProblem.AMOUNT_TOO_LARGE -> FormError.AMOUNT_TOO_LARGE
                ValidationProblem.AMOUNT_NEGATIVE -> FormError.AMOUNT_INVALID
                ValidationProblem.REMINDER_OUT_OF_RANGE -> FormError.REMINDER_INVALID
                ValidationProblem.NAME_EMPTY -> FormError.NAME_EMPTY
                ValidationProblem.NAME_TOO_LONG -> FormError.NAME_TOO_LONG
                ValidationProblem.NOTES_TOO_LONG -> FormError.NOTES_TOO_LONG
            }
        }.toSet()
        return if (problems.isEmpty()) Result.Valid(subscription) else Result.Invalid(problems)
    }

    companion object {
        fun from(subscription: Subscription) = EditForm(
            id = subscription.id,
            name = subscription.name,
            kind = subscription.kind,
            amount = subscription.price.toPlainString(),
            currency = subscription.price.currency.code,
            intervalChoice = when {
                subscription.interval.isMonthly -> IntervalChoice.MONTHLY
                subscription.interval.isYearly -> IntervalChoice.YEARLY
                else -> IntervalChoice.CUSTOM
            },
            customCount = subscription.interval.count.toString(),
            customUnit = subscription.interval.unit,
            firstRenewal = subscription.firstRenewal,
            endDate = subscription.endDate,
            categoryId = subscription.categoryId,
            notes = subscription.notes,
            reminderEnabled = subscription.reminderDaysBefore != null,
            reminderDays = (subscription.reminderDaysBefore ?: 1).toString(),
            active = subscription.active,
        )
    }
}
