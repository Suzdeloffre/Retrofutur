package com.example.retrofutur.lifequest

import android.content.Context

/** LifeQuest settings, in private preferences. */
class LifeQuestSettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("lifequest_settings", Context.MODE_PRIVATE)

    fun load() = LifeQuestSettings(
        server = prefs.getString(SERVER, "").orEmpty(),
        token = prefs.getString(TOKEN, "").orEmpty(),
        lockWallpaper = prefs.getBoolean(LOCK_WALLPAPER, false),
        hideLockTitle = prefs.getBoolean(HIDE_TITLE, false)
    )

    /** False, and nothing kept, when the server is not allowed or the token has the wrong shape. */
    fun saveConnection(server: String, token: String): Boolean {
        val origin = Pairing.normalizeServer(server) ?: return false
        if (!Pairing.isAllowedServer(origin) || !Pairing.isDeviceToken(token)) return false
        prefs.edit().putString(SERVER, origin).putString(TOKEN, token.trim()).apply()
        return true
    }

    fun clearConnection() = prefs.edit().remove(SERVER).remove(TOKEN).apply()

    fun setLockWallpaper(enabled: Boolean) = prefs.edit().putBoolean(LOCK_WALLPAPER, enabled).apply()

    fun setHideLockTitle(hidden: Boolean) = prefs.edit().putBoolean(HIDE_TITLE, hidden).apply()

    private companion object {
        const val SERVER = "server"
        const val TOKEN = "token"
        const val LOCK_WALLPAPER = "lock_wallpaper"
        const val HIDE_TITLE = "hide_lock_title"
    }
}
