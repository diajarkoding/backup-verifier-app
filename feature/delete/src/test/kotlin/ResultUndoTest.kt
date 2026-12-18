import com.diajarkoding.backupverifier.core.designsystem.UiText
import com.diajarkoding.backupverifier.feature.delete.R
import com.diajarkoding.backupverifier.feature.delete.ResultUi
import com.diajarkoding.backupverifier.feature.delete.afterUndo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultUndoTest {
    private val base = ResultUi(loading = false, batchId = "b1", ok = 120, okBytes = 3_000_000_000, undoing = true)

    @Test fun pulihkan_semua_menandai_undone_dan_sisa_nol() {
        val u = base.afterUndo(remaining = 0, ok = 120, failed = 0, refused = null)
        assertTrue(u.undone); assertEquals(0L, u.inTrash); assertFalse(u.canUndo); assertFalse(u.undoing)
    }

    @Test fun pemulihan_parsial_menampilkan_sisa_dan_masih_bisa_diulang() {
        val u = base.afterUndo(remaining = 10, ok = 110, failed = 10, refused = null)
        assertFalse(u.undone); assertEquals(10L, u.inTrash); assertTrue(u.canUndo)
        val rest = (u.message as UiText.Res).args[2] as UiText.Res
        assertEquals(R.string.delete_restored_remaining, rest.id)
    }

    @Test fun ditolak_tidak_menandai_undone_dan_boleh_dicoba_lagi() {
        val u = base.afterUndo(remaining = 120, ok = 0, failed = 0, refused = "operasi lain berjalan")
        assertFalse(u.undone); assertTrue(u.canUndo); assertEquals(R.string.delete_refused, (u.message as UiText.Res).id)
    }

    @Test fun belum_dihitung_ulang_tetap_bisa_urungkan() {
        assertTrue(base.copy(undoing = false).canUndo)
    }
}
