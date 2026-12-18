package io.github.jahau.pocketrenewals.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jahau.pocketrenewals.core.model.Category
import io.github.jahau.pocketrenewals.core.model.Limits
import io.github.jahau.pocketrenewals.data.SettingsStore
import io.github.jahau.pocketrenewals.data.SubscriptionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class EditUiState(
    val form: EditForm? = null,
    val categories: List<Category> = emptyList(),
    val errors: Set<FormError> = emptySet(),
    /** Errors are shown only after the first save attempt. */
    val showErrors: Boolean = false,
    val notFound: Boolean = false,
    val finished: Boolean = false,
) {
    val isNew: Boolean get() = form?.id == 0L
}

class EditViewModel(
    private val id: Long,
    private val repository: SubscriptionRepository,
    private val settings: SettingsStore,
    today: () -> LocalDate,
) : ViewModel() {
    private val mutableState = MutableStateFlow(EditUiState())
    val state: StateFlow<EditUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val form = if (id == 0L) {
                EditForm(firstRenewal = today(), currency = settings.settings.value.defaultCurrency.code)
            } else {
                repository.get(id)?.let(EditForm::from)
            }
            mutableState.update { it.copy(form = form, notFound = form == null) }
        }
        viewModelScope.launch {
            repository.categories.collect { categories -> mutableState.update { it.copy(categories = categories) } }
        }
    }

    fun update(transform: (EditForm) -> EditForm) {
        mutableState.update { state ->
            val form = state.form?.let(transform) ?: return@update state
            state.copy(form = form, errors = errorsOf(form))
        }
    }

    fun save() {
        val form = state.value.form ?: return
        when (val result = form.toSubscription()) {
            is EditForm.Result.Invalid -> mutableState.update { it.copy(errors = result.errors, showErrors = true) }
            is EditForm.Result.Valid -> viewModelScope.launch {
                repository.save(result.subscription)
                settings.setDefaultCurrency(result.subscription.price.currency)
                mutableState.update { it.copy(finished = true) }
            }
        }
    }

    fun delete() {
        val form = state.value.form ?: return
        if (form.id == 0L) return
        viewModelScope.launch {
            repository.delete(form.id)
            mutableState.update { it.copy(finished = true) }
        }
    }

    fun createCategory(name: String) {
        val trimmed = name.trim().take(Limits.CATEGORY_NAME_MAX)
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val existing = state.value.categories.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
            val categoryId = existing?.id ?: repository.saveCategory(Category(name = trimmed))
            update { it.copy(categoryId = categoryId) }
        }
    }

    private fun errorsOf(form: EditForm): Set<FormError> =
        (form.toSubscription() as? EditForm.Result.Invalid)?.errors ?: emptySet()
}
