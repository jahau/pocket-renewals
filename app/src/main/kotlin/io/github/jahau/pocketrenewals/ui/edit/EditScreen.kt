package io.github.jahau.pocketrenewals.ui.edit

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.jahau.pocketrenewals.R
import io.github.jahau.pocketrenewals.core.model.Category
import io.github.jahau.pocketrenewals.core.model.Limits
import io.github.jahau.pocketrenewals.core.model.RecordKind
import io.github.jahau.pocketrenewals.core.recurrence.IntervalUnit
import io.github.jahau.pocketrenewals.reminders.Notifications
import io.github.jahau.pocketrenewals.ui.common.DateField
import io.github.jahau.pocketrenewals.ui.common.DropdownField
import io.github.jahau.pocketrenewals.ui.kindLabel
import io.github.jahau.pocketrenewals.ui.unitLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(
    state: EditUiState,
    onChange: ((EditForm) -> EditForm) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onCreateCategory: (String) -> Unit,
    onBack: () -> Unit,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (state.isNew) R.string.title_new_subscription else R.string.title_edit_subscription)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (state.form != null && !state.isNew) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                    TextButton(onClick = onSave, enabled = state.form != null, modifier = Modifier.testTag("save")) {
                        Text(stringResource(R.string.action_save))
                    }
                },
            )
        },
    ) { padding ->
        val form = state.form
        when {
            state.notFound -> Text(stringResource(R.string.error_not_found), Modifier.padding(padding).padding(16.dp))
            form != null -> EditFormContent(
                form = form,
                categories = state.categories,
                errors = if (state.showErrors) state.errors else emptySet(),
                onChange = onChange,
                onCreateCategory = onCreateCategory,
                onSave = onSave,
                modifier = Modifier.padding(padding),
            )
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_title)) },
            text = { Text(stringResource(R.string.delete_text, state.form?.name.orEmpty())) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditFormContent(
    form: EditForm,
    categories: List<Category>,
    errors: Set<FormError>,
    onChange: ((EditForm) -> EditForm) -> Unit,
    onCreateCategory: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var permissionDenied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionDenied = !granted
    }
    var newCategoryDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = form.name,
            onValueChange = { value -> onChange { it.copy(name = value.take(Limits.NAME_MAX + 1)) } },
            label = { Text(stringResource(R.string.field_name)) },
            singleLine = true,
            isError = FormError.NAME_EMPTY in errors || FormError.NAME_TOO_LONG in errors,
            supportingText = errorText(errors, FormError.NAME_EMPTY, FormError.NAME_TOO_LONG),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().testTag("field_name"),
        )

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            RecordKind.entries.forEachIndexed { index, kind ->
                SegmentedButton(
                    selected = form.kind == kind,
                    onClick = { onChange { it.copy(kind = kind) } },
                    shape = SegmentedButtonDefaults.itemShape(index, RecordKind.entries.size),
                ) { Text(kindLabel(kind)) }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = form.amount,
                onValueChange = { value -> onChange { it.copy(amount = value.take(24)) } },
                label = { Text(stringResource(R.string.field_amount)) },
                singleLine = true,
                isError = errors.any { it.name.startsWith("AMOUNT") },
                supportingText = errorText(
                    errors,
                    FormError.AMOUNT_EMPTY, FormError.AMOUNT_INVALID, FormError.AMOUNT_TOO_MANY_DECIMALS, FormError.AMOUNT_TOO_LARGE,
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("field_amount"),
            )
            OutlinedTextField(
                value = form.currency,
                onValueChange = { value -> onChange { it.copy(currency = value.uppercase().filter(Char::isLetter).take(3)) } },
                label = { Text(stringResource(R.string.field_currency)) },
                singleLine = true,
                isError = FormError.CURRENCY_INVALID in errors,
                supportingText = errorText(errors, FormError.CURRENCY_INVALID),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.width(112.dp).testTag("field_currency"),
            )
        }

        Text(stringResource(R.string.field_interval), style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val labels = listOf(R.string.interval_monthly, R.string.interval_yearly, R.string.interval_custom)
            IntervalChoice.entries.forEachIndexed { index, choice ->
                SegmentedButton(
                    selected = form.intervalChoice == choice,
                    onClick = { onChange { it.copy(intervalChoice = choice) } },
                    shape = SegmentedButtonDefaults.itemShape(index, IntervalChoice.entries.size),
                ) { Text(stringResource(labels[index])) }
            }
        }
        if (form.intervalChoice == IntervalChoice.CUSTOM) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                OutlinedTextField(
                    value = form.customCount,
                    onValueChange = { value -> onChange { it.copy(customCount = value.filter(Char::isDigit).take(4)) } },
                    label = { Text(stringResource(R.string.field_every)) },
                    singleLine = true,
                    isError = FormError.INTERVAL_INVALID in errors,
                    supportingText = errorText(errors, FormError.INTERVAL_INVALID),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(112.dp),
                )
                DropdownField(
                    label = stringResource(R.string.field_unit),
                    value = unitLabel(form.customUnit),
                    options = IntervalUnit.entries.map { unit -> unitLabel(unit) to { onChange { it.copy(customUnit = unit) } } },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        DateField(
            label = stringResource(R.string.field_first_renewal),
            date = form.firstRenewal,
            onDateChange = { date -> onChange { it.copy(firstRenewal = date) } },
            isError = FormError.DATE_OUT_OF_RANGE in errors,
            supportingText = stringResource(R.string.field_first_renewal_help),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            DateField(
                label = stringResource(R.string.field_end_date),
                date = form.endDate,
                placeholder = stringResource(R.string.no_end_date),
                onDateChange = { date -> onChange { it.copy(endDate = date) } },
                isError = FormError.END_BEFORE_FIRST in errors,
                supportingText = if (FormError.END_BEFORE_FIRST in errors) {
                    stringResource(R.string.error_end_before_first)
                } else {
                    stringResource(R.string.field_end_date_help)
                },
                modifier = Modifier.weight(1f),
            )
            if (form.endDate != null) {
                TextButton(onClick = { onChange { it.copy(endDate = null) } }) { Text(stringResource(R.string.action_clear)) }
            }
        }

        val noCategory = stringResource(R.string.no_category)
        val newCategory = stringResource(R.string.action_new_category)
        DropdownField(
            label = stringResource(R.string.field_category),
            value = categories.firstOrNull { it.id == form.categoryId }?.name ?: noCategory,
            options = listOf<Pair<String, () -> Unit>>(noCategory to { onChange { it.copy(categoryId = null) } }) +
                categories.map { c -> c.name to { onChange { it.copy(categoryId = c.id) } } } +
                listOf(newCategory to { newCategoryDialog = true }),
            modifier = Modifier.fillMaxWidth(),
        )

        LabelledSwitch(
            text = stringResource(R.string.field_reminder),
            checked = form.reminderEnabled,
            onCheckedChange = { enabled ->
                onChange { it.copy(reminderEnabled = enabled) }
                if (enabled && Notifications.needsRuntimePermission() && !Notifications.canPost(context)) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            tag = "switch_reminder",
        )
        if (form.reminderEnabled) {
            OutlinedTextField(
                value = form.reminderDays,
                onValueChange = { value -> onChange { it.copy(reminderDays = value.filter(Char::isDigit).take(2)) } },
                label = { Text(stringResource(R.string.field_reminder_days)) },
                singleLine = true,
                isError = FormError.REMINDER_INVALID in errors,
                supportingText = {
                    Text(
                        if (FormError.REMINDER_INVALID in errors) {
                            stringResource(R.string.error_reminder_days, Limits.REMINDER_DAYS_MAX)
                        } else {
                            stringResource(R.string.field_reminder_days_help)
                        },
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            if (permissionDenied || !Notifications.canPost(context)) {
                Text(
                    stringResource(R.string.notifications_blocked),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        OutlinedTextField(
            value = form.notes,
            onValueChange = { value -> onChange { it.copy(notes = value.take(Limits.NOTES_MAX + 1)) } },
            label = { Text(stringResource(R.string.field_notes)) },
            isError = FormError.NOTES_TOO_LONG in errors,
            supportingText = errorText(errors, FormError.NOTES_TOO_LONG),
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )

        LabelledSwitch(
            text = stringResource(R.string.field_active),
            checked = form.active,
            onCheckedChange = { active -> onChange { it.copy(active = active) } },
            supporting = stringResource(R.string.field_active_help),
            tag = "switch_active",
        )

        Button(onClick = onSave, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text(stringResource(R.string.action_save))
        }
    }

    if (newCategoryDialog) {
        TextInputDialog(
            title = stringResource(R.string.action_new_category),
            label = stringResource(R.string.field_category_name),
            initial = "",
            onConfirm = { name -> newCategoryDialog = false; onCreateCategory(name) },
            onDismiss = { newCategoryDialog = false },
        )
    }
}

@Composable
fun LabelledSwitch(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    supporting: String? = null,
    tag: String? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            if (supporting != null) {
                Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (tag != null) Modifier.testTag(tag) else Modifier,
        )
    }
}

@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(Limits.CATEGORY_NAME_MAX) },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.testTag("dialog_text"),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun errorText(errors: Set<FormError>, vararg candidates: FormError): (@Composable () -> Unit)? {
    val error = candidates.firstOrNull { it in errors } ?: return null
    val text = when (error) {
        FormError.NAME_EMPTY -> stringResource(R.string.error_name_empty)
        FormError.NAME_TOO_LONG -> stringResource(R.string.error_too_long, Limits.NAME_MAX)
        FormError.AMOUNT_EMPTY -> stringResource(R.string.error_amount_empty)
        FormError.AMOUNT_INVALID -> stringResource(R.string.error_amount_invalid)
        FormError.AMOUNT_TOO_MANY_DECIMALS -> stringResource(R.string.error_amount_decimals)
        FormError.AMOUNT_TOO_LARGE -> stringResource(R.string.error_amount_too_large)
        FormError.CURRENCY_INVALID -> stringResource(R.string.error_currency)
        FormError.INTERVAL_INVALID -> stringResource(R.string.error_interval)
        FormError.NOTES_TOO_LONG -> stringResource(R.string.error_too_long, Limits.NOTES_MAX)
        FormError.DATE_OUT_OF_RANGE, FormError.END_BEFORE_FIRST, FormError.REMINDER_INVALID -> ""
    }
    return { Text(text) }
}
