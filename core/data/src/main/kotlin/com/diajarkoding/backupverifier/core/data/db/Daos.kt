package com.diajarkoding.backupverifier.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.diajarkoding.backupverifier.core.model.DirState
import kotlinx.coroutines.flow.Flow

@Dao
interface ManifestDao {
    @Query("SELECT * FROM manifest ORDER BY id DESC LIMIT 1")
    fun observeActive(): Flow<ManifestEntity?>

    @Query("SELECT * FROM manifest ORDER BY id DESC LIMIT 1")
    suspend fun active(): ManifestEntity?

    @Insert suspend fun insert(m: ManifestEntity): Long

    @Query("DELETE FROM manifest") suspend fun deleteAll()
}

@Dao
abstract class ScanDao {
    // ---- sesi
    @Query("SELECT * FROM scan_session ORDER BY id DESC LIMIT 1")
    abstract fun observeLatestSession(): Flow<ScanSessionEntity?>

    @Query("SELECT * FROM scan_session ORDER BY id DESC LIMIT 1")
    abstract suspend fun latestSession(): ScanSessionEntity?

    @Query("SELECT COALESCE(MAX(scanGen), 0) FROM scan_session")
    abstract suspend fun maxGen(): Int

    @Insert abstract suspend fun insertSession(s: ScanSessionEntity): Long

    @Query("UPDATE scan_session SET state = :state, filesSeen = :files, bytesRead = :bytes WHERE id = :id")
    abstract suspend fun updateSession(id: Long, state: com.diajarkoding.backupverifier.core.model.ScanSessionState, files: Long, bytes: Long)

    // ---- direktori (checkpoint)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertDirs(dirs: List<DirStateEntity>)

    @Query("SELECT path FROM dir_state WHERE scanGen = :gen AND state = 'PENDING' LIMIT :limit")
    abstract suspend fun pendingDirs(gen: Int, limit: Int): List<String>

    @Query("SELECT COUNT(*) FROM dir_state WHERE scanGen = :gen AND state = 'PENDING'")
    abstract suspend fun countPending(gen: Int): Int

    @Query("SELECT COUNT(*) FROM dir_state WHERE scanGen = :gen AND state = 'DONE'")
    abstract suspend fun countDone(gen: Int): Int

    @Query("UPDATE dir_state SET state = :state WHERE scanGen = :gen AND path = :path")
    abstract suspend fun setDirState(gen: Int, path: String, state: DirState)

    // ---- file
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertFiles(rows: List<LocalFileEntity>)

    @Query(
        "SELECT path, size, lastModified, partialHash, fullHash, fullHashedAt, status, matchedRelPath " +
            "FROM local_file WHERE path IN (:paths)",
    )
    abstract suspend fun existing(paths: List<String>): List<ExistingFile>

    /** Satu transaksi: baris file + subdirektori baru + (opsional) tandai direktori DONE. */
    @Transaction
    open suspend fun commit(gen: Int, rows: List<LocalFileEntity>, newDirs: List<DirStateEntity>, doneDir: String?) {
        if (rows.isNotEmpty()) upsertFiles(rows)
        if (newDirs.isNotEmpty()) insertDirs(newDirs)
        if (doneDir != null) setDirState(gen, doneDir, DirState.DONE)
    }

    @Query("DELETE FROM local_file WHERE scanGen < :gen")
    abstract suspend fun deleteStale(gen: Int): Int

    @Transaction
    open suspend fun finish(session: ScanSessionEntity, now: Long, files: Long, bytes: Long) {
        deleteStale(session.scanGen)
        markFinished(session.id, now, files, bytes)
    }

    @Query("UPDATE scan_session SET state = 'FINISHED', finishedAt = :now, filesSeen = :files, bytesRead = :bytes WHERE id = :id")
    abstract suspend fun markFinished(id: Long, now: Long, files: Long, bytes: Long)

    @Query("SELECT status, COUNT(*) AS n, COALESCE(SUM(size), 0) AS bytes FROM local_file GROUP BY status")
    abstract fun observeStatusSummary(): Flow<List<StatusCount>>

    @Query("SELECT COUNT(*) FROM local_file WHERE status = 'VERIFIED' AND size > 49152")
    abstract suspend fun countVerifiedAboveSmallLimit(): Int

    @Query("SELECT * FROM local_file") abstract suspend fun allFiles(): List<LocalFileEntity>

    @Query("SELECT path FROM dir_state WHERE scanGen = :gen AND state = 'DONE'")
    abstract suspend fun doneDirs(gen: Int): List<String>

    @Query("DELETE FROM local_file") abstract suspend fun clearFiles()
    @Query("DELETE FROM dir_state") abstract suspend fun clearDirs()
    @Query("DELETE FROM scan_session") abstract suspend fun clearSessions()

    @Transaction
    open suspend fun clearAll() { clearFiles(); clearDirs(); clearSessions() }
}
