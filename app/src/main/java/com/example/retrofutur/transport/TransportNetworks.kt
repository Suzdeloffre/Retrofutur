package com.example.retrofutur.transport

/** Bus / tram networks shown on the TRANSPORT page (trains are handled separately, see TrainJourneys). */
enum class BusNetworkId { OPTYMO, GINKO }

data class BusNetwork(
    val id: BusNetworkId,
    /** Label of the filter button, e.g. "BELFORT" */
    val label: String,
    /** Icon of the filter button */
    val icon: String,
    /** Static GTFS (permanent link) */
    val gtfsUrl: String,
    /** Stops followed by default, matched on their name (normalized, "contains") */
    val defaultStops: List<String>,
)

object TransportNetworks {

    const val SNCF_GTFS_URL =
        "https://eu.ftp.opendatasoft.com/sncf/plandata/Export_OpenData_SNCF_GTFS_NewTripId.zip"

    val OPTYMO = BusNetwork(
        id = BusNetworkId.OPTYMO,
        label = "BELFORT",
        icon = "🚌",
        // Permanent data.gouv.fr link: always redirects to the latest Optymo file
        gtfsUrl = "https://www.data.gouv.fr/fr/datasets/r/797c424e-7d28-4e65-84f6-6677e47d8a6e",
        defaultStops = listOf("Gare", "Faubourg de Lyon", "IUT", "Mairie Valdoie"),
    )

    /** Ginko (Besançon, bus + tram). URL filled in once verified (see GINKO_GTFS_URL). */
    val GINKO = BusNetwork(
        id = BusNetworkId.GINKO,
        label = "BESANÇON",
        icon = "🚋",
        gtfsUrl = GINKO_GTFS_URL,
        defaultStops = listOf("Viotte"),
    )

    val ALL: List<BusNetwork> = listOf(OPTYMO, GINKO).filter { it.gtfsUrl.isNotBlank() }

    fun byId(id: BusNetworkId) = ALL.first { it.id == id }
}
