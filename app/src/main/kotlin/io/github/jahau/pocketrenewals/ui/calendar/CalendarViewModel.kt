package io.github.jahau.pocketrenewals.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jahau.pocketrenewals.core.model.Renewal
import io.github.jahau.pocketrenewals.core.summary.CurrencyTotal
import io.github.jahau.pocketrenewals.core.summary.Spending
import io.github.jahau.pocketrenewals.data.SubscriptionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

data class CalendarUiState(
    val month: YearMonth,
    val today: LocalDate,
    val selectedDay: LocalDate? = null,
    /** All renewals of [month], by date. */
    val renewals: List<Renewal> = emptyList(),
    val totals: List<CurrencyTotal> = emptyList(),
) {
    val renewalsByDay: Map<LocalDate, List<Renewal>> get() = renewals.groupBy { it.date }
    val visibleRenewals: List<Renewal> get() = selectedDay?.let { day -> renewals.filter { it.date == day } } ?: renewals
}

class CalendarViewModel(
    repository: SubscriptionRepository,
    today: () -> LocalDate,
) : ViewModel() {
    private val initialToday = today()
    private val month = MutableStateFlow(YearMonth.from(initialToday))
    private val selected = MutableStateFlow<LocalDate?>(null)

    val state: StateFlow<CalendarUiState> = combine(repository.subscriptions, month, selected) { subs, m, day ->
        CalendarUiState(
            month = m,
            today = today(),
            selectedDay = day?.takeIf { YearMonth.from(it) == m },
            renewals = Spending.renewals(subs, m.atDay(1), m.atEndOfMonth()),
            totals = Spending.monthTotals(subs, m),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState(YearMonth.from(initialToday), initialToday))

    fun showMonth(value: YearMonth) {
        month.value = value
        selected.value = null
    }

    fun select(day: LocalDate?) {
        selected.value = if (selected.value == day) null else day
    }
}
