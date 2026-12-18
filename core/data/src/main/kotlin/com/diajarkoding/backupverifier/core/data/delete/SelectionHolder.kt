package com.diajarkoding.backupverifier.core.data.delete

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Satu file terpilih: [size] untuk total GB, [recent] apakah masih baru (< N hari), [group] grup di layar folder. */
data class SelectedFile(val size: Long, val recent: Boolean, val group: Int)

/**
 * Pilihan file eksplisit dari layar daftar folder. Default KOSONG (aturan keselamatan B10.1-1: tidak ada yang terpilih
 * sampai pengguna memilih). Pilihan hanya mempersempit himpunan yang diverifikasi penuh; semua gerbang hapus tetap berlaku.
 */
data class Selection(val folder: String = "", val files: Map<Long, SelectedFile> = emptyMap()) {
    val count: Int get() = files.size
    val bytes: Long get() = files.values.sumOf { it.size }
    val hasRecent: Boolean get() = files.values.any { it.recent }
    val isEmpty: Boolean get() = files.isEmpty()
}

@Singleton
class SelectionHolder @Inject constructor() {
    private val _state = MutableStateFlow(Selection())
    val state: StateFlow<Selection> = _state.asStateFlow()

    /** Masuk ke folder: pilihan folder lain dibuang agar tidak terbawa tanpa sadar. */
    fun enterFolder(folder: String) = _state.update { if (it.folder == folder) it else Selection(folder) }

    fun toggle(id: Long, file: SelectedFile) = _state.update {
        it.copy(files = if (id in it.files) it.files - id else it.files + (id to file))
    }

    fun addAll(entries: Map<Long, SelectedFile>) = _state.update { it.copy(files = it.files + entries) }
    fun removeAll(ids: Collection<Long>) = _state.update { it.copy(files = it.files - ids.toSet()) }
    fun clear() = _state.update { Selection() }
}
