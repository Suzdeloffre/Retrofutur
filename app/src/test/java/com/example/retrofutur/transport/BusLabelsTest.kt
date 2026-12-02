package com.example.retrofutur.transport

import org.junit.Assert.assertEquals
import org.junit.Test

/** A-06 (R-10): bus destination shortening. */
class BusLabelsTest {
    @Test
    fun ginkoRouteAfterParIsDropped() {
        assertEquals("Pôle Temis", BusLabels.destination("Pôle Temis par Gare Viotte et Campus"))
    }

    @Test
    fun plainDestinationIsKept() {
        assertEquals("Valdoie", BusLabels.destination("Valdoie"))
        assertEquals("Parc des Expos", BusLabels.destination("  Parc des Expos "))
    }

    @Test
    fun emptyHeadsignGivesEmpty() {
        assertEquals("", BusLabels.destination(""))
    }
}
