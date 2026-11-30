package com.example.retrofutur.todo

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class TodoWidgetUiState(
    val isLoading: Boolean = true,
    val isAppInstalled: Boolean = true,
    val tasks: List<TodoTaskUi> = emptyList(),
    val error: String? = null,
)

class TodoWidgetViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(TodoWidgetUiState())
    val state: StateFlow<TodoWidgetUiState> = _state.asStateFlow()

    // Champ pour le dialog d'ajout
    private val _showAddDialog = MutableStateFlow(false)
    val showAddDialog: StateFlow<Boolean> = _showAddDialog.asStateFlow()

    init { load() }

    fun load() = viewModelScope.launch {
        val ctx = getApplication<Application>()
        if (!TodoWidgetRepository.isToDoTodayInstalled(ctx)) {
            _state.value = TodoWidgetUiState(isLoading = false, isAppInstalled = false)
            return@launch
        }
        _state.value = _state.value.copy(isLoading = true, error = null)
        TodoWidgetRepository.loadTasks(ctx)
            .onSuccess { tasks ->
                _state.value = TodoWidgetUiState(
                    isLoading = false,
                    tasks = tasks.take(5),     // ← top 5 du jour
                )
            }
            .onFailure { e ->
                _state.value = TodoWidgetUiState(
                    isLoading = false,
                    error = e.message ?: "Impossible de lire ToDoToday",
                )
            }
    }

    fun toggleTask(task: TodoTaskUi) = viewModelScope.launch {
        val ctx = getApplication<Application>()
        TodoWidgetRepository.toggleTask(ctx, task.id, task.isCompleted)
            .onSuccess { load() }   // rafraîchit la liste après toggle
    }

    fun addTask(title: String) = viewModelScope.launch {
        if (title.isBlank()) return@launch
        val ctx = getApplication<Application>()
        TodoWidgetRepository.addTask(ctx, title)
            .onSuccess {
                _showAddDialog.value = false
                load()
            }
    }

    fun openAddDialog()  { _showAddDialog.value = true }
    fun closeAddDialog() { _showAddDialog.value = false }
}
