import com.diajarkoding.backupverifier.core.data.db.LocalFileEntity
import com.diajarkoding.backupverifier.core.model.FileStatus
import com.diajarkoding.backupverifier.feature.results.StepState
import com.diajarkoding.backupverifier.feature.results.fileDetailUi
import com.diajarkoding.backupverifier.feature.results.groupedHex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FileDetailTest {
    private fun file(status: FileStatus, pf: ByteArray? = null, full: ByteArray? = null, error: String? = null) = LocalFileEntity(
        id = 1, path = "/s/DCIM/a.jpg", relPath = "DCIM/a.jpg", parentDir = "DCIM", size = 2048, lastModified = 0,
        partialHash = pf, fullHash = full, fullHashedAt = null, status = status, matchedManifestId = null,
        matchedRelPath = null, scanGen = 1, error = error,
    )

    @Test fun hashGroupedPerFour() = assertEquals("00ff 10ab", byteArrayOf(0, -1, 16, -85).groupedHex())

    @Test fun notInManifestFailsStageOne() {
        val u = fileDetailUi(file(FileStatus.NOT_IN_MANIFEST))
        assertEquals("a.jpg", u.name)
        assertEquals(StepState.FAILED, u.steps[0].state)
        assertEquals(StepState.PENDING, u.steps[2].state)
        assertNull(u.hash)
    }

    @Test fun verifiedPassesAllStages() {
        val u = fileDetailUi(file(FileStatus.VERIFIED, ByteArray(16), ByteArray(32)))
        assertEquals(listOf(StepState.DONE, StepState.DONE, StepState.DONE), u.steps.map { it.state })
        assertEquals(64 + 15, u.hash!!.length) // 32 byte = 64 hex, 16 grup, 15 spasi
    }

    @Test fun probableIsNotConfirmedAndExplained() {
        val u = fileDetailUi(file(FileStatus.PROBABLE_MATCH, ByteArray(16)))
        assertEquals(listOf(StepState.DONE, StepState.DONE, StepState.PENDING), u.steps.map { it.state })
        assertNotNull(u.note) // catatan: bagian lain belum dibandingkan
    }

    @Test fun sameSizeDifferentFingerprintFailsStageTwoNotStageOne() {
        val u = fileDetailUi(file(FileStatus.NOT_IN_MANIFEST, ByteArray(16), error = "SAME_SIZE_DIFF_PARTIAL"))
        assertEquals(listOf(StepState.DONE, StepState.FAILED, StepState.PENDING), u.steps.map { it.state })
    }

    @Test fun noSizeFailsStageOneOnly() {
        val u = fileDetailUi(file(FileStatus.NOT_IN_MANIFEST, error = "NO_SIZE"))
        assertEquals(listOf(StepState.FAILED, StepState.PENDING, StepState.PENDING), u.steps.map { it.state })
    }

    @Test fun smallFileWithDifferentFullHashFailsStageThree() {
        val u = fileDetailUi(file(FileStatus.NOT_IN_MANIFEST, ByteArray(16), ByteArray(32), "SAME_SIZE_DIFF_HASH"))
        assertEquals(listOf(StepState.DONE, StepState.DONE, StepState.FAILED), u.steps.map { it.state })
    }

    @Test fun legacyFreeTextErrorStillShown() {
        assertNotNull(fileDetailUi(file(FileStatus.UNREADABLE, error = "teks lama")).note)
    }
}
