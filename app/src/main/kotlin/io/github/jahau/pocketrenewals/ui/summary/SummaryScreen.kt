package io.github.jahau.pocketrenewals.ui.summary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jahau.pocketrenewals.R
import io.github.jahau.pocketrenewals.core.money.Money
import io.github.jahau.pocketrenewals.core.summary.CurrencyTotal
import io.github.jahau.pocketrenewals.core.summary.Spending
import io.github.jahau.pocketrenewals.data.SubscriptionRepository
import io.github.jahau.pocketrenewals.ui.display
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth

data class SummaryUiState(
    val month: YearMonth,
    val monthTotals: List<CurrencyTotal> = emptyList(),
    val yearTotals: List<CurrencyTotal> = emptyList(),
    val averageMonthly: List<Money> = emptyList(),
    val activeCount: Int = 0,
)

class SummaryViewModel(repository: SubscriptionRepository, today: () -> LocalDate) : ViewModel() {
    private val initial = YearMonth.from(today())
    private val month = MutableStateFlow(initial)

    val state: StateFlow<SummaryUiState> = combine(repository.subscriptions, month) { subs, m ->
        val now = today()
        SummaryUiState(
            month = m,
            monthTotals = Spending.monthTotals(subs, m),
            yearTotals = Spending.yearTotals(subs, Year.of(m.year)),
            averageMonthly = Spending.averageMonthly(subs, now),
            activeCount = subs.count { it.active && !it.hasEnded(now) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SummaryUiState(initial))

    fun showMonth(value: YearMonth) {
        month.value = value
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryScreen(state: SummaryUiState, onMonthChange: (YearMonth) -> Unit) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.title_summary)) }) },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onMonthChange(state.month.minusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.action_previous_month))
                }
                Text(
                    state.month.display(),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                IconButton(onClick = { onMonthChange(state.month.plusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.action_next_month))
                }
            }
            TotalsCard(stringResource(R.string.summary_month, state.month.display()), state.monthTotals)
            TotalsCard(stringResource(R.string.summary_year, state.month.year), state.yearTotals)
            SummaryCard(stringResource(R.string.summary_average)) {
                if (state.averageMonthly.isEmpty()) {
                    Text(stringResource(R.string.summary_nothing))
                } else {
                    state.averageMonthly.forEach { Text(it.display(), style = MaterialTheme.typography.titleLarge) }
                }
                Text(
                    pluralStringResource(R.plurals.summary_active_count, state.activeCount, state.activeCount),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text(
                stringResource(R.string.summary_no_conversion),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TotalsCard(title: String, totals: List<CurrencyTotal>) {
    SummaryCard(title) {
        if (totals.isEmpty()) {
            Text(stringResource(R.string.summary_nothing))
        } else {
            totals.forEach { total ->
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
                    Text(total.total.display(), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Text(
                        pluralStringResource(R.plurals.renewal_count, total.renewalCount, total.renewalCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}
