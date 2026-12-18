package io.github.jahau.pocketrenewals

import io.github.jahau.pocketrenewals.core.model.Category
import io.github.jahau.pocketrenewals.core.model.RecordKind
import io.github.jahau.pocketrenewals.core.model.Subscription
import io.github.jahau.pocketrenewals.core.money.CurrencyCode
import io.github.jahau.pocketrenewals.core.money.Money
import io.github.jahau.pocketrenewals.core.recurrence.IntervalUnit
import io.github.jahau.pocketrenewals.core.recurrence.RenewalInterval
import java.time.LocalDate

/** Synthetic sample records used by tests and screenshots. No real services or people. */
object TestData {
    val TODAY: LocalDate = LocalDate.of(2026, 12, 18)
    private val EUR = CurrencyCode.of("EUR")
    private val USD = CurrencyCode.of("USD")

    val categories = listOf(
        Category(1, "Entertainment"),
        Category(2, "Software"),
        Category(3, "Health"),
    )

    val subscriptions = listOf(
        Subscription(
            id = 1, name = "Video streaming", price = Money(1299, EUR), interval = RenewalInterval.MONTHLY,
            firstRenewal = LocalDate.of(2025, 1, 31), categoryId = 1, reminderDaysBefore = 2,
        ),
        Subscription(
            id = 2, name = "Music streaming", price = Money(1099, EUR), interval = RenewalInterval.MONTHLY,
            firstRenewal = LocalDate.of(2024, 6, 22), categoryId = 1,
        ),
        Subscription(
            id = 3, name = "Cloud storage", price = Money(9999, EUR), interval = RenewalInterval.YEARLY,
            firstRenewal = LocalDate.of(2024, 2, 29), categoryId = 2, reminderDaysBefore = 7,
        ),
        Subscription(
            id = 4, name = "Gym", kind = RecordKind.MEMBERSHIP, price = Money(4500, EUR),
            interval = RenewalInterval.MONTHLY, firstRenewal = LocalDate.of(2026, 3, 1), categoryId = 3,
            reminderDaysBefore = 1,
        ),
        Subscription(
            id = 5, name = "Code hosting", price = Money(400, USD), interval = RenewalInterval.MONTHLY,
            firstRenewal = LocalDate.of(2026, 9, 12), categoryId = 2,
        ),
        Subscription(
            id = 6, name = "Contact lenses", price = Money(8900, EUR), interval = RenewalInterval(3, IntervalUnit.MONTHS),
            firstRenewal = LocalDate.of(2026, 10, 5), categoryId = 3, notes = "Order online",
        ),
        Subscription(
            id = 7, name = "News site", price = Money(799, EUR), interval = RenewalInterval.MONTHLY,
            firstRenewal = LocalDate.of(2025, 5, 3), active = false,
        ),
    )
}
