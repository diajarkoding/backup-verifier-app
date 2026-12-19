package com.diajarkoding.backupverifier.core.data.db

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.diajarkoding.backupverifier.core.model.DeleteMethod
import com.diajarkoding.backupverifier.core.model.DeleteOutcome
import com.diajarkoding.backupverifier.core.model.DirState
import com.diajarkoding.backupverifier.core.model.FileStatus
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

    @Query("SELECT COUNT(*) FROM dir_state WHERE scanGen = :gen AND path = :path AND state = 'PENDING'")
    abstract suspend fun isPending(gen: Int, path: String): Int

    @Query("SELECT COUNT(*) FROM dir_state WHERE scanGen = :gen AND state = 'PENDING'")
    abstract suspend fun countPending(gen: Int): Int

    @Query("SELECT COUNT(*) FROM dir_state WHERE scanGen = :gen AND state = 'DONE'")
    abstract suspend fun countDone(gen: Int): Int

    @Query("SELECT COUNT(*) FROM dir_state WHERE scanGen = :gen AND state = 'DONE'")
    abstract fun observeDirsDone(gen: Int): Flow<Int>

    @Query("SELECT COUNT(*) FROM dir_state WHERE scanGen = :gen")
    abstract fun observeDirsTotal(gen: Int): Flow<Int>

    @Query("UPDATE dir_state SET state = :state WHERE scanGen = :gen AND path = :path")
    abstract suspend fun setDirState(gen: Int, path: String, state: DirState)

    // ---- file
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertFiles(rows: List<LocalFileEntity>)

    @Query(
        "SELECT path, size, lastModified, partialHash, fullHash, fullHashedAt, status, matchedRelPath, error " +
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

    /** Ukuran file yang sudah diperiksa di sesi (scanGen) ini; bertambah selama pindai, juga pada pindai ulang. */
    @Query("SELECT COALESCE(SUM(size), 0) FROM local_file WHERE scanGen = :gen")
    abstract fun observeBytesSeen(gen: Int): Flow<Long>

    /** Ringkasan status file yang sudah diperiksa di sesi (scanGen) ini saja, bukan sisa sesi lama. */
    @Query("SELECT status, COUNT(*) AS n, COALESCE(SUM(size), 0) AS bytes FROM local_file WHERE scanGen = :gen GROUP BY status")
    abstract fun observeStatusSummary(gen: Int): Flow<List<StatusCount>>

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

@Dao
interface ResultsDao {
    /** Grup: 0 = siap dihapus (VERIFIED, lama), 1 = masih baru (VERIFIED), 2 = kemungkinan cocok (perlu tahap 3). */
    @Query(
        "SELECT * FROM (SELECT id, relPath, size, lastModified, status, " +
            "CASE WHEN status = 'VERIFIED' AND lastModified < :cutoff THEN 0 WHEN status = 'VERIFIED' THEN 1 ELSE 2 END AS grp " +
            "FROM local_file WHERE parentDir = :folder AND status IN ('VERIFIED','PROBABLE_MATCH') " +
            "AND (:media = 0 OR (:media = 1 AND (lower(relPath) LIKE '%.jpg' OR lower(relPath) LIKE '%.jpeg' OR lower(relPath) LIKE '%.png' OR lower(relPath) LIKE '%.heic' OR lower(relPath) LIKE '%.webp' OR lower(relPath) LIKE '%.gif')) " +
            "OR (:media = 2 AND (lower(relPath) LIKE '%.mp4' OR lower(relPath) LIKE '%.mov' OR lower(relPath) LIKE '%.mkv' OR lower(relPath) LIKE '%.3gp' OR lower(relPath) LIKE '%.webm')))) " +
            "WHERE (:grp < 0 OR grp = :grp) ORDER BY grp ASC, size DESC, id ASC",
    )
    fun folderFiles(folder: String, cutoff: Long, grp: Int, media: Int): PagingSource<Int, FolderFileRow>

    @Query(
        "SELECT id, size, CASE WHEN lastModified >= :cutoff THEN 1 ELSE 0 END AS recent FROM local_file WHERE parentDir = :folder AND status IN ('VERIFIED','PROBABLE_MATCH') " +
            "AND (CASE WHEN status = 'VERIFIED' AND lastModified < :cutoff THEN 0 WHEN status = 'VERIFIED' THEN 1 ELSE 2 END) = :grp",
    )
    suspend fun folderGroupIds(folder: String, cutoff: Long, grp: Int): List<GroupIdRow>

    @Query(
        "SELECT CASE WHEN status = 'VERIFIED' AND lastModified < :cutoff THEN 0 WHEN status = 'VERIFIED' THEN 1 ELSE 2 END AS grp, " +
            "COUNT(*) AS n, COALESCE(SUM(size), 0) AS bytes FROM local_file WHERE parentDir = :folder AND status IN ('VERIFIED','PROBABLE_MATCH') GROUP BY grp",
    )
    fun observeFolderGroups(folder: String, cutoff: Long): Flow<List<GroupTotalRow>>

    @Query("SELECT * FROM local_file WHERE id = :id")
    suspend fun fileById(id: Long): LocalFileEntity?

    /** Semua baris selain EXCLUDED jatuh ke tepat satu grup; kartu dihitung dari grup ini lewat ResultRules.categoryOf. */
    @Query(
        "SELECT status, CASE WHEN lastModified >= :cutoff THEN 1 ELSE 0 END AS isRecent, COUNT(*) AS n, COALESCE(SUM(size), 0) AS bytes " +
            "FROM local_file GROUP BY status, isRecent",
    )
    fun observeStatusAge(cutoff: Long): Flow<List<StatusAgeCount>>

    @Query(
        "SELECT parentDir AS folder, " +
            "SUM(CASE WHEN status = 'VERIFIED' AND lastModified < :cutoff THEN 1 ELSE 0 END) AS readyFiles, " +
            "SUM(CASE WHEN status = 'VERIFIED' AND lastModified < :cutoff THEN size ELSE 0 END) AS readyBytes, " +
            "SUM(CASE WHEN status = 'VERIFIED' AND lastModified >= :cutoff THEN 1 ELSE 0 END) AS recentFiles, " +
            "SUM(CASE WHEN status = 'VERIFIED' AND lastModified >= :cutoff THEN size ELSE 0 END) AS recentBytes, " +
            "SUM(CASE WHEN status IN ('PROBABLE_MATCH','SIZE_MATCH') THEN 1 ELSE 0 END) AS probableFiles, " +
            "SUM(CASE WHEN status IN ('PROBABLE_MATCH','SIZE_MATCH') THEN size ELSE 0 END) AS probableBytes, " +
            "SUM(CASE WHEN status IN ('NOT_IN_MANIFEST','MISMATCH','CHANGED_SINCE_HASH','UNREADABLE') THEN 1 ELSE 0 END) AS unsafeFiles, " +
            "SUM(CASE WHEN status IN ('NOT_IN_MANIFEST','MISMATCH','CHANGED_SINCE_HASH','UNREADABLE') THEN size ELSE 0 END) AS unsafeBytes, " +
            "COUNT(*) AS totalFiles, COALESCE(SUM(size), 0) AS totalBytes " +
            "FROM local_file WHERE status <> 'EXCLUDED' GROUP BY parentDir ORDER BY totalBytes DESC, parentDir ASC",
    )
    fun folders(cutoff: Long): PagingSource<Int, FolderRow>

    @Query("SELECT status, 0 AS isRecent, COUNT(*) AS n, COALESCE(SUM(size), 0) AS bytes FROM local_file WHERE status IN (:statuses) GROUP BY status")
    fun observeUnsafeCounts(statuses: List<FileStatus>): Flow<List<StatusAgeCount>>

    @Query("SELECT id, relPath, size, lastModified, status FROM local_file WHERE status = :status ORDER BY size DESC, id ASC")
    fun unsafeByStatus(status: FileStatus): PagingSource<Int, UnsafeRow>

    /** Folder terakhir yang memuat file satu kategori (status + rentang mtime dari ResultRules.filterFor), terbesar dulu. */
    @Query(
        "SELECT parentDir AS folder, COUNT(*) AS n, COALESCE(SUM(size), 0) AS bytes FROM local_file " +
            "WHERE status IN (:statuses) AND lastModified >= :minMtime AND lastModified < :maxMtime GROUP BY parentDir ORDER BY bytes DESC, parentDir ASC",
    )
    fun categoryFolders(statuses: List<String>, minMtime: Long, maxMtime: Long): PagingSource<Int, CategoryFolderRow>

    /** Folder untuk satu alasan "Belum aman". */
    @Query("SELECT parentDir AS folder, COUNT(*) AS n, COALESCE(SUM(size), 0) AS bytes FROM local_file WHERE status = :status GROUP BY parentDir ORDER BY bytes DESC, parentDir ASC")
    fun unsafeFolders(status: FileStatus): PagingSource<Int, CategoryFolderRow>

    @Query("SELECT id, relPath, size, lastModified, status FROM local_file WHERE status = :status AND parentDir = :folder ORDER BY size DESC, id ASC")
    fun unsafeInFolder(status: FileStatus, folder: String): PagingSource<Int, UnsafeRow>

    /** Untuk ekspor CSV: keyset per id, tidak memuat semua baris sekaligus. */
    @Query("SELECT id, relPath, size, status FROM local_file WHERE status IN (:statuses) AND id > :afterId ORDER BY id ASC LIMIT :limit")
    suspend fun unsafeBatch(statuses: List<FileStatus>, afterId: Long, limit: Int): List<UnsafeExportRow>
}

@Dao
interface DeleteDao {
    /** Sampah dikelompokkan per batch (layar Sampah). */
    @Query(
        "SELECT batchId, MIN(originalPath) AS samplePath, COUNT(*) AS n, COALESCE(SUM(size), 0) AS bytes, MIN(requestedAt) AS at FROM deletion_log t " +
            "WHERE t.method = 'TRASH' AND t.outcome = 'OK' AND t.trashPath IS NOT NULL AND NOT EXISTS (" +
            "SELECT 1 FROM deletion_log r WHERE r.trashPath = t.trashPath AND r.method IN ('RESTORE','DELETE_PERMANENT') AND r.outcome = 'OK' AND r.id > t.id) " +
            "GROUP BY batchId ORDER BY MAX(id) DESC",
    )
    fun trashBatches(): PagingSource<Int, TrashBatchRow>

    /** Riwayat per batch+metode. [filter]: 0 semua, 1 sampah, 2 permanen, 3 gagal/dilewati. */
    @Query(
        "SELECT batchId, method, MIN(requestedAt) AS at, COUNT(*) AS n, COALESCE(SUM(size), 0) AS bytes, " +
            "SUM(CASE WHEN outcome = 'FAILED' THEN 1 ELSE 0 END) AS failed, SUM(CASE WHEN outcome = 'SKIPPED_CHANGED' THEN 1 ELSE 0 END) AS skipped, " +
            "SUM(CASE WHEN outcome = 'PENDING' THEN 1 ELSE 0 END) AS pending, MIN(originalPath) AS samplePath, " +
            "SUM(CASE WHEN kind = 'MANUAL_UNVERIFIED' THEN 1 ELSE 0 END) AS manual FROM deletion_log " +
            "WHERE (:filter = 0 OR (:filter = 1 AND method = 'TRASH') OR (:filter = 2 AND method = 'DELETE_PERMANENT') OR (:filter = 3 AND outcome IN ('FAILED','SKIPPED_CHANGED'))) " +
            "GROUP BY batchId, method ORDER BY MAX(id) DESC",
    )
    fun historyBatches(filter: Int): PagingSource<Int, HistoryBatchRow>

    @Query("SELECT * FROM deletion_log WHERE batchId = :batchId AND method = :method ORDER BY id ASC")
    fun batchRows(batchId: String, method: DeleteMethod): PagingSource<Int, DeletionLogEntity>

    /** Ringkasan satu batch hapus per outcome (layar Hasil). */
    @Query("SELECT outcome, COUNT(*) AS n, COALESCE(SUM(size), 0) AS bytes FROM deletion_log WHERE batchId = :batchId AND method <> 'RESTORE' GROUP BY outcome")
    suspend fun batchSummary(batchId: String): List<OutcomeAgg>

    @Query("SELECT method FROM deletion_log WHERE batchId = :batchId AND method <> 'RESTORE' LIMIT 1")
    suspend fun batchMethod(batchId: String): DeleteMethod?

    /** Isi batch yang masih ada di sampah (untuk URUNGKAN). */
    @Query(
        "SELECT * FROM deletion_log t WHERE t.batchId = :batchId AND t.method = 'TRASH' AND t.outcome = 'OK' AND t.trashPath IS NOT NULL AND NOT EXISTS (" +
            "SELECT 1 FROM deletion_log r WHERE r.trashPath = t.trashPath AND r.method IN ('RESTORE','DELETE_PERMANENT') AND r.outcome = 'OK' AND r.id > t.id) ORDER BY t.id ASC",
    )
    suspend fun batchTrashRows(batchId: String): List<DeletionLogEntity>

    // ---- deletion_log
    @Insert suspend fun insertLog(e: DeletionLogEntity): Long

    @Query("UPDATE deletion_log SET outcome = :outcome, completedAt = :at, error = :error WHERE id = :id")
    suspend fun finishLog(id: Long, outcome: DeleteOutcome, at: Long, error: String?)

    @Query("SELECT * FROM deletion_log WHERE outcome = 'PENDING' ORDER BY id ASC")
    suspend fun pendingLogs(): List<DeletionLogEntity>

    @Query("SELECT * FROM deletion_log WHERE id = :id")
    suspend fun log(id: Long): DeletionLogEntity?

    @Query("SELECT * FROM deletion_log ORDER BY id DESC")
    fun history(): PagingSource<Int, DeletionLogEntity>

    @Query("SELECT * FROM deletion_log WHERE id > :afterId ORDER BY id ASC LIMIT :limit")
    suspend fun historyBatch(afterId: Long, limit: Int): List<DeletionLogEntity>

    /** Isi sampah: baris TRASH yang OK dan belum diikuti RESTORE/DELETE_PERMANENT yang OK untuk trashPath yang sama. */
    @Query(
        "SELECT * FROM deletion_log t WHERE t.method = 'TRASH' AND t.outcome = 'OK' AND t.trashPath IS NOT NULL AND NOT EXISTS (" +
            "SELECT 1 FROM deletion_log r WHERE r.trashPath = t.trashPath AND r.method IN ('RESTORE','DELETE_PERMANENT') AND r.outcome = 'OK' AND r.id > t.id) " +
            "ORDER BY t.id DESC",
    )
    fun trashItems(): PagingSource<Int, DeletionLogEntity>

    @Query(
        "SELECT * FROM deletion_log t WHERE t.method = 'TRASH' AND t.outcome = 'OK' AND t.trashPath IS NOT NULL AND t.id > :afterId AND NOT EXISTS (" +
            "SELECT 1 FROM deletion_log r WHERE r.trashPath = t.trashPath AND r.method IN ('RESTORE','DELETE_PERMANENT') AND r.outcome = 'OK' AND r.id > t.id) " +
            "ORDER BY t.id ASC LIMIT :limit",
    )
    suspend fun trashBatch(afterId: Long, limit: Int): List<DeletionLogEntity>

    @Query(
        "SELECT COUNT(*) AS n, COALESCE(SUM(t.size), 0) AS bytes FROM deletion_log t WHERE t.method = 'TRASH' AND t.outcome = 'OK' AND t.trashPath IS NOT NULL AND NOT EXISTS (" +
            "SELECT 1 FROM deletion_log r WHERE r.trashPath = t.trashPath AND r.method IN ('RESTORE','DELETE_PERMANENT') AND r.outcome = 'OK' AND r.id > t.id)",
    )
    fun observeTrashCount(): Flow<CountBytes>

    // ---- verification
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertVerification(v: VerificationEntity)

    @Query("SELECT * FROM verification WHERE sessionId = :session AND path = :path")
    suspend fun verification(session: String, path: String): VerificationEntity?

    @Query("DELETE FROM verification WHERE sessionId <> :keep") suspend fun dropOtherSessions(keep: String)

    @Query("SELECT COUNT(*) AS n, COALESCE(SUM(size), 0) AS bytes FROM verification WHERE sessionId = :session AND lastModified < :cutoff")
    fun observeVerifiedOld(session: String, cutoff: Long): Flow<CountBytes>

    @Query("SELECT COUNT(*) AS n, COALESCE(SUM(size), 0) AS bytes FROM verification WHERE sessionId = :session AND lastModified >= :cutoff")
    fun observeVerifiedRecent(session: String, cutoff: Long): Flow<CountBytes>

    @Query("SELECT * FROM verification WHERE sessionId = :session AND path > :afterPath AND (:includeRecent = 1 OR lastModified < :cutoff) ORDER BY path ASC LIMIT :limit")
    suspend fun verifiedBatch(session: String, afterPath: String, includeRecent: Int, cutoff: Long, limit: Int): List<VerificationEntity>

    @Query("SELECT path FROM verification WHERE sessionId = :session ORDER BY path ASC LIMIT :limit")
    suspend fun verifiedSample(session: String, limit: Int): List<String>

    // ---- local_file (tahap 3 dan sesudah aksi)
    @Query(
        "SELECT id, path, relPath, size, lastModified FROM local_file WHERE id > :afterId AND status IN ('PROBABLE_MATCH','VERIFIED') " +
            "AND (:includeRecent = 1 OR lastModified < :cutoff) AND (:folder IS NULL OR parentDir = :folder) ORDER BY id ASC LIMIT :limit",
    )
    suspend fun stage3Batch(afterId: Long, includeRecent: Int, cutoff: Long, folder: String?, limit: Int): List<Stage3Candidate>

    @Query(
        "SELECT COUNT(*) AS n, COALESCE(SUM(size), 0) AS bytes FROM local_file WHERE status IN ('PROBABLE_MATCH','VERIFIED') " +
            "AND (:includeRecent = 1 OR lastModified < :cutoff) AND (:folder IS NULL OR parentDir = :folder)",
    )
    suspend fun stage3Scope(includeRecent: Int, cutoff: Long, folder: String?): CountBytes

    @Query("UPDATE local_file SET status = :status, fullHash = :full, fullHashedAt = :at, matchedRelPath = :rel, matchedManifestId = :mid, error = :error WHERE path = :path")
    suspend fun updateStage3(path: String, status: FileStatus, full: ByteArray?, at: Long?, rel: String?, mid: Long?, error: String?)

    @Query("DELETE FROM local_file WHERE path = :path") suspend fun deleteLocalByPath(path: String)

    // ---- hapus manual (file Belum aman)
    @Query("SELECT path, size, lastModified, status FROM local_file WHERE status IN (:statuses) AND parentDir = :folder AND path > :afterPath ORDER BY path ASC LIMIT :limit")
    suspend fun manualByFolder(statuses: List<FileStatus>, folder: String, afterPath: String, limit: Int): List<ManualCandidate>

    @Query("SELECT path, size, lastModified, status FROM local_file WHERE status IN (:statuses) AND id IN (:ids) ORDER BY path ASC")
    suspend fun manualByIds(statuses: List<FileStatus>, ids: List<Long>): List<ManualCandidate>

    @Query("SELECT status FROM local_file WHERE path = :path") suspend fun localStatus(path: String): FileStatus?
}
