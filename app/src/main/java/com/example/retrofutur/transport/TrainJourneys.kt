package com.example.retrofutur.transport

import com.example.retrofutur.transport.TransportGtfsRepository.normalizeSearch

/** A train trip between the two stations, in the direction it actually runs. */
data class TrainJourney(
    val fromName: String,
    val departureTime: String,
    val toName: String,
    val arrivalTime: String,
    val sortKey: Int,
    /** GTFS trip id (matches the SNCF real-time feed) */
    val tripId: String = "",
    /** stop id of the departure station (real-time delays are given per stop) */
    val fromStopId: String = "",
)

object TrainJourneys {

    /**
     * Journeys between station A and station B (both directions) departing from [fromSeconds] on.
     * A train counts as soon as it STOPS at both stations — including trains that start or end
     * elsewhere (e.g. Lyon → Belfort via Besançon), which the old version missed.
     */
    fun between(
        feed: TransportFeedData,
        isStationA: (String) -> Boolean,
        isStationB: (String) -> Boolean,
        fromSeconds: Int,
        limit: Int = 6,
    ): List<TrainJourney> {
        val stopsA = feed.stops.filter { isStationA(it.name) }.map { it.id }
        val stopsB = feed.stops.filter { isStationB(it.name) }.map { it.id }
        val atA = stopsA.flatMap { feed.departuresByStopId[it].orEmpty() }.associateBy { it.tripId }
        val atB = stopsB.flatMap { feed.departuresByStopId[it].orEmpty() }.associateBy { it.tripId }

        return atA.keys.intersect(atB.keys)
            .map { tripId ->
                val a = atA.getValue(tripId)
                val b = atB.getValue(tripId)
                val (from, to) = if (a.stopSequence < b.stopSequence) a to b else b to a
                TrainJourney(
                    fromName = from.stopName,
                    departureTime = from.departureTime.take(5),
                    toName = to.stopName,
                    arrivalTime = to.arrivalTime.take(5),
                    sortKey = from.sortKey,
                    tripId = tripId,
                    fromStopId = from.stopId,
                )
            }
            .filter { it.sortKey >= fromSeconds }
            // the same train can appear under several trip ids (one per service day): keep one
            .distinctBy { Triple(it.fromName, it.departureTime, it.toName) }
            .sortedBy { it.sortKey }
            .take(limit)
    }

    fun isBesanconViotte(name: String) = name.normalizeSearch().contains("besancon viotte")
    fun isBelfortVille(name: String) = name.normalizeSearch().contains("belfort ville")
}
