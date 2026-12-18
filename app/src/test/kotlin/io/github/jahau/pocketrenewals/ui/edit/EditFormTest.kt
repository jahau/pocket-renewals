package io.github.jahau.pocketrenewals.ui.edit

import io.github.jahau.pocketrenewals.TestData
import io.github.jahau.pocketrenewals.core.money.CurrencyCode
import io.github.jahau.pocketrenewals.core.money.Money
import io.github.jahau.pocketrenewals.core.recurrence.IntervalUnit
import io.github.jahau.pocketrenewals.core.recurrence.RenewalInterval
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class EditFormTest {
    private val base = EditForm(name = "Video", amount = "12,99", currency = "eur", firstRenewal = LocalDate.of(2027, 1, 31))

    private fun errors(form: EditForm) = assertIs<EditForm.Result.Invalid>(form.toSubscription()).errors

    @Test
    fun `valid form becomes a subscription with minor units`() {
        val sub = assertIs<EditForm.Result.Valid>(base.toSubscription()).subscription
        assertEquals(Money(1299, CurrencyCode.of("EUR")), sub.price)
        assertEquals(RenewalInterval.MONTHLY, sub.interval)
        assertNull(sub.reminderDaysBefore)
    }

    @Test
    fun `custom interval and reminder`() {
        val form = base.copy(intervalChoice = IntervalChoice.CUSTOM, customCount = "6", customUnit = IntervalUnit.WEEKS, reminderEnabled = true, reminderDays = "0")
        val sub = assertIs<EditForm.Result.Valid>(form.toSubscription()).subscription
        assertEquals(RenewalInterval(6, IntervalUnit.WEEKS), sub.interval)
        assertEquals(0, sub.reminderDaysBefore)
    }

    @Test
    fun `reports every invalid field`() {
        assertEquals(setOf(FormError.NAME_EMPTY, FormError.AMOUNT_EMPTY), errors(base.copy(name = " ", amount = "")))
        assertEquals(setOf(FormError.AMOUNT_TOO_MANY_DECIMALS), errors(base.copy(amount = "1.999")))
        assertEquals(setOf(FormError.AMOUNT_INVALID), errors(base.copy(amount = "-3")))
        assertEquals(setOf(FormError.CURRENCY_INVALID), errors(base.copy(currency = "EU")))
        assertEquals(setOf(FormError.INTERVAL_INVALID), errors(base.copy(intervalChoice = IntervalChoice.CUSTOM, customCount = "0")))
        assertEquals(setOf(FormError.REMINDER_INVALID), errors(base.copy(reminderEnabled = true, reminderDays = "61")))
        assertEquals(setOf(FormError.END_BEFORE_FIRST), errors(base.copy(endDate = LocalDate.of(2026, 1, 1))))
    }

    @Test
    fun `decimals are checked against the selected currency`() {
        assertEquals(setOf(FormError.AMOUNT_TOO_MANY_DECIMALS), errors(base.copy(amount = "100.5", currency = "JPY")))
        val sub = assertIs<EditForm.Result.Valid>(base.copy(amount = "1500", currency = "JPY").toSubscription()).subscription
        assertEquals(1500, sub.price.minorUnits)
    }

    @Test
    fun `round trip through the form keeps the record`() {
        TestData.subscriptions.forEach { original ->
            val back = assertIs<EditForm.Result.Valid>(EditForm.from(original).toSubscription()).subscription
            assertEquals(original, back)
        }
    }
}
