package com.example.retrofutur.todo

import android.app.Application
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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

    /**
     * Reloads when ToDoToday changes its tasks (added / edited / ticked inside the app):
     * ToDoToday notifies its provider URI on every change of its tasks table.
     * Debounced, so a burst of notifications triggers a single reload.
     */
    private var reloadJob: Job? = null
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            reloadJob?.cancel()
            reloadJob = viewModelScope.launch {
                delay(300)
                load()
            }
        }
    }

    init {
        // Registering an observer on a provider that is not installed is harmless
        app.contentResolver.registerContentObserver(Uri.parse(TodoTaskContract.CONTENT_URI), true, observer)
        load()
    }

    override fun onCleared() {
        getApplication<Application>().contentResolver.unregisterContentObserver(observer)
        super.onCleared()
    }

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
