package com.example.retrofutur.ui

import java.text.Normalizer

/** One launchable app of the phone. */
data class AppEntry(val label: String, val packageName: String, val activityName: String = "")

/** Pure search of the app drawer: no accents, no case, names that start with the query first. */
object AppSearch {
    const val MAX_RESULTS = 6

    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
            .lowercase()
            .trim()

    /** Nothing for a blank query: the drawer never shows the whole list. */
    fun search(apps: List<AppEntry>, query: String): List<AppEntry> {
        val q = normalize(query)
        if (q.isEmpty()) return emptyList()
        return apps
            .mapNotNull { app ->
                val name = normalize(app.label)
                val rank = when {
                    name.startsWith(q) -> 0
                    name.split(' ', '-', '.', '\'').any { it.startsWith(q) } -> 1
                    name.contains(q) -> 2
                    else -> return@mapNotNull null
                }
                Triple(rank, name, app)
            }
            .sortedWith(compareBy({ it.first }, { it.second }))
            .take(MAX_RESULTS)
            .map { it.third }
    }
}
