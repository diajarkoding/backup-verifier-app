package com.diajarkoding.backupverifier.feature.results

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.diajarkoding.backupverifier.core.data.SettingsRepository
import com.diajarkoding.backupverifier.core.data.db.ResultsDao
import com.diajarkoding.backupverifier.core.designsystem.UiText
import com.diajarkoding.backupverifier.core.designsystem.uiPlural
import com.diajarkoding.backupverifier.core.designsystem.uiText
import com.diajarkoding.backupverifier.core.model.ResultCategory
import com.diajarkoding.backupverifier.core.model.ResultRules
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Halaman Siap dihapus / Masih baru / Kemungkinan cocok. Argumen rute `cat` = nama [ResultCategory]. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CategoryViewModel @Inject constructor(private val dao: ResultsDao, settings: SettingsRepository, saved: SavedStateHandle) : ViewModel() {
    val category: ResultCategory = runCatching { ResultCategory.valueOf(saved.get<String>("cat").orEmpty()) }.getOrDefault(ResultCategory.READY)

    private val days: StateFlow<Int> = settings.newFileDays.stateIn(viewModelScope, SharingStarted.Eagerly, ResultRules.DEFAULT_NEW_FILE_DAYS)

    val title: StateFlow<UiText> = days.map { d ->
        when (category) {
            ResultCategory.READY -> uiText(R.string.results_card_ready)
            ResultCategory.RECENT -> uiPlural(R.plurals.results_card_recent, d, d)
            ResultCategory.PROBABLE -> uiText(R.string.results_card_probable)
            else -> uiText(R.string.results_card_unsafe)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, uiText(R.string.results_card_ready))

    val folders: Flow<PagingData<CatFolderUi>> = days.flatMapLatest { d ->
        val f = ResultRules.filterFor(category, ResultRules.cutoff(System.currentTimeMillis(), d))
        Pager(PagingConfig(pageSize = 40, enablePlaceholders = false)) { dao.categoryFolders(f.statuses, f.minMtime, f.maxMtime) }.flow
    }.map { page -> page.map(::catFolderUi) }.cachedIn(viewModelScope)
}
