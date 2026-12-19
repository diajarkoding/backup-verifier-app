package com.diajarkoding.backupverifier.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.diajarkoding.backupverifier.core.model.DeleteMethod
import com.diajarkoding.backupverifier.core.model.DeleteOutcome
import com.diajarkoding.backupverifier.core.model.DirState
import com.diajarkoding.backupverifier.core.model.FileStatus
import com.diajarkoding.backupverifier.core.model.ScanSessionState

@Entity(tableName = "manifest")
data class ManifestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val formatVersion: Int,
    val hashAlgo: String,
    val partialSpec: String,
    val createdAt: Long,
    val importedAt: Long,
    val entryCount: Int,
    val fileSha256: ByteArray,
    val dbFileName: String,
)

@Entity(
    tableName = "local_file",
    indices = [Index(value = ["path"], unique = true), Index("size"), Index("status"), Index("scanGen"), Index("parentDir")],
)
data class LocalFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val path: String,
    val relPath: String,
    /** Folder induk relatif terhadap root storage ("" = root). Untuk baris UNREADABLE: folder yang gagal dibaca itu sendiri. */
    @ColumnInfo(defaultValue = "''") val parentDir: String = "",
    val size: Long,
    val lastModified: Long,
    val partialHash: ByteArray?,
    val fullHash: ByteArray?,
    val fullHashedAt: Long?,
    val status: FileStatus,
    val matchedManifestId: Long?,
    val matchedRelPath: String?,
    val scanGen: Int,
    val error: String?,
)

@Entity(tableName = "deletion_log", indices = [Index("batchId"), Index("trashPath")])
data class DeletionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchId: String,
    val originalPath: String,
    val trashPath: String?,
    val size: Long,
    /** null untuk hapus manual (tidak ada bukti backup). */
    val sha256: ByteArray?,
    val manifestId: Long?,
    val manifestRelPath: String?,
    val method: DeleteMethod,
    val requestedAt: Long,
    val completedAt: Long?,
    val outcome: DeleteOutcome,
    val error: String?,
    @ColumnInfo(defaultValue = "VERIFIED") val kind: com.diajarkoding.backupverifier.core.model.DeleteKind = com.diajarkoding.backupverifier.core.model.DeleteKind.VERIFIED,
)

@Entity(tableName = "scan_session")
data class ScanSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scanGen: Int,
    val manifestId: Long,
    val startedAt: Long,
    val finishedAt: Long?,
    val state: ScanSessionState,
    val filesSeen: Long,
    val bytesRead: Long,
)

@Entity(tableName = "dir_state", primaryKeys = ["scanGen", "path"], indices = [Index("scanGen", "state")])
data class DirStateEntity(
    val scanGen: Int,
    val path: String,
    val state: DirState,
)

/** Baris ringkasan status (untuk kartu ringkasan). */
data class StatusCount(val status: FileStatus, val n: Long, val bytes: Long)

/** Kolom ringan untuk cek ulang tambahan (incremental). */
class ExistingFile(
    val path: String,
    val size: Long,
    val lastModified: Long,
    val partialHash: ByteArray?,
    val fullHash: ByteArray?,
    val fullHashedAt: Long?,
    val status: FileStatus,
    val matchedRelPath: String?,
    val error: String?,
)

/** Baris ringkasan per (status, apakah lastModified >= cutoff). Dipetakan ke kategori oleh ResultRules, bukan di SQL. */
data class StatusAgeCount(val status: FileStatus, val isRecent: Int, val n: Long, val bytes: Long)

/** Satu folder di daftar Ringkasan. Pemisahan siap/baru memakai cutoff yang sama dengan kartu. */
data class FolderRow(
    val folder: String,
    val readyFiles: Long, val readyBytes: Long,
    val recentFiles: Long, val recentBytes: Long,
    val probableFiles: Long, val probableBytes: Long,
    val unsafeFiles: Long, val unsafeBytes: Long,
    val totalFiles: Long, val totalBytes: Long,
)

/** Folder terakhir beserta jumlah/ukuran file satu kategori (halaman kategori, folder dulu baru file). */
data class CategoryFolderRow(val folder: String, val n: Long, val bytes: Long)
data class UnsafeRow(val id: Long, val relPath: String, val size: Long, val lastModified: Long, val status: FileStatus)
data class UnsafeExportRow(val id: Long, val relPath: String, val size: Long, val status: FileStatus)

/**
 * Bukti verifikasi penuh DALAM SESI HAPUS (aturan 4.9 no. 1). Sengaja terpisah dari local_file.fullHash/fullHashedAt:
 * yang terakhir juga diisi scan tahap 2 untuk file kecil dan tidak boleh dianggap "hash ulang di sesi hapus yang sama".
 */
@Entity(tableName = "verification", primaryKeys = ["sessionId", "path"])
data class VerificationEntity(
    val sessionId: String,
    val path: String,
    val size: Long,
    val lastModified: Long,
    val sha256: ByteArray,
    val manifestId: Long,
    val manifestRelPath: String,
    val hashedAt: Long,
)

data class Stage3Candidate(val id: Long, val path: String, val relPath: String, val size: Long, val lastModified: Long)
data class CountBytes(val n: Long, val bytes: Long)

data class FolderFileRow(val id: Long, val relPath: String, val size: Long, val lastModified: Long, val status: FileStatus, val grp: Int)
data class GroupIdRow(val id: Long, val size: Long, val recent: Int)
data class GroupTotalRow(val grp: Int, val n: Long, val bytes: Long)
data class OutcomeAgg(val outcome: com.diajarkoding.backupverifier.core.model.DeleteOutcome, val n: Long, val bytes: Long)
data class TrashBatchRow(val batchId: String, val samplePath: String, val n: Long, val bytes: Long, val at: Long)
data class HistoryBatchRow(
    val batchId: String, val method: com.diajarkoding.backupverifier.core.model.DeleteMethod, val at: Long, val n: Long, val bytes: Long,
    val failed: Long, val skipped: Long, val pending: Long, val samplePath: String, val manual: Long = 0,
)

/** File Belum aman yang dimuat tepat sebelum hapus manual; ukuran/mtime dari scan dipakai gerbang untuk mendeteksi perubahan. */
data class ManualCandidate(val path: String, val size: Long, val lastModified: Long, val status: FileStatus)
