package com.diajarkoding.backupverifier.feature.results

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.diajarkoding.backupverifier.core.designsystem.UiText
import com.diajarkoding.backupverifier.core.designsystem.asUiText
import com.diajarkoding.backupverifier.core.designsystem.uiFiles
import com.diajarkoding.backupverifier.core.designsystem.uiPlural
import com.diajarkoding.backupverifier.core.designsystem.uiText
import com.diajarkoding.backupverifier.core.data.SettingsRepository
import com.diajarkoding.backupverifier.core.data.db.ResultsDao
import com.diajarkoding.backupverifier.core.data.db.ScanDao
import com.diajarkoding.backupverifier.core.data.delete.DeletionGate
import com.diajarkoding.backupverifier.core.data.manifest.ManifestRepository
import com.diajarkoding.backupverifier.core.model.ResultRules
import com.diajarkoding.backupverifier.core.model.ScanSessionState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ResultsViewModel @Inject constructor(
    private val dao: ResultsDao,
    scanDao: ScanDao,
    private val settings: SettingsRepository,
    manifests: ManifestRepository,
) : ViewModel() {

    /** Satu cutoff per nilai N, dihitung sekali dan dibagi (StateFlow): kartu dan daftar folder memakai nilai yang sama persis. */
    private val days: StateFlow<Int> = settings.newFileDays.stateIn(viewModelScope, SharingStarted.Eagerly, ResultRules.DEFAULT_NEW_FILE_DAYS)
    private val cutoff: StateFlow<Pair<Int, Long>> = days.map { it to ResultRules.cutoff(System.currentTimeMillis(), it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ResultRules.DEFAULT_NEW_FILE_DAYS to ResultRules.cutoff(System.currentTimeMillis(), ResultRules.DEFAULT_NEW_FILE_DAYS))

    val summary: StateFlow<SummaryUi> = cutoff.flatMapLatest { (d, c) ->
        combine(dao.observeStatusAge(c), scanDao.observeLatestSession(), manifests.observeActive()) { rows, session, man ->
            val banner = when {
                session == null && rows.isEmpty() -> uiText(R.string.results_banner_none)
                session != null && session.state != ScanSessionState.FINISHED -> uiText(R.string.results_banner_unfinished)
                else -> null
            }
            val ageDays = man?.let { (System.currentTimeMillis() - it.createdAt) / ResultRules.DAY_MS } ?: 0
            buildSummary(rows, c, d, banner).copy(
                manifestLabel = man?.label, manifestAgeDays = ageDays,
                manifestBlocked = man != null && System.currentTimeMillis() - man.createdAt > DeletionGate.MANIFEST_MAX_AGE_MS,
                scanText = session?.let { s -> (s.finishedAt ?: s.startedAt).let { ts -> uiText(R.string.results_scan_at, java.text.SimpleDateFormat("d MMM yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date(ts))) } },
                noScanYet = session == null && rows.isEmpty(),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SummaryUi())

    val folders: Flow<PagingData<FolderUi>> = cutoff.flatMapLatest { (_, c) ->
        Pager(PagingConfig(pageSize = 40, enablePlaceholders = false)) { dao.folders(c) }.flow
    }.map { page -> page.map(::folderUi) }.cachedIn(viewModelScope)

    fun setDays(d: Int) { viewModelScope.launch { settings.setNewFileDays(d) } }
}
