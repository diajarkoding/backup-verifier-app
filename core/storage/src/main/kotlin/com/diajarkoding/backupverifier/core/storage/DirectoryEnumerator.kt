package com.diajarkoding.backupverifier.core.storage

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes

class DirEntry(val path: String, val name: String, val isDir: Boolean, val size: Long, val lastModified: Long)

/** [error] terisi bila direktori tidak bisa dibaca; [entries] berisi yang sempat terbaca. */
class Listing(val entries: List<DirEntry>, val error: String?)

/**
 * Enumerasi java.io/NIO satu direktori dengan pengecualian bawaan (prompt 4.2):
 * `Android/` di root, folder berawalan titik, dan symlink tidak diikuti. File 0 byte tidak dibuang di sini
 * (dipakai pemindai untuk status EXCLUDED).
 */
class DirectoryEnumerator(private val root: File, extraExcluded: Set<String> = emptySet()) {
    /** Path relatif terhadap root, huruf kecil, tanpa garis miring di tepi. Folder ini dan seluruh isinya dilewati. */
    private val extra: Set<String> = extraExcluded.map { it.trim().trim('/').lowercase() }.filter { it.isNotEmpty() }.toSet()

    fun skipDir(entry: DirEntry): Boolean =
        entry.name.startsWith(".") ||
            (File(entry.path).parentFile == root && entry.name.equals("Android", ignoreCase = true)) ||
            (extra.isNotEmpty() && relative(entry.path) in extra)

    private fun relative(path: String): String {
        val r = root.path.trimEnd('/')
        return path.removePrefix(r).trim('/').lowercase()
    }

    fun list(dir: File): Listing {
        val out = ArrayList<DirEntry>()
        return try {
            Files.newDirectoryStream(dir.toPath()).use { ds ->
                for (p in ds) {
                    try {
                        val a = Files.readAttributes(p, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
                        if (a.isSymbolicLink || a.isOther) continue
                        out += DirEntry(p.toString(), p.fileName.toString(), a.isDirectory, a.size(), a.lastModifiedTime().toMillis())
                    } catch (_: IOException) {
                        // entri hilang di tengah enumerasi: lewati
                    }
                }
            }
            Listing(out, null)
        } catch (e: IOException) {
            Listing(out, "${e::class.simpleName}: ${e.message}")
        } catch (e: SecurityException) {
            Listing(out, "SecurityException: ${e.message}")
        }
    }
}
