package com.example.retrofutur.transport

/** Text shown on the bus / tram rows of the TRANSPORT page. */
object BusLabels {
    /**
     * Direction = destination only: Ginko adds the route
     * ("Pôle Temis par Gare Viotte et Campus" -> "Pôle Temis").
     */
    fun destination(headsign: String): String = headsign.substringBefore(" par ").trim()
}
