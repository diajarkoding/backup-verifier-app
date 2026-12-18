import com.diajarkoding.backupverifier.core.data.db.StatusAgeCount
import com.diajarkoding.backupverifier.core.model.FileStatus
import com.diajarkoding.backupverifier.core.model.ResultCategory
import com.diajarkoding.backupverifier.core.designsystem.uiPlural
import com.diajarkoding.backupverifier.core.designsystem.uiText
import com.diajarkoding.backupverifier.feature.results.R
import com.diajarkoding.backupverifier.feature.results.buildSummary
import com.diajarkoding.backupverifier.feature.results.totalsByCategory
import org.junit.Assert.assertEquals
import org.junit.Test

class ResultsModelsTest {
    private val cut = 1_000_000L
    private val rows = listOf(
        StatusAgeCount(FileStatus.VERIFIED, 0, 10, 1000), StatusAgeCount(FileStatus.VERIFIED, 1, 4, 400),
        StatusAgeCount(FileStatus.PROBABLE_MATCH, 0, 7, 7000), StatusAgeCount(FileStatus.PROBABLE_MATCH, 1, 3, 3000),
        StatusAgeCount(FileStatus.NOT_IN_MANIFEST, 1, 5, 50), StatusAgeCount(FileStatus.UNREADABLE, 0, 1, 0),
        StatusAgeCount(FileStatus.EXCLUDED, 0, 9, 0),
    )

    @Test fun kartu_tidak_menghitung_ganda_dan_memisahkan_lama_baru() {
        val t = totalsByCategory(rows, cut)
        assertEquals(10L, t[ResultCategory.READY]!!.files)
        assertEquals(4L, t[ResultCategory.RECENT]!!.files)
        assertEquals(10L, t[ResultCategory.PROBABLE]!!.files) // lama + baru digabung
        assertEquals(6L, t[ResultCategory.UNSAFE]!!.files)
        assertEquals(rows.sumOf { it.n }, t.values.sumOf { it.files })
    }

    @Test fun kartu_hanya_VERIFIED_yang_hijau() {
        val s = buildSummary(rows, cut, 30, null)
        assertEquals(
            listOf(uiText(R.string.results_card_ready), uiPlural(R.plurals.results_card_recent, 30, 30), uiText(R.string.results_card_probable), uiText(R.string.results_card_unsafe)),
            s.cards.map { it.title },
        )
        assertEquals("1 KB", s.cards[0].bytesText)
        assertEquals(uiPlural(R.plurals.results_excluded, 9, "9"), s.excludedText)
    }
}
