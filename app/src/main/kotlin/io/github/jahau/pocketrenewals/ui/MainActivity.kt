package io.github.jahau.pocketrenewals.ui

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.jahau.pocketrenewals.AppContainer
import io.github.jahau.pocketrenewals.PocketRenewalsApp
import io.github.jahau.pocketrenewals.R
import io.github.jahau.pocketrenewals.core.backup.BackupData
import io.github.jahau.pocketrenewals.core.model.Category
import io.github.jahau.pocketrenewals.data.ThemeMode
import io.github.jahau.pocketrenewals.ui.calendar.CalendarScreen
import io.github.jahau.pocketrenewals.ui.calendar.CalendarViewModel
import io.github.jahau.pocketrenewals.ui.edit.EditScreen
import io.github.jahau.pocketrenewals.ui.edit.EditViewModel
import io.github.jahau.pocketrenewals.ui.settings.SettingsActions
import io.github.jahau.pocketrenewals.ui.settings.SettingsScreen
import io.github.jahau.pocketrenewals.ui.settings.SettingsViewModel
import io.github.jahau.pocketrenewals.ui.subscriptions.SubscriptionsScreen
import io.github.jahau.pocketrenewals.ui.subscriptions.SubscriptionsViewModel
import io.github.jahau.pocketrenewals.ui.summary.SummaryScreen
import io.github.jahau.pocketrenewals.ui.summary.SummaryViewModel
import io.github.jahau.pocketrenewals.ui.theme.PocketRenewalsTheme
import kotlinx.serialization.Serializable
import java.time.LocalTime

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as PocketRenewalsApp).container
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle()
            PocketRenewalsTheme(settings.theme) {
                PocketRenewalsNavHost(container)
            }
        }
    }
}

@Serializable data object SubscriptionsRoute

@Serializable data object CalendarRoute

@Serializable data object SummaryRoute

@Serializable data object SettingsRoute

@Serializable data class EditRoute(val id: Long = 0L)

private data class TopLevel(val route: Any, val label: Int, val icon: ImageVector? = null, val drawable: Int = 0)

private val topLevel = listOf(
    TopLevel(SubscriptionsRoute, R.string.title_subscriptions, Icons.AutoMirrored.Filled.List),
    TopLevel(CalendarRoute, R.string.title_calendar, Icons.Filled.DateRange),
    TopLevel(SummaryRoute, R.string.title_summary, drawable = R.drawable.ic_summary),
)

@Composable
fun PocketRenewalsNavHost(container: AppContainer, navController: NavHostController = rememberNavController()) {
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val showBottomBar = destination == null || topLevel.any { destination.hasRoute(it.route::class) }

    LaunchedEffect(Unit) {
        // Plan reminders whenever the app starts (also repairs a schedule lost by a force stop).
        container.reminderScheduler.reschedule()
    }

    Scaffold(
        contentWindowInsets = WindowInsets.navigationBars,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    topLevel.forEach { item ->
                        NavigationBarItem(
                            selected = destination?.hasRoute(item.route::class) == true,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { if (item.icon != null) Icon(item.icon, contentDescription = null) else Icon(painterResource(item.drawable), contentDescription = null) },
                            label = { Text(stringResource(item.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(navController, startDestination = SubscriptionsRoute, modifier = Modifier.padding(padding)) {
            composable<SubscriptionsRoute> {
                val vm: SubscriptionsViewModel = viewModel(
                    factory = viewModelFactory { initializer { SubscriptionsViewModel(container.repository, container::today) } },
                )
                val state by vm.state.collectAsStateWithLifecycle()
                SubscriptionsScreen(
                    state = state,
                    onQueryChange = vm::setQuery,
                    onCategoryFilter = vm::setCategoryFilter,
                    onAdd = { navController.navigate(EditRoute()) },
                    onOpen = { navController.navigate(EditRoute(it)) },
                    onSettings = { navController.navigate(SettingsRoute) },
                )
            }
            composable<CalendarRoute> {
                val vm: CalendarViewModel = viewModel(
                    factory = viewModelFactory { initializer { CalendarViewModel(container.repository, container::today) } },
                )
                val state by vm.state.collectAsStateWithLifecycle()
                CalendarScreen(
                    state = state,
                    onMonthChange = vm::showMonth,
                    onSelectDay = vm::select,
                    onOpen = { navController.navigate(EditRoute(it)) },
                )
            }
            composable<SummaryRoute> {
                val vm: SummaryViewModel = viewModel(
                    factory = viewModelFactory { initializer { SummaryViewModel(container.repository, container::today) } },
                )
                val state by vm.state.collectAsStateWithLifecycle()
                SummaryScreen(state = state, onMonthChange = vm::showMonth)
            }
            composable<EditRoute> { entry ->
                val id = entry.toRoute<EditRoute>().id
                val vm: EditViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { EditViewModel(id, container.repository, container.settings, container::today) }
                    },
                )
                val state by vm.state.collectAsStateWithLifecycle()
                LaunchedEffect(state.finished) {
                    if (state.finished) navController.popBackStack()
                }
                EditScreen(
                    state = state,
                    onChange = vm::update,
                    onSave = vm::save,
                    onDelete = vm::delete,
                    onCreateCategory = vm::createCategory,
                    onBack = { navController.popBackStack() },
                )
            }
            composable<SettingsRoute> {
                val vm: SettingsViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            SettingsViewModel(container.settings, container.repository, container.backupManager, container.reminderScheduler)
                        }
                    },
                )
                val state by vm.state.collectAsStateWithLifecycle()
                SettingsScreen(state, settingsActions(vm) { navController.popBackStack() }, container.today())
            }
        }
    }
}

private fun settingsActions(vm: SettingsViewModel, onBack: () -> Unit) = object : SettingsActions {
    override fun setTheme(theme: ThemeMode) = vm.setTheme(theme)
    override fun setReminderTime(time: LocalTime) = vm.setReminderTime(time)
    override fun addCategory(name: String) = vm.addCategory(name)
    override fun renameCategory(category: Category, name: String) = vm.renameCategory(category, name)
    override fun deleteCategory(category: Category) = vm.deleteCategory(category)
    override fun requestExport() = vm.requestExport()
    override fun export(uri: Uri) = vm.export(uri)
    override fun read(uri: Uri) = vm.read(uri)
    override fun restore(data: BackupData) = vm.restore(data)
    override fun dismissDialog() = vm.dismissDialog()
    override fun messageShown() = vm.messageShown()
    override fun back() {
        onBack()
    }
}
