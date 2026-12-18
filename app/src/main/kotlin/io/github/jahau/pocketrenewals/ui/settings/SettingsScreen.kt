package io.github.jahau.pocketrenewals.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.jahau.pocketrenewals.BuildConfig
import io.github.jahau.pocketrenewals.R
import io.github.jahau.pocketrenewals.core.backup.BackupData
import io.github.jahau.pocketrenewals.core.backup.BackupError
import io.github.jahau.pocketrenewals.core.model.Category
import io.github.jahau.pocketrenewals.data.ThemeMode
import io.github.jahau.pocketrenewals.reminders.Notifications
import io.github.jahau.pocketrenewals.ui.edit.TextInputDialog
import io.github.jahau.pocketrenewals.ui.currentLocale
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Callbacks of the settings screen; activity-result launchers stay inside the composable. */
interface SettingsActions {
    fun setTheme(theme: ThemeMode)
    fun setReminderTime(time: LocalTime)
    fun addCategory(name: String)
    fun renameCategory(category: Category, name: String)
    fun deleteCategory(category: Category)
    fun requestExport()
    fun export(uri: android.net.Uri)
    fun read(uri: android.net.Uri)
    fun restore(data: BackupData)
    fun dismissDialog()
    fun messageShown()
    fun back()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(state: SettingsUiState, actions: SettingsActions, today: LocalDate) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) actions.export(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) actions.read(uri)
    }
    var canPost by remember { mutableStateOf(Notifications.canPost(context)) }
    LifecycleResumeEffect(Unit) {
        canPost = Notifications.canPost(context)
        onPauseOrDispose { }
    }

    val message = state.message
    val messageText = when (message) {
        is SettingsMessage.Exported -> pluralStringResource(R.plurals.backup_exported, message.count, message.count)
        is SettingsMessage.Restored -> pluralStringResource(R.plurals.backup_restored, message.count, message.count)
        null -> null
    }
    LaunchedEffect(messageText) {
        if (messageText != null) {
            snackbar.showSnackbar(messageText)
            actions.messageShown()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_settings)) },
                navigationIcon = {
                    IconButton(onClick = actions::back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())

            SectionTitle(stringResource(R.string.settings_appearance))
            Column(Modifier.selectableGroup()) {
                ThemeMode.entries.forEach { mode ->
                    val label = stringResource(
                        when (mode) {
                            ThemeMode.SYSTEM -> R.string.theme_system
                            ThemeMode.LIGHT -> R.string.theme_light
                            ThemeMode.DARK -> R.string.theme_dark
                        },
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = state.settings.theme == mode, role = Role.RadioButton, onClick = { actions.setTheme(mode) })
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = state.settings.theme == mode, onClick = null)
                        Text(label, Modifier.padding(start = 12.dp))
                    }
                }
            }
            Text(
                stringResource(R.string.settings_language_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider()

            SectionTitle(stringResource(R.string.settings_reminders))
            ReminderTimeRow(state.settings.reminderTime, actions::setReminderTime)
            Text(
                if (canPost) stringResource(R.string.notifications_allowed) else stringResource(R.string.notifications_blocked),
                color = if (canPost) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
            )
            OutlinedButton(onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            }) { Text(stringResource(R.string.action_notification_settings)) }
            Text(
                stringResource(R.string.reminder_limits),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider()

            SectionTitle(stringResource(R.string.settings_categories))
            CategoriesSection(state.categories, actions)
            HorizontalDivider()

            SectionTitle(stringResource(R.string.settings_backup))
            Text(stringResource(R.string.backup_description), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = actions::requestExport, enabled = !state.busy, modifier = Modifier.testTag("export")) {
                    Text(stringResource(R.string.action_export))
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    enabled = !state.busy,
                ) { Text(stringResource(R.string.action_restore)) }
            }
            HorizontalDivider()

            SectionTitle(stringResource(R.string.settings_privacy))
            Text(stringResource(R.string.privacy_summary), style = MaterialTheme.typography.bodyMedium)
            HorizontalDivider()

            SectionTitle(stringResource(R.string.settings_about))
            Text(stringResource(R.string.about_text, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.about_source), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(24.dp))
        }
    }

    when (val dialog = state.dialog) {
        BackupDialog.ExportWarning -> AlertDialog(
            onDismissRequest = actions::dismissDialog,
            icon = { Icon(Icons.Filled.Warning, contentDescription = null) },
            title = { Text(stringResource(R.string.export_warning_title)) },
            text = { Text(stringResource(R.string.export_warning_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        actions.dismissDialog()
                        exportLauncher.launch("pocket-renewals-backup-$today.json")
                    },
                    modifier = Modifier.testTag("export_confirm"),
                ) { Text(stringResource(R.string.action_continue)) }
            },
            dismissButton = { TextButton(onClick = actions::dismissDialog) { Text(stringResource(R.string.action_cancel)) } },
        )
        is BackupDialog.ConfirmRestore -> AlertDialog(
            onDismissRequest = actions::dismissDialog,
            title = { Text(stringResource(R.string.restore_title)) },
            text = {
                Text(
                    pluralStringResource(R.plurals.restore_text_backup, dialog.data.subscriptions.size, dialog.data.subscriptions.size) +
                        "\n\n" +
                        pluralStringResource(R.plurals.restore_text_current, dialog.currentCount, dialog.currentCount),
                )
            },
            confirmButton = {
                TextButton(onClick = { actions.restore(dialog.data) }) { Text(stringResource(R.string.action_replace)) }
            },
            dismissButton = { TextButton(onClick = actions::dismissDialog) { Text(stringResource(R.string.action_cancel)) } },
        )
        is BackupDialog.Failed -> AlertDialog(
            onDismissRequest = actions::dismissDialog,
            title = { Text(stringResource(R.string.backup_failed_title)) },
            text = { Text(backupErrorText(dialog.error)) },
            confirmButton = { TextButton(onClick = actions::dismissDialog) { Text(stringResource(R.string.action_ok)) } },
        )
        null -> Unit
    }
}

