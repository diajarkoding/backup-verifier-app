package com.diajarkoding.backupverifier.feature.delete

import android.content.Context
import android.graphics.Bitmap
import android.media.ThumbnailUtils
import android.util.Size
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diajarkoding.backupverifier.core.designsystem.UiText
import com.diajarkoding.backupverifier.core.designsystem.asUiText
import com.diajarkoding.backupverifier.core.designsystem.uiFiles
import com.diajarkoding.backupverifier.core.designsystem.uiPlural
import com.diajarkoding.backupverifier.core.designsystem.uiText
import com.diajarkoding.backupverifier.core.data.SettingsRepository
import com.diajarkoding.backupverifier.core.data.delete.Operation
import com.diajarkoding.backupverifier.core.data.db.CountBytes
import com.diajarkoding.backupverifier.core.data.db.DeleteDao
import com.diajarkoding.backupverifier.core.data.db.ScanDao
import com.diajarkoding.backupverifier.core.data.delete.DeleteExecutor
import com.diajarkoding.backupverifier.core.data.delete.DeletionGate
import com.diajarkoding.backupverifier.core.data.delete.OperationLock
import com.diajarkoding.backupverifier.core.data.delete.PermanentConfirmation
import com.diajarkoding.backupverifier.core.data.delete.SelectionHolder
import com.diajarkoding.backupverifier.core.data.manifest.ManifestRepository
import com.diajarkoding.backupverifier.core.model.Format
import com.diajarkoding.backupverifier.core.model.ResultRules
import com.diajarkoding.backupverifier.core.model.ScanSessionState
import com.diajarkoding.backupverifier.core.work.Stage3Scope
import com.diajarkoding.backupverifier.core.work.Stage3Verifier
import com.diajarkoding.backupverifier.core.work.ThrottleController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Phase { IDLE, VERIFYING, VERIFIED, DELETING, DONE }

@Immutable data class Thumb(val name: String, val bitmap: ImageBitmap?)

@Immutable
data class DeleteUi(
    val phase: Phase = Phase.IDLE,
    val manifestText: UiText = UiText.Plain(""),
    val blockReason: UiText? = null,
    val scopeText: UiText = UiText.Plain(""),
    val includeRecent: Boolean = false,
    val newFileDays: Int = ResultRules.DEFAULT_NEW_FILE_DAYS,
    val progressText: UiText? = null,
    val verifySummary: UiText? = null,
    val readyText: UiText = UiText.Plain(""),
    val recentText: UiText = UiText.Plain(""),
    val selectedText: UiText = UiText.Plain(""),
    val canVerify: Boolean = false,
    val canDelete: Boolean = false,
    val permanent: Boolean = false,
    val typed: String = "",
    val thumbs: ImmutableList<Thumb> = persistentListOf(),
    val resultText: UiText? = null,
    /** Teks pilihan eksplisit dari daftar folder; null = tanpa pilihan (semua kandidat). */
    val selectionText: UiText? = null,
    // Progres tahap 3 (mockup 10)
    val vDone: Int = 0, val vTotal: Long = 0, val vVerified: Int = 0, val vMismatch: Int = 0, val vChanged: Int = 0,
    val vBytesText: String = "0 B", val vTotalBytesText: String = "0 B", val vFraction: Float? = null,
    /** Diisi saat penghapusan selesai; UI menavigasi ke layar Hasil lalu memanggil [consumeResult]. */
    val resultBatch: String? = null,
    val recentCount: Long = 0,
    /** Boleh membuka sheet permanen (belum perlu HAPUS diketik). */
    val canDeletePermanentStep: Boolean = false,
)

internal data class Local(
    val phase: Phase = Phase.IDLE, val session: String? = null, val cutoff: Long = 0, val includeRecent: Boolean = false,
    /** Dibekukan saat verifikasi: dipakai verifier, eksekutor, dan hitungan "siap dihapus". TIDAK mengubah sakelar [includeRecent] milik pengguna. */
    val sessionIncludeRecent: Boolean = false,
    val permanent: Boolean = false, val typed: String = "", val scope: CountBytes = CountBytes(0, 0), val progress: UiText? = null,
    val verifySummary: UiText? = null, val result: UiText? = null, val manifestText: UiText = UiText.Plain(""), val block: UiText? = null,
    val thumbs: List<Thumb> = emptyList(),
    val vp: com.diajarkoding.backupverifier.core.work.Stage3Progress? = null, val resultBatch: String? = null,
)

/** Dengan pilihan eksplisit, file baru yang dipilih ikut; tanpa pilihan, ikuti sakelar pengguna. */
internal fun verifyIncludeRecent(userSwitch: Boolean, selectionEmpty: Boolean, selectionHasRecent: Boolean): Boolean =
    if (selectionEmpty) userSwitch else selectionHasRecent

/**
 * Pilihan berubah setelah verifikasi selesai → hasil verifikasi itu tidak lagi sesuai dengan yang tampil di layar.
 * Buang sesi supaya pengguna harus memverifikasi ulang (gerbang hapus tidak pernah memakai sesi basi).
 */
