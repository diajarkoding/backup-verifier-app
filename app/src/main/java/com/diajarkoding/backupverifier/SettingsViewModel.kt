package com.diajarkoding.backupverifier

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diajarkoding.backupverifier.core.data.SettingsRepository
import com.diajarkoding.backupverifier.core.model.ResultRules
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class SettingsUi(val newFileDays: Int = ResultRules.DEFAULT_NEW_FILE_DAYS, val themeMode: String = "system", val dynamicColor: Boolean = false, val excluded: List<String> = emptyList(), val error: String? = null)

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repo: SettingsRepository) : ViewModel() {
    private val error = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    val state: StateFlow<SettingsUi> = combine(repo.newFileDays, repo.themeMode, repo.dynamicColor, repo.excludedFolders, error) { d, t, c, ex, e -> SettingsUi(d, t, c, ex.sorted(), e) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUi())

    fun addExcluded(raw: String) { viewModelScope.launch { error.value = repo.addExcludedFolder(raw) } }
    fun removeExcluded(p: String) { viewModelScope.launch { repo.removeExcludedFolder(p) } }

    fun setDays(d: Int) { viewModelScope.launch { repo.setNewFileDays(d) } }
    fun setTheme(m: String) { viewModelScope.launch { repo.setThemeMode(m) } }
    fun setDynamic(on: Boolean) { viewModelScope.launch { repo.setDynamicColor(on) } }
}
