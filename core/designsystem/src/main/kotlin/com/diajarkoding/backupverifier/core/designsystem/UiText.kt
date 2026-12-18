package com.diajarkoding.backupverifier.core.designsystem

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.platform.LocalContext

/**
 * Teks UI yang dibentuk di ViewModel tanpa membakar bahasa: berupa id resource + argumen, baru diterjemahkan di composable
 * (mengikuti locale saat ini, termasuk setelah ganti bahasa tanpa membuat ulang ViewModel).
 * Argumen boleh berupa [UiText] lain (disusun bersarang), angka, atau String yang sudah final (mis. nama file, hasil [Format]).
 */
@Immutable
sealed interface UiText {
    @Immutable data class Plain(val value: String) : UiText
    @Immutable class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText {
        override fun equals(other: Any?) = other is Res && id == other.id && args == other.args
        override fun hashCode() = 31 * id + args.hashCode()
    }
    @Immutable class Plural(@PluralsRes val id: Int, val count: Int, val args: List<Any> = emptyList()) : UiText {
        override fun equals(other: Any?) = other is Plural && id == other.id && count == other.count && args == other.args
        override fun hashCode() = 31 * (31 * id + count) + args.hashCode()
    }

    fun resolve(context: Context): String = when (this) {
        is Plain -> value
        is Res -> context.getString(id, *args.map { resolveArg(it, context) }.toTypedArray())
        is Plural -> context.resources.getQuantityString(id, count, *args.map { resolveArg(it, context) }.toTypedArray())
    }

    companion object {
        private fun resolveArg(a: Any, context: Context): Any = if (a is UiText) a.resolve(context) else a
    }
}

fun uiText(@StringRes id: Int, vararg args: Any): UiText = UiText.Res(id, args.toList())
fun uiPlural(@PluralsRes id: Int, count: Int, vararg args: Any): UiText = UiText.Plural(id, count, args.toList())
fun String.asUiText(): UiText = UiText.Plain(this)

@Composable
fun UiText.asString(): String = resolve(LocalContext.current)

/** "N file" / "N files" dengan pluralisasi sesuai bahasa. Angka diformat mengikuti locale. */
fun uiFiles(n: Long): UiText = UiText.Plural(R.plurals.bv_files, n.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(), listOf(com.diajarkoding.backupverifier.core.model.Format.count(n)))

/** Label status file untuk UI (dilokalkan). */
@StringRes
fun com.diajarkoding.backupverifier.core.model.FileStatus.labelRes(): Int = when (this) {
    com.diajarkoding.backupverifier.core.model.FileStatus.VERIFIED -> R.string.bv_status_verified
    com.diajarkoding.backupverifier.core.model.FileStatus.PROBABLE_MATCH -> R.string.bv_status_probable
    com.diajarkoding.backupverifier.core.model.FileStatus.NOT_IN_MANIFEST -> R.string.bv_status_not_in_manifest
    com.diajarkoding.backupverifier.core.model.FileStatus.SIZE_MATCH -> R.string.bv_status_size_match
    com.diajarkoding.backupverifier.core.model.FileStatus.MISMATCH -> R.string.bv_status_mismatch
    com.diajarkoding.backupverifier.core.model.FileStatus.CHANGED_SINCE_HASH -> R.string.bv_status_changed
    com.diajarkoding.backupverifier.core.model.FileStatus.UNREADABLE -> R.string.bv_status_unreadable
    com.diajarkoding.backupverifier.core.model.FileStatus.EXCLUDED -> R.string.bv_status_excluded
}
