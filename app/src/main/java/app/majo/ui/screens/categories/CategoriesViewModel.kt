package app.majo.ui.screens.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.majo.domain.model.action.ActionColors
import app.majo.domain.model.action.Category
import app.majo.domain.repository.ActionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel экрана управления категориями (решение №33, шаг 10).
 *
 * Три операции: добавить, переименовать/покрасить, удалить. Удаление разрешено
 * только для пустой категории (№36): если репозиторий вернул `false`, экран
 * покажет диалог «удалить нельзя».
 *
 * @property repository Категории живут в [ActionRepository]: активность и её
 *   категория связаны именем, поэтому операции над ними делаются в одном месте.
 */
class CategoriesViewModel(
    private val repository: ActionRepository
) : ViewModel() {

    var state = MutableStateFlow(CategoriesState())
        private set

    init {
        viewModelScope.launch {
            repository.getCategories().collect { categories ->
                state.update { it.copy(categories = categories) }
            }
        }
    }

    /** Открыть диалог добавления. */
    fun onAddClick() = state.update {
        it.copy(
            showEditor = true,
            editingId = null,
            nameField = "",
            colorField = "Purple",
            error = null
        )
    }

    /** Открыть диалог редактирования с текущими значениями категории. */
    fun onEditClick(category: Category) = state.update {
        it.copy(
            showEditor = true,
            editingId = category.id,
            nameField = category.name,
            colorField = category.color,
            error = null
        )
    }

    fun onNameChange(value: String) = state.update { it.copy(nameField = value, error = null) }

    fun onColorChange(value: String) = state.update { it.copy(colorField = value) }

    fun onEditorDismiss() = state.update { it.copy(showEditor = false, error = null) }

    /** Сохранить: добавить новую или обновить текущую (с каскадным переименованием). */
    fun onSaveClick() {
        val s = state.value
        viewModelScope.launch {
            val ok = if (s.editingId == null) {
                repository.addCategory(s.nameField, s.colorField)
            } else {
                repository.updateCategory(s.editingId, s.nameField, s.colorField)
            }
            if (ok) {
                state.update { it.copy(showEditor = false, error = null) }
            } else {
                // Текст, как в AddActionViewModel: VM пишет по-русски, экран показывает.
                state.update { it.copy(error = "Название не может быть пустым или занято") }
            }
        }
    }

    /** Удалить: репозиторий сам проверяет, пустая ли категория (№36). */
    fun onDeleteClick(category: Category) {
        viewModelScope.launch {
            val ok = repository.deleteCategory(category.id)
            state.update { it.copy(deleteBlocked = !ok) }
        }
    }

    fun onDeleteBlockedDismiss() = state.update { it.copy(deleteBlocked = false) }
}

/**
 * Ручная фабрика для [CategoriesViewModel] — тот же приём, что
 * `ActionListViewModelFactory`: Hilt-фабрики здесь не используются.
 */
class CategoriesViewModelFactory(
    private val actionRepository: ActionRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CategoriesViewModel::class.java)) {
            return CategoriesViewModel(actionRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
