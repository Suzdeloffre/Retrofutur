package com.example.retrofutur.lifequest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DayLogicTest {
    private val past = LqEvent("Passé", 10, 20)
    private val current = LqEvent("En cours", 30, 70)
    private val next = LqEvent("Suivant", 80, 90)
    private val later = LqEvent("Plus tard", 100, 110)
    private val allDay = LqEvent("Journée", 0, 1, allDay = true)
    private val events = listOf(allDay, past, current, later, next)

    @Test fun A24_nextEventIsTheFirstNotStarted() {
        assertEquals(next, DayLogic.nextEvent(events, 50))
        assertEquals(later, DayLogic.nextEvent(events, 80))
        assertNull(DayLogic.nextEvent(events, 100))
    }

    @Test fun A24_phases() {
        assertEquals(
            listOf(DayLogic.Phase.LATER, DayLogic.Phase.PAST, DayLogic.Phase.NOW, DayLogic.Phase.LATER, DayLogic.Phase.NEXT),
            events.map { DayLogic.phase(it, events, 50) }
        )
    }
}
