package com.example.retrofutur.agenda

import android.app.Application
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.retrofutur.todo.TodoTaskContract
import com.example.retrofutur.todo.TodoWidgetRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Raw data of the panel. Grouping (AgendaFormatter.group) is done by the panel with the current
 * time, every minute, so countdowns and past events update without reloading the calendar.
 */
data class AgendaUiState(
    val hasPermission: Boolean = false,
    val isLoading: Boolean = false,
    val events: List<AgendaEvent> = emptyList(),
    /** ToDoToday deadlines (empty if ToDoToday is not installed or unreadable) */
    val deadlines: List<TodoDeadline> = emptyList(),
    val error: String? = null
)

class AgendaViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(AgendaUiState())
    val state: StateFlow<AgendaUiState> = _state.asStateFlow()

    /** Reloads as soon as an event is added / changed in the calendar app, or a task in ToDoToday. */
    private var reloadJob: Job? = null
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            // debounced: a sync or a burst of task changes triggers a single reload
            reloadJob?.cancel()
            reloadJob = viewModelScope.launch {
                delay(300)
                load()
            }
        }
    }
    private var observing = false

    init { load() }

    fun load() = viewModelScope.launch {
        val ctx = getApplication<Application>()
        if (!CalendarEventsRepository.hasPermission(ctx)) {
            _state.value = AgendaUiState(hasPermission = false)
            return@launch
        }
        startObserving()
        _state.value = _state.value.copy(hasPermission = true, isLoading = true, error = null)
        val deadlines = async { TodoWidgetRepository.loadDeadlines(ctx).getOrDefault(emptyList()) }
        CalendarEventsRepository.loadUpcoming(ctx)
            .onSuccess { events ->
                _state.value = AgendaUiState(hasPermission = true, events = events, deadlines = deadlines.await())
            }
            .onFailure { e ->
                _state.value = AgendaUiState(hasPermission = true, error = e.message ?: "Lecture de l'agenda impossible")
            }
    }

    private fun startObserving() {
        if (observing) return
        getApplication<Application>().contentResolver
            .registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        getApplication<Application>().contentResolver
            .registerContentObserver(Uri.parse(TodoTaskContract.CONTENT_URI), true, observer)
        observing = true
    }

    override fun onCleared() {
        if (observing) getApplication<Application>().contentResolver.unregisterContentObserver(observer)
        super.onCleared()
    }
}
