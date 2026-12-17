import com.diajarkoding.backupverifier.core.model.Csv
import com.diajarkoding.backupverifier.core.model.FileStatus
import com.diajarkoding.backupverifier.core.model.ResultCategory
import com.diajarkoding.backupverifier.core.model.ResultRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ResultRulesTest {
    private val now = 1_800_000_000_000L
    private val cut = ResultRules.cutoff(now, 30)

    @Test fun verified_lama_siap_baru_dipisah() {
        assertEquals(ResultCategory.READY, ResultRules.categoryOf(FileStatus.VERIFIED, cut - 1, cut))
        assertEquals(ResultCategory.RECENT, ResultRules.categoryOf(FileStatus.VERIFIED, cut, cut)) // tepat di batas = masih baru
        assertEquals(ResultCategory.RECENT, ResultRules.categoryOf(FileStatus.VERIFIED, now, cut))
    }

    @Test fun hanya_VERIFIED_yang_bisa_siap_hapus() {
        for (s in FileStatus.entries) {
            val c = ResultRules.categoryOf(s, 0, cut)
            assertEquals("$s", s == FileStatus.VERIFIED, c == ResultCategory.READY)
        }
        assertEquals(ResultCategory.PROBABLE, ResultRules.categoryOf(FileStatus.PROBABLE_MATCH, 0, cut))
        assertEquals(ResultCategory.UNSAFE, ResultRules.categoryOf(FileStatus.MISMATCH, 0, cut))
    }

    @Test fun setiap_status_tepat_satu_kategori_dan_cocok_dengan_filter() {
        for (s in FileStatus.entries) for (m in listOf(0L, cut - 1, cut, now)) {
            val cat = ResultRules.categoryOf(s, m, cut)
            val hits = ResultCategory.entries.filter { c -> ResultRules.filterFor(c, cut).let { f -> s.name in f.statuses && m >= f.minMtime && m < f.maxMtime } }
            assertEquals("$s mtime=$m", listOf(cat), hits)
        }
    }

    @Test fun hari_baru_dibatasi_0_sampai_90() {
        assertEquals(now, ResultRules.cutoff(now, -5))
        assertEquals(now - 90 * ResultRules.DAY_MS, ResultRules.cutoff(now, 500))
    }

    @Test fun csv_escape() {
        assertEquals("a,b\r\n", Csv.row("a", "b"))
        assertEquals("\"x,y\",\"say \"\"hi\"\"\",\"l1\nl2\",\r\n", Csv.row("x,y", "say \"hi\"", "l1\nl2", null))
        assertFalse(Csv.field("plain").contains('"'))
    }
}
