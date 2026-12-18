import com.diajarkoding.backupverifier.core.model.ReasonCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReasonCodeTest {
    @Test fun roundTripWithoutDetail() = assertEquals(ReasonCode.NO_SIZE to null, ReasonCode.parse(ReasonCode.encode(ReasonCode.NO_SIZE)))

    @Test fun roundTripWithDetailKeepsColons() =
        assertEquals(ReasonCode.READ_ERROR to "IOException: a: b", ReasonCode.parse(ReasonCode.encode(ReasonCode.READ_ERROR, "IOException: a: b")))

    @Test fun legacyFreeTextAndNullAreNotCodes() {
        assertNull(ReasonCode.parse("berubah saat dibaca"))
        assertNull(ReasonCode.parse(null))
    }

    @Test fun everyCodeParsesBack() = ReasonCode.entries.forEach { assertEquals(it, ReasonCode.parse(it.name)!!.first) }
}
