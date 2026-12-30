package com.example.retrofutur.lifequest

/** Pairing link made by LifeQuest (Réglages > Téléphone): `lifequest://pair?server=…&token=lqd_…`. */
data class Pairing(val server: String, val token: String) {
    companion object {
        /** STUB (contract): null when [raw] is not a valid pairing link. */
        fun parse(raw: String): Pairing? = null
    }
}
