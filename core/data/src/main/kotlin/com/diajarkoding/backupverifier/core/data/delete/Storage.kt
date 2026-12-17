package com.diajarkoding.backupverifier.core.data.delete

import android.media.MediaScannerConnection
import android.os.Environment
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes
import javax.inject.Inject
import javax.inject.Singleton

/** Root scan dan folder sampah. Disuntik supaya tes memakai folder milik app, bukan storage bersama. */
class StoragePaths(val scanRoot: File, val trashRoot: File = File(scanRoot, TRASH_NAME)) {
    companion object { const val TRASH_NAME = ".BackupVerifier-Sampah" }
}

fun interface MediaNotifier { fun changed(path: String) }

@Singleton
class AndroidMediaNotifier @Inject constructor(@ApplicationContext private val ctx: android.content.Context) : MediaNotifier {
    override fun changed(path: String) { MediaScannerConnection.scanFile(ctx, arrayOf(path), null, null) }
}

@Singleton
class DefaultStoragePaths @Inject constructor() {
    val paths: StoragePaths by lazy { StoragePaths(Environment.getExternalStorageDirectory()) }
}

internal object Fs {
    /** stat tanpa mengikuti symlink; null bila tidak ada atau tidak bisa dibaca. */
    fun stat(path: String): FileStat? = try {
        val a = Files.readAttributes(File(path).toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        FileStat(a.size(), a.lastModifiedTime().toMillis(), a.isRegularFile)
    } catch (_: java.io.IOException) { null }

    fun existsNoFollow(path: String): Boolean = Files.exists(File(path).toPath(), LinkOption.NOFOLLOW_LINKS)

    /** Ada komponen symlink di antara root (eksklusif) dan file (inklusif)? */
    fun symlinkInPath(root: File, path: String): Boolean {
        val r = root.toPath().normalize(); val p = File(path).toPath().normalize()
        if (!p.startsWith(r)) return false
        var cur = r
        for (seg in r.relativize(p)) {
            cur = cur.resolve(seg)
            if (Files.isSymbolicLink(cur)) return true
        }
        return false
    }

    /** Hapus folder kosong dari [from] ke atas, berhenti di [stopAt] (tidak ikut dihapus). Folder berisi tidak disentuh. */
    fun pruneEmptyDirs(from: File?, stopAt: File) {
        var d = from
        val stop = stopAt.toPath().normalize()
        while (d != null && d.toPath().normalize().startsWith(stop) && d.toPath().normalize() != stop) {
            val kids = d.list() ?: return
            if (kids.isNotEmpty() || !d.delete()) return
            d = d.parentFile
        }
    }
}
