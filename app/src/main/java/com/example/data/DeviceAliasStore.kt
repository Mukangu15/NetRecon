package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.aliasDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "netrecon_device_aliases",
)

class DeviceAliasStore(private val context: Context) {

    val aliasesFlow: Flow<Map<String, String>> = context.aliasDataStore.data.map { prefs ->
        prefs.asMap().entries
            .mapNotNull { (key, value) ->
                val strVal = value as? String
                if (strVal != null) key.name to strVal else null
            }
            .toMap()
    }

    suspend fun saveAlias(deviceKey: String, alias: String) {
        val prefKey = stringPreferencesKey(deviceKey)
        context.aliasDataStore.edit { prefs ->
            val trimmed = alias.trim()
            if (trimmed.isEmpty()) {
                prefs.remove(prefKey)
            } else {
                prefs[prefKey] = trimmed
            }
        }
    }
}
