package com.diajarkoding.backupverifier.feature.results

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.os.ParcelFileDescriptor
import android.util.Size
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

enum class PreviewKind { IMAGE, VIDEO, AUDIO, PDF, TEXT, NONE }

/**
 * Aturan murni (tanpa Android) untuk pratinjau dan berbagi file: jenis dari ekstensi, MIME, dan path mana yang boleh diberikan
 * ke app lain. Dipisah supaya bisa diuji JVM.
 */
object PreviewRules {
    const val TRASH_DIR = ".BackupVerifier-Sampah"
    const val TEXT_LIMIT = 64 * 1024

    private val image = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp")
    private val video = setOf("mp4", "mov", "mkv", "3gp", "webm", "avi", "m4v")
    private val audio = setOf("mp3", "m4a", "aac", "wav", "ogg", "opus", "flac", "amr")
    private val text = setOf("txt", "csv", "json", "log", "md", "xml", "html", "htm", "ini", "yaml", "yml")

    private val mimes = mapOf(
        "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "png" to "image/png", "webp" to "image/webp", "heic" to "image/heic", "heif" to "image/heif",
        "gif" to "image/gif", "bmp" to "image/bmp", "mp4" to "video/mp4", "m4v" to "video/mp4", "mov" to "video/quicktime", "mkv" to "video/x-matroska",
        "3gp" to "video/3gpp", "webm" to "video/webm", "avi" to "video/x-msvideo", "mp3" to "audio/mpeg", "m4a" to "audio/mp4", "aac" to "audio/aac",
        "wav" to "audio/x-wav", "ogg" to "audio/ogg", "opus" to "audio/ogg", "flac" to "audio/flac", "amr" to "audio/amr", "pdf" to "application/pdf",
        "txt" to "text/plain", "csv" to "text/csv", "json" to "application/json", "log" to "text/plain", "md" to "text/markdown", "xml" to "text/xml",
        "html" to "text/html", "htm" to "text/html", "ini" to "text/plain", "yaml" to "text/plain", "yml" to "text/plain",
        "doc" to "application/msword", "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xls" to "application/vnd.ms-excel", "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint", "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "zip" to "application/zip", "apk" to "application/vnd.android.package-archive",
    )

    private fun ext(name: String) = name.substringAfterLast('.', "").lowercase(Locale.ROOT)

    fun kindOf(name: String): PreviewKind = ext(name).let {
        when {
            it in image -> PreviewKind.IMAGE
            it in video -> PreviewKind.VIDEO
            it in audio -> PreviewKind.AUDIO
            it == "pdf" -> PreviewKind.PDF
            it in text -> PreviewKind.TEXT
            else -> PreviewKind.NONE
        }
    }

    /** 75_000 -> "1:15"; 3_725_000 -> "1:02:05". */
    fun duration(ms: Long): String {
        val t = (ms / 1000).coerceAtLeast(0)
        val h = t / 3600; val m = (t % 3600) / 60; val sec = t % 60
        return if (h > 0) "%d:%02d:%02d".format(Locale.ROOT, h, m, sec) else "%d:%02d".format(Locale.ROOT, m, sec)
    }

    /** MIME dari ekstensi; null bila tidak dikenal (pemanggil memakai MimeTypeMap sistem lalu cadangan). */
    fun mimeOf(name: String): String? = mimes[ext(name)]

    /**
     * Hanya file di dalam root storage yang boleh diberikan ke app lain, tidak pernah folder sampah app. Menerima path KANONIK
     * (symlink dan `..` sudah diselesaikan pemanggil), jadi perbandingan teks di sini cukup.
     */
    fun shareable(canonicalPath: String, canonicalRoot: String): Boolean {
        val root = canonicalRoot.trimEnd('/')
        if (!canonicalPath.startsWith("$root/")) return false
        return canonicalPath.removePrefix("$root/").split('/').none { it == TRASH_DIR }
    }
}

sealed interface PreviewState {
    data object Loading : PreviewState
    data object Unavailable : PreviewState
    data class Image(val bitmap: Bitmap) : PreviewState
    data class Video(val bitmap: Bitmap?, val durationMs: Long?) : PreviewState
    data class Audio(val title: String?, val artist: String?, val durationMs: Long?) : PreviewState
    data class Pdf(val bitmap: Bitmap, val page: Int, val pages: Int) : PreviewState
    data class Text(val text: String, val truncated: Boolean) : PreviewState
}

/** Pembaca pratinjau. Hanya API platform (tanpa library gambar, B8.11). Semua fungsi memblokir: panggil dari Dispatchers.IO. */
object PreviewLoader {
    private const val MAX_PX = 1280

    fun load(file: File, kind: PreviewKind, page: Int = 0): PreviewState = runCatching {
        when (kind) {
            PreviewKind.IMAGE -> PreviewState.Image(image(file))
            PreviewKind.VIDEO -> video(file)
            PreviewKind.AUDIO -> audio(file)
            PreviewKind.PDF -> pdf(file, page)
            PreviewKind.TEXT -> text(file)
            PreviewKind.NONE -> PreviewState.Unavailable
        }
    }.getOrDefault(PreviewState.Unavailable)

    /** Didekode langsung ke ukuran tampil (bukan ukuran asli) supaya foto 48 MP tidak memenuhi heap. */
    private fun image(file: File): Bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { dec, info, _ ->
        val s = min(1f, MAX_PX.toFloat() / max(info.size.width, info.size.height))
        dec.setTargetSize(max(1, (info.size.width * s).toInt()), max(1, (info.size.height * s).toInt()))
        dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }

    private fun video(file: File): PreviewState.Video {
        val thumb = runCatching { ThumbnailUtils.createVideoThumbnail(file, Size(MAX_PX, MAX_PX), null) }.getOrNull()
        return PreviewState.Video(thumb, duration(file))
    }

    private fun audio(file: File): PreviewState.Audio {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.absolutePath)
            PreviewState.Audio(
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE), r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull(),
            )
        } finally { r.release() }
    }

    private fun duration(file: File): Long? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.absolutePath)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (_: Exception) { null } finally { r.release() }
    }

    private fun pdf(file: File, page: Int): PreviewState.Pdf =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { r ->
                val idx = page.coerceIn(0, r.pageCount - 1)
                r.openPage(idx).use { p ->
                    val w = MAX_PX
                    val bmp = Bitmap.createBitmap(w, max(1, (w.toLong() * p.height / p.width).toInt()), Bitmap.Config.ARGB_8888)
                    Canvas(bmp).drawColor(Color.WHITE) // PdfRenderer tidak mengisi latar
                    p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    PreviewState.Pdf(bmp, idx, r.pageCount)
                }
            }
        }

    /** Membaca paling banyak [PreviewRules.TEXT_LIMIT] byte pertama; byte yang bukan UTF-8 valid diganti, tidak melempar. */
    private fun text(file: File): PreviewState.Text {
        val buf = ByteArray(PreviewRules.TEXT_LIMIT)
        // readNBytes baru ada di API 33; minSdk 29 butuh loop manual.
        val n = file.inputStream().use { ins ->
            var off = 0
            while (off < buf.size) { val r = ins.read(buf, off, buf.size - off); if (r < 0) break; off += r }
            off
        }
        return PreviewState.Text(String(buf, 0, n, Charsets.UTF_8), truncated = file.length() > n)
    }
}
