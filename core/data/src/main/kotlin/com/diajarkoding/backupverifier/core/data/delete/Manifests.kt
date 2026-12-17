package com.diajarkoding.backupverifier.core.data.delete

import com.diajarkoding.backupverifier.core.data.manifest.ManifestReader

/** Akses baca ke manifest aktif untuk satu sesi hapus. */
interface ManifestAccess {
    val manifestId: Long
    val createdAt: Long
    fun hasIdentity(size: Long, sha256: ByteArray): Boolean
}

class ReaderManifestAccess(override val manifestId: Long, override val createdAt: Long, private val reader: ManifestReader) : ManifestAccess, AutoCloseable {
    override fun hasIdentity(size: Long, sha256: ByteArray) = reader.findByFull(size, sha256) != null
    fun findByFull(size: Long, sha256: ByteArray): String? = reader.findByFull(size, sha256)
    override fun close() = reader.close()
}

/**
 * Konfirmasi hapus permanen. Satu-satunya cara membuatnya adalah [parse] dengan teks persis "HAPUS" (huruf besar, tanpa spasi).
 * API hapus permanen menuntut objek ini, jadi aturan "ketik HAPUS" tidak bisa dilewati dari UI manapun.
 */
@JvmInline
value class PermanentConfirmation private constructor(val text: String) {
    companion object {
        const val REQUIRED = "HAPUS"
        fun parse(input: String): PermanentConfirmation? = if (input == REQUIRED) PermanentConfirmation(input) else null
    }
}
