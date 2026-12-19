package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "daunsehat_prefs")

data class UserPrefState(
    val onboardingCompleted: Boolean = false,
    val offlineModeForced: Boolean = false,
    val savedLocationName: String = "Padang, Sumatera Barat",
    val savedLatitude: Double = -0.9471,
    val savedLongitude: Double = 100.4172
)

class UserPreferencesRepository(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val OFFLINE_MODE_FORCED = booleanPreferencesKey("offline_mode_forced")
        val LOCATION_NAME = stringPreferencesKey("saved_location_name")
        val LATITUDE = doublePreferencesKey("saved_latitude")
        val LONGITUDE = doublePreferencesKey("saved_longitude")
    }

    val preferencesFlow: Flow<UserPrefState> = appContext.dataStore.data.map { prefs ->
        UserPrefState(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            offlineModeForced = prefs[Keys.OFFLINE_MODE_FORCED] ?: false,
            savedLocationName = prefs[Keys.LOCATION_NAME] ?: "Padang, Sumatera Barat",
            savedLatitude = prefs[Keys.LATITUDE] ?: -0.9471,
            savedLongitude = prefs[Keys.LONGITUDE] ?: 100.4172
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        appContext.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setOfflineModeForced(forced: Boolean) {
        appContext.dataStore.edit { it[Keys.OFFLINE_MODE_FORCED] = forced }
    }

    suspend fun saveLocation(name: String, latitude: Double, longitude: Double) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.LOCATION_NAME] = name
            prefs[Keys.LATITUDE] = latitude
            prefs[Keys.LONGITUDE] = longitude
        }
    }
}
