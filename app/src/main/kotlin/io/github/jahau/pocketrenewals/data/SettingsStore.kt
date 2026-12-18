package io.github.jahau.pocketrenewals.data

import android.content.Context
import androidx.core.content.edit
import io.github.jahau.pocketrenewals.core.money.CurrencyCode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeParseException
import java.util.Currency
import java.util.Locale

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val reminderTime: LocalTime = DEFAULT_REMINDER_TIME,
    /** Currency suggested for new records: the last one used, or the device locale's currency. */
    val defaultCurrency: CurrencyCode = localeCurrency(),
) {
    companion object {
        val DEFAULT_REMINDER_TIME: LocalTime = LocalTime.of(9, 0)

        fun localeCurrency(locale: Locale = Locale.getDefault()): CurrencyCode {
            val code = try {
                Currency.getInstance(locale)?.currencyCode
            } catch (e: IllegalArgumentException) {
                null
            }
            return code?.let(CurrencyCode::parseOrNull) ?: CurrencyCode.of("EUR")
        }
    }
}

/** Small preferences kept in private SharedPreferences (excluded from Android backup). */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    val settings: StateFlow<AppSettings> = state.asStateFlow()

    fun setTheme(theme: ThemeMode) {
        prefs.edit { putString(KEY_THEME, theme.name) }
        state.value = read()
    }

    fun setReminderTime(time: LocalTime) {
        prefs.edit { putString(KEY_REMINDER_TIME, time.toString()) }
        state.value = read()
    }

    fun setDefaultCurrency(currency: CurrencyCode) {
        prefs.edit { putString(KEY_CURRENCY, currency.code) }
        state.value = read()
    }

    /** End of the last reminder check; reminders due before it have been handled. */
    var lastReminderCheck: Instant?
        get() = prefs.getLong(KEY_LAST_CHECK, -1).takeIf { it >= 0 }?.let(Instant::ofEpochMilli)
        set(value) = prefs.edit { if (value == null) remove(KEY_LAST_CHECK) else putLong(KEY_LAST_CHECK, value.toEpochMilli()) }

    private fun read(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            theme = prefs.getString(KEY_THEME, null)
                ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } } ?: defaults.theme,
            reminderTime = prefs.getString(KEY_REMINDER_TIME, null)?.let {
                try {
                    LocalTime.parse(it)
                } catch (e: DateTimeParseException) {
                    null
                }
            } ?: defaults.reminderTime,
            defaultCurrency = prefs.getString(KEY_CURRENCY, null)?.let(CurrencyCode::parseOrNull)
                ?: defaults.defaultCurrency,
        )
    }

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_REMINDER_TIME = "reminder_time"
        const val KEY_CURRENCY = "default_currency"
        const val KEY_LAST_CHECK = "last_reminder_check"
    }
}
