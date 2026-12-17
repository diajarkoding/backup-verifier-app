package com.diajarkoding.backupverifier.core.data.delete

import com.diajarkoding.backupverifier.core.data.db.VerificationEntity
import java.io.File
import java.nio.file.Path

/** Hasil stat file (tanpa mengikuti symlink). */
data class FileStat(val size: Long, val lastModified: Long, val isRegular: Boolean)

/**
 * Gerbang aturan 4.9: SATU fungsi murni yang dipanggil per file tepat sebelum aksi. Tombol yang nonaktif di UI bukan penegakan;
 * eksekutor menolak sendiri. `null` = boleh. Urutan pemeriksaan disengaja: yang paling "keras" dulu.
 */
object DeletionGate {
    const val SESSION_MAX_AGE_MS = 24L * 3600_000
    const val MANIFEST_MAX_AGE_MS = 30L * 86_400_000

    enum class Block(val text: String, val changed: Boolean = false) {
        OUTSIDE_ROOT("di luar root storage"),
        IN_TRASH("berada di folder sampah"),
        EXCLUDED_DIR("di dalam Android/ atau folder berawalan titik"),
        SYMLINK("berupa/melalui symlink"),
        MISSING("file sudah tidak ada"),
        NOT_REGULAR("bukan file biasa"),
        EMPTY("file 0 byte"),
        NOT_VERIFIED("belum diverifikasi penuh di sesi hapus ini"),
        VERIFICATION_EXPIRED("verifikasi penuh lebih dari 24 jam"),
        MANIFEST_CHANGED("manifest aktif berbeda dari yang dipakai saat verifikasi"),
        MANIFEST_TOO_OLD("manifest lebih dari 30 hari"),
        NOT_IN_MANIFEST("(ukuran, SHA-256) tidak ada di manifest aktif"),
        CHANGED("ukuran atau waktu ubah berubah sejak verifikasi", changed = true),
    }

    class Input(
        val path: String,
        val scanRoot: File,
        val trashRoot: File,
        val stat: FileStat?,
        val symlinkInPath: Boolean,
        val record: VerificationEntity?,
        val activeManifestId: Long?,
        val manifestCreatedAt: Long?,
        val manifestHasIdentity: Boolean,
        val now: Long,
    )

    /** Pengecualian 4.2 + batas root, dipakai juga oleh pemulihan. null = path boleh disentuh. */
    fun pathBlock(path: String, scanRoot: File, trashRoot: File): Block? {
        val p: Path = File(path).toPath().normalize()
        val root: Path = scanRoot.toPath().normalize()
        if (!p.startsWith(root) || p == root) return Block.OUTSIDE_ROOT
        if (p.startsWith(trashRoot.toPath().normalize())) return Block.IN_TRASH
        val segs = root.relativize(p).map { it.toString() }
        if (segs.first().equals("Android", ignoreCase = true) || segs.dropLast(1).any { it.startsWith(".") }) return Block.EXCLUDED_DIR
        return null
    }

    fun check(i: Input): Block? {
        pathBlock(i.path, i.scanRoot, i.trashRoot)?.let { return it }
        if (i.symlinkInPath) return Block.SYMLINK
        val st = i.stat ?: return Block.MISSING
        if (!st.isRegular) return Block.NOT_REGULAR
        if (st.size <= 0L) return Block.EMPTY
        val rec = i.record
        if (rec == null || rec.path != i.path) return Block.NOT_VERIFIED
        if (i.now - rec.hashedAt > SESSION_MAX_AGE_MS || rec.hashedAt > i.now + 60_000) return Block.VERIFICATION_EXPIRED
        if (i.activeManifestId == null || rec.manifestId != i.activeManifestId) return Block.MANIFEST_CHANGED
        val created = i.manifestCreatedAt ?: return Block.MANIFEST_TOO_OLD
        if (i.now - created > MANIFEST_MAX_AGE_MS) return Block.MANIFEST_TOO_OLD
        if (!i.manifestHasIdentity) return Block.NOT_IN_MANIFEST
        if (st.size != rec.size || st.lastModified != rec.lastModified) return Block.CHANGED
        return null
    }
}
