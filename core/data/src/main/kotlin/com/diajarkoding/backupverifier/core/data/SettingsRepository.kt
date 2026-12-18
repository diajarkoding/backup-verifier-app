package com.diajarkoding.backupverifier.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.diajarkoding.backupverifier.core.model.ResultRules
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Pengaturan pengguna (DataStore Preferences). Nilai selalu dipaksa ke 0..90 saat ditulis dan dibaca. */
@Singleton
class SettingsRepository @Inject constructor(private val store: DataStore<Preferences>) {
    private val newFileDaysKey = intPreferencesKey("new_file_days")

    val newFileDays: Flow<Int> = store.data.map { (it[newFileDaysKey] ?: ResultRules.DEFAULT_NEW_FILE_DAYS).coerceIn(0, ResultRules.MAX_NEW_FILE_DAYS) }

    suspend fun setNewFileDays(days: Int) {
        store.edit { it[newFileDaysKey] = days.coerceIn(0, ResultRules.MAX_NEW_FILE_DAYS) }
    }

    private val themeKey = stringPreferencesKey("theme_mode")
    private val dynamicKey = booleanPreferencesKey("dynamic_color")

    /** "system" | "light" | "dark". Nilai tak dikenal dianggap "system". */
    val themeMode: Flow<String> = store.data.map { (it[themeKey] ?: "system").takeIf { m -> m in setOf("system", "light", "dark") } ?: "system" }
    suspend fun setThemeMode(mode: String) { store.edit { it[themeKey] = mode } }

    /** Warna dinamis (Android 12+), mati secara default. */
    val dynamicColor: Flow<Boolean> = store.data.map { it[dynamicKey] ?: false }
    suspend fun setDynamicColor(on: Boolean) { store.edit { it[dynamicKey] = on } }
}
