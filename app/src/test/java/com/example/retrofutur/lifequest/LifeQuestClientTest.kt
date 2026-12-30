package com.example.retrofutur.lifequest

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetAddress
import java.net.ServerSocket
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LifeQuestClientTest {
    @get:Rule val tmp = TemporaryFolder()
    private val http = FakeHttp()
    private val cache by lazy { LifeQuestCache(tmp.newFolder("cache")) }
    private val client by lazy { LifeQuestClient(http, cache) }

    private fun read() = runBlocking { client.read(SETTINGS, DAY) }

    @Test fun A03_fiveTasksAtMostInServerOrderWithoutDuplicates() {
        http.todayBody = tasksJson("t4", "t1", "t9", done = setOf("t9"))
        http.openBody = tasksJson("t1", "t8", "t2", "t7", "t6", "t5")
        assertEquals(listOf("t4", "t1", "t8", "t2", "t7"), read().tasks!!.map { it.id })
        assertTrue(http.gets.any { it.endsWith("/api/v1/tasks?state=open&visible=true&sort=score&limit=10") })
        assertEquals("2026-12-09", read().tasks!![0].dueDate)
    }

    @Test fun A03_todayTasksAreKeptWhenTheCompletingCallFails() {
        read()
        http.openFails = true
        val day = read()
        assertEquals(listOf("t1", "t2"), day.tasks!!.map { it.id })
        assertEquals(false, day.offline)
    }

    @Test fun A04_completePostsAnEncodedIdAndForgetsItInTheCache() {
        read()
        client.complete(SETTINGS, "t1")
        assertEquals("https://lq.example.test/api/v1/tasks/t1/complete" to "{}", http.posts.single())
        assertEquals(listOf("t2", "t3"), client.cached(DAY).tasks!!.map { it.id })
        client.complete(SETTINGS, "a/b ?")
        assertEquals("https://lq.example.test/api/v1/tasks/a%2Fb%20%3F/complete", http.posts.last().first)
    }

    @Test fun A05_eventsOfTheDayAreConverted() {
        val events = read().events!!
        assertEquals(listOf("Anniversaire", "Sport", "Cours d'anglais"), events.map { it.title })
        assertNull(events[0].location)
        assertNull(events[1].location)
        assertEquals("salle 12", events[2].location)
        assertEquals(Instant.parse("2026-12-09T09:00:00Z").toEpochMilli(), events[2].begin)
        assertEquals(Instant.parse("2026-12-09T11:00:00Z").toEpochMilli(), events[2].end)
    }

    @Test fun A05_planningDownUsesTheCacheNotAnEmptyAgenda() {
        read()
        http.dayBody = """{"agenda":{"events":[]},"unavailable":["planning"]}"""
        val day = read()
        assertEquals(3, day.events!!.size)
        assertTrue(day.offline)
    }

    @Test fun A21_offlineUsesTheCacheButNotYesterdaysDay() {
        val fresh = read()
        http.offline = true
        val day = read()
        assertTrue(day.offline)
        assertEquals(fresh.events, day.events)
        assertEquals(fresh.tasks, day.tasks)
        val tomorrow = runBlocking { client.read(SETTINGS, DAY.plusDays(1)) }
        assertNull(tomorrow.events)
        assertEquals(fresh.tasks, tomorrow.tasks)
    }

    @Test fun A22_refusedTokenIsNotHiddenByTheCache() {
        read()
        for (code in listOf(401, 403)) {
            http.getCode = code
            val error = assertThrows(LqDeniedException::class.java) { read() }
            assertTrue(error.message!!.startsWith("Jeton refusé"))
        }
    }

    @Test fun A22_redirectsAreNotFollowedSoTheTokenStaysHome() {
        // A tiny local server: com.sun.net.httpserver is not on the Android test classpath.
        val server = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        val requests = CopyOnWriteArrayList<String>()
        val serving = thread {
            runCatching {
                while (true) server.accept().use { socket ->
                    val input = socket.getInputStream().bufferedReader()
                    val first = input.readLine().substringBeforeLast(' ')
                    var token = ""
                    var length = 0
                    while (true) {
                        val line = input.readLine()
                        if (line.isNullOrEmpty()) break
                        if (line.startsWith("Authorization:", true)) token = line.substringAfter(": ")
                        if (line.startsWith("Content-Length:", true)) length = line.substringAfter(": ").toInt()
                    }
                    repeat(length) { input.read() }
                    requests += "$first $token"
                    socket.getOutputStream().write(
                        "HTTP/1.1 302 Found\r\nLocation: /elsewhere\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()
                    )
                }
            }
        }
        try {
            val url = "http://127.0.0.1:${server.localPort}"
            assertEquals(302, UrlLqHttp.get("$url/a", TOKEN).code)
            assertEquals(302, UrlLqHttp.post("$url/b", TOKEN, "{}").code)
            assertEquals(listOf("GET /a Bearer $TOKEN", "POST /b Bearer $TOKEN"), requests.toList())
        } finally {
            server.close()
            serving.join(2_000)
        }
    }

    @Test fun A23_nothingIsAskedWhenNotConfigured() {
        runBlocking {
            client.read(LifeQuestSettings(), DAY)
            client.read(LifeQuestSettings(server = "https://lq.example.test"), DAY)
            client.read(LifeQuestSettings(token = TOKEN), DAY)
        }
        assertTrue(http.gets.isEmpty())
    }

    @Test fun A23_aReadStartedBeforeTheCacheWasClearedWritesNothing() {
        val since = cache.generation
        cache.clear()
        cache.saveDay(DAY, DAY_JSON, since)
        cache.saveTasks(tasksJson("t1"), null, since)
        assertNull(client.cached(DAY).events)
        assertNull(client.cached(DAY).tasks)
    }
}
