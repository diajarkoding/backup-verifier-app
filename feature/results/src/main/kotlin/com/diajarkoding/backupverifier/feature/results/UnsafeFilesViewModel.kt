package com.diajarkoding.backupverifier.feature.results

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.diajarkoding.backupverifier.core.data.db.ResultsDao
import com.diajarkoding.backupverifier.core.data.manifest.ManifestReader
import com.diajarkoding.backupverifier.core.data.manifest.ManifestRepository
import com.diajarkoding.backupverifier.core.designsystem.UiText
import com.diajarkoding.backupverifier.core.designsystem.asUiText
import com.diajarkoding.backupverifier.core.designsystem.uiText
import com.diajarkoding.backupverifier.core.model.UnsafeReason
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** File "Belum aman" di satu folder untuk satu alasan. Argumen rute: `dir`, `reason` (nama [UnsafeReason]). */
@HiltViewModel
class UnsafeFilesViewModel @Inject constructor(private val dao: ResultsDao, private val manifests: ManifestRepository, private val saved: SavedStateHandle) : ViewModel() {
    private val folderArg: String = saved.get<String>("dir").orEmpty()
    val reason: UnsafeReason = runCatching { UnsafeReason.valueOf(saved.get<String>("reason").orEmpty()) }.getOrDefault(UnsafeReason.NOT_IN_MANIFEST)
    val title: UiText = if (folderArg.isEmpty()) uiText(R.string.results_root) else folderArg.asUiText()

    private val readerLock = Mutex()
    private var reader: ManifestReader? = null
    private var readerOpened = false

    /** FR-28: baris MISMATCH yang path-nya juga ada di manifest. Pembaca dibuka sekali, malas. */
    private suspend fun pathInManifest(rel: String): Boolean = withContext(Dispatchers.IO) {
        readerLock.withLock {
            if (!readerOpened) { reader = manifests.openActiveReader(); readerOpened = true }
            reader?.hasRelPath(rel) == true
        }
    }

    val items: Flow<PagingData<UnsafeItemUi>> = Pager(PagingConfig(pageSize = 50, enablePlaceholders = false)) { dao.unsafeInFolder(reason.status, folderArg) }.flow
        .map { page: PagingData<com.diajarkoding.backupverifier.core.data.db.UnsafeRow> ->
            page.map { r ->
                val flag = if (reason == UnsafeReason.MISMATCH && pathInManifest(r.relPath)) uiText(R.string.results_flag_other_version) else null
                unsafeItemUi(r.id, r.relPath, r.size, r.lastModified, flag)
            }
        }.cachedIn(viewModelScope)

    /** Pilihan eksplisit file untuk hapus manual (default kosong). */
    private val _selected = kotlinx.coroutines.flow.MutableStateFlow<Set<Long>>(emptySet())
    val selected: kotlinx.coroutines.flow.StateFlow<Set<Long>> = _selected
    fun toggle(id: Long) = _selected.update { if (id in it) it - id else it + id }
    fun clearSelection() { _selected.value = emptySet() }
    val folder: String get() = folderArg

    override fun onCleared() { reader?.close() }
}
