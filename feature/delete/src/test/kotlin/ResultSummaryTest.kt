import com.diajarkoding.backupverifier.core.data.db.OutcomeAgg
import com.diajarkoding.backupverifier.core.model.DeleteMethod
import com.diajarkoding.backupverifier.core.model.DeleteOutcome
import com.diajarkoding.backupverifier.feature.delete.summarize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultSummaryTest {
    private val rows = listOf(OutcomeAgg(DeleteOutcome.OK, 10, 1000), OutcomeAgg(DeleteOutcome.FAILED, 2, 50), OutcomeAgg(DeleteOutcome.SKIPPED_CHANGED, 1, 5))

    @Test fun countsPerOutcome() {
        val u = summarize("b1", DeleteMethod.TRASH, rows)
        assertEquals(10, u.ok); assertEquals(1000, u.okBytes); assertEquals(2, u.failed); assertEquals(1, u.skipped); assertEquals(0, u.pending)
    }

    @Test fun trashCanBeUndoneButPermanentCannot() {
        assertTrue(summarize("b1", DeleteMethod.TRASH, rows).canUndo)
        assertFalse(summarize("b1", DeleteMethod.DELETE_PERMANENT, rows).canUndo)
        assertFalse(summarize("b1", DeleteMethod.TRASH, listOf(OutcomeAgg(DeleteOutcome.FAILED, 3, 0))).canUndo)
    }
}
