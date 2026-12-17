package com.diajarkoding.backupverifier.tests

import androidx.test.platform.app.InstrumentationRegistry
import com.diajarkoding.backupverifier.core.data.manifest.ManifestRejectedException
import com.diajarkoding.backupverifier.core.data.manifest.ManifestValidator
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ManifestValidatorTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private fun asset(name: String): File = File(inst.targetContext.cacheDir, name).also { f ->
        inst.context.assets.open("manifests/$name").use { i -> f.outputStream().use { o -> i.copyTo(o) } }
    }

    @Test fun manifest_valid_dari_bv_ref_diterima() {
        val m = ManifestValidator.validate(asset("ok.bvm"))
        assertEquals(6, m.entryCount); assertEquals("BVP1", m.partialSpec); assertEquals("sha256", m.hashAlgo); assertEquals(1, m.minReaderVersion)
        assertTrue(m.createdAtMs > 0)
    }

    private fun rejects(name: String, contains: String) {
        try {
            ManifestValidator.validate(asset(name))
            fail("$name seharusnya ditolak")
        } catch (e: ManifestRejectedException) {
            assertTrue("$name: pesan '${e.message}' tidak memuat '$contains'", e.message!!.contains(contains, ignoreCase = true))
        }
    }

    @Test fun bukan_sqlite() = rejects("bukan_sqlite.bvm", "header")
    @Test fun terpotong() = rejects("terpotong.bvm", "rusak")
    @Test fun korup_halaman() = rejects("korup_halaman.bvm", "rusak")
    @Test fun hash_31_byte() = rejects("hash_31_byte.bvm", "32 byte")
    @Test fun partial_15_byte() = rejects("partial_15_byte.bvm", "16 byte")
    @Test fun size_bukan_angka() = rejects("size_bukan_angka.bvm", "ukuran yang salah")
    @Test fun trigger() = rejects("trigger.bvm", "trigger")
    @Test fun view() = rejects("view.bvm", "view")
    @Test fun tabel_asing() = rejects("tabel_asing.bvm", "tak dikenal")
    @Test fun min_reader_2() = rejects("min_reader_2.bvm", "app versi lebih baru")
    @Test fun entry_count_salah() = rejects("entry_count_salah.bvm", "entry_count")
    @Test fun hash_algo_tak_didukung() = rejects("hash_algo_blake3.bvm", "blake3")
    @Test fun created_at_rusak() = rejects("created_at_rusak.bvm", "created_at")
}
