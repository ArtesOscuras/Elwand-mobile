package com.elwand.mobile

import android.content.Context

/**
 * Small private preference store for the server URL and bearer token.
 *
 * The application has `allowBackup="false"` so the token is not copied to
 * cloud backups. A future version can wrap it with a Keystore-backed key.
 */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("elwand_mobile", Context.MODE_PRIVATE)

    var baseUrl: String
        get() = prefs.getString("base_url", "").orEmpty()
        set(value) = prefs.edit().putString("base_url", value).apply()

    var token: String
        get() = prefs.getString("token", "").orEmpty()
        set(value) = prefs.edit().putString("token", value).apply()

    var serverName: String
        get() = prefs.getString("server_name", "Elwand").orEmpty()
        set(value) = prefs.edit().putString("server_name", value).apply()

    var mode: String
        get() = prefs.getString("mode", "agent").orEmpty()
        set(value) = prefs.edit().putString("mode", value).apply()

    fun clear() = prefs.edit().clear().apply()
}
