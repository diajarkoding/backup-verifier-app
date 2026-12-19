import com.diajarkoding.backupverifier.core.data.delete.FileStat
import com.diajarkoding.backupverifier.core.data.delete.ManualDeletionGate
import com.diajarkoding.backupverifier.core.data.delete.ManualDeletionGate.Block
import com.diajarkoding.backupverifier.core.model.FileStatus
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManualDeletionGateTest {
    private val root = File("/storage/emulated/0")
    private val trash = File(root, ".BackupVerifier-Sampah")
    private val path = "/storage/emulated/0/DCIM/Camera/a.jpg"

    private fun input(
        p: String = path, stat: FileStat? = FileStat(100, 5000, true), symlink: Boolean = false,
        status: FileStatus? = FileStatus.NOT_IN_MANIFEST, size: Long = 100, mtime: Long = 5000,
    ) = ManualDeletionGate.Input(p, root, trash, stat, symlink, status, size, mtime)

    @Test fun file_belum_aman_biasa_lolos() = assertNull(ManualDeletionGate.check(input()))

    @Test fun semua_status_belum_aman_lolos() {
        for (s in listOf(FileStatus.NOT_IN_MANIFEST, FileStatus.MISMATCH, FileStatus.CHANGED_SINCE_HASH, FileStatus.UNREADABLE))
            assertNull(s.name, ManualDeletionGate.check(input(status = s)))
    }

    @Test fun file_yang_sudah_terbukti_atau_dikecualikan_ditolak() {
        for (s in listOf(FileStatus.VERIFIED, FileStatus.PROBABLE_MATCH, FileStatus.SIZE_MATCH, FileStatus.EXCLUDED, null))
            assertEquals(s?.name ?: "null", Block.NOT_UNSAFE, ManualDeletionGate.check(input(status = s)))
    }

    @Test fun setiap_pagar_non_bukti_tetap_berlaku() {
        assertEquals(Block.OUTSIDE_ROOT, ManualDeletionGate.check(input(p = "/storage/emulated/1/a.jpg")))
        assertEquals(Block.OUTSIDE_ROOT, ManualDeletionGate.check(input(p = "/storage/emulated/0/../../data/x")))
        assertEquals(Block.OUTSIDE_ROOT, ManualDeletionGate.check(input(p = "/storage/emulated/0")))
        assertEquals(Block.IN_TRASH, ManualDeletionGate.check(input(p = "/storage/emulated/0/.BackupVerifier-Sampah/b1/a.jpg")))
        assertEquals(Block.EXCLUDED_DIR, ManualDeletionGate.check(input(p = "/storage/emulated/0/Android/data/x/a.db")))
        assertEquals(Block.EXCLUDED_DIR, ManualDeletionGate.check(input(p = "/storage/emulated/0/DCIM/.thumbnails/a.jpg")))
        assertEquals(Block.SYMLINK, ManualDeletionGate.check(input(symlink = true)))
        assertEquals(Block.MISSING, ManualDeletionGate.check(input(stat = null)))
        assertEquals(Block.NOT_REGULAR, ManualDeletionGate.check(input(stat = FileStat(100, 5000, false))))
        assertEquals(Block.EMPTY, ManualDeletionGate.check(input(stat = FileStat(0, 5000, true), size = 0)))
    }

    @Test fun berubah_sejak_pindai_ditandai_changed() {
        val a = ManualDeletionGate.check(input(stat = FileStat(101, 5000, true)))
        val b = ManualDeletionGate.check(input(stat = FileStat(100, 5001, true)))
        assertEquals(Block.CHANGED, a); assertEquals(Block.CHANGED, b)
        assertEquals(true, Block.CHANGED.changed)
    }
}
