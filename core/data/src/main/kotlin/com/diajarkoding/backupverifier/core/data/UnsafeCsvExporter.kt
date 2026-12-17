package com.diajarkoding.backupverifier.core.data

import com.diajarkoding.backupverifier.core.data.db.ResultsDao
import com.diajarkoding.backupverifier.core.model.Csv
import com.diajarkoding.backupverifier.core.model.UnsafeReason
import java.io.OutputStream
import javax.inject.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Ekspor daftar "Belum aman" ke CSV (FR-26/27). Path RELATIF terhadap root storage. Dibaca per halaman (keyset id),
 * ditulis langsung ke stream, jadi memori tetap kecil walau puluhan ribu baris. Hanya menulis ke stream yang diberikan pemanggil.
 */
class UnsafeCsvExporter @Inject constructor(private val dao: ResultsDao) {
    /** @return jumlah baris data yang ditulis (tanpa header). */
    suspend fun export(out: OutputStream, reasons: List<UnsafeReason> = UnsafeReason.entries, pageSize: Int = 1000): Int {
        val statuses = reasons.map { it.status }
        val w = out.bufferedWriter(Charsets.UTF_8)
        w.write(Csv.row("path_relatif", "ukuran_byte", "alasan"))
        var after = 0L
        var n = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val page = dao.unsafeBatch(statuses, after, pageSize)
            if (page.isEmpty()) break
            for (r in page) {
                w.write(Csv.row(r.relPath, r.size.toString(), UnsafeReason.of(r.status)?.csvCode ?: r.status.name))
                n++
            }
            after = page.last().id
        }
        w.flush()
        return n
    }
}
