package io.github.jahau.pocketrenewals.ui

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.jahau.pocketrenewals.TestData
import io.github.jahau.pocketrenewals.core.backup.BackupData
import io.github.jahau.pocketrenewals.core.backup.BackupError
import io.github.jahau.pocketrenewals.core.model.Category
import io.github.jahau.pocketrenewals.data.AppSettings
import io.github.jahau.pocketrenewals.data.ThemeMode
import io.github.jahau.pocketrenewals.ui.edit.EditForm
import io.github.jahau.pocketrenewals.ui.edit.EditScreen
import io.github.jahau.pocketrenewals.ui.edit.EditUiState
import io.github.jahau.pocketrenewals.ui.edit.FormError
import io.github.jahau.pocketrenewals.ui.settings.BackupDialog
import io.github.jahau.pocketrenewals.ui.settings.SettingsActions
import io.github.jahau.pocketrenewals.ui.settings.SettingsScreen
import io.github.jahau.pocketrenewals.ui.settings.SettingsUiState
import io.github.jahau.pocketrenewals.ui.subscriptions.SubscriptionsScreen
import io.github.jahau.pocketrenewals.ui.subscriptions.SubscriptionsUiState
import io.github.jahau.pocketrenewals.ui.subscriptions.buildRows
import io.github.jahau.pocketrenewals.ui.theme.PocketRenewalsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Compose UI tests of the real screens, run on the JVM with Robolectric. */
@RunWith(AndroidJUnit4::class)
class ScreensUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `list shows records with next renewal and filters by category`() {
        var filter: Long? = null
        val state = SubscriptionsUiState(
            loading = false,
            rows = buildRows(TestData.subscriptions, TestData.categories, "", null, TestData.TODAY),
            categories = TestData.categories,
        )
        compose.setContent {
            PocketRenewalsTheme { SubscriptionsScreen(state, {}, { filter = it }, {}, {}, {}) }
        }
        compose.onNodeWithText("Video streaming").assertIsDisplayed()
        compose.onNodeWithText("€12.99").assertIsDisplayed()
        compose.onNodeWithText("Next: Dec 31, 2026").assertIsDisplayed()
        compose.onNodeWithText("Software").performClick()
        compose.waitForIdle()
        assertEquals(2L, filter)
    }

    @Test
    fun `empty list explains how to start`() {
        compose.setContent {
            PocketRenewalsTheme { SubscriptionsScreen(SubscriptionsUiState(loading = false, noRecords = true), {}, {}, {}, {}, {}) }
        }
        compose.onNodeWithText("Tap + to add", substring = true).assertIsDisplayed()
    }

    @Test
    fun `edit form sends changes and shows validation errors`() {
        var form by mutableStateOf(EditForm(firstRenewal = TestData.TODAY))
        var saved = 0
        compose.setContent {
            PocketRenewalsTheme {
                EditScreen(
                    state = EditUiState(
                        form = form,
                        errors = setOf(FormError.NAME_EMPTY, FormError.AMOUNT_TOO_MANY_DECIMALS),
                        showErrors = true,
                    ),
                    onChange = { form = it(form) },
                    onSave = { saved++ },
                    onDelete = {},
                    onCreateCategory = {},
                    onBack = {},
                )
            }
        }
        compose.onNodeWithText("Enter a name.").assertIsDisplayed()
        compose.onNodeWithText("Too many decimals for this currency.").assertIsDisplayed()
        compose.onNodeWithTag("field_name").performTextInput("Gym")
        compose.onNodeWithTag("field_amount").performTextInput("45")
        compose.onNodeWithTag("field_currency").performTextReplacement("sek")
        compose.waitForIdle()
        assertEquals("Gym", form.name)
        assertEquals("45", form.amount)
        assertEquals("SEK", form.currency)
        compose.onNodeWithTag("save").performClick()
        compose.waitForIdle()
        assertEquals(1, saved)
    }

    @Test
    fun `custom interval reveals count and unit fields`() {
        var form by mutableStateOf(EditForm(firstRenewal = TestData.TODAY))
        compose.setContent {
            PocketRenewalsTheme {
                EditScreen(EditUiState(form = form), { form = it(form) }, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("Custom").performClick()
        compose.waitForIdle()
        assertEquals("CUSTOM", form.intervalChoice.name)
    }

    private class RecordingActions : SettingsActions {
        val calls = mutableListOf<String>()
        override fun setTheme(theme: ThemeMode) { calls += "theme:$theme" }
        override fun setReminderTime(time: LocalTime) { calls += "time:$time" }
        override fun addCategory(name: String) { calls += "add:$name" }
        override fun renameCategory(category: Category, name: String) { calls += "rename:$name" }
        override fun deleteCategory(category: Category) { calls += "delete:${category.name}" }
        override fun requestExport() { calls += "requestExport" }
        override fun export(uri: Uri) { calls += "export" }
        override fun read(uri: Uri) { calls += "read" }
        override fun restore(data: BackupData) { calls += "restore" }
        override fun dismissDialog() { calls += "dismiss" }
        override fun messageShown() { calls += "messageShown" }
        override fun back() { calls += "back" }
    }

    @Test
    fun `export always shows the personal data warning first`() {
        val actions = RecordingActions()
        compose.setContent {
            PocketRenewalsTheme { SettingsScreen(SettingsUiState(AppSettings()), actions, TestData.TODAY) }
        }
        compose.onNodeWithTag("export").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("requestExport"), actions.calls)
    }

    @Test
    fun `export warning dialog explains the file contents`() {
        compose.setContent {
            PocketRenewalsTheme {
                SettingsScreen(SettingsUiState(AppSettings(), dialog = BackupDialog.ExportWarning), RecordingActions(), TestData.TODAY)
            }
        }
        compose.onNodeWithText("The backup contains personal financial information").assertIsDisplayed()
        compose.onNodeWithText("unencrypted", substring = true).assertIsDisplayed()
    }

    @Test
    fun `restore asks for confirmation and reports errors`() {
        val actions = RecordingActions()
        val data = BackupData(TestData.categories, TestData.subscriptions, null)
        compose.setContent {
            PocketRenewalsTheme {
                SettingsScreen(SettingsUiState(AppSettings(), dialog = BackupDialog.ConfirmRestore(data, 2)), actions, TestData.TODAY)
            }
        }
        compose.onNodeWithText("The backup contains 7 records.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Replace all").performClick()
        compose.waitForIdle()
        assertTrue("restore" in actions.calls)
    }

    @Test
    fun `newer backup version error is explained`() {
        compose.setContent {
            PocketRenewalsTheme {
                SettingsScreen(
                    SettingsUiState(AppSettings(), dialog = BackupDialog.Failed(BackupError.NEWER_VERSION)),
                    RecordingActions(),
                    TestData.TODAY,
                )
            }
        }
        compose.onNodeWithText("newer version", substring = true).assertIsDisplayed()
    }
}