internal fun Local.invalidatedBySelectionChange(): Local =
    if (phase != Phase.VERIFIED) this
    else copy(phase = Phase.IDLE, session = null, vp = null, verifySummary = null, thumbs = emptyList(), sessionIncludeRecent = false)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DeleteViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val manifests: ManifestRepository,
    private val dao: DeleteDao,
    private val scanDao: ScanDao,
    private val settings: SettingsRepository,
    private val executor: DeleteExecutor,
    private val lock: OperationLock,
    private val selection: SelectionHolder,
) : ViewModel() {
    private val local = MutableStateFlow(Local())
    private val days = settings.newFileDays.stateIn(viewModelScope, SharingStarted.Eagerly, ResultRules.DEFAULT_NEW_FILE_DAYS)

    private val old = local.flatMapLatest { l -> l.session?.let { dao.observeVerifiedOld(it, l.cutoff) } ?: flowOf(CountBytes(0, 0)) }
    private val recent = local.flatMapLatest { l -> l.session?.let { dao.observeVerifiedRecent(it, l.cutoff) } ?: flowOf(CountBytes(0, 0)) }

    val state: StateFlow<DeleteUi> = combine(local, lock.current, days, combine(old, recent) { o, r -> o to r }, selection.state) { l, busy, d, or, sel ->
        val o = or.first; val r = or.second
        val selected = if (l.sessionIncludeRecent) CountBytes(o.n + r.n, o.bytes + r.bytes) else o
        val ready = l.session != null && l.phase in setOf(Phase.VERIFIED, Phase.DONE)
        val blocked = l.block ?: busy?.let { uiText(R.string.delete_busy, uiText(when (it) { Operation.SCAN -> R.string.delete_op_scan; Operation.VERIFY -> R.string.delete_op_verify; Operation.DELETE -> R.string.delete_op_delete })) }
        DeleteUi(
            phase = l.phase, manifestText = l.manifestText, blockReason = blocked,
            scopeText = uiText(R.string.delete_scope, uiFiles(l.scope.n), Format.bytes(l.scope.bytes)),
            includeRecent = l.includeRecent, newFileDays = d, progressText = l.progress, verifySummary = l.verifySummary,
            readyText = uiText(R.string.delete_ready, uiFiles(o.n), Format.bytes(o.bytes)),
            recentText = uiText(R.string.delete_recent, uiPlural(R.plurals.delete_days_lt, d, d), uiFiles(r.n), Format.bytes(r.bytes)),
            selectedText = uiText(R.string.delete_selected, uiFiles(selected.n), Format.bytes(selected.bytes)),
            canVerify = blocked == null && l.scope.n > 0 && l.phase in setOf(Phase.IDLE, Phase.VERIFIED, Phase.DONE),
            canDelete = blocked == null && ready && selected.n > 0 && (!l.permanent || PermanentConfirmation.parse(l.typed) != null),
            permanent = l.permanent, typed = l.typed, thumbs = l.thumbs.toImmutableList(), resultText = l.result,
            vDone = l.vp?.done ?: 0, vTotal = l.vp?.total ?: 0, vVerified = l.vp?.verified ?: 0, vMismatch = l.vp?.mismatch ?: 0, vChanged = l.vp?.changed ?: 0,
            vBytesText = Format.bytes(l.vp?.bytesDone ?: 0), vTotalBytesText = Format.bytes(l.scope.bytes),
            vFraction = l.vp?.let { if (it.total > 0) (it.done.toFloat() / it.total).coerceIn(0f, 1f) else null },
            resultBatch = l.resultBatch, recentCount = r.n,
            canDeletePermanentStep = blocked == null && ready && selected.n > 0,
            selectionText = if (sel.isEmpty) null else uiText(R.string.delete_selection, uiFiles(sel.count.toLong()), if (sel.folder.isEmpty()) uiText(R.string.delete_root) else sel.folder.asUiText(), Format.bytes(sel.bytes)),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DeleteUi())

    init {
        // Cakupan harus mengikuti pilihan (SelectionHolder) yang diubah dari layar folder; emisi pertama = refresh awal.
        viewModelScope.launch {
            var first = true
            selection.state.collect {
                if (!first) local.update { l -> l.invalidatedBySelectionChange() }
                first = false
                refresh()
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val m = manifests.active()
            val lastScan = scanDao.latestSession()
            val block = when {
                m == null -> uiText(R.string.delete_block_no_manifest)
                System.currentTimeMillis() - m.createdAt > DeletionGate.MANIFEST_MAX_AGE_MS -> uiText(R.string.delete_block_stale)
                lastScan == null || lastScan.state != ScanSessionState.FINISHED -> uiText(R.string.delete_block_scan_first)
                else -> null
            }
            val text = m?.let {
                val age = ((System.currentTimeMillis() - it.createdAt) / ResultRules.DAY_MS).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
                uiText(R.string.delete_manifest_text, it.label, uiPlural(R.plurals.delete_entries, it.entryCount, Format.count(it.entryCount.toLong())), uiPlural(R.plurals.delete_age_days, age, age))
            } ?: UiText.Plain("-")
            val cutoff = ResultRules.cutoff(System.currentTimeMillis(), days.value)
            val sel = selection.state.value
            local.update { l ->
                val scope = if (sel.isEmpty) dao.stage3Scope(if (l.includeRecent) 1 else 0, cutoff, null) else CountBytes(sel.count.toLong(), sel.bytes)
                l.copy(manifestText = text, block = block, scope = scope)
            }
        }
    }

    /** Dipanggil setelah UI membuka layar Hasil. */
    fun consumeResult() { local.update { it.copy(result = null, resultBatch = null, phase = Phase.IDLE, session = null, vp = null, verifySummary = null, thumbs = emptyList()) } }

    fun clearSelection() { selection.clear(); refresh() }

    fun setIncludeRecent(v: Boolean) { local.update { it.copy(includeRecent = v) }; refresh() }
    fun setPermanent(v: Boolean) = local.update { it.copy(permanent = v, typed = "") }
    fun setTyped(t: String) = local.update { it.copy(typed = t) }

    fun verify() {
        if (!state.value.canVerify) return
        viewModelScope.launch {
            val access = manifests.openAccess() ?: return@launch
            val session = UUID.randomUUID().toString()
            val cutoff = ResultRules.cutoff(System.currentTimeMillis(), days.value)
            val sel = selection.state.value
            // Dengan pilihan eksplisit: file baru yang dipilih ikut; tanpa pilihan: ikuti sakelar.
            val includeRecent = verifyIncludeRecent(local.value.includeRecent, sel.isEmpty, sel.hasRecent)
            local.update { it.copy(phase = Phase.VERIFYING, session = null, cutoff = cutoff, sessionIncludeRecent = includeRecent, progress = uiText(R.string.delete_starting), verifySummary = null, result = null, thumbs = emptyList(), vp = null, resultBatch = null) }
            try {
                val ids = if (sel.isEmpty) null else sel.files.keys
                val res = Stage3Verifier(dao, access, lock, ThrottleController(ctx)).run(session, Stage3Scope(includeRecent, cutoff, null, ids)) { p ->
                    local.update { it.copy(vp = p, progress = uiText(R.string.delete_verifying, Format.count(p.done.toLong()), Format.count(p.total), Format.count(p.verified.toLong()))) }
                }
                if (res.refused != null) { local.update { it.copy(phase = Phase.IDLE, progress = null, result = uiText(R.string.delete_refused, res.refused!!)) }; return@launch }
                local.update {
                    it.copy(phase = Phase.VERIFIED, session = session, progress = null,
                        verifySummary = uiText(R.string.delete_verify_summary, res.verified, res.mismatch, res.changed, res.unreadable))
                }
                loadThumbs(session)
            } finally { access.close(); refresh() }
        }
    }

    private suspend fun loadThumbs(session: String) {
        val recs = dao.verifiedBatch(session, "", if (local.value.sessionIncludeRecent) 1 else 0, local.value.cutoff, 6)
        val thumbs = withContext(Dispatchers.IO) { recs.map { Thumb(File(it.path).name, thumbOf(File(it.path))) } }
        local.update { it.copy(thumbs = thumbs) }
    }

    private fun thumbOf(f: File): ImageBitmap? = runCatching {
        val size = Size(96, 96); val ext = f.extension.lowercase()
        val bmp: Bitmap? = when (ext) {
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic" -> ThumbnailUtils.createImageThumbnail(f, size, null)
            "mp4", "3gp", "mkv", "webm", "mov" -> ThumbnailUtils.createVideoThumbnail(f, size, null)
            else -> null
        }
        bmp?.asImageBitmap()
    }.getOrNull()

    fun delete() {
        val s = state.value
        if (!s.canDelete) return
        val l = local.value
        if (l.phase == Phase.DELETING) return
        // Fase diset SINKRON sebelum coroutine: ketuk ganda tidak bisa meluncurkan dua eksekusi.
        local.update { it.copy(phase = Phase.DELETING, progress = uiText(R.string.delete_processing), result = null) }
        viewModelScope.launch {
            val access = manifests.openAccess() ?: run { local.update { it.copy(phase = l.phase, progress = null) }; return@launch }
            val conf = if (l.permanent) PermanentConfirmation.parse(l.typed) ?: run { local.update { it.copy(phase = l.phase, progress = null, result = uiText(R.string.delete_type_exact)) }; access.close(); return@launch } else null
            try {
                val r = executor.executeSession(l.session!!, access, conf, l.sessionIncludeRecent, l.cutoff) { n ->
                    local.update { it.copy(progress = uiText(R.string.delete_processing_n, uiFiles(n.toLong()))) }
                }
                val msg = r.refused?.let { uiText(R.string.delete_refused, it) }
                    ?: uiText(R.string.delete_done, uiText(if (conf != null) R.string.delete_method_permanent else R.string.delete_method_trash), r.ok, r.skippedChanged, r.failed)
                local.update { it.copy(phase = Phase.DONE, progress = null, result = msg, resultBatch = if (r.refused == null) r.batchId else null, session = if (r.refused == null) null else it.session, typed = "") }
                if (r.refused == null) selection.clear()
            } finally { access.close(); refresh() }
        }
    }
}
