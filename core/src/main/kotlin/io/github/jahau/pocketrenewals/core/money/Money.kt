package io.github.jahau.pocketrenewals.core.money

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * An amount in integer minor units (cents for EUR, yen for JPY) of one currency.
 *
 * Amounts of different currencies are never added together and never converted: [plus] rejects
 * mixed currencies, and summaries are always per currency.
 */
data class Money(val minorUnits: Long, val currency: CurrencyCode) {

    operator fun plus(other: Money): Money {
        require(currency == other.currency) { "Cannot add $currency and ${other.currency}" }
        return Money(Math.addExact(minorUnits, other.minorUnits), currency)
    }

    /** Exact decimal value, e.g. `12.99`. */
    fun toBigDecimal(): BigDecimal = BigDecimal.valueOf(minorUnits, currency.fractionDigits)

    /** Canonical, locale-independent text used in backups, e.g. `12.99` or `1500`. */
    fun toPlainString(): String = toBigDecimal().toPlainString()

    /** Localised display text, e.g. `12,99 €` in Finnish or `€12.99` in English. */
    fun format(locale: Locale): String {
        val format = NumberFormat.getCurrencyInstance(locale)
        format.currency = Currency.getInstance(currency.code)
        format.minimumFractionDigits = currency.fractionDigits
        format.maximumFractionDigits = currency.fractionDigits
        return format.format(toBigDecimal())
    }

    companion object {
        /** Largest accepted amount in minor units; far above any real subscription price. */
        const val MAX_MINOR_UNITS: Long = 1_000_000_000_000L

        fun zero(currency: CurrencyCode) = Money(0, currency)

        /**
         * Converts an exact decimal to minor units. With the default [RoundingMode.UNNECESSARY] a
         * value with more decimals than the currency allows is an error, never silently rounded.
         */
        fun of(
            value: BigDecimal,
            currency: CurrencyCode,
            rounding: RoundingMode = RoundingMode.UNNECESSARY,
        ): Money {
            val scaled = value.setScale(currency.fractionDigits, rounding)
            return Money(scaled.unscaledValue().longValueExact(), currency)
        }
    }
}

/** Why user input could not be read as an amount. */
enum class AmountError { EMPTY, NEGATIVE, INVALID, TOO_MANY_DECIMALS, TOO_LARGE }

class AmountFormatException(val error: AmountError, input: String) :
    IllegalArgumentException("Invalid amount ($error): '$input'")

/**
 * Parses amounts typed by a user.
 *
 * - Spaces (including no-break spaces) are ignored, so `1 200,50` works.
 * - A single `,` or `.` that occurs once is the decimal separator: `12,99` and `12.99` are equal.
 * - When both occur, the last one is the decimal separator and the other one must group thousands:
 *   `1.200,50` and `1,200.50` are equal.
 * - A separator that occurs several times without the other one groups thousands: `1.200.000`.
 * - More decimals than the currency allows is an error ([AmountError.TOO_MANY_DECIMALS]); input is
 *   never rounded.
 */
object AmountParser {
    private val DIGITS = Regex("\\d+")
    private val GROUPED = Regex("\\d{1,3}(X\\d{3})+")

    fun parse(input: String, currency: CurrencyCode): Money {
        val text = input.filterNot { it.isWhitespace() || it == '\u00A0' || it == '\u202F' }
        if (text.isEmpty()) throw AmountFormatException(AmountError.EMPTY, input)
        if (text.startsWith("-") || text.startsWith("\u2212")) {
            throw AmountFormatException(AmountError.NEGATIVE, input)
        }
        val lastDot = text.lastIndexOf('.')
        val lastComma = text.lastIndexOf(',')
        val dots = text.count { it == '.' }
        val commas = text.count { it == ',' }

        val decimalIndex: Int
        val groupChar: Char?
        when {
            dots == 0 && commas == 0 -> { decimalIndex = -1; groupChar = null }
            dots > 0 && commas > 0 -> {
                decimalIndex = maxOf(lastDot, lastComma)
                groupChar = if (lastDot > lastComma) ',' else '.'
                if (text.count { it == text[decimalIndex] } != 1) invalid(input)
            }
            dots + commas == 1 -> { decimalIndex = maxOf(lastDot, lastComma); groupChar = null }
            else -> { decimalIndex = -1; groupChar = if (dots > 0) '.' else ',' }
        }

        val integerText = if (decimalIndex >= 0) text.substring(0, decimalIndex) else text
        val fractionText = if (decimalIndex >= 0) text.substring(decimalIndex + 1) else ""

        val integerDigits = if (groupChar != null && integerText.contains(groupChar)) {
            if (!GROUPED.matches(integerText.replace(groupChar, 'X'))) invalid(input)
            integerText.replace(groupChar.toString(), "")
        } else {
            integerText
        }
        if (integerDigits.isEmpty() && fractionText.isEmpty()) invalid(input)
        if (integerDigits.isNotEmpty() && !DIGITS.matches(integerDigits)) invalid(input)
        if (fractionText.isNotEmpty() && !DIGITS.matches(fractionText)) invalid(input)
        if (fractionText.length > currency.fractionDigits) {
            throw AmountFormatException(AmountError.TOO_MANY_DECIMALS, input)
        }

        val value = BigDecimal((integerDigits.ifEmpty { "0" }) + "." + fractionText.ifEmpty { "0" })
        val minor = value.movePointRight(currency.fractionDigits).setScale(0, RoundingMode.UNNECESSARY)
        if (minor > BigDecimal.valueOf(Money.MAX_MINOR_UNITS)) {
            throw AmountFormatException(AmountError.TOO_LARGE, input)
        }
        return Money(minor.longValueExact(), currency)
    }

    private fun invalid(input: String): Nothing = throw AmountFormatException(AmountError.INVALID, input)
}
