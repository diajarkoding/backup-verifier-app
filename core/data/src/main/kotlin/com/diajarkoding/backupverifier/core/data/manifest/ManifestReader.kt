package com.diajarkoding.backupverifier.core.data.manifest

import android.database.sqlite.SQLiteDatabase
import java.io.Closeable
import java.io.File

/**
 * Pembaca manifest read-only (koneksi SQLite sendiri, manifest tidak dimuat ke heap).
 * Dipakai bersama oleh beberapa worker (SQLiteDatabase aman antar-thread).
 */
class ManifestReader(file: File, val partialSpec: String) : Closeable {
    private val db: SQLiteDatabase = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)

    val supportsBvp1: Boolean get() = partialSpec == "BVP1"

    /** Tahap 1. */
    fun hasSize(size: Long): Boolean =
        db.rawQuery("SELECT 1 FROM entry WHERE size = $size LIMIT 1", null).use { it.moveToFirst() }

    /** Tahap 2: rel_path entri pertama dengan (size, partial) sama, atau null. */
    fun findByPartial(size: Long, partial: ByteArray): String? =
        db.rawQuery("SELECT rel_path FROM entry WHERE size = $size AND partial = x'${hex(partial)}' LIMIT 1", null)
            .use { if (it.moveToFirst()) it.getString(0) else null }

    /** Identitas penuh (size, sha256). rel_path entri yang cocok, atau null. */
    fun findByFull(size: Long, sha256: ByteArray): String? =
        db.rawQuery("SELECT rel_path FROM entry WHERE size = $size AND sha256 = x'${hex(sha256)}' LIMIT 1", null)
            .use { if (it.moveToFirst()) it.getString(0) else null }

    /** Jumlah entri backup dengan (size, partial) sama (salinan yang mungkin identik). */
    fun countByPartial(size: Long, partial: ByteArray): Int =
        db.rawQuery("SELECT COUNT(*) FROM entry WHERE size = $size AND partial = x'${hex(partial)}'", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    /** Jumlah entri backup dengan (size, sha256) sama: salinan identik terbukti. */
    fun countByFull(size: Long, sha256: ByteArray): Int =
        db.rawQuery("SELECT COUNT(*) FROM entry WHERE size = $size AND sha256 = x'${hex(sha256)}'", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    /** Entri manifest dengan rel_path sama (untuk label "versi berbeda di backup"). */
    fun hasRelPath(relPath: String): Boolean =
        db.rawQuery("SELECT 1 FROM entry WHERE rel_path = ? LIMIT 1", arrayOf(relPath)).use { it.moveToFirst() }

    override fun close() = db.close()

    private fun hex(b: ByteArray): String {
        val sb = StringBuilder(b.size * 2)
        for (x in b) { sb.append("0123456789abcdef"[(x.toInt() shr 4) and 0xF]); sb.append("0123456789abcdef"[x.toInt() and 0xF]) }
        return sb.toString()
    }
}
