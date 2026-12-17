import com.diajarkoding.backupverifier.core.data.db.VerificationEntity
import com.diajarkoding.backupverifier.core.data.delete.DeletionGate
import com.diajarkoding.backupverifier.core.data.delete.DeletionGate.Block
import com.diajarkoding.backupverifier.core.data.delete.FileStat
import com.diajarkoding.backupverifier.core.data.delete.PermanentConfirmation
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DeletionGateTest {
    private val root = File("/storage/emulated/0")
    private val trash = File(root, ".BackupVerifier-Sampah")
    private val now = 1_800_000_000_000L
    private val path = "/storage/emulated/0/DCIM/Camera/a.jpg"
    private fun rec(p: String = path, hashedAt: Long = now - 1000, manifest: Long = 7, size: Long = 100, mtime: Long = 5000) =
        VerificationEntity("s1", p, size, mtime, ByteArray(32), manifest, "x/a.jpg", hashedAt)

    private fun input(
        p: String = path, stat: FileStat? = FileStat(100, 5000, true), symlink: Boolean = false, record: VerificationEntity? = rec(p),
        manifestId: Long? = 7, created: Long? = now - 86_400_000L, has: Boolean = true,
    ) = DeletionGate.Input(p, root, trash, stat, symlink, record, manifestId, created, has, now)

    @Test fun kasus_normal_lolos() = assertNull(DeletionGate.check(input()))

    @Test fun setiap_aturan_menolak() {
        assertEquals(Block.OUTSIDE_ROOT, DeletionGate.check(input(p = "/storage/emulated/1/a.jpg")))
        assertEquals(Block.OUTSIDE_ROOT, DeletionGate.check(input(p = "/storage/emulated/0/../../data/x")))
        assertEquals(Block.OUTSIDE_ROOT, DeletionGate.check(input(p = "/storage/emulated/0")))
        assertEquals(Block.IN_TRASH, DeletionGate.check(input(p = "/storage/emulated/0/.BackupVerifier-Sampah/b1/a.jpg")))
        assertEquals(Block.EXCLUDED_DIR, DeletionGate.check(input(p = "/storage/emulated/0/Android/data/x/a.db")))
        assertEquals(Block.EXCLUDED_DIR, DeletionGate.check(input(p = "/storage/emulated/0/android/obb/a")))
        assertEquals(Block.EXCLUDED_DIR, DeletionGate.check(input(p = "/storage/emulated/0/DCIM/.thumbnails/a.jpg")))
        assertEquals(Block.SYMLINK, DeletionGate.check(input(symlink = true)))
        assertEquals(Block.MISSING, DeletionGate.check(input(stat = null)))
        assertEquals(Block.NOT_REGULAR, DeletionGate.check(input(stat = FileStat(100, 5000, false))))
        assertEquals(Block.EMPTY, DeletionGate.check(input(stat = FileStat(0, 5000, true))))
        assertEquals(Block.NOT_VERIFIED, DeletionGate.check(input(record = null)))
        assertEquals(Block.NOT_VERIFIED, DeletionGate.check(input(record = rec(p = "/storage/emulated/0/DCIM/Camera/lain.jpg"))))
        assertEquals(Block.VERIFICATION_EXPIRED, DeletionGate.check(input(record = rec(hashedAt = now - 24 * 3600_000L - 1))))
        assertEquals(Block.MANIFEST_CHANGED, DeletionGate.check(input(manifestId = 8)))
        assertEquals(Block.MANIFEST_CHANGED, DeletionGate.check(input(manifestId = null)))
        assertEquals(Block.MANIFEST_TOO_OLD, DeletionGate.check(input(created = now - 31L * 86_400_000L)))
        assertEquals(Block.MANIFEST_TOO_OLD, DeletionGate.check(input(created = null)))
        assertEquals(Block.NOT_IN_MANIFEST, DeletionGate.check(input(has = false)))
        assertEquals(Block.CHANGED, DeletionGate.check(input(stat = FileStat(101, 5000, true))))
        assertEquals(Block.CHANGED, DeletionGate.check(input(stat = FileStat(100, 5001, true))))
    }

    @Test fun batas_tepat() {
        assertNull(DeletionGate.check(input(record = rec(hashedAt = now - 24 * 3600_000L)))) // tepat 24 jam: masih boleh
        assertNull(DeletionGate.check(input(created = now - 30L * 86_400_000L))) // tepat 30 hari: masih boleh
        assertNotNull(DeletionGate.check(input(created = now - 30L * 86_400_000L - 1)))
    }

    @Test fun hash_dari_scan_tanpa_catatan_sesi_tidak_cukup() {
        // local_file.fullHashedAt dari scan tahap 2 tidak punya padanan di gerbang: tanpa VerificationEntity sesi ini selalu ditolak.
        assertEquals(Block.NOT_VERIFIED, DeletionGate.check(input(record = null, has = true, created = now)))
    }

    @Test fun konfirmasi_permanen_hanya_dari_teks_persis_HAPUS() {
        assertNotNull(PermanentConfirmation.parse("HAPUS"))
        for (bad in listOf("", "hapus", "Hapus", " HAPUS", "HAPUS ", "HAPUS\n", "HAPUSS", "H A P U S", "DELETE")) assertNull(bad, PermanentConfirmation.parse(bad))
    }
}
