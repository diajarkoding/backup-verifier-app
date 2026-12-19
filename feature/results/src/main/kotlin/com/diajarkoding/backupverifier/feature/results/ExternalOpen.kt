package com.diajarkoding.backupverifier.feature.results

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File

enum class OpenResult { OK, NO_APP, BLOCKED }

/**
 * Membuka atau membagikan file ke app lain lewat FileProvider (`content://`, izin BACA saja; `file://` ke app lain melempar
 * FileUriExposedException). Tidak mengubah status verifikasi. File di luar root storage atau di folder sampah app ditolak.
 */
object ExternalOpen {
    fun launch(ctx: Context, path: String, share: Boolean, chooserTitle: String): OpenResult {
        val file = File(path)
        if (!file.isFile) return OpenResult.BLOCKED
        val root = Environment.getExternalStorageDirectory().canonicalPath
        if (!PreviewRules.shareable(file.canonicalPath, root)) return OpenResult.BLOCKED
        val uri = runCatching { FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file) }.getOrNull() ?: return OpenResult.BLOCKED
        val ext = file.name.substringAfterLast('.', "").lowercase()
        val mime = PreviewRules.mimeOf(file.name) ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        val intent = (if (share) Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri) else Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) // hanya baca; sengaja tanpa FLAG_GRANT_WRITE_URI_PERMISSION
        intent.clipData = ClipData.newRawUri(file.name, uri)
        val chooser = Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (ctx !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try { ctx.startActivity(chooser); OpenResult.OK } catch (_: ActivityNotFoundException) { OpenResult.NO_APP }
    }
}
