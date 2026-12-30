package com.example.retrofutur.lifequest

import java.io.IOException
import java.time.LocalDate

/** Fictitious data and a fake server: no test talks to a real one. */
internal val DAY: LocalDate = LocalDate.of(2026, 12, 9)
internal const val TOKEN = "lqd_fictitious_token_0123456789"
internal val SETTINGS = LifeQuestSettings(server = "https://lq.example.test", token = TOKEN)

internal val DAY_JSON = """{"date":"2026-12-09","agenda":{"events":[
    {"title":"Cours d'anglais","location":"salle 12","startsAt":"2026-12-09T09:00:00.000Z","endsAt":"2026-12-09T11:00:00.000Z","allDay":false},
    {"title":"Anniversaire","location":"","startsAt":"2026-12-09T00:00:00.000Z","endsAt":"2026-12-10T00:00:00.000Z","allDay":true},
    {"title":"Sport","location":null,"startsAt":"2026-12-09T07:00:00.000Z","endsAt":"2026-12-09T08:00:00.000Z","allDay":false}]},
    "unavailable":[]}"""

internal fun tasksJson(vararg ids: String, done: Set<String> = emptySet()) = ids.joinToString(",", """{"items":[""", "]}") {
    """{"id":"$it","title":"Tâche $it","priority":"URGENT","dueDate":null,"drivingDueDate":"2026-12-09","isCompleted":${it in done}}"""
}

internal class FakeHttp : LqHttp {
    var dayBody = DAY_JSON
    var todayBody = tasksJson("t1", "t2")
    var openBody = tasksJson("t2", "t3")
    var offline = false
    var openFails = false
    var getCode = 200
    var postCode = 200
    var postOffline = false
    var onPost: () -> Unit = {}
    val gets = mutableListOf<String>()
    val posts = mutableListOf<Pair<String, String>>()

    override fun get(url: String, token: String): LqResponse {
        gets += url
        if (offline || (openFails && "state=open" in url)) throw IOException("offline")
        val body = when {
            "/day/" in url -> dayBody
            url.endsWith("/tasks/today") -> todayBody
            "/tasks?" in url -> openBody
            else -> """{"access":"device","label":"Téléphone d'essai"}"""
        }
        return LqResponse(getCode, if (getCode == 200) body else "")
    }

    override fun post(url: String, token: String, body: String): LqResponse {
        posts += url to body
        onPost()
        if (postOffline) throw IOException("offline")
        return LqResponse(postCode, "")
    }
}
