import com.diajarkoding.backupverifier.core.data.delete.SelectedFile
import com.diajarkoding.backupverifier.core.data.delete.SelectionHolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionHolderTest {
    private val f = SelectedFile(100, false, 0)

    @Test fun startsEmpty() = assertTrue(SelectionHolder().state.value.isEmpty)

    @Test fun toggleAddsAndRemoves() {
        val h = SelectionHolder(); h.enterFolder("DCIM")
        h.toggle(1, f); h.toggle(2, SelectedFile(50, true, 1))
        assertEquals(2, h.state.value.count); assertEquals(150L, h.state.value.bytes); assertTrue(h.state.value.hasRecent)
        h.toggle(2, f)
        assertEquals(1, h.state.value.count); assertFalse(h.state.value.hasRecent)
    }

    @Test fun enteringOtherFolderDropsSelection() {
        val h = SelectionHolder(); h.enterFolder("A"); h.toggle(1, f)
        h.enterFolder("A"); assertEquals(1, h.state.value.count)
        h.enterFolder("B"); assertTrue(h.state.value.isEmpty)
    }

    @Test fun addAllAndRemoveAll() {
        val h = SelectionHolder(); h.enterFolder("A")
        h.addAll(mapOf(1L to f, 2L to f, 3L to f)); h.removeAll(listOf(1, 3))
        assertEquals(setOf(2L), h.state.value.files.keys)
    }
}
