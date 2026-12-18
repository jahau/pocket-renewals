package io.github.jahau.pocketrenewals.core.money

import java.util.Currency
import java.util.Locale

/**
 * An ISO 4217 alphabetic currency code such as `EUR`.
 *
 * The number of minor-unit digits comes from [fractionDigitsOf], a table kept in this module, and
 * not from the platform's locale data. Stored amounts are integers in minor units, so the
 * interpretation of a stored amount must never change because a phone or JDK ships different
 * currency data.
 */
@JvmInline
value class CurrencyCode private constructor(val code: String) {

    /** Number of digits after the decimal separator, e.g. 2 for EUR, 0 for JPY, 3 for KWD. */
    val fractionDigits: Int get() = fractionDigitsOf(code)

    override fun toString(): String = code

    companion object {
        private val FORMAT = Regex("[A-Z]{3}")

        // ISO 4217 currencies whose minor unit is not 2. Everything else that is a real currency
        // has two digits. Codes without a minor unit (precious metals, SDR, testing codes) are not
        // accepted at all, see [isAccepted].
        private val ZERO_DIGITS = setOf(
            "BIF", "CLP", "DJF", "GNF", "ISK", "JPY", "KMF", "KRW", "PYG", "RWF", "UGX", "UYI",
            "VND", "VUV", "XAF", "XOF", "XPF",
        )
        private val THREE_DIGITS = setOf("BHD", "IQD", "JOD", "KWD", "LYD", "OMR", "TND")
        private val FOUR_DIGITS = setOf("CLF", "UYW")
        private val REJECTED = setOf("XXX", "XTS")

        fun fractionDigitsOf(code: String): Int = when (code) {
            in ZERO_DIGITS -> 0
            in THREE_DIGITS -> 3
            in FOUR_DIGITS -> 4
            else -> 2
        }

        /** Parses user or file input; returns null for anything that is not an accepted code. */
        fun parseOrNull(input: String): CurrencyCode? {
            val code = input.trim().uppercase(Locale.ROOT)
            return if (isAccepted(code)) CurrencyCode(code) else null
        }

        fun of(input: String): CurrencyCode =
            requireNotNull(parseOrNull(input)) { "Not an accepted ISO 4217 currency code: '$input'" }

        /** Codes the platform knows that have a minor unit, sorted; used for suggestions. */
        fun available(): List<CurrencyCode> =
            Currency.getAvailableCurrencies()
                .map { it.currencyCode }
                .filter { isAccepted(it) }
                .sorted()
                .map { CurrencyCode(it) }

        private fun isAccepted(code: String): Boolean {
            if (!FORMAT.matches(code) || code in REJECTED) return false
            val currency = try {
                Currency.getInstance(code)
            } catch (_: IllegalArgumentException) {
                return false
            }
            // -1 marks codes without a minor unit (gold, SDR, ...): not used for payments.
            return currency.defaultFractionDigits >= 0
        }
    }
}
