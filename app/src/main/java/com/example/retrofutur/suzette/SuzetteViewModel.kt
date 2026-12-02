package com.example.retrofutur.suzette

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Exposes the state of today's edition; the envelope is shown only while it is UNREAD. */
class SuzetteViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(SuzetteEditionState.ABSENT)
    val state: StateFlow<SuzetteEditionState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            SuzetteEditionRepository.observe(app).collect { _state.value = it }
        }
    }

    fun open(): Boolean = SuzetteEditionRepository.open(getApplication())
}
