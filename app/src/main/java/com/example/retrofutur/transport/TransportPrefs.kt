package com.example.retrofutur.transport

import android.content.Context

/** User choices for the TRANSPORT page, kept between launches. */
class TransportPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("transport", Context.MODE_PRIVATE)

    /** Sections shown by the filter buttons: "TRAIN", "OPTYMO", "GINKO" */
    var visibleSections: Set<String>
        get() = prefs.getStringSet("visible", null) ?: (listOf("TRAIN") + TransportNetworks.ALL.map { it.id.name }).toSet()
        set(value) = prefs.edit().putStringSet("visible", value).apply()

    /** Followed stop ids of a network (null = never configured: use the defaults) */
    fun followedStops(network: BusNetworkId): Set<String>? = prefs.getStringSet("followed_${network.name}", null)
    fun setFollowedStops(network: BusNetworkId, ids: Set<String>) =
        prefs.edit().putStringSet("followed_${network.name}", ids).apply()

    /** Followed stop NAMES currently hidden by the stop filter */
    fun hiddenStops(network: BusNetworkId): Set<String> = prefs.getStringSet("hidden_${network.name}", emptySet()) ?: emptySet()
    fun setHiddenStops(network: BusNetworkId, names: Set<String>) =
        prefs.edit().putStringSet("hidden_${network.name}", names).apply()
}
