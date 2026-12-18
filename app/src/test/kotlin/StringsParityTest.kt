import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Menjaga i18n: `values` = Inggris (bahasa cadangan umum), `values-in` = Indonesia (eksplisit, supaya pengguna dengan
 * daftar locale [id, en-US] tidak mendapat teks Inggris). Setiap kunci harus ada di keduanya dengan placeholder yang sama.
 * Dijalankan terhadap SEMUA modul yang punya res/values/strings.xml.
 */
class StringsParityTest {
    private val root: File = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").exists() }

    private val modules: List<File> = root.walkTopDown()
        .onEnter { it.name != "build" && it.name != ".git" && it.name != ".gradle" }
        .filter { it.isFile && it.name == "strings.xml" && it.parentFile.name == "values" && File(it.parentFile.parentFile, "values-in/strings.xml").exists() && "src/main/res" in it.path.replace('\\', '/') }
        .map { it.parentFile.parentFile }.toList()

    private val ph = Regex("%(\\d+\\$)?[sd]")

    /** name -> daftar placeholder terurut. Plural: tiap item jadi "name#quantity". */
    private fun load(f: File): Map<String, List<String>> {
        if (!f.exists()) return emptyMap()
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f)
        val out = LinkedHashMap<String, List<String>>()
        fun placeholders(s: String) = ph.findAll(s).map { it.value }.sorted().toList()
        val nodes = doc.documentElement.childNodes
        for (i in 0 until nodes.length) {
            val e = nodes.item(i) as? Element ?: continue
            when (e.tagName) {
                "string" -> out[e.getAttribute("name")] = placeholders(e.textContent)
                "plurals" -> {
                    val items = e.getElementsByTagName("item")
                    for (j in 0 until items.length) {
                        val it = items.item(j) as Element
                        out[e.getAttribute("name") + "#" + it.getAttribute("quantity")] = placeholders(it.textContent)
                    }
                }
            }
        }
        return out
    }

    @Test fun ada_modul_yang_diperiksa() = assertTrue("modul: $modules", modules.size >= 9)

    @Test fun kunci_dan_placeholder_id_sama_dengan_en() {
        for (m in modules) {
            val id = load(File(m, "values-in/strings.xml"))
            val en = load(File(m, "values/strings.xml"))
            val idNames = id.keys.map { it.substringBefore('#') }.toSet()
            val enNames = en.keys.map { it.substringBefore('#') }.toSet()
            assertEquals("${m.path}: kunci id tanpa padanan en / sebaliknya", idNames, enNames)
            for (name in idNames) {
                // Bahasa Indonesia hanya memakai "other"; "other" di Inggris harus punya placeholder yang sama.
                val a = id[name] ?: id[name + "#other"]
                val b = en[name] ?: en[name + "#other"]
                assertEquals("${m.path}: placeholder $name", a, b)
                // Item "one" di en (bila ada) memakai placeholder yang sama dengan "other".
                en[name + "#one"]?.let { assertEquals("${m.path}: placeholder $name#one", b, it) }
            }
        }
    }

    @Test fun kata_kunci_konfirmasi_hapus_permanen_tetap_HAPUS_di_semua_bahasa() {
        val m = modules.first { it.path.replace('\\', '/').contains("feature/delete") }
        for (lang in listOf("values-in", "values")) {
            val text = File(m, "$lang/strings.xml").readText()
            assertTrue("$lang: label konfirmasi harus memuat HAPUS", Regex("name=\"delete_type_label\">[^<]*HAPUS").containsMatchIn(text))
            assertTrue("$lang: deskripsi konfirmasi harus memuat HAPUS", Regex("name=\"delete_type_desc\">[^<]*HAPUS").containsMatchIn(text))
        }
    }
}
