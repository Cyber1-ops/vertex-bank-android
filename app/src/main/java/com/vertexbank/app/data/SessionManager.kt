package com.vertexbank.app.data

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit

/**
 * Small key-value store (SharedPreferences) for the logged-in user, the data-source mode,
 * the server address, the session cookie and the theme preference.
 */
class SessionManager(context: Context) {

    private val prefs = context.getSharedPreferences("vertex_session", Context.MODE_PRIVATE)

    var userId: Long
        get() = prefs.getLong(KEY_USER_ID, NO_USER)
        set(value) = prefs.edit { putLong(KEY_USER_ID, value) }

    val isLoggedIn: Boolean get() = userId != NO_USER

    /** false = offline (Room only, demo data). true = Vertex Bank web backend + Room cache. */
    var serverMode: Boolean
        get() = prefs.getBoolean(KEY_SERVER_MODE, false)
        set(value) = prefs.edit { putBoolean(KEY_SERVER_MODE, value) }

    var serverUrl: String
        get() = prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL) ?: DEFAULT_SERVER_URL
        set(value) = prefs.edit { putString(KEY_SERVER_URL, value) }

    var cookies: Set<String>
        get() = prefs.getStringSet(KEY_COOKIES, emptySet()) ?: emptySet()
        set(value) = prefs.edit { putStringSet(KEY_COOKIES, value) }

    var themeMode: Int
        get() = prefs.getInt(KEY_THEME, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        set(value) = prefs.edit { putInt(KEY_THEME, value) }

    fun logout() {
        prefs.edit {
            putLong(KEY_USER_ID, NO_USER)
            remove(KEY_COOKIES)
        }
    }

    companion object {
        const val NO_USER = -1L
        /** 10.0.2.2 is the host machine as seen from the Android emulator; "bank" is the WAR context. */
        const val DEFAULT_SERVER_URL = "http://10.0.2.2:8080/bank/"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_SERVER_MODE = "server_mode"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_COOKIES = "cookies"
        private const val KEY_THEME = "theme_mode"
    }
}
