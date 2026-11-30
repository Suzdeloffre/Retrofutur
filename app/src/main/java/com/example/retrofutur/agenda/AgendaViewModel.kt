package com.example.retrofutur.agenda

import android.app.Application
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

data class AgendaUiState(
    val hasPermission: Boolean = false,
    val isLoading: Boolean = false,
    val days: List<AgendaDay> = emptyList(),
    val error: String? = null
)

class AgendaViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(AgendaUiState())
    val state: StateFlow<AgendaUiState> = _state.asStateFlow()

    /** Reloads as soon as an event is added / changed in the calendar app. */
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { load() }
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
        CalendarEventsRepository.loadUpcoming(ctx)
            .onSuccess { events ->
                _state.value = AgendaUiState(
                    hasPermission = true,
                    days = AgendaFormatter.group(events, Instant.now(), ZoneId.systemDefault())
                )
            }
            .onFailure { e ->
                _state.value = AgendaUiState(hasPermission = true, error = e.message ?: "Lecture de l'agenda impossible")
            }
    }

    private fun startObserving() {
        if (observing) return
        getApplication<Application>().contentResolver
            .registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        observing = true
    }

    override fun onCleared() {
        if (observing) getApplication<Application>().contentResolver.unregisterContentObserver(observer)
        super.onCleared()
    }
}
