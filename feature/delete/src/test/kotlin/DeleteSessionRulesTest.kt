import com.diajarkoding.backupverifier.feature.delete.Local
import com.diajarkoding.backupverifier.core.designsystem.UiText
import com.diajarkoding.backupverifier.feature.delete.Phase
import com.diajarkoding.backupverifier.feature.delete.invalidatedBySelectionChange
import com.diajarkoding.backupverifier.feature.delete.verifyIncludeRecent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DeleteSessionRulesTest {
    // Temuan 1: sakelar pengguna tidak boleh berubah karena pilihan berisi file baru.
    @Test fun tanpa_pilihan_mengikuti_sakelar_pengguna() {
        assertFalse(verifyIncludeRecent(userSwitch = false, selectionEmpty = true, selectionHasRecent = true))
        assertTrue(verifyIncludeRecent(userSwitch = true, selectionEmpty = true, selectionHasRecent = false))
    }

    @Test fun dengan_pilihan_hanya_ditentukan_isi_pilihan_bukan_sakelar() {
        assertTrue(verifyIncludeRecent(userSwitch = false, selectionEmpty = false, selectionHasRecent = true))
        assertFalse(verifyIncludeRecent(userSwitch = true, selectionEmpty = false, selectionHasRecent = false))
    }

    @Test fun cakupan_sesi_terpisah_dari_sakelar_pengguna() {
        val l = Local(includeRecent = false)
        val verifying = l.copy(sessionIncludeRecent = verifyIncludeRecent(l.includeRecent, false, true))
        assertTrue(verifying.sessionIncludeRecent)
        assertFalse("sakelar pengguna harus tetap mati", verifying.includeRecent)
        // Sesudah pilihan dibersihkan & sesi dibuang, verifikasi 'semua kandidat' berikutnya tidak menyertakan file baru.
        assertFalse(verifyIncludeRecent(verifying.includeRecent, selectionEmpty = true, selectionHasRecent = false))
    }

    // Temuan 3: pilihan berubah setelah verifikasi → sesi dibuang.
    @Test fun pilihan_berubah_saat_VERIFIED_membuang_sesi() {
        val l = Local(phase = Phase.VERIFIED, session = "s1", sessionIncludeRecent = true, verifySummary = UiText.Plain("x")).invalidatedBySelectionChange()
        assertEquals(Phase.IDLE, l.phase)
        assertNull(l.session)
        assertNull(l.verifySummary)
        assertFalse(l.sessionIncludeRecent)
    }

    @Test fun fase_lain_tidak_disentuh() {
        for (p in listOf(Phase.IDLE, Phase.VERIFYING, Phase.DELETING, Phase.DONE)) {
            val l = Local(phase = p, session = "s1")
            assertSame("fase $p", l, l.invalidatedBySelectionChange())
        }
    }
}
