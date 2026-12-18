package io.github.jahau.pocketrenewals.ui.subscriptions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jahau.pocketrenewals.R
import io.github.jahau.pocketrenewals.ui.display
import io.github.jahau.pocketrenewals.ui.intervalLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(
    state: SubscriptionsUiState,
    onQueryChange: (String) -> Unit,
    onCategoryFilter: (Long?) -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onSettings: () -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_subscriptions)) },
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.title_settings))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd, modifier = Modifier.testTag("add")) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_add))
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (!state.noRecords) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("search"),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.action_clear_search))
                            }
                        }
                    },
                )
                if (state.categories.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = state.categoryFilter == null,
                                onClick = { onCategoryFilter(null) },
                                label = { Text(stringResource(R.string.filter_all)) },
                            )
                        }
                        items(state.categories, key = { it.id }) { category ->
                            FilterChip(
                                selected = state.categoryFilter == category.id,
                                onClick = { onCategoryFilter(if (state.categoryFilter == category.id) null else category.id) },
                                label = { Text(category.name) },
                            )
                        }
                    }
                }
            }
            when {
                state.loading -> Unit
                state.noRecords -> EmptyMessage(stringResource(R.string.empty_subscriptions))
                state.rows.isEmpty() -> EmptyMessage(stringResource(R.string.empty_search))
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("subscription_list"),
                    contentPadding = PaddingValues(bottom = 88.dp),
                ) {
                    items(state.rows, key = { it.subscription.id }) { row ->
                        SubscriptionListItem(row, onClick = { onOpen(row.subscription.id) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun SubscriptionListItem(row: SubscriptionRow, onClick: () -> Unit) {
    val sub = row.subscription
    val status = when {
        !sub.active -> stringResource(R.string.status_paused)
        row.nextRenewal == null -> stringResource(R.string.status_ended)
        else -> stringResource(R.string.next_renewal, row.nextRenewal.display())
    }
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        supportingContent = {
            Column {
                Text(status)
                if (row.categoryName != null) {
                    Text(row.categoryName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                Text(sub.price.display(), style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (sub.reminderDaysBefore != null && sub.active) {
                        Icon(
                            Icons.Filled.Notifications,
                            contentDescription = stringResource(R.string.reminder_on),
                            modifier = Modifier.padding(end = 4.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(intervalLabel(sub.interval), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
    ) {
        Text(sub.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun EmptyMessage(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
    }
}