@Composable
private fun backupErrorText(error: BackupError?): String = stringResource(
    when (error) {
        null -> R.string.backup_error_io
        BackupError.TOO_LARGE -> R.string.backup_error_too_large
        BackupError.NOT_JSON, BackupError.NOT_A_BACKUP -> R.string.backup_error_not_backup
        BackupError.NEWER_VERSION -> R.string.backup_error_newer
        BackupError.INVALID_CONTENT -> R.string.backup_error_invalid
    },
)

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimeRow(time: LocalTime, onChange: (LocalTime) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val formatted = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(currentLocale()).format(time)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.reminder_time), modifier = Modifier.weight(1f))
        TextButton(onClick = { open = true }) { Text(formatted) }
    }
    if (open) {
        val state = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute)
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.reminder_time)) },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = { open = false; onChange(LocalTime.of(state.hour, state.minute)) }) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun CategoriesSection(categories: List<Category>, actions: SettingsActions) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Category?>(null) }
    var deleting by remember { mutableStateOf<Category?>(null) }

    if (categories.isEmpty()) {
        Text(stringResource(R.string.categories_empty), style = MaterialTheme.typography.bodyMedium)
    }
    categories.forEach { category ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(category.name, modifier = Modifier.weight(1f))
            IconButton(onClick = { renaming = category }) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_rename_named, category.name))
            }
            IconButton(onClick = { deleting = category }) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete_named, category.name))
            }
        }
    }
    OutlinedButton(onClick = { adding = true }) { Text(stringResource(R.string.action_new_category)) }

    if (adding) {
        TextInputDialog(
            title = stringResource(R.string.action_new_category),
            label = stringResource(R.string.field_category_name),
            initial = "",
            onConfirm = { adding = false; actions.addCategory(it) },
            onDismiss = { adding = false },
        )
    }
    renaming?.let { category ->
        TextInputDialog(
            title = stringResource(R.string.rename_category),
            label = stringResource(R.string.field_category_name),
            initial = category.name,
            onConfirm = { renaming = null; actions.renameCategory(category, it) },
            onDismiss = { renaming = null },
        )
    }
    deleting?.let { category ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete_category_title)) },
            text = { Text(stringResource(R.string.delete_category_text, category.name)) },
            confirmButton = {
                TextButton(onClick = { deleting = null; actions.deleteCategory(category) }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
