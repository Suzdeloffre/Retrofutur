package com.example.retrofutur.transport

/** "dans 12 min" labels for departures (seconds of the service day). */
object Countdown {
    fun label(nowSeconds: Int, departureSeconds: Int): String {
        val minutes = Math.floorDiv(departureSeconds - nowSeconds, 60)
        return when {
            minutes <= 0 -> "maintenant"
            minutes < 60 -> "dans $minutes min"
            else -> {
                val h = minutes / 60
                val m = minutes % 60
                if (m == 0) "dans $h h" else "dans $h h ${"%02d".format(m)}"
            }
        }
    }
}
