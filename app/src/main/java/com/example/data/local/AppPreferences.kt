package com.example.data.local

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "us_and_only_prefs")

data class LocalAppSettings(
    val darkTheme: Boolean = true,
    val inAppNotifications: Boolean = true,
    val appLockEnabled: Boolean = false,
    val hasPinConfigured: Boolean = false,
    val autoLockMinutes: Int = 5,
    val lastBackgroundMs: Long = 0L
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val IN_APP_NOTIFS = booleanPreferencesKey("in_app_notifications")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val AUTO_LOCK_MINUTES = intPreferencesKey("auto_lock_minutes")
        val LAST_BG_MS = longPreferencesKey("last_background_ms")
    }

    val settingsFlow: Flow<LocalAppSettings> = context.dataStore.data.map { prefs ->
        LocalAppSettings(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            inAppNotifications = prefs[Keys.IN_APP_NOTIFS] ?: true,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            hasPinConfigured = !prefs[Keys.PIN_HASH].isNullOrBlank(),
            autoLockMinutes = prefs[Keys.AUTO_LOCK_MINUTES] ?: 5,
            lastBackgroundMs = prefs[Keys.LAST_BG_MS] ?: 0L
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setInAppNotifications(enabled: Boolean) {
        context.dataStore.edit { it[Keys.IN_APP_NOTIFS] = enabled }
    }

    suspend fun setAutoLockMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.AUTO_LOCK_MINUTES] = minutes.coerceIn(0, 60) }
    }

    suspend fun recordBackgroundTimestamp(nowMs: Long = System.currentTimeMillis()) {
        context.dataStore.edit { it[Keys.LAST_BG_MS] = nowMs }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            if (!enabled) {
                prefs[Keys.APP_LOCK_ENABLED] = false
            } else if (!prefs[Keys.PIN_HASH].isNullOrBlank()) {
                prefs[Keys.APP_LOCK_ENABLED] = true
            }
        }
    }

    /**
     * Hashes a user-chosen 4-digit PIN with a fresh 16-byte SecureRandom salt using SHA-256.
     * PIN is never stored in plain text and never uploaded to Firestore.
     */
    suspend fun savePin(pin: String) {
        require(pin.length == 4 && pin.all { it.isDigit() }) { "PIN must be exactly 4 digits." }
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltB64 = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hashB64 = computeHash(pin, saltBytes)
        context.dataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = saltB64
            prefs[Keys.PIN_HASH] = hashB64
            prefs[Keys.APP_LOCK_ENABLED] = true
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val prefs = context.dataStore.data.first()
        val storedHash = prefs[Keys.PIN_HASH] ?: return false
        val storedSalt = prefs[Keys.PIN_SALT] ?: return false
        val saltBytes = try {
            Base64.decode(storedSalt, Base64.NO_WRAP)
        } catch (_: Exception) {
            return false
        }
        val candidateHash = computeHash(pin, saltBytes)
        return MessageDigest.isEqual(candidateHash.toByteArray(), storedHash.toByteArray())
    }

    suspend fun clearPin() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.PIN_HASH)
            prefs.remove(Keys.PIN_SALT)
            prefs[Keys.APP_LOCK_ENABLED] = false
        }
    }

    private fun computeHash(pin: String, salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        // Apply multi-round stretching for extra brute-force resistance on 4-digit PINs
        var state = salt + pin.toByteArray(Charsets.UTF_8)
        repeat(10_000) {
            digest.reset()
            digest.update(salt)
            state = digest.digest(state)
        }
        return Base64.encodeToString(state, Base64.NO_WRAP)
    }
}
