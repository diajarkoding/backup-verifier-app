package com.diajarkoding.backupverifier.feature.results

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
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
import com.diajarkoding.backupverifier.core.data.UnsafeCsvExporter
import com.diajarkoding.backupverifier.core.data.db.ResultsDao
import com.diajarkoding.backupverifier.core.data.manifest.ManifestReader
import com.diajarkoding.backupverifier.core.data.manifest.ManifestRepository
import com.diajarkoding.backupverifier.core.model.Format
import com.diajarkoding.backupverifier.core.model.UnsafeReason
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Immutable data class ReasonTab(val reason: UnsafeReason, val title: UiText, val countText: String, val count: Long)
@Immutable data class UnsafeUi(val tabs: ImmutableList<ReasonTab>, val selected: UnsafeReason, val exporting: Boolean = false, val message: UiText? = null)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class UnsafeViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val dao: ResultsDao,
    private val manifests: ManifestRepository,
    private val exporter: UnsafeCsvExporter,
) : ViewModel() {
    private val selected = MutableStateFlow(UnsafeReason.NOT_IN_MANIFEST)
    private val ui = MutableStateFlow<Pair<Boolean, UiText?>>(false to null)

    val state: StateFlow<UnsafeUi> = kotlinx.coroutines.flow.combine(dao.observeUnsafeCounts(UnsafeReason.entries.map { it.status }), selected, ui) { counts, sel, u ->
        val byStatus = counts.associateBy { it.status }
        UnsafeUi(
            tabs = UnsafeReason.entries.map {
                val n = byStatus[it.status]?.n ?: 0
                ReasonTab(it, title(it), Format.count(n), n)
            }.toImmutableList(),
            selected = sel, exporting = u.first, message = u.second,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UnsafeUi(initialTabs(), UnsafeReason.NOT_IN_MANIFEST))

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

    val items: Flow<PagingData<UnsafeItemUi>> = selected.flatMapLatest { reason ->
        Pager(PagingConfig(pageSize = 50, enablePlaceholders = false)) { dao.unsafeByStatus(reason.status) }.flow
            .map { page ->
                page.map { r ->
                    val flag = when (reason) {
                        UnsafeReason.MISMATCH -> if (pathInManifest(r.relPath)) uiText(R.string.results_flag_other_version) else null
                        else -> null
                    }
                    unsafeItemUi(r.id, r.relPath, r.size, r.lastModified, flag)
                }
            }
    }.cachedIn(viewModelScope)

    fun select(r: UnsafeReason) { selected.value = r }

    /** Menulis HANYA ke Uri yang dipilih pengguna lewat ACTION_CREATE_DOCUMENT. */
    fun export(uri: Uri) {
        if (ui.value.first) return
        ui.value = true to null
        viewModelScope.launch {
            val msg = try {
                val n = withContext(Dispatchers.IO) {
                    val out = ctx.contentResolver.openOutputStream(uri, "wt") ?: error("cannot open destination file")
                    out.use { exporter.export(it) }
                }
                uiText(R.string.results_export_done, Format.count(n.toLong()))
            } catch (e: Exception) {
                uiText(R.string.results_export_failed, e.message ?: e.javaClass.simpleName)
            }
            ui.update { false to msg }
        }
    }

    override fun onCleared() { reader?.close() }

    private fun initialTabs() = UnsafeReason.entries.map { ReasonTab(it, title(it), "0", 0) }.toImmutableList()

    private fun title(r: UnsafeReason) = uiText(when (r) {
        UnsafeReason.NOT_IN_MANIFEST -> R.string.results_reason_not_in_manifest
        UnsafeReason.MISMATCH -> R.string.results_reason_mismatch
        UnsafeReason.CHANGED -> R.string.results_reason_changed
        UnsafeReason.UNREADABLE -> R.string.results_reason_unreadable
    })
}
