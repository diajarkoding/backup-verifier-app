import com.diajarkoding.backupverifier.feature.scan.MonotonicFraction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonotonicFractionTest {
    @Test fun nilai_mentah_yang_turun_tidak_menurunkan_tampilan() {
        val m = MonotonicFraction()
        // urutan nyata dari Realme X: total folder bertambah saat folder baru ditemukan
        val shown = listOf(0.67f, 0.33f, 0.30f, 0.61f, 0.89f, 1f).map { m.next(1, it) }
        assertEquals(listOf(0.67f, 0.67f, 0.67f, 0.67f, 0.89f, 1f), shown)
    }

    @Test fun nilai_naik_diteruskan_apa_adanya() {
        val m = MonotonicFraction()
        assertEquals(0.1f, m.next(1, 0.1f)); assertEquals(0.5f, m.next(1, 0.5f))
    }

    @Test fun sesi_baru_mulai_dari_nol() {
        val m = MonotonicFraction()
        m.next(1, 1f)
        assertEquals(0.2f, m.next(2, 0.2f))
    }

    @Test fun null_tidak_menghapus_riwayat_sesi_yang_sama() {
        val m = MonotonicFraction()
        m.next(1, 0.6f)
        assertNull(m.next(1, null))
        assertEquals(0.6f, m.next(1, 0.4f))
    }
}
