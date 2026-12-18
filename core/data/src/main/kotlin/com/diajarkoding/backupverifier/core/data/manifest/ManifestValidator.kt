package com.diajarkoding.backupverifier.core.data.manifest

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import java.io.File
import java.time.Instant

/** Manifest ditolak. [message] sudah dalam bahasa Indonesia dan aman ditampilkan ke pengguna. */
class ManifestRejectedException(message: String, val rule: ManifestRule = ManifestRule.OTHER) : Exception(message)

/** Aturan validasi (4.5) dalam urutan pemeriksaan; dipakai UI untuk checklist ✓/✗. OTHER tidak tampil di checklist. */
enum class ManifestRule(val label: String) {
    SIZE("Ukuran ≤ 200 MB"),
    HEADER("Berkas SQLite yang valid"),
    INTEGRITY("Integritas database (integrity_check)"),
    OBJECTS("Tanpa trigger/view/objek asing"),
    STRUCTURE("Tabel & kolom wajib lengkap"),
    META("Metadata lengkap"),
    VERSION("Versi pembaca didukung"),
    ALGO("Algoritma hash sha256"),
    ENTRY_DATA("Panjang hash & ukuran entri benar"),
    ENTRY_COUNT("Jumlah entri sesuai"),
    OTHER("Lainnya"),
}

class ManifestMeta(
    val label: String,
    val formatVersion: Int,
    val minReaderVersion: Int,
    val hashAlgo: String,
    val partialSpec: String,
    val createdAtMs: Long,
    val entryCount: Int,
    val toolVersion: String,
)

/** Validasi impor manifest (prompt 4.5). Manifest dianggap input tak tepercaya. */
object ManifestValidator {
    const val MAX_BYTES: Long = 200L * 1024 * 1024
    const val SUPPORTED_MIN_READER = 1
    private val MAGIC = "SQLite format 3\u0000".toByteArray(Charsets.ISO_8859_1)
    private val TABLES = setOf("meta", "entry", "errors")
    private val INDEXES = setOf("entry_size_partial", "entry_sha")
    private val REQUIRED_ENTRY_COLUMNS = setOf("id", "size", "sha256", "partial", "rel_path")

    fun validate(file: File, fallbackLabel: String = file.nameWithoutExtension): ManifestMeta {
        if (file.length() > MAX_BYTES) reject("Ukuran file melebihi batas 200 MB.", ManifestRule.SIZE)
        val head = ByteArray(MAGIC.size)
        val n = file.inputStream().use { it.read(head) }
        if (n != MAGIC.size || !head.contentEquals(MAGIC)) reject("Bukan file manifest SQLite (header tidak valid).", ManifestRule.HEADER)
        val db = try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
        } catch (e: SQLiteException) {
            reject("Manifest rusak, tidak bisa dibuka: ${e.message}", ManifestRule.HEADER)
        }
        db.use {
            try {
                return check(it, fallbackLabel)
            } catch (e: SQLiteException) {
                reject("Manifest rusak atau skemanya tidak sesuai: ${e.message}", ManifestRule.INTEGRITY)
            }
        }
    }

    private fun check(db: SQLiteDatabase, fallbackLabel: String): ManifestMeta {
        // 1) integritas
        val ic = db.rawQuery("PRAGMA integrity_check", null).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
        if (ic != listOf("ok")) reject("Manifest rusak: integrity_check gagal (${ic.firstOrNull()}).", ManifestRule.INTEGRITY)

        // 2) hanya objek yang dikenal; tolak trigger/view/objek lain
        val tables = mutableSetOf<String>()
        db.rawQuery("SELECT type, name FROM sqlite_master", null).use { c ->
            while (c.moveToNext()) {
                val type = c.getString(0); val name = c.getString(1)
                val ok = when (type) {
                    "table" -> name in TABLES.also { if (name in TABLES) tables += name }
                    "index" -> name in INDEXES || name.startsWith("sqlite_autoindex_")
                    else -> false
                }
                if (!ok) reject("Manifest berisi objek tak dikenal ($type '$name'); ditolak demi keamanan (trigger/view tidak diizinkan).", ManifestRule.OBJECTS)
            }
        }
        if ("meta" !in tables || "entry" !in tables) reject("Manifest tidak lengkap: tabel meta/entry tidak ada.", ManifestRule.STRUCTURE)
        val cols = db.rawQuery("PRAGMA table_info(entry)", null).use { c -> buildSet { while (c.moveToNext()) add(c.getString(1)) } }
        if (!cols.containsAll(REQUIRED_ENTRY_COLUMNS)) reject("Tabel entry kehilangan kolom wajib: ${REQUIRED_ENTRY_COLUMNS - cols}.", ManifestRule.STRUCTURE)

        // 3) meta
        val meta = db.rawQuery("SELECT key, value FROM meta", null).use { c -> buildMap { while (c.moveToNext()) put(c.getString(0), c.getString(1)) } }
        fun intMeta(k: String): Int = meta[k]?.toIntOrNull() ?: reject("Meta '$k' hilang atau bukan angka.", ManifestRule.META)
        fun strMeta(k: String): String = meta[k]?.takeIf { it.isNotBlank() } ?: reject("Meta '$k' hilang.", ManifestRule.META)
        val formatVersion = intMeta("format_version")
        val minReader = intMeta("min_reader_version")
        if (minReader > SUPPORTED_MIN_READER) reject("Manifest ini butuh app versi lebih baru (min_reader_version=$minReader). Perbarui app.", ManifestRule.VERSION)
        val algo = strMeta("hash_algo")
        if (algo != "sha256") reject("Algoritma hash '$algo' tidak didukung (hanya sha256).", ManifestRule.ALGO)
        val entryCount = intMeta("entry_count")
        val created = try { Instant.parse(strMeta("created_at")).toEpochMilli() } catch (_: Exception) { reject("Meta 'created_at' bukan tanggal ISO-8601 yang valid.", ManifestRule.META) }

        // 4) isi entri: panjang hash dan ukuran (tidak boleh hanya bergantung pada constraint skema)
        val bad = db.rawQuery(
            "SELECT COUNT(*) FROM entry WHERE typeof(sha256) <> 'blob' OR length(sha256) <> 32 " +
                "OR typeof(partial) <> 'blob' OR length(partial) <> 16 OR typeof(size) <> 'integer' OR size <= 0",
            null,
        ).use { it.moveToFirst(); it.getLong(0) }
        if (bad != 0L) reject("Manifest tidak valid: $bad entri punya hash/ukuran yang salah (hash harus 32 byte, sidik jari 16 byte).", ManifestRule.ENTRY_DATA)
        val actual = db.rawQuery("SELECT COUNT(*) FROM entry", null).use { it.moveToFirst(); it.getLong(0) }
        if (actual != entryCount.toLong()) reject("Jumlah entri ($actual) tidak sama dengan entry_count di meta ($entryCount); manifest terpotong atau diubah.", ManifestRule.ENTRY_COUNT)

        return ManifestMeta(
            label = meta["source_label"]?.takeIf { it.isNotBlank() } ?: fallbackLabel,
            formatVersion = formatVersion, minReaderVersion = minReader, hashAlgo = algo,
            partialSpec = meta["partial_spec"].orEmpty(), createdAtMs = created, entryCount = entryCount,
            toolVersion = meta["tool_version"].orEmpty(),
        )
    }

    private fun reject(msg: String, rule: ManifestRule = ManifestRule.OTHER): Nothing = throw ManifestRejectedException(msg, rule)
}
