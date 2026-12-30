package com.example.retrofutur.lifequest

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate

class LqResponse(val code: Int, val body: String)

/** Minimal HTTP, injectable in tests. Network failures are thrown as [IOException]. */
interface LqHttp {
    fun get(url: String, token: String): LqResponse
    fun post(url: String, token: String, body: String): LqResponse
}

object UrlLqHttp : LqHttp {
    private const val TIMEOUT_MS = 8_000

    override fun get(url: String, token: String) = call(url, token, null)
    override fun post(url: String, token: String, body: String) = call(url, token, body)

    private fun call(url: String, token: String, body: String?): LqResponse {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            // A redirect would send the token to another address.
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")
            if (body != null) {
                val bytes = body.toByteArray()
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
            }
            val code = connection.responseCode
            val text = if (code in 200..299) connection.inputStream.bufferedReader().use { it.readText() } else ""
            return LqResponse(code, text)
        } finally {
            connection.disconnect()
        }
    }
}

/** 401 or 403: the token is wrong or revoked. Never hidden behind the cache. */
class LqDeniedException : IOException("Jeton refusé : il est faux ou révoqué. Créez-en un autre dans LifeQuest.")

/** Any other answer than a success. */
class LqStatusException(val code: Int) : IOException("HTTP $code")

/** What was read. A null list is unknown (no answer and no cache). */
data class LqDay(
    val events: List<LqEvent>? = null,
    val tasks: List<LqTask>? = null,
    val offline: Boolean = false,
    val tasksFromCache: Boolean = false
)

/** Last answers kept on the phone, as received (raw JSON): the day per date, the tasks once. */
class LifeQuestCache(private val dir: File) {
    constructor(context: Context) : this(File(context.applicationContext.filesDir, "lifequest"))

    private fun dayName(date: LocalDate) = "day-$date.json"

    /** Changes at each [clear]: a read started before must not write its answer back. */
    val generation: Int get() = synchronized(LOCK) { clears }

    fun loadDay(date: LocalDate): String? = read(dayName(date))
    fun loadTodayTasks(): String? = read(TODAY)
    fun loadOpenTasks(): String? = read(OPEN)

    fun saveDay(date: LocalDate, json: String, since: Int): Unit = synchronized(LOCK) {
        if (since != clears) return@synchronized
        // Only the latest day is useful: drop older ones.
        dir.listFiles { f -> f.name.startsWith("day-") && f.name != dayName(date) }?.forEach { it.delete() }
        write(dayName(date), json)
    }

    /** [open] null: the completing list was not read, so none is kept. */
    fun saveTasks(today: String, open: String?, since: Int): Unit = synchronized(LOCK) {
        if (since != clears) return@synchronized
        write(TODAY, today)
        if (open != null) write(OPEN, open) else File(dir, OPEN).delete()
    }

    /** A ticked task must not come back from the cache. */
    fun removeTask(id: String): Unit = synchronized(LOCK) {
        for (name in listOf(TODAY, OPEN)) {
            runCatching {
                val root = JSONObject(read(name) ?: return@runCatching)
                val items = root.getJSONArray("items")
                for (i in items.length() - 1 downTo 0) {
                    if (items.getJSONObject(i).optString("id") == id) items.remove(i)
                }
                write(name, root.toString())
            }
        }
    }

    fun clear() = synchronized(LOCK) {
        clears++
        dir.listFiles()?.forEach { it.delete() }
        Unit
    }

    private fun read(name: String): String? =
        synchronized(LOCK) { runCatching { File(dir, name).takeIf { it.isFile }?.readText() }.getOrNull() }

    // A full disk must not lose the answer just read.
    private fun write(name: String, text: String) {
        runCatching {
            dir.mkdirs()
            File(dir, name).writeText(text)
        }
    }

    private companion object {
        // Shared by the ViewModel and the worker, which have their own instances.
        val LOCK = Any()
        var clears = 0
        const val TODAY = "tasks-today.json"
        const val OPEN = "tasks-open.json"
    }
}

/** Reads the day and the tasks from LifeQuest, and ticks tasks. Blocking calls: not for the main thread. */
class LifeQuestClient(private val http: LqHttp = UrlLqHttp, private val cache: LifeQuestCache) {

    /** @throws LqDeniedException when the token is refused. */
    suspend fun read(settings: LifeQuestSettings, date: LocalDate): LqDay {
        if (!settings.configured) return LqDay()
        val since = cache.generation
        return coroutineScope {
            val day = async { readEvents(settings, date, since) }
            val tasks = async { readTasks(settings, since) }
            val (events, eventsCached) = day.await()
            val (list, tasksCached) = tasks.await()
            LqDay(events, list, offline = eventsCached || tasksCached, tasksFromCache = tasksCached)
        }
    }

    /** What the last answers said, without any request. */
    fun cached(date: LocalDate): LqDay = LqDay(
        events = cache.loadDay(date)?.let(::parseEvents),
        tasks = cachedTasks(),
        offline = true,
        tasksFromCache = true
    )

