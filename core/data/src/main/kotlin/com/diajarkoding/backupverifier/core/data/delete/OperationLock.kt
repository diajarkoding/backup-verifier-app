package com.diajarkoding.backupverifier.core.data.delete

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Satu operasi berat pada satu waktu: pemindaian, verifikasi penuh, dan hapus/pulihkan/kosongkan sampah saling mengunci.
 * Alasan: upsert scan memakai REPLACE (id baris berganti) dan menghapus baris yang file-nya hilang; menjalankannya bersamaan
 * dengan aksi hapus membuat hasil keduanya tidak bisa dipercaya.
 */
enum class Operation(val label: String) { SCAN("pemindaian"), VERIFY("verifikasi penuh"), DELETE("hapus/pulihkan/kosongkan sampah") }

@Singleton
class OperationLock @Inject constructor() {
    private val _current = MutableStateFlow<Operation?>(null)
    val current: StateFlow<Operation?> = _current.asStateFlow()

    /** @return true bila berhasil. Gagal bila operasi lain (atau yang sama) sedang berjalan. */
    fun tryAcquire(op: Operation): Boolean = _current.compareAndSet(null, op)

    fun release(op: Operation) { _current.compareAndSet(op, null) }
}
