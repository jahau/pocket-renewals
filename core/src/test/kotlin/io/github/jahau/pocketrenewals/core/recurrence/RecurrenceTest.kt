package io.github.jahau.pocketrenewals.core.recurrence

import java.time.LocalDate
import java.time.Month
import java.time.temporal.ChronoUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecurrenceTest {

    private fun d(text: String) = LocalDate.parse(text)

    private fun series(anchor: String, interval: RenewalInterval, n: Int) =
        (0 until n).map { Recurrence.occurrence(d(anchor), interval, it.toLong()).toString() }

    @Test
    fun `monthly from the 31st clamps to month end and returns to the 31st`() {
        assertEquals(
            listOf("2026-01-31", "2026-02-28", "2026-03-31", "2026-04-30", "2026-05-31", "2026-06-30"),
            series("2026-01-31", RenewalInterval.MONTHLY, 6),
        )
    }

    @Test
    fun `monthly from the 31st uses 29 February in a leap year`() {
        assertEquals(
            listOf("2028-01-31", "2028-02-29", "2028-03-31"),
            series("2028-01-31", RenewalInterval.MONTHLY, 3),
        )
    }

    @Test
    fun `monthly from the 30th and 29th`() {
        assertEquals(listOf("2027-01-30", "2027-02-28", "2027-03-30"), series("2027-01-30", RenewalInterval.MONTHLY, 3))
        assertEquals(listOf("2027-01-29", "2027-02-28", "2027-03-29"), series("2027-01-29", RenewalInterval.MONTHLY, 3))
        assertEquals(listOf("2028-01-29", "2028-02-29", "2028-03-29"), series("2028-01-29", RenewalInterval.MONTHLY, 3))
    }

    @Test
    fun `monthly anchored on 28 February stays on the 28th`() {
        assertEquals(listOf("2027-02-28", "2027-03-28", "2027-04-28"), series("2027-02-28", RenewalInterval.MONTHLY, 3))
    }

    @Test
    fun `yearly from 29 February falls on 28 February in common years`() {
        assertEquals(
            listOf("2028-02-29", "2029-02-28", "2030-02-28", "2031-02-28", "2032-02-29"),
            series("2028-02-29", RenewalInterval.YEARLY, 5),
        )
    }

    @Test
    fun `yearly across a century that is not a leap year`() {
        val dates = series("2096-02-29", RenewalInterval.YEARLY, 5)
        assertEquals(listOf("2096-02-29", "2097-02-28", "2098-02-28", "2099-02-28", "2100-02-28"), dates)
    }

    @Test
    fun `every four years from 29 February stays on the 29th except in 2100`() {
        val every4 = RenewalInterval(4, IntervalUnit.YEARS)
        assertEquals(listOf("2088-02-29", "2092-02-29", "2096-02-29", "2100-02-28", "2104-02-29"), series("2088-02-29", every4, 5))
    }

    @Test
    fun `custom intervals of days weeks and months`() {
        assertEquals(listOf("2026-12-30", "2027-01-09", "2027-01-19"), series("2026-12-30", RenewalInterval(10, IntervalUnit.DAYS), 3))
        assertEquals(listOf("2026-12-28", "2027-01-11", "2027-01-25"), series("2026-12-28", RenewalInterval(2, IntervalUnit.WEEKS), 3))
        assertEquals(listOf("2026-08-31", "2026-11-30", "2027-02-28", "2027-05-31"), series("2026-08-31", RenewalInterval(3, IntervalUnit.MONTHS), 4))
        assertEquals(listOf("2026-01-31", "2026-07-31", "2027-01-31"), series("2026-01-31", RenewalInterval(6, IntervalUnit.MONTHS), 3))
    }

    @Test
    fun `daily interval crosses month year and leap day`() {
        assertEquals(listOf("2028-02-28", "2028-02-29", "2028-03-01"), series("2028-02-28", RenewalInterval(1, IntervalUnit.DAYS), 3))
    }

    @Test
    fun `next on or after returns the anchor for earlier dates`() {
        assertEquals(d("2026-05-15"), Recurrence.nextOnOrAfter(d("2026-05-15"), RenewalInterval.MONTHLY, d("2020-01-01")))
        assertEquals(d("2026-05-15"), Recurrence.nextOnOrAfter(d("2026-05-15"), RenewalInterval.MONTHLY, d("2026-05-15")))
    }

    @Test
    fun `next on or after for month-end anchors`() {
        val anchor = d("2026-01-31")
        assertEquals(d("2026-02-28"), Recurrence.nextOnOrAfter(anchor, RenewalInterval.MONTHLY, d("2026-02-01")))
        assertEquals(d("2026-02-28"), Recurrence.nextOnOrAfter(anchor, RenewalInterval.MONTHLY, d("2026-02-28")))
        assertEquals(d("2026-03-31"), Recurrence.nextOnOrAfter(anchor, RenewalInterval.MONTHLY, d("2026-03-01")))
        assertEquals(d("2026-04-30"), Recurrence.nextOnOrAfter(anchor, RenewalInterval.MONTHLY, d("2026-04-01")))
        assertEquals(d("2030-12-31"), Recurrence.nextOnOrAfter(anchor, RenewalInterval.MONTHLY, d("2030-12-01")))
    }

    @Test
    fun `next on or after respects the end date`() {
        val anchor = d("2026-01-10")
        assertEquals(d("2026-03-10"), Recurrence.nextOnOrAfter(anchor, RenewalInterval.MONTHLY, d("2026-03-01"), d("2026-03-10")))
        assertNull(Recurrence.nextOnOrAfter(anchor, RenewalInterval.MONTHLY, d("2026-03-11"), d("2026-04-09")))
    }

    @Test
    fun `next on or after agrees with brute force for many anchors and intervals`() {
        val intervals = listOf(
            RenewalInterval.MONTHLY, RenewalInterval.YEARLY,
            RenewalInterval(2, IntervalUnit.MONTHS), RenewalInterval(3, IntervalUnit.MONTHS),
            RenewalInterval(13, IntervalUnit.MONTHS), RenewalInterval(2, IntervalUnit.YEARS),
            RenewalInterval(1, IntervalUnit.DAYS), RenewalInterval(9, IntervalUnit.DAYS),
            RenewalInterval(1, IntervalUnit.WEEKS), RenewalInterval(5, IntervalUnit.WEEKS),
        )
        val anchors = listOf("2024-01-31", "2024-02-29", "2025-03-30", "2026-12-31", "2027-06-15").map(::d)
        for (interval in intervals) for (anchor in anchors) {
            val all = (0L until 200L).map { Recurrence.occurrence(anchor, interval, it) }
            var date = anchor.minusDays(3)
            while (date.isBefore(all.last().minusDays(1))) {
                val expected = all.first { !it.isBefore(date) }
                assertEquals(expected, Recurrence.nextOnOrAfter(anchor, interval, date), "anchor=$anchor interval=$interval date=$date")
                date = date.plusDays(if (interval.unit == IntervalUnit.YEARS) 17 else 1)
            }
        }
    }

    @Test
    fun `occurrences between is inclusive and ordered`() {
        val dates = Recurrence.occurrencesBetween(d("2026-01-31"), RenewalInterval.MONTHLY, d("2026-02-28"), d("2026-04-30"))
        assertEquals(listOf(d("2026-02-28"), d("2026-03-31"), d("2026-04-30")), dates)
    }

    @Test
    fun `occurrences between handles empty and reversed ranges and end dates`() {
        assertEquals(emptyList(), Recurrence.occurrencesBetween(d("2026-01-15"), RenewalInterval.MONTHLY, d("2026-03-16"), d("2026-04-14")))
        assertEquals(emptyList(), Recurrence.occurrencesBetween(d("2026-01-15"), RenewalInterval.MONTHLY, d("2026-05-01"), d("2026-04-01")))
        assertEquals(
            listOf(d("2026-01-15"), d("2026-02-15")),
            Recurrence.occurrencesBetween(d("2026-01-15"), RenewalInterval.MONTHLY, d("2026-01-01"), d("2026-12-31"), d("2026-02-20")),
        )
    }

    @Test
    fun `occurrences between is bounded`() {
        val dates = Recurrence.occurrencesBetween(d("1900-01-01"), RenewalInterval(1, IntervalUnit.DAYS), d("1900-01-01"), d("2199-12-31"))
        assertEquals(Recurrence.MAX_OCCURRENCES, dates.size)
    }

    @Test
    fun `daily occurrences over a year count leap days`() {
        val leap = Recurrence.occurrencesBetween(d("2028-01-01"), RenewalInterval(1, IntervalUnit.DAYS), d("2028-01-01"), d("2028-12-31"))
        assertEquals(366, leap.size)
        assertTrue(leap.contains(LocalDate.of(2028, Month.FEBRUARY, 29)))
    }

    @Test
    fun `weekly occurrences keep the weekday`() {
        val dates = Recurrence.occurrencesBetween(d("2026-12-18"), RenewalInterval(1, IntervalUnit.WEEKS), d("2026-12-01"), d("2027-12-31"))
        assertTrue(dates.all { it.dayOfWeek == d("2026-12-18").dayOfWeek })
        assertTrue(dates.zipWithNext().all { (a, b) -> ChronoUnit.DAYS.between(a, b) == 7L })
    }

    @Test
    fun `interval count is validated`() {
        assertFailsWith<IllegalArgumentException> { RenewalInterval(0, IntervalUnit.MONTHS) }
        assertFailsWith<IllegalArgumentException> { RenewalInterval(RenewalInterval.MAX_COUNT + 1, IntervalUnit.DAYS) }
        assertTrue(RenewalInterval.MONTHLY.isMonthly)
        assertTrue(RenewalInterval.YEARLY.isYearly)
    }
}
