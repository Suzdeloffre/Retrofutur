package com.example.retrofutur.lifequest

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** STUB (contract): the public signatures are fixed, the bodies are to be written. */
class LifeQuestViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(LifeQuestUiState())
    val state: StateFlow<LifeQuestUiState> = _state
    private val _settings = MutableStateFlow(LifeQuestSettings())
    val settings: StateFlow<LifeQuestSettings> = _settings

    /** Reads the day again. Without [force], does nothing if the last read is less than 30 s old. */
    fun refresh(force: Boolean = false) {}
    /** Ticks a task in LifeQuest; it leaves the list at once and comes back with a message if the server refuses. */
    fun complete(task: LqTask) {}
    /** The message was shown. */
    fun messageShown() {}
    /** Checks the server and the token, then keeps them. [onResult]: null when it worked, else a French message. */
    fun connect(server: String, token: String, onResult: (String?) -> Unit) {}
    fun disconnect() {}
    fun setLockWallpaper(enabled: Boolean) {}
    fun setHideLockTitle(hidden: Boolean) {}
}
