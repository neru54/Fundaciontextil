package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore by preferencesDataStore(name = "session_prefs")

/** Sesión: id de la socia y su token (JWT) emitido por usuarios-service. */
class SessionDataStore(private val context: Context) {

    private object Keys {
        val LOGGED_PARTNER_ID = longPreferencesKey("logged_partner_id")
        val TOKEN = stringPreferencesKey("session_token")
    }

    /**
     * Id de la socia SOLO si también hay token: las sesiones guardadas por versiones anteriores
     * de la app (sin token) quedan cerradas y piden iniciar sesión de nuevo.
     */
    val loggedPartnerId: Flow<Long?> = context.sessionDataStore.data.map { prefs ->
        prefs[Keys.LOGGED_PARTNER_ID]?.takeIf { prefs[Keys.TOKEN] != null }
    }

    val token: Flow<String?> = context.sessionDataStore.data.map { prefs -> prefs[Keys.TOKEN] }

    suspend fun saveSession(partnerId: Long, token: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.LOGGED_PARTNER_ID] = partnerId
            prefs[Keys.TOKEN] = token
        }
    }

    suspend fun clear() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(Keys.LOGGED_PARTNER_ID)
            prefs.remove(Keys.TOKEN)
        }
    }
}
