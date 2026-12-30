package com.example.retrofutur.lifequest

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.retrofutur.lockscreen.LockWallpaper
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class LifeQuestViewModel internal constructor(
    app: Application,
    private val client: LifeQuestClient,
    private val io: CoroutineDispatcher,
    private val elapsed: () -> Long = SystemClock::elapsedRealtime,
    private val today: () -> LocalDate = LocalDate::now,
    private val applyWallpaper: (Context, LifeQuestSettings, List<LqEvent>?) -> Unit =
        { context, settings, events -> LockWallpaper.applyIfChanged(context, settings, events) }
) : AndroidViewModel(app) {

    constructor(app: Application) : this(app, LifeQuestClient(cache = LifeQuestCache(app)), Dispatchers.IO)

    private val store = LifeQuestSettingsStore(app)
    private val _state = MutableStateFlow(LifeQuestUiState())
    val state: StateFlow<LifeQuestUiState> = _state
    private val _settings = MutableStateFlow(store.load())
    val settings: StateFlow<LifeQuestSettings> = _settings

    // All of these are only touched on the main thread.
    private var reading: Job? = null
    private var readAgain = false
    private var readCount = 0L
    private var lastReadAt: Long? = null
    private var lastReadDate: LocalDate? = null
    private var connectionCount = 0

    /** Ticked tasks to hide: null while the POST runs, then the last read started before it succeeded. */
    private val hidden = mutableMapOf<String, Long?>()

    init {
        if (_settings.value.configured) {
            _state.value = LifeQuestUiState(configured = true)
            runCatching { RefreshWorker.schedule(app) }
            refresh(force = true)
        }
    }

    /** Reads the day again. Without [force], does nothing if the last read is less than 30 s old. */
    fun refresh(force: Boolean = false) {
        if (!_settings.value.configured) return
        if (reading?.isActive == true) {
            // The read going on may be older than what motivated this one.
            if (force) readAgain = true
            return
        }
        val last = lastReadAt
        if (!force && last != null && lastReadDate == today() && elapsed() - last < MIN_DELAY_MS) return
        reading = viewModelScope.launch {
            do {
                readAgain = false
                readOnce()
            } while (readAgain)
        }
    }

    private suspend fun readOnce() {
        val settings = _settings.value
        val date = today()
        val number = ++readCount
        lastReadAt = elapsed()
        lastReadDate = date
        if (_state.value.events == null && _state.value.tasks == null) {
            val cached = withContext(io) { client.cached(date) }
            _state.update { it.copy(events = cached.events, tasks = visible(cached.tasks, number, fromCache = true)) }
        }
        val day = try {
            withContext(io) { client.read(settings, date) }
        } catch (e: LqDeniedException) {
            _state.update { it.copy(offline = false, message = e.message) }
            return
        }
        val tasks = visible(day.tasks, number, day.tasksFromCache)
        // A fresh list read after the tick is the truth again.
        if (!day.tasksFromCache) hidden.values.removeAll { it != null && it < number }
        _state.update { it.copy(events = day.events, tasks = tasks, offline = day.offline) }
        if (!day.offline) {
            updateWallpaper(day.events)
            runCatching { RefreshWorker.planNextEvent(getApplication(), day.events, System.currentTimeMillis()) }
        }
    }

    /** Hides the ticked tasks that an old read, or an old cache, could bring back. */
    private fun visible(tasks: List<LqTask>?, readNumber: Long, fromCache: Boolean): List<LqTask>? = tasks?.filterNot { task ->
        val tickedAt = hidden[task.id]
        task.id in hidden && (tickedAt == null || readNumber <= tickedAt || fromCache)
    }

    private suspend fun updateWallpaper(events: List<LqEvent>?) {
        val settings = _settings.value
        withContext(io) { runCatching { applyWallpaper(getApplication(), settings, events) } }
    }

    /** Ticks a task in LifeQuest; it leaves the list at once and comes back with a message if the server refuses. */
    fun complete(task: LqTask) {
        val settings = _settings.value
        if (!settings.configured || (task.id in hidden && hidden[task.id] == null)) return
        val index = _state.value.tasks?.indexOfFirst { it.id == task.id } ?: -1
        val connection = connectionCount
        hidden[task.id] = null
        _state.update { state -> state.copy(tasks = state.tasks?.filterNot { it.id == task.id }) }
        viewModelScope.launch {
            val failure = withContext(io) { runCatching { client.complete(settings, task.id) }.exceptionOrNull() }
            if (connection != connectionCount) return@launch
            if (failure == null) {
                hidden[task.id] = readCount
                refresh(force = true)
                return@launch
            }
            hidden.remove(task.id)
            val message = when (failure) {
                is LqDeniedException -> failure.message
                is LqStatusException -> "Tâche non cochée : le serveur a répondu une erreur (${failure.code})."
                else -> "Tâche non cochée : serveur injoignable."
            }
            _state.update { state ->
                val tasks = state.tasks?.toMutableList()
                if (tasks != null && index >= 0 && tasks.none { it.id == task.id }) {
                    tasks.add(index.coerceAtMost(tasks.size), task)
                }
                state.copy(tasks = tasks?.take(LifeQuestUiState.MAX_TASKS), message = message)
            }
        }
    }

    /** The message was shown. */
    fun messageShown() {
        _state.update { it.copy(message = null) }
    }

    /** Checks the server and the token, then keeps them. [onResult]: null when it worked, else a French message. */
    fun connect(server: String, token: String, onResult: (String?) -> Unit) {
        val origin = Pairing.normalizeServer(server)
        val secret = token.trim()
        val invalid = when {
            origin == null -> "Adresse du serveur invalide."
            !Pairing.isAllowedServer(origin) -> "Adresse refusée : le serveur doit être en https."
            !Pairing.isDeviceToken(secret) -> "Ce jeton n’a pas la bonne forme (il commence par lqd_)."
            else -> null
        }
        if (origin == null || invalid != null) {
            onResult(invalid)
            return
        }
        viewModelScope.launch {
            val error = withContext(io) { client.checkSession(origin, secret) }
            if (error == null) {
                forgetData()
                withContext(io) { client.clearCache() }
                store.saveConnection(origin, secret)
                _settings.value = store.load()
                _state.value = LifeQuestUiState(configured = true)
                runCatching { RefreshWorker.schedule(getApplication()) }
                refresh(force = true)
            }
            onResult(error)
        }
    }

    fun disconnect() {
        forgetData()
        store.clearConnection()
        _settings.value = store.load()
        _state.value = LifeQuestUiState()
        runCatching { RefreshWorker.cancel(getApplication()) }
        // Not on the IO dispatcher: nothing must survive, even if the screen closes right after.
        client.clearCache()
    }

    /** Drops what belongs to the current connection, including the reads going on. */
    private fun forgetData() {
        connectionCount++
        reading?.cancel()
        reading = null
        readAgain = false
        lastReadAt = null
        hidden.clear()
    }

    fun setLockWallpaper(enabled: Boolean) {
        store.setLockWallpaper(enabled)
        applySettings()
    }

    fun setHideLockTitle(hidden: Boolean) {
        store.setHideLockTitle(hidden)
        applySettings()
    }

    private fun applySettings() {
        _settings.value = store.load()
        viewModelScope.launch { updateWallpaper(_state.value.events) }
    }

    private companion object {
        const val MIN_DELAY_MS = 30_000L
    }
}
