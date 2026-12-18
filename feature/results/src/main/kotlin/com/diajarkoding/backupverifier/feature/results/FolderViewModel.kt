package com.diajarkoding.backupverifier.feature.results

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.insertSeparators
import androidx.paging.map
import com.diajarkoding.backupverifier.core.data.SettingsRepository
import com.diajarkoding.backupverifier.core.data.db.ResultsDao
import com.diajarkoding.backupverifier.core.data.delete.SelectedFile
import com.diajarkoding.backupverifier.core.data.delete.SelectionHolder
import com.diajarkoding.backupverifier.core.model.Format
import com.diajarkoding.backupverifier.core.model.ResultRules
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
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

enum class FolderFilter(val label: String, val grp: Int, val media: Int) {
    ALL("Semua", -1, 0), READY("Siap dihapus", 0, 0), RECENT("Masih baru", 1, 0), PROBABLE("Kemungkinan", 2, 0), PHOTO("Foto", -1, 1), VIDEO("Video", -1, 2),
}

object Grp { const val READY = 0; const val RECENT = 1; const val PROBABLE = 2 }

sealed interface FolderRowUi {
    @Immutable data class Header(val grp: Int) : FolderRowUi
    @Immutable data class File(val id: Long, val grp: Int, val name: String, val detail: String, val size: Long, val recent: Boolean) : FolderRowUi
}

@Immutable data class GroupUi(val grp: Int, val title: String, val note: String, val count: Long, val bytesText: String, val selected: Int)

@Immutable
data class FolderUi2(
    val title: String = "",
    val groups: Map<Int, GroupUi> = emptyMap(),
    val selectedIds: Set<Long> = emptySet(),
    val selectedCount: Int = 0,
    val selectedBytesText: String = "0 B",
)

private val DATE = DateTimeFormatter.ofPattern("MMM yyyy", Locale.forLanguageTag("id-ID")).withZone(ZoneId.systemDefault())

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FolderViewModel @Inject constructor(
    private val dao: ResultsDao,
    private val selection: SelectionHolder,
    settings: SettingsRepository,
    saved: SavedStateHandle,
) : ViewModel() {
    private val folder: String = saved.get<String>("dir") ?: ""
    private var cutoff = 0L

    init { selection.enterFolder(folder) }

    private val cutoffs: Flow<Long> = settings.newFileDays.map { ResultRules.cutoff(System.currentTimeMillis(), it).also { c -> cutoff = c } }

    private val _filter = kotlinx.coroutines.flow.MutableStateFlow(FolderFilter.ALL)
    val filter: StateFlow<FolderFilter> = _filter
    fun setFilter(f: FolderFilter) { _filter.value = f }

    val rows: Flow<PagingData<FolderRowUi>> = combine(cutoffs, _filter) { c, f -> c to f }.flatMapLatest { (c, f) ->
        Pager(PagingConfig(pageSize = 60, enablePlaceholders = false)) { dao.folderFiles(folder, c, f.grp, f.media) }.flow
            .map { page ->
                page.map<com.diajarkoding.backupverifier.core.data.db.FolderFileRow, FolderRowUi> { r ->
                    FolderRowUi.File(
                        r.id, r.grp, r.relPath.substringAfterLast('/'),
                        "${Format.bytes(r.size)} · ${if (r.lastModified > 0) DATE.format(Instant.ofEpochMilli(r.lastModified)) else "-"}",
                        r.size, r.lastModified >= c,
                    )
                }
            }
            .map { page ->
                page.insertSeparators { before, after ->
                    if (after is FolderRowUi.File && (before == null || (before as? FolderRowUi.File)?.grp != after.grp)) FolderRowUi.Header(after.grp) else null
                }
            }
    }.cachedIn(viewModelScope)

    val state: StateFlow<FolderUi2> = cutoffs.flatMapLatest { c ->
        combine(dao.observeFolderGroups(folder, c), selection.state) { totals, sel ->
            val groups = totals.associate { t ->
                val (title, note) = when (t.grp) {
                    Grp.READY -> "Siap dihapus" to "Hash penuh cocok dengan backup."
                    Grp.RECENT -> "Sudah terbackup, masih baru" to "Tidak dipilih otomatis; pilih sendiri bila yakin."
                    else -> "Kemungkinan cocok" to "BELUM aman. Akan diverifikasi penuh (tahap 3) sebelum bisa dihapus."
                }
                t.grp to GroupUi(t.grp, title, note, t.n, Format.bytes(t.bytes), sel.files.values.count { it.group == t.grp })
            }
            FolderUi2(folder.ifEmpty { "(root penyimpanan)" }, groups, sel.files.keys, sel.count, Format.bytes(sel.bytes))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FolderUi2(folder.ifEmpty { "(root penyimpanan)" }))

    fun toggle(f: FolderRowUi.File) = selection.toggle(f.id, SelectedFile(f.size, f.recent, f.grp))

    /** Pilih/batalkan seluruh grup (termasuk baris yang belum dimuat paging). */
    fun toggleGroup(grp: Int) {
        val g = state.value.groups[grp] ?: return
        viewModelScope.launch {
            val ids = dao.folderGroupIds(folder, cutoff, grp)
            if (g.selected.toLong() >= g.count) selection.removeAll(ids.map { it.id })
            else selection.addAll(ids.associate { it.id to SelectedFile(it.size, it.recent == 1, grp) })
        }
    }

    fun clear() = selection.clear()
}
