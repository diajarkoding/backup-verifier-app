import com.diajarkoding.backupverifier.core.data.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderNormalizeTest {
    @Test fun acceptsRelativePaths() {
        assertEquals("Download/Tmp", SettingsRepository.normalizeFolder(" /Download/Tmp/ "))
        assertEquals("A/B", SettingsRepository.normalizeFolder("A\\B"))
    }

    @Test fun rejectsEscapesAndEmpty() {
        assertNull(SettingsRepository.normalizeFolder("")); assertNull(SettingsRepository.normalizeFolder("/"))
        assertNull(SettingsRepository.normalizeFolder("../x")); assertNull(SettingsRepository.normalizeFolder("a//b"))
    }
}
