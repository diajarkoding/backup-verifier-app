import com.diajarkoding.backupverifier.LocaleHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocaleHelperTest {
    @Test fun sistem_dan_tag_asing_ikut_sistem() {
        assertNull(LocaleHelper.localeOf(LocaleHelper.SYSTEM))
        assertNull(LocaleHelper.localeOf("fr"))
    }

    @Test fun id_dan_en_dipetakan() {
        assertEquals("en", LocaleHelper.localeOf("en")!!.language)
        // Java 17 menyimpan "id", Android masih melaporkan "in"; resource values-in cocok dengan keduanya.
        assertTrue(LocaleHelper.localeOf("id")!!.language in setOf("id", "in"))
    }
}
