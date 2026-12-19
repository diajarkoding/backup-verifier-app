import com.diajarkoding.backupverifier.feature.results.PreviewKind
import com.diajarkoding.backupverifier.feature.results.PreviewRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewRulesTest {
    @Test fun jenis_dari_ekstensi_tanpa_peduli_huruf_besar() {
        assertEquals(PreviewKind.IMAGE, PreviewRules.kindOf("IMG_1.JPG"))
        assertEquals(PreviewKind.VIDEO, PreviewRules.kindOf("a.b.mp4"))
        assertEquals(PreviewKind.AUDIO, PreviewRules.kindOf("x.m4a"))
        assertEquals(PreviewKind.PDF, PreviewRules.kindOf("laporan.pdf"))
        assertEquals(PreviewKind.TEXT, PreviewRules.kindOf("catatan.TXT"))
        assertEquals(PreviewKind.NONE, PreviewRules.kindOf("arsip.zip"))
        assertEquals(PreviewKind.NONE, PreviewRules.kindOf("tanpa_ekstensi"))
    }

    @Test fun mime_dikenal_dan_tidak_dikenal() {
        assertEquals("image/jpeg", PreviewRules.mimeOf("a.JPEG"))
        assertEquals("application/pdf", PreviewRules.mimeOf("a.pdf"))
        assertEquals("application/vnd.openxmlformats-officedocument.wordprocessingml.document", PreviewRules.mimeOf("a.docx"))
        assertNull(PreviewRules.mimeOf("a.xyz"))
    }

    @Test fun hanya_file_di_dalam_root_dan_bukan_sampah_yang_boleh_dibagikan() {
        val root = "/storage/emulated/0"
        assertTrue(PreviewRules.shareable("$root/DCIM/a.jpg", root))
        assertTrue(PreviewRules.shareable("$root/DCIM/a.jpg", "$root/"))
        assertFalse(PreviewRules.shareable(root, root))
        assertFalse(PreviewRules.shareable("/storage/emulated/0evil/a.jpg", root)) // awalan sama, folder beda
        assertFalse(PreviewRules.shareable("/data/data/app/databases/x.db", root))
        assertFalse(PreviewRules.shareable("$root/.BackupVerifier-Sampah/b1/a.jpg", root))
        assertFalse(PreviewRules.shareable("$root/DCIM/.BackupVerifier-Sampah/a.jpg", root))
    }

    @Test fun durasi_diformat() {
        assertEquals("0:00", PreviewRules.duration(0))
        assertEquals("1:15", PreviewRules.duration(75_000))
        assertEquals("1:02:05", PreviewRules.duration(3_725_000))
        assertEquals("0:00", PreviewRules.duration(-5))
    }
}
