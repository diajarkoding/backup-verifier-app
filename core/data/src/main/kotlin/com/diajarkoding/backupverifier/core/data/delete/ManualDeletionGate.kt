package com.diajarkoding.backupverifier.core.data.delete

import com.diajarkoding.backupverifier.core.model.FileStatus
import com.diajarkoding.backupverifier.core.model.UnsafeReason
import java.io.File

/**
 * Gerbang HAPUS MANUAL file "Belum aman". Sengaja terpisah dari [DeletionGate]: yang itu menegakkan "hanya file dengan bukti hash
 * di backup" dan TIDAK diubah. Di sini bukti itu memang tidak ada, jadi yang dipertahankan adalah semua pagar non-bukti:
 * batas root, folder sampah, folder terlarang, symlink, file hilang, bukan file biasa, file kosong, dan file berubah sejak scan.
 * Ditambah syarat khusus: baris scan HARUS masih berstatus Belum aman (file yang sudah terbukti aman lewat pindai ulang
 * dihapus lewat alur terverifikasi, bukan di sini). `null` = boleh.
 */
object ManualDeletionGate {
    enum class Block(val text: String, val changed: Boolean = false) {
        OUTSIDE_ROOT("di luar root storage"),
        IN_TRASH("berada di folder sampah"),
        EXCLUDED_DIR("di dalam Android/ atau folder berawalan titik"),
        SYMLINK("berupa/melalui symlink"),
        MISSING("file sudah tidak ada"),
        NOT_REGULAR("bukan file biasa"),
        EMPTY("file 0 byte"),
        NOT_UNSAFE("status file bukan Belum aman lagi (pindai ulang mengubahnya)"),
        CHANGED("ukuran atau waktu ubah berubah sejak pindai", changed = true),
    }

    class Input(
        val path: String, val scanRoot: File, val trashRoot: File, val stat: FileStat?, val symlinkInPath: Boolean,
        val currentStatus: FileStatus?, val scannedSize: Long, val scannedLastModified: Long,
    )

    private val unsafe: Set<FileStatus> = UnsafeReason.entries.map { it.status }.toSet()

    fun check(i: Input): Block? {
        DeletionGate.pathBlock(i.path, i.scanRoot, i.trashRoot)?.let {
            return when (it) {
                DeletionGate.Block.IN_TRASH -> Block.IN_TRASH
                DeletionGate.Block.EXCLUDED_DIR -> Block.EXCLUDED_DIR
                else -> Block.OUTSIDE_ROOT
            }
        }
        if (i.symlinkInPath) return Block.SYMLINK
        val st = i.stat ?: return Block.MISSING
        if (!st.isRegular) return Block.NOT_REGULAR
        if (st.size <= 0L) return Block.EMPTY
        if (i.currentStatus !in unsafe) return Block.NOT_UNSAFE
        if (st.size != i.scannedSize || st.lastModified != i.scannedLastModified) return Block.CHANGED
        return null
    }
}
