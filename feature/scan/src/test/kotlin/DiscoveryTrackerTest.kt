import com.diajarkoding.backupverifier.feature.scan.DiscoveryTracker
import com.diajarkoding.backupverifier.core.model.Format
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoveryTrackerTest {
    @Test fun mulai_sesi_dianggap_menemukan_folder() {
        assertTrue(DiscoveryTracker().update(1, 1, 0))
    }

    @Test fun selama_total_terus_naik_tetap_menemukan() {
        val d = DiscoveryTracker(settleMs = 3_000)
        var total = 10; var t = 0L
        repeat(20) { total += 5; t += 1_000; assertTrue(d.update(1, total, t)) }
    }

    @Test fun total_stabil_selama_jendela_beralih_ke_determinate() {
        val d = DiscoveryTracker(settleMs = 3_000)
        d.update(1, 100, 0)
        assertTrue(d.update(1, 100, 2_999))
        assertFalse(d.update(1, 100, 3_000))
    }

    @Test fun pertumbuhan_kecil_setelah_stabil_tidak_membalik_status() {
        val d = DiscoveryTracker(settleMs = 3_000, regrowFraction = 0.05)
        d.update(1, 1000, 0); d.update(1, 1000, 3_000)
        assertFalse(d.update(1, 1020, 4_000)) // +2% < 5%
    }

    @Test fun pertumbuhan_besar_setelah_stabil_kembali_menemukan_lalu_stabil_lagi() {
        val d = DiscoveryTracker(settleMs = 3_000, regrowFraction = 0.05)
        d.update(1, 1000, 0); d.update(1, 1000, 3_000)
        assertTrue(d.update(1, 1200, 4_000))
        assertFalse(d.update(1, 1200, 7_000))
    }

    @Test fun sesi_baru_mulai_menemukan_lagi() {
        val d = DiscoveryTracker(settleMs = 3_000)
        d.update(1, 100, 0); d.update(1, 100, 5_000)
        assertTrue(d.update(2, 1, 6_000))
    }

    @Test fun format_laju_file_mengikuti_locale() {
        val old = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("id-ID"))
            assertEquals("1.250", Format.rate(1249.6))
            java.util.Locale.setDefault(java.util.Locale.US)
            assertEquals("1,250", Format.rate(1249.6))
            assertEquals("0", Format.rate(0.0))
        } finally { java.util.Locale.setDefault(old) }
    }
}
