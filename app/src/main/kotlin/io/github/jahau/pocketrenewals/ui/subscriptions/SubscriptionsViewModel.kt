package io.github.jahau.pocketrenewals.ui.subscriptions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jahau.pocketrenewals.core.model.Category
import io.github.jahau.pocketrenewals.core.model.Subscription
import io.github.jahau.pocketrenewals.data.SubscriptionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.util.Locale

data class SubscriptionRow(
    val subscription: Subscription,
    val categoryName: String?,
    val nextRenewal: LocalDate?,
)

data class SubscriptionsUiState(
    val loading: Boolean = true,
    val rows: List<SubscriptionRow> = emptyList(),
    val categories: List<Category> = emptyList(),
    val query: String = "",
    val categoryFilter: Long? = null,
    /** True when there are no records at all (as opposed to no search results). */
    val noRecords: Boolean = false,
)

/** Builds the list: search over name, notes and category; upcoming renewals first. */
fun buildRows(
    subscriptions: List<Subscription>,
    categories: List<Category>,
    query: String,
    categoryFilter: Long?,
    today: LocalDate,
): List<SubscriptionRow> {
    val names = categories.associate { it.id to it.name }
    val needle = query.trim().lowercase(Locale.ROOT)
    return subscriptions
        .filter { categoryFilter == null || it.categoryId == categoryFilter }
        .map { SubscriptionRow(it, it.categoryId?.let(names::get), it.nextRenewal(today)) }
        .filter { row ->
            needle.isEmpty() ||
                row.subscription.name.lowercase(Locale.ROOT).contains(needle) ||
                row.subscription.notes.lowercase(Locale.ROOT).contains(needle) ||
                (row.categoryName?.lowercase(Locale.ROOT)?.contains(needle) ?: false)
        }
        .sortedWith(
            compareBy<SubscriptionRow>({ it.nextRenewal == null }, { it.nextRenewal })
                .thenBy { it.subscription.name.lowercase(Locale.ROOT) },
        )
}

class SubscriptionsViewModel(
    repository: SubscriptionRepository,
    private val today: () -> LocalDate,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val categoryFilter = MutableStateFlow<Long?>(null)

    val state: StateFlow<SubscriptionsUiState> = combine(
        repository.subscriptions,
        repository.categories,
        query,
        categoryFilter,
    ) { subs, categories, q, filter ->
        val validFilter = filter?.takeIf { id -> categories.any { it.id == id } }
        SubscriptionsUiState(
            loading = false,
            rows = buildRows(subs, categories, q, validFilter, today()),
            categories = categories,
            query = q,
            categoryFilter = validFilter,
            noRecords = subs.isEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SubscriptionsUiState())

    fun setQuery(value: String) {
        query.value = value
    }

    fun setCategoryFilter(id: Long?) {
        categoryFilter.value = id
    }
}
