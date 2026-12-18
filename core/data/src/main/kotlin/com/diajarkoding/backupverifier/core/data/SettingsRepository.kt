package com.diajarkoding.backupverifier.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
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

    private val autoVerifyKey = booleanPreferencesKey("auto_full_verify")
    /** Setelah pindai selesai, jalankan SHA-256 penuh untuk semua "belum diverifikasi penuh". Default aktif. */
    val autoFullVerify: Flow<Boolean> = store.data.map { it[autoVerifyKey] ?: true }
    suspend fun setAutoFullVerify(on: Boolean) { store.edit { it[autoVerifyKey] = on } }

    private val excludedKey = stringSetPreferencesKey("excluded_folders")

    /** Folder tambahan yang tidak dipindai (path relatif dari root storage). Bawaan (Android/, titik, 0 byte) tidak ada di sini. */
    val excludedFolders: Flow<Set<String>> = store.data.map { it[excludedKey] ?: emptySet() }

    /** @return true bila tersimpan; false bila path tidak valid (teks galat dibuat UI agar mengikuti bahasa). */
    suspend fun addExcludedFolder(raw: String): Boolean {
        val v = normalizeFolder(raw) ?: return false
        store.edit { it[excludedKey] = (it[excludedKey] ?: emptySet()) + v }
        return true
    }

    suspend fun removeExcludedFolder(path: String) { store.edit { it[excludedKey] = (it[excludedKey] ?: emptySet()) - path } }

    companion object {
        /** Relatif, tanpa "..", tidak kosong, tanpa garis miring di tepi. null = ditolak. */
        fun normalizeFolder(raw: String): String? {
            val v = raw.trim().replace('\\', '/').trim('/')
            if (v.isEmpty() || v.split('/').any { it == ".." || it == "." || it.isEmpty() }) return null
            return v
        }
    }
}