    fun clearCache() = cache.clear()

    /** @throws IOException when the task was not ticked ([LqDeniedException], [LqStatusException] or network). */
    fun complete(settings: LifeQuestSettings, id: String) {
        val segment = URLEncoder.encode(id, "UTF-8").replace("+", "%20")
        check(http.post("${base(settings)}/api/v1/tasks/$segment/complete", settings.token, "{}"))
        cache.removeTask(id)
    }

    /** Checks a server and a token before keeping them: null when they work, else a French message. */
    fun checkSession(server: String, token: String): String? {
        val response = try {
            http.get("$server/api/v1/session", token)
        } catch (e: Exception) {
            return "Serveur injoignable : Tailscale est-il actif sur le téléphone et le PC allumé ?"
        }
        return when {
            response.code == 401 || response.code == 403 -> LqDeniedException().message
            response.code == 429 -> "Trop de tentatives : réessayez dans une minute."
            response.code !in 200..299 -> "Le serveur a répondu une erreur (${response.code})."
            runCatching { JSONObject(response.body).optString("access") }.getOrNull() != "device" ->
                "Ce serveur n’a pas reconnu un jeton d’appareil."
            else -> null
        }
    }

    private fun base(settings: LifeQuestSettings) = settings.server.trim().trimEnd('/')

    private fun check(response: LqResponse): String = when (response.code) {
        in 200..299 -> response.body
        401, 403 -> throw LqDeniedException()
        else -> throw LqStatusException(response.code)
    }

    /** Null when the server could not answer; a refused token is thrown. */
    private fun fetch(settings: LifeQuestSettings, path: String): String? = try {
        check(http.get(base(settings) + path, settings.token))
    } catch (e: LqDeniedException) {
        throw e
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    /** Events and whether they come from the cache (or are unknown). */
    private fun readEvents(settings: LifeQuestSettings, date: LocalDate, since: Int): Pair<List<LqEvent>?, Boolean> {
        val raw = fetch(settings, "/api/v1/day/$date")
        val fresh = raw?.let(::parseEvents)
        if (fresh != null) {
            cache.saveDay(date, raw, since)
            return fresh to false
        }
        return cache.loadDay(date)?.let(::parseEvents) to true
    }

    private fun readTasks(settings: LifeQuestSettings, since: Int): Pair<List<LqTask>?, Boolean> {
        val raw = fetch(settings, "/api/v1/tasks/today")
        val today = raw?.let(::parseTasks) ?: return cachedTasks() to true
        var openRaw: String? = null
        var open: List<LqTask>? = null
        if (today.size < LifeQuestUiState.MAX_TASKS) {
            openRaw = fetch(settings, "/api/v1/tasks?state=open&visible=true&sort=score&limit=10")
            open = openRaw?.let(::parseTasks)
        }
        cache.saveTasks(raw, openRaw.takeIf { open != null }, since)
        return merge(today, open.orEmpty()) to false
    }

    private fun cachedTasks(): List<LqTask>? {
        val today = cache.loadTodayTasks()?.let(::parseTasks) ?: return null
        return merge(today, cache.loadOpenTasks()?.let(::parseTasks).orEmpty())
    }

    private fun merge(today: List<LqTask>, open: List<LqTask>) =
        (today + open).distinctBy { it.id }.take(LifeQuestUiState.MAX_TASKS)

    /** Null when the answer is unusable, or when the planning service was down (not an empty agenda). */
    private fun parseEvents(raw: String): List<LqEvent>? = runCatching {
        val root = JSONObject(raw)
        val unavailable = root.optJSONArray("unavailable")
        if (unavailable != null && (0 until unavailable.length()).any { unavailable.optString(it) == "planning" }) return null
        val events = root.getJSONObject("agenda").getJSONArray("events")
        (0 until events.length()).map { i ->
            val e = events.getJSONObject(i)
            LqEvent(
                title = e.text("title").orEmpty(),
                begin = Instant.parse(e.getString("startsAt")).toEpochMilli(),
                end = Instant.parse(e.getString("endsAt")).toEpochMilli(),
                allDay = e.optBoolean("allDay"),
                location = e.text("location")
            )
        }.sortedWith(compareByDescending<LqEvent> { it.allDay }.thenBy { it.begin })
    }.getOrNull()

    private fun parseTasks(raw: String): List<LqTask>? = runCatching {
        val items = JSONObject(raw).getJSONArray("items")
        (0 until items.length()).map { items.getJSONObject(it) }
            .filter { !it.optBoolean("isCompleted") }
            .mapNotNull { t ->
                val id = t.text("id") ?: return@mapNotNull null
                LqTask(id, t.text("title").orEmpty(), t.text("priority") ?: "OTHER", t.text("drivingDueDate") ?: t.text("dueDate"))
            }
    }.getOrNull()

    /** org.json turns a JSON null into the string "null": treat it, and blanks, as absent. */
    private fun JSONObject.text(name: String): String? =
        if (isNull(name)) null else optString(name).takeIf { it.isNotBlank() }
}
