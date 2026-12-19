package com.diajarkoding.backupverifier.core.data

import com.diajarkoding.backupverifier.core.data.db.DeleteDao
import com.diajarkoding.backupverifier.core.model.Csv
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Ekspor riwayat (`deletion_log`) ke CSV (FR-24). Dibaca per halaman, ditulis langsung ke stream. */
class HistoryCsvExporter @Inject constructor(private val dao: DeleteDao) {
    suspend fun export(out: OutputStream, pageSize: Int = 1000): Int {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val w = out.bufferedWriter(Charsets.UTF_8)
        w.write(Csv.row("waktu_utc", "metode", "hasil", "path_asal", "path_sampah", "ukuran_byte", "sha256", "manifest_id", "path_di_manifest", "batch", "keterangan", "jenis"))
        var after = 0L; var n = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val page = dao.historyBatch(after, pageSize)
            if (page.isEmpty()) break
            for (r in page) {
                w.write(Csv.row(fmt.format(Date(r.completedAt ?: r.requestedAt)), r.method.name, r.outcome.name, r.originalPath, r.trashPath, r.size.toString(),
                    r.sha256?.joinToString("") { "%02x".format(it) }, r.manifestId?.toString(), r.manifestRelPath, r.batchId, r.error, r.kind.name))
                n++
            }
            after = page.last().id
        }
        w.flush()
        return n
    }
}
