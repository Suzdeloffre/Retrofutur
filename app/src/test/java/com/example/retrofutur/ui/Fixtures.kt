package com.example.retrofutur.ui

import com.example.retrofutur.lifequest.LifeQuestUiState
import com.example.retrofutur.lifequest.LqEvent
import com.example.retrofutur.lifequest.LqTask
import com.example.retrofutur.notifications.AlertItem
import com.example.retrofutur.wake.DayWindow
import java.time.ZoneId
import java.time.ZonedDateTime

/** Data of the mockup, shared by the screen tests and the captures. */
object Fixtures {
    private val zone: ZoneId = ZoneId.of("Europe/Paris")

    fun at(hour: Int, minute: Int = 0): ZonedDateTime = ZonedDateTime.of(2026, 12, 30, hour, minute, 0, 0, zone)

    private fun millis(hour: Int, minute: Int = 0) = at(hour, minute).toInstant().toEpochMilli()

    fun alert(key: String, name: String, text: String, app: String = "WhatsApp", hour: Int = 14, minute: Int = 20) =
        AlertItem(key, "com.whatsapp", app, name, text, millis(hour, minute))

    const val LONG_TEXT = "Coucou ! On se retrouve toujours à 19 h devant la salle ? J’apporte les chaussures " +
        "que tu m’as prêtées, et si tu veux on mange un bout après."

    val messages = listOf(
        alert("1", "Inès", LONG_TEXT),
        alert(
            "2", "Marc", "J’ai relu ta partie, c’est clair. Il manque juste la conclusion, mais rien d’urgent : demain ça ira.",
            app = "Discord", hour = 13, minute = 55
        )
    )

    val manyMessages = (1..30).map { alert("m$it", "Personne $it", "Message numéro $it, assez long pour passer à la ligne.") }

    val events = listOf(
        LqEvent("Atelier", millis(9), millis(11)),
        LqEvent("Déjeuner Inès", millis(12, 30), millis(13, 30)),
        LqEvent("Bibliothèque", millis(15, 30), millis(17)),
        LqEvent("Cours de tango", millis(19), millis(20, 30))
    )

    val tasks = listOf("Rendre le dossier", "Appeler la banque", "Relire le rapport", "Lancer la lessive", "Acheter du fil")
        .mapIndexed { index, title -> LqTask("t$index", title) }

    val day = LifeQuestUiState(configured = true, events = events, tasks = tasks)

    val home = HomeState(
        now = at(14, 32), alarm = "réveil 7:00", window = DayWindow(at(7).toLocalDateTime(), at(23).toLocalDateTime()), status = "62 %", alerts = messages, day = day
    )
}
