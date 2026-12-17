package com.diajarkoding.backupverifier.core.data.delete

import com.diajarkoding.backupverifier.core.data.db.DeleteDao
import com.diajarkoding.backupverifier.core.model.DeleteMethod
import com.diajarkoding.backupverifier.core.model.DeleteOutcome

/**
 * Rekonsiliasi baris `PENDING` (proses mati di antara "catat niat" dan "catat hasil"). Hanya membaca keadaan file dan
 * menulis log; TIDAK PERNAH memindah atau menghapus file. Dijalankan sebelum aksi baru apa pun.
 *
 * | Metode  | asal | sampah | hasil |
 * | TRASH   | tidak ada | ada | OK |
 * | TRASH   | ada | tidak ada | FAILED (aksi belum terjadi) |
 * | TRASH   | ada | ada | FAILED + tanda, tidak ada yang dihapus |
 * | TRASH   | tidak ada | tidak ada | FAILED (hilang) |
 * | RESTORE | kebalikan dari TRASH |
 * | DELETE_PERMANENT | target tidak ada -> OK; ada -> FAILED |
 */
class Reconciler(private val dao: DeleteDao, private val clock: () -> Long = System::currentTimeMillis) {
    data class Report(val resolvedOk: Int, val resolvedFailed: Int)

    suspend fun run(): Report {
        var ok = 0; var failed = 0
        for (row in dao.pendingLogs()) {
            val orig = Fs.existsNoFollow(row.originalPath)
            val trash = row.trashPath?.let { Fs.existsNoFollow(it) } ?: false
            val (outcome, msg) = when (row.method) {
                DeleteMethod.TRASH -> when {
                    !orig && trash -> DeleteOutcome.OK to "direkonsiliasi: file ada di sampah"
                    orig && !trash -> DeleteOutcome.FAILED to "direkonsiliasi: aksi belum terjadi, file masih di tempat asal"
                    orig && trash -> DeleteOutcome.FAILED to "direkonsiliasi: DITANDAI, file ada di asal dan di sampah; tidak ada yang dihapus"
                    else -> DeleteOutcome.FAILED to "direkonsiliasi: HILANG, file tidak ada di asal maupun di sampah"
                }
                DeleteMethod.RESTORE -> when {
                    orig && !trash -> DeleteOutcome.OK to "direkonsiliasi: file sudah kembali ke asal"
                    !orig && trash -> DeleteOutcome.FAILED to "direkonsiliasi: pemulihan belum terjadi, file masih di sampah"
                    orig && trash -> DeleteOutcome.FAILED to "direkonsiliasi: DITANDAI, file ada di asal dan di sampah; tidak ada yang dihapus"
                    else -> DeleteOutcome.FAILED to "direkonsiliasi: HILANG, file tidak ada di asal maupun di sampah"
                }
                DeleteMethod.DELETE_PERMANENT -> {
                    val target = row.trashPath ?: row.originalPath
                    if (!Fs.existsNoFollow(target)) DeleteOutcome.OK to "direkonsiliasi: file sudah terhapus"
                    else DeleteOutcome.FAILED to "direkonsiliasi: file masih ada, penghapusan belum terjadi"
                }
            }
            dao.finishLog(row.id, outcome, clock(), msg)
            // file memang sudah pergi dari asalnya: buang baris scan-nya agar kartu tidak menghitung file yang tidak ada
            if (outcome == DeleteOutcome.OK && row.method != DeleteMethod.RESTORE) dao.deleteLocalByPath(row.originalPath)
            if (outcome == DeleteOutcome.OK) ok++ else failed++
        }
        return Report(ok, failed)
    }
}
