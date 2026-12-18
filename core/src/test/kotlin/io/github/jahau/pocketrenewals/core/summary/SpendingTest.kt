package io.github.jahau.pocketrenewals.core.summary

import io.github.jahau.pocketrenewals.core.model.Subscription
import io.github.jahau.pocketrenewals.core.money.CurrencyCode
import io.github.jahau.pocketrenewals.core.money.Money
import io.github.jahau.pocketrenewals.core.recurrence.IntervalUnit
import io.github.jahau.pocketrenewals.core.recurrence.RenewalInterval
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals

class SpendingTest {
    private val eur = CurrencyCode.of("EUR")
    private val usd = CurrencyCode.of("USD")
    private val jpy = CurrencyCode.of("JPY")

    private fun sub(
        id: Long,
        minor: Long,
        currency: CurrencyCode = eur,
        interval: RenewalInterval = RenewalInterval.MONTHLY,
        first: String = "2026-01-31",
        end: String? = null,
        active: Boolean = true,
    ) = Subscription(
        id = id, name = "S$id", price = Money(minor, currency), interval = interval,
        firstRenewal = LocalDate.parse(first), endDate = end?.let(LocalDate::parse), active = active,
    )

    @Test
    fun `month totals are per currency and never converted`() {
        val subs = listOf(
            sub(1, 999),
            sub(2, 1299, first = "2026-02-10"),
            sub(3, 500, usd, first = "2026-02-01"),
            sub(4, 12000, eur, RenewalInterval.YEARLY, first = "2026-02-28"),
            sub(5, 1500, jpy, first = "2026-02-05"),
        )
        val totals = Spending.monthTotals(subs, YearMonth.of(2026, 2))
        assertEquals(
            listOf(
                CurrencyTotal(Money(999 + 1299 + 12000, eur), 3),
                CurrencyTotal(Money(1500, jpy), 1),
                CurrencyTotal(Money(500, usd), 1),
            ),
            totals,
        )
    }

    @Test
    fun `month-end subscription is counted once in February`() {
        val totals = Spending.monthTotals(listOf(sub(1, 1000)), YearMonth.of(2026, 2))
        assertEquals(listOf(CurrencyTotal(Money(1000, eur), 1)), totals)
    }

    @Test
    fun `year totals count every renewal in the calendar year`() {
        val subs = listOf(
            sub(1, 999), // Jan 31 .. Dec 31: 12 renewals
            sub(2, 100, interval = RenewalInterval(2, IntervalUnit.WEEKS), first = "2026-01-01"), // 27 renewals in 2026
            sub(3, 5000, interval = RenewalInterval.YEARLY, first = "2025-03-01"),
        )
        val totals = Spending.yearTotals(subs, Year.of(2026))
        assertEquals(listOf(CurrencyTotal(Money(12 * 999 + 27 * 100 + 5000, eur), 12 + 27 + 1)), totals)
    }

    @Test
    fun `inactive and ended subscriptions are excluded`() {
        val subs = listOf(
            sub(1, 999, active = false),
            sub(2, 1000, first = "2026-01-15", end = "2026-03-15"),
        )
        assertEquals(listOf(CurrencyTotal(Money(3000, eur), 3)), Spending.yearTotals(subs, Year.of(2026)))
        assertEquals(emptyList(), Spending.monthTotals(subs, YearMonth.of(2026, 4)))
    }

    @Test
    fun `renewals are ordered by date then name`() {
        val a = sub(1, 1, first = "2026-03-05").copy(name = "b")
        val b = sub(2, 1, first = "2026-03-05").copy(name = "A")
        val c = sub(3, 1, first = "2026-03-01")
        val renewals = Spending.renewals(listOf(a, b, c), LocalDate.parse("2026-03-01"), LocalDate.parse("2026-03-31"))
        assertEquals(listOf(3L, 2L, 1L), renewals.map { it.subscription.id })
    }

    @Test
    fun `monthly equivalent rounds half-even to minor units`() {
        // 100.00 / 12 = 8.3333.. -> 8.33
        assertEquals(Money(833, eur), Spending.monthlyEquivalent(Money(10000, eur), RenewalInterval.YEARLY))
        // 0.30 / 12 = 0.025 -> 0.02 (half-even), not 0.03
        assertEquals(Money(2, eur), Spending.monthlyEquivalent(Money(30, eur), RenewalInterval.YEARLY))
        // 0.90 / 12 = 0.075 -> 0.08 (half-even)
        assertEquals(Money(8, eur), Spending.monthlyEquivalent(Money(90, eur), RenewalInterval.YEARLY))
        // 10.00 every 3 months = 3.3333.. -> 3.33
        assertEquals(Money(333, eur), Spending.monthlyEquivalent(Money(1000, eur), RenewalInterval(3, IntervalUnit.MONTHS)))
        // 1.00 per week = 365.2425 / 7 / 12 = 4.3482.. -> 4.35
        assertEquals(Money(435, eur), Spending.monthlyEquivalent(Money(100, eur), RenewalInterval(1, IntervalUnit.WEEKS)))
        // 1.00 per day = 30.436875 -> 30.44
        assertEquals(Money(3044, eur), Spending.monthlyEquivalent(Money(100, eur), RenewalInterval(1, IntervalUnit.DAYS)))
        // JPY has no decimals: 1000 / 12 = 83.33 -> 83
        assertEquals(Money(83, jpy), Spending.monthlyEquivalent(Money(1000, jpy), RenewalInterval.YEARLY))
    }

    @Test
    fun `average monthly cost sums exact values before rounding once`() {
        // Three yearly 1.00 subscriptions: each 0.0833.., rounded separately 3 x 0.08 = 0.24; exact sum 0.25.
        val subs = (1L..3L).map { sub(it, 100, interval = RenewalInterval.YEARLY) } + sub(4, 500, usd)
        assertEquals(listOf(Money(25, eur), Money(500, usd)), Spending.averageMonthly(subs, LocalDate.parse("2026-06-01")))
    }

    @Test
    fun `average monthly cost ignores ended and paused subscriptions`() {
        val subs = listOf(
            sub(1, 1000, end = "2026-03-31"),
            sub(2, 2000, active = false),
            sub(3, 300),
        )
        assertEquals(listOf(Money(300, eur)), Spending.averageMonthly(subs, LocalDate.parse("2026-06-01")))
        assertEquals(listOf(Money(1300, eur)), Spending.averageMonthly(subs, LocalDate.parse("2026-03-01")))
    }
}
