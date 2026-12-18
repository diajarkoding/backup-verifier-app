import com.diajarkoding.backupverifier.core.storage.DirEntry
import com.diajarkoding.backupverifier.core.storage.DirectoryEnumerator
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectoryEnumeratorTest {
    private val root = File("/storage/emulated/0")
    private fun dir(rel: String) = DirEntry("$root/$rel", rel.substringAfterLast('/'), true, 0, 0)

    @Test fun builtInExclusions() {
        val e = DirectoryEnumerator(root)
        assertTrue(e.skipDir(dir("Android"))); assertTrue(e.skipDir(dir(".thumbnails"))); assertFalse(e.skipDir(dir("DCIM")))
    }

    @Test fun userExclusionMatchesExactRelativePathCaseInsensitive() {
        val e = DirectoryEnumerator(root, setOf("Download/Sementara/"))
        assertTrue(e.skipDir(dir("download/sementara")))
        assertFalse(e.skipDir(dir("Download")))
        assertFalse(e.skipDir(dir("Download/Sementara2")))
        assertFalse(e.skipDir(dir("Lain/Sementara")))
    }
}
