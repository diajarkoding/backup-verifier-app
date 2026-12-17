package com.diajarkoding.backupverifier.core.data.db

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
    indices = [Index(value = ["path"], unique = true), Index("size"), Index("status"), Index("scanGen")],
)
data class LocalFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val path: String,
    val relPath: String,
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

@Entity(tableName = "deletion_log", indices = [Index("batchId")])
data class DeletionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchId: String,
    val originalPath: String,
    val trashPath: String?,
    val size: Long,
    val sha256: ByteArray,
    val manifestId: Long,
    val manifestRelPath: String,
    val method: DeleteMethod,
    val requestedAt: Long,
    val completedAt: Long?,
    val outcome: DeleteOutcome,
    val error: String?,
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
)
