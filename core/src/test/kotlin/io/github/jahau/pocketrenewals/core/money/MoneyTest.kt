package io.github.jahau.pocketrenewals.core.money

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class MoneyTest {
    private val eur = CurrencyCode.of("EUR")
    private val jpy = CurrencyCode.of("JPY")
    private val kwd = CurrencyCode.of("KWD")

    private fun parse(text: String, currency: CurrencyCode = eur) = AmountParser.parse(text, currency).minorUnits

    private fun error(text: String, currency: CurrencyCode = eur) =
        assertFailsWith<AmountFormatException> { AmountParser.parse(text, currency) }.error

    @Test
    fun `currency codes are validated and normalised`() {
        assertEquals("EUR", CurrencyCode.parseOrNull(" eur ")?.code)
        assertNull(CurrencyCode.parseOrNull("EU"))
        assertNull(CurrencyCode.parseOrNull("ABC"))
        assertNull(CurrencyCode.parseOrNull("XXX"))
        assertNull(CurrencyCode.parseOrNull("XAU"), "gold has no minor unit")
        assertNull(CurrencyCode.parseOrNull("€"))
    }

    @Test
    fun `fraction digits come from the ISO 4217 minor unit`() {
        assertEquals(2, eur.fractionDigits)
        assertEquals(2, CurrencyCode.of("USD").fractionDigits)
        assertEquals(0, jpy.fractionDigits)
        assertEquals(0, CurrencyCode.of("ISK").fractionDigits)
        assertEquals(0, CurrencyCode.of("KRW").fractionDigits)
        assertEquals(3, kwd.fractionDigits)
        assertEquals(3, CurrencyCode.of("BHD").fractionDigits)
        assertEquals(4, CurrencyCode.of("CLF").fractionDigits)
    }

    @Test
    fun `available currencies are accepted codes`() {
        val all = CurrencyCode.available()
        assert(all.contains(eur) && all.contains(jpy))
        assert(all.none { it.code == "XAU" || it.code == "XXX" })
    }

    @Test
    fun `parses both decimal separators`() {
        assertEquals(1299, parse("12.99"))
        assertEquals(1299, parse("12,99"))
        assertEquals(1290, parse("12,9"))
        assertEquals(1200, parse("12"))
        assertEquals(1200, parse("12."))
        assertEquals(50, parse(",5"))
        assertEquals(0, parse("0"))
    }

    @Test
    fun `parses grouping separators and spaces`() {
        assertEquals(120050, parse("1 200,50"))
        assertEquals(120050, parse("1\u00A0200,50"))
        assertEquals(120050, parse("1.200,50"))
        assertEquals(120050, parse("1,200.50"))
        assertEquals(120000000, parse("1.200.000"))
        assertEquals(120000000, parse("1,200,000"))
    }

    @Test
    fun `rejects malformed input`() {
        assertEquals(AmountError.EMPTY, error(""))
        assertEquals(AmountError.EMPTY, error("   "))
        assertEquals(AmountError.NEGATIVE, error("-5"))
        assertEquals(AmountError.INVALID, error("abc"))
        assertEquals(AmountError.INVALID, error("12€"))
        assertEquals(AmountError.INVALID, error("."))
        assertEquals(AmountError.INVALID, error("1.2.3"))
        assertEquals(AmountError.INVALID, error("12,34.56,7"))
        assertEquals(AmountError.INVALID, error("1e3"))
    }

    @Test
    fun `never rounds input silently`() {
        assertEquals(AmountError.TOO_MANY_DECIMALS, error("12.999"))
        assertEquals(AmountError.TOO_MANY_DECIMALS, error("100.5", jpy))
        assertEquals(12999, parse("12.999", kwd))
        assertEquals(AmountError.TOO_MANY_DECIMALS, error("12.9999", kwd))
        assertEquals(1500, parse("1500", jpy))
    }

    @Test
    fun `rejects amounts above the limit`() {
        assertEquals(AmountError.TOO_LARGE, error("99999999999999999999"))
        assertEquals(Money.MAX_MINOR_UNITS, parse("10000000000.00"))
        assertEquals(AmountError.TOO_LARGE, error("10000000000.01"))
    }

    @Test
    fun `plain string is canonical and exact`() {
        assertEquals("12.99", Money(1299, eur).toPlainString())
        assertEquals("0.05", Money(5, eur).toPlainString())
        assertEquals("1500", Money(1500, jpy).toPlainString())
        assertEquals("1.005", Money(1005, kwd).toPlainString())
    }

    @Test
    fun `adding money keeps the currency and refuses to mix currencies`() {
        assertEquals(Money(300, eur), Money(100, eur) + Money(200, eur))
        assertFailsWith<IllegalArgumentException> { Money(100, eur) + Money(100, jpy) }
        assertFailsWith<ArithmeticException> { Money(Long.MAX_VALUE, eur) + Money(1, eur) }
    }

    @Test
    fun `conversion from decimals rounds only when asked`() {
        assertFailsWith<ArithmeticException> { Money.of(BigDecimal("1.005"), eur) }
        assertEquals(100, Money.of(BigDecimal("1.005"), eur, RoundingMode.HALF_EVEN).minorUnits)
        assertEquals(102, Money.of(BigDecimal("1.015"), eur, RoundingMode.HALF_EVEN).minorUnits)
        assertEquals(101, Money.of(BigDecimal("1.005"), eur, RoundingMode.HALF_UP).minorUnits)
    }

    @Test
    fun `formats with the currency's own number of decimals`() {
        fun spaces(s: String) = s.replace('\u00A0', ' ').replace('\u202F', ' ')
        assertEquals("1 234,50 €", spaces(Money(123450, eur).format(Locale.forLanguageTag("fi-FI"))))
        assertEquals("€12.99", Money(1299, eur).format(Locale.forLanguageTag("en-IE")))
        assertEquals("¥1,500", Money(1500, jpy).format(Locale.JAPAN).replace('\uFFE5', '¥'))
        assert(Money(1005, kwd).format(Locale.US).contains("1.005"))
    }
}
