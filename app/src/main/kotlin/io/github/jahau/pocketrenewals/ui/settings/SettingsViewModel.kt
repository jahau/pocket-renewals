package io.github.jahau.pocketrenewals.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jahau.pocketrenewals.backup.BackupManager
import io.github.jahau.pocketrenewals.core.backup.BackupData
import io.github.jahau.pocketrenewals.core.backup.BackupError
import io.github.jahau.pocketrenewals.core.backup.BackupException
import io.github.jahau.pocketrenewals.core.model.Category
import io.github.jahau.pocketrenewals.core.model.Limits
import io.github.jahau.pocketrenewals.data.AppSettings
import io.github.jahau.pocketrenewals.data.SettingsStore
import io.github.jahau.pocketrenewals.data.SubscriptionRepository
import io.github.jahau.pocketrenewals.data.ThemeMode
import io.github.jahau.pocketrenewals.reminders.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalTime

sealed interface BackupDialog {
    /** Shown before every export: the file contains personal financial information. */
    data object ExportWarning : BackupDialog
    data class ConfirmRestore(val data: BackupData, val currentCount: Int) : BackupDialog
    /** [error] is null for I/O problems (file not readable or writable). */
    data class Failed(val error: BackupError?) : BackupDialog
}

sealed interface SettingsMessage {
    data class Exported(val count: Int) : SettingsMessage
    data class Restored(val count: Int) : SettingsMessage
}

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val categories: List<Category> = emptyList(),
    val dialog: BackupDialog? = null,
    val message: SettingsMessage? = null,
    val busy: Boolean = false,
)

class SettingsViewModel(
    private val settingsStore: SettingsStore,
    private val repository: SubscriptionRepository,
    private val backupManager: BackupManager,
    private val scheduler: ReminderScheduler,
) : ViewModel() {
    private val dialog = MutableStateFlow<BackupDialog?>(null)
    private val message = MutableStateFlow<SettingsMessage?>(null)
    private val busy = MutableStateFlow(false)

    val state: StateFlow<SettingsUiState> = combine(
        settingsStore.settings,
        repository.categories,
        dialog,
        message,
        busy,
    ) { settings, categories, d, m, b -> SettingsUiState(settings, categories, d, m, b) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState(settingsStore.settings.value))

    fun setTheme(theme: ThemeMode) = settingsStore.setTheme(theme)

    fun setReminderTime(time: LocalTime) {
        settingsStore.setReminderTime(time)
        scheduler.reschedule()
    }

    fun addCategory(name: String) = saveCategory(Category(name = name))

    fun renameCategory(category: Category, name: String) = saveCategory(category.copy(name = name))

    private fun saveCategory(category: Category) {
        val name = category.name.trim().take(Limits.CATEGORY_NAME_MAX)
        if (name.isEmpty()) return
        viewModelScope.launch { repository.saveCategory(category.copy(name = name)) }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch { repository.deleteCategory(category.id) }
    }

    fun requestExport() {
        dialog.value = BackupDialog.ExportWarning
    }

    fun dismissDialog() {
        dialog.value = null
    }

    fun messageShown() {
        message.value = null
    }

    fun export(uri: Uri) = runBackupTask {
        val count = backupManager.export(uri)
        message.value = SettingsMessage.Exported(count)
    }

    fun read(uri: Uri) = runBackupTask {
        val data = backupManager.read(uri)
        dialog.value = BackupDialog.ConfirmRestore(data, repository.allSubscriptions().size)
    }

    fun restore(data: BackupData) = runBackupTask {
        dialog.value = null
        backupManager.restore(data)
        message.value = SettingsMessage.Restored(data.subscriptions.size)
    }

    private fun runBackupTask(block: suspend () -> Unit) {
        viewModelScope.launch {
            busy.value = true
            try {
                block()
            } catch (e: BackupException) {
                dialog.value = BackupDialog.Failed(e.error)
            } catch (e: IOException) {
                dialog.value = BackupDialog.Failed(null)
            } catch (e: SecurityException) {
                dialog.value = BackupDialog.Failed(null)
            } catch (e: android.database.SQLException) {
                // The restore transaction was rolled back; the previous data is unchanged.
                dialog.value = BackupDialog.Failed(null)
            } finally {
                busy.value = false
            }
        }
    }
}
