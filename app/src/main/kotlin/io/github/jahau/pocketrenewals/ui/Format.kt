package io.github.jahau.pocketrenewals.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.jahau.pocketrenewals.R
import io.github.jahau.pocketrenewals.core.model.RecordKind
import io.github.jahau.pocketrenewals.core.money.Money
import io.github.jahau.pocketrenewals.core.recurrence.IntervalUnit
import io.github.jahau.pocketrenewals.core.recurrence.RenewalInterval
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

@Composable
@ReadOnlyComposable
fun Money.display(): String = format(currentLocale())

@Composable
@ReadOnlyComposable
fun LocalDate.display(): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(currentLocale()).format(this)

@Composable
@ReadOnlyComposable
fun YearMonth.display(): String {
    val locale = currentLocale()
    val name = month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
    return name.replaceFirstChar { it.titlecase(locale) } + " " + year
}

@Composable
fun intervalLabel(interval: RenewalInterval): String = when {
    interval.isMonthly -> stringResource(R.string.interval_monthly)
    interval.isYearly -> stringResource(R.string.interval_yearly)
    else -> when (interval.unit) {
        IntervalUnit.DAYS -> pluralStringResource(R.plurals.interval_every_days, interval.count, interval.count)
        IntervalUnit.WEEKS -> pluralStringResource(R.plurals.interval_every_weeks, interval.count, interval.count)
        IntervalUnit.MONTHS -> pluralStringResource(R.plurals.interval_every_months, interval.count, interval.count)
        IntervalUnit.YEARS -> pluralStringResource(R.plurals.interval_every_years, interval.count, interval.count)
    }
}

@Composable
fun unitLabel(unit: IntervalUnit): String = stringResource(
    when (unit) {
        IntervalUnit.DAYS -> R.string.unit_days
        IntervalUnit.WEEKS -> R.string.unit_weeks
        IntervalUnit.MONTHS -> R.string.unit_months
        IntervalUnit.YEARS -> R.string.unit_years
    },
)

@Composable
fun kindLabel(kind: RecordKind): String = stringResource(
    when (kind) {
        RecordKind.SUBSCRIPTION -> R.string.kind_subscription
        RecordKind.MEMBERSHIP -> R.string.kind_membership
    },
)
