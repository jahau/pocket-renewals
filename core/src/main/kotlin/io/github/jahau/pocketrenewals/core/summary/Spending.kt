package io.github.jahau.pocketrenewals.core.summary

import io.github.jahau.pocketrenewals.core.model.Renewal
import io.github.jahau.pocketrenewals.core.model.Subscription
import io.github.jahau.pocketrenewals.core.money.CurrencyCode
import io.github.jahau.pocketrenewals.core.money.Money
import io.github.jahau.pocketrenewals.core.recurrence.IntervalUnit
import io.github.jahau.pocketrenewals.core.recurrence.RenewalInterval
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth

/** Total of the renewals of one currency in a period. */
data class CurrencyTotal(val total: Money, val renewalCount: Int) {
    val currency: CurrencyCode get() = total.currency
}

/**
 * Spending summaries. Totals are always per currency: amounts in different currencies are listed
 * separately and never converted or added together.
 */
object Spending {

    /** Days in an average Gregorian year (400-year cycle), used to normalise day/week intervals. */
    private val DAYS_PER_YEAR = BigDecimal("365.2425")
    private val MONTHS_PER_YEAR = BigDecimal(12)
    private val DAYS_PER_WEEK = BigDecimal(7)

    /** Renewals in `[from, to]`, ordered by date, then name. */
    fun renewals(subscriptions: List<Subscription>, from: LocalDate, to: LocalDate): List<Renewal> =
        subscriptions
            .flatMap { sub -> sub.renewalsBetween(from, to).map { Renewal(sub, it) } }
            .sortedWith(compareBy<Renewal>({ it.date }, { it.subscription.name.lowercase() }, { it.subscription.id }))

    /** Exact amounts actually due in `[from, to]`, per currency, sorted by currency code. */
    fun totals(subscriptions: List<Subscription>, from: LocalDate, to: LocalDate): List<CurrencyTotal> =
        renewals(subscriptions, from, to)
            .groupBy { it.subscription.price.currency }
            .map { (currency, renewals) ->
                CurrencyTotal(
                    total = renewals.fold(Money.zero(currency)) { sum, r -> sum + r.subscription.price },
                    renewalCount = renewals.size,
                )
            }
            .sortedBy { it.currency.code }

    fun monthTotals(subscriptions: List<Subscription>, month: YearMonth) =
        totals(subscriptions, month.atDay(1), month.atEndOfMonth())

    fun yearTotals(subscriptions: List<Subscription>, year: Year) =
        totals(subscriptions, year.atDay(1), year.atMonth(12).atEndOfMonth())

    /**
     * Average cost per month of the subscriptions still running on [today], per currency: yearly
     * prices divided by 12, weekly and daily prices scaled with an average Gregorian year. The exact
     * values are added first and rounded once per currency (half-even, to the currency's minor
     * unit), so the result does not depend on the number or order of subscriptions.
     */
    fun averageMonthly(subscriptions: List<Subscription>, today: LocalDate): List<Money> =
        subscriptions
            .filter { it.active && !it.hasEnded(today) }
            .groupBy { it.price.currency }
            .map { (currency, subs) ->
                val exact = subs.fold(BigDecimal.ZERO) { sum, s -> sum + monthlyEquivalentExact(s.price, s.interval) }
                Money.of(exact, currency, RoundingMode.HALF_EVEN)
            }
            .sortedBy { it.currency.code }

    /** Monthly equivalent of one price, rounded half-even to the currency's minor unit. */
    fun monthlyEquivalent(price: Money, interval: RenewalInterval): Money =
        Money.of(monthlyEquivalentExact(price, interval), price.currency, RoundingMode.HALF_EVEN)

    private fun monthlyEquivalentExact(price: Money, interval: RenewalInterval): BigDecimal {
        val amount = price.toBigDecimal()
        val count = BigDecimal(interval.count)
        // amount / months-per-interval, where a day is 1/365.2425 of a year and a year 12 months.
        return when (interval.unit) {
            IntervalUnit.MONTHS -> amount.divide(count, MATH)
            IntervalUnit.YEARS -> amount.divide(count.multiply(MONTHS_PER_YEAR), MATH)
            IntervalUnit.WEEKS -> amount.multiply(DAYS_PER_YEAR)
                .divide(count.multiply(DAYS_PER_WEEK).multiply(MONTHS_PER_YEAR), MATH)
            IntervalUnit.DAYS -> amount.multiply(DAYS_PER_YEAR).divide(count.multiply(MONTHS_PER_YEAR), MATH)
        }
    }

    // Plenty of precision for intermediate results; the final value is rounded once.
    private val MATH = MathContext(34, RoundingMode.HALF_EVEN)
}
