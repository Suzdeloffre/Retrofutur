package com.example.retrofutur.lifequest

import java.net.URI
import java.net.URLDecoder
import java.util.Locale

/** Pairing link made by LifeQuest (Réglages > Téléphone): `lifequest://pair?server=…&token=lqd_…`. */
data class Pairing(val server: String, val token: String) {
    // The token must not end up in a log by accident.
    override fun toString() = "Pairing(server=$server)"

    companion object {
        private val TOKEN = Regex("lqd_[A-Za-z0-9_-]{20,}")
        private val SCHEME_PREFIX = Regex("^[a-z][a-z0-9+.-]*://", RegexOption.IGNORE_CASE)
        private val LOCAL_HOSTS = setOf("localhost", "127.0.0.1")

        /** Null when [raw] is not a valid pairing link. */
        fun parse(raw: String): Pairing? = runCatching {
            val uri = URI(raw.trim())
            if (!"lifequest".equals(uri.scheme, ignoreCase = true) || uri.host != "pair") return null
            val params = uri.rawQuery.orEmpty().split('&').reversed().associate {
                decode(it.substringBefore('=')) to decode(it.substringAfter('=', ""))
            }
            val server = normalizeServer(params["server"].orEmpty()) ?: return null
            val token = params["token"].orEmpty().trim()
            if (isDeviceToken(token)) Pairing(server, token) else null
        }.getOrNull()

        private fun decode(s: String) = URLDecoder.decode(s, "UTF-8")

        /** Origin only (scheme, host, port): adds https:// when missing. Null when unusable. */
        internal fun normalizeServer(raw: String): String? = runCatching {
            val text = raw.trim()
            if (text.isEmpty()) return null
            val uri = URI(if (SCHEME_PREFIX.containsMatchIn(text)) text else "https://$text")
            val scheme = uri.scheme.lowercase(Locale.ROOT)
            if (scheme != "https" && scheme != "http") return null
            val host = uri.host?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: return null
            val port = uri.port
            if (port > 65535) return null
            val default = if (scheme == "https") 443 else 80
            "$scheme://$host" + if (port == -1 || port == default) "" else ":$port"
        }.getOrNull()

        /** Plain http is only for a server on the phone itself (tests). [server] is a normalised origin. */
        internal fun isAllowedServer(server: String): Boolean =
            server.startsWith("https://") || runCatching { URI(server).host in LOCAL_HOSTS }.getOrDefault(false)

        internal fun isDeviceToken(token: String): Boolean = TOKEN.matches(token.trim())
    }
}
