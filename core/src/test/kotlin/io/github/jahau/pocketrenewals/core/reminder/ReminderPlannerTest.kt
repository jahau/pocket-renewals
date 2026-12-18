package io.github.jahau.pocketrenewals.core.reminder

import io.github.jahau.pocketrenewals.core.model.Subscription
import io.github.jahau.pocketrenewals.core.money.CurrencyCode
import io.github.jahau.pocketrenewals.core.money.Money
import io.github.jahau.pocketrenewals.core.recurrence.RenewalInterval
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReminderPlannerTest {
    private val helsinki = ZoneId.of("Europe/Helsinki")
    private val newYork = ZoneId.of("America/New_York")
    private val nine = LocalTime.of(9, 0)

    private fun sub(id: Long, first: String, daysBefore: Int?, active: Boolean = true, end: String? = null) = Subscription(
        id = id, name = "S$id", price = Money(100, CurrencyCode.of("EUR")), interval = RenewalInterval.MONTHLY,
        firstRenewal = LocalDate.parse(first), reminderDaysBefore = daysBefore, active = active,
        endDate = end?.let(LocalDate::parse),
    )

    private fun at(text: String, zone: ZoneId = helsinki): Instant = ZonedDateTime.of(java.time.LocalDateTime.parse(text), zone).toInstant()

    @Test
    fun `trigger is the local reminder time days before the renewal`() {
        assertEquals(at("2027-01-28T09:00"), ReminderPlanner.triggerAt(LocalDate.parse("2027-01-31"), 3, nine, helsinki))
        assertEquals(at("2027-01-31T09:00"), ReminderPlanner.triggerAt(LocalDate.parse("2027-01-31"), 0, nine, helsinki))
    }

    @Test
    fun `a reminder time inside the spring-forward gap moves forward`() {
        // Europe/Helsinki skips 03:00-04:00 on 2026-03-29.
        val trigger = ReminderPlanner.triggerAt(LocalDate.parse("2026-03-29"), 0, LocalTime.of(3, 30), helsinki)
        assertEquals(ZonedDateTime.parse("2026-03-29T04:30+03:00[Europe/Helsinki]").toInstant(), trigger)
    }

    @Test
    fun `a reminder time inside the autumn overlap uses the earlier instant`() {
        // 03:00-04:00 happens twice on 2026-10-25 in Europe/Helsinki.
        val trigger = ReminderPlanner.triggerAt(LocalDate.parse("2026-10-25"), 0, LocalTime.of(3, 30), helsinki)
        assertEquals(Instant.parse("2026-10-25T00:30:00Z"), trigger)
    }

    @Test
    fun `reminders are 24 wall-clock hours apart across a DST change`() {
        val before = ReminderPlanner.triggerAt(LocalDate.parse("2026-03-28"), 0, nine, helsinki)
        val after = ReminderPlanner.triggerAt(LocalDate.parse("2026-03-29"), 0, nine, helsinki)
        assertEquals(23 * 3600L, after.epochSecond - before.epochSecond)
    }

    @Test
    fun `renewal dates do not move with the time zone, reminders follow local time`() {
        val s = sub(1, "2027-01-31", 1)
        val inHelsinki = ReminderPlanner.next(listOf(s), at("2027-01-01T00:00"), nine, helsinki)!!
        val inNewYork = ReminderPlanner.next(listOf(s), at("2027-01-01T00:00"), nine, newYork)!!
        assertEquals(LocalDate.parse("2027-01-31"), inHelsinki.renewalDate)
        assertEquals(LocalDate.parse("2027-01-31"), inNewYork.renewalDate)
        assertEquals(at("2027-01-30T09:00", helsinki), inHelsinki.triggerAt)
        assertEquals(at("2027-01-30T09:00", newYork), inNewYork.triggerAt)
    }

    @Test
    fun `next picks the earliest future reminder across subscriptions`() {
        val subs = listOf(
            sub(1, "2027-01-20", 0),
            sub(2, "2027-01-31", 14), // reminder 2027-01-17
            sub(3, "2027-01-10", null),
            sub(4, "2027-01-05", 1, active = false),
        )
        val next = ReminderPlanner.next(subs, at("2027-01-01T12:00"), nine, helsinki)!!
        assertEquals(2, next.subscription.id)
        assertEquals(at("2027-01-17T09:00"), next.triggerAt)
    }

    @Test
    fun `next skips a reminder whose time has passed today`() {
        val s = sub(1, "2027-01-20", 0)
        val next = ReminderPlanner.next(listOf(s), at("2027-01-20T09:00"), nine, helsinki)!!
        assertEquals(LocalDate.parse("2027-02-20"), next.renewalDate)
        val sameDay = ReminderPlanner.next(listOf(s), at("2027-01-20T08:59"), nine, helsinki)!!
        assertEquals(LocalDate.parse("2027-01-20"), sameDay.renewalDate)
    }

    @Test
    fun `next is null without reminders or after the end date`() {
        assertNull(ReminderPlanner.next(listOf(sub(1, "2027-01-20", null)), at("2027-01-01T00:00"), nine, helsinki))
        assertNull(ReminderPlanner.next(listOf(sub(1, "2027-01-20", 2, end = "2027-02-20")), at("2027-02-18T10:00"), nine, helsinki))
    }

    @Test
    fun `due returns reminders in the window only`() {
        val subs = listOf(sub(1, "2027-01-20", 3), sub(2, "2027-01-18", 0))
        val due = ReminderPlanner.due(subs, at("2027-01-17T08:00"), at("2027-01-18T10:00"), nine, helsinki)
        assertEquals(listOf(1L to "2027-01-20", 2L to "2027-01-18"), due.map { it.subscription.id to it.renewalDate.toString() })
        // Window end is inclusive, start exclusive.
        assertEquals(1, ReminderPlanner.due(subs, at("2027-01-17T08:00"), at("2027-01-17T09:00"), nine, helsinki).size)
        assertEquals(0, ReminderPlanner.due(subs, at("2027-01-17T09:00"), at("2027-01-17T12:00"), nine, helsinki).size)
    }

    @Test
    fun `a late run still delivers reminders for upcoming renewals but not past ones`() {
        val subs = listOf(sub(1, "2027-01-20", 7), sub(2, "2027-01-12", 2))
        // Phone was off from 2027-01-05 until 2027-01-15 12:00.
        val due = ReminderPlanner.due(subs, at("2027-01-05T00:00"), at("2027-01-15T12:00"), nine, helsinki)
        assertEquals(listOf(1L), due.map { it.subscription.id })
    }

    @Test
    fun `due is empty for an empty or reversed window`() {
        val subs = listOf(sub(1, "2027-01-20", 0))
        assertEquals(emptyList(), ReminderPlanner.due(subs, at("2027-01-20T10:00"), at("2027-01-20T10:00"), nine, helsinki))
        assertEquals(emptyList(), ReminderPlanner.due(subs, at("2027-01-21T10:00"), at("2027-01-20T10:00"), nine, helsinki))
    }

    @Test
    fun `month-end renewal reminders follow the clamped date`() {
        val s = sub(1, "2027-01-31", 1)
        val next = ReminderPlanner.next(listOf(s), at("2027-02-01T00:00"), nine, helsinki)!!
        assertEquals(LocalDate.parse("2027-02-28"), next.renewalDate)
        assertEquals(at("2027-02-27T09:00"), next.triggerAt)
    }
}
