package com.diajarkoding.backupverifier.feature.manifest

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diajarkoding.backupverifier.core.data.db.ManifestEntity
import com.diajarkoding.backupverifier.core.designsystem.UiText
import com.diajarkoding.backupverifier.core.designsystem.uiPlural
import com.diajarkoding.backupverifier.core.designsystem.uiText
import com.diajarkoding.backupverifier.core.data.manifest.ManifestRejectedException
import com.diajarkoding.backupverifier.core.data.manifest.ManifestRule
import com.diajarkoding.backupverifier.core.data.manifest.ManifestRepository
import com.diajarkoding.backupverifier.core.work.ScanController
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Jembatan intent VIEW/SEND dari Activity ke ViewModel (satu jalur impor yang sama dengan picker). */
object ImportIntentBus {
    val uris = MutableSharedFlow<Uri>(replay = 1, extraBufferCapacity = 4)
    fun offer(uri: Uri) { uris.tryEmit(uri) }
    fun consume() { uris.resetReplayCache() }
}

@Immutable
data class ManifestUi(
    val label: String, val createdText: String, val ageDays: Long, val ageLevel: AgeLevel,
    val ageText: UiText, val entryCountText: UiText, val partialSpec: String,
)

enum class AgeLevel { OK, WARN, BLOCK }

@Immutable
data class ManifestScreenState(val manifest: ManifestUi? = null, val importing: Boolean = false, val error: UiText? = null, val info: UiText? = null, val rejectedRule: ManifestRule? = null,
    /** Pesan teknis asli validator (nama kolom, angka). Bahasa Indonesia, ditampilkan sebagai detail. */ val errorDetail: String? = null)

@HiltViewModel
class ManifestViewModel @Inject constructor(
    private val repo: ManifestRepository,
    private val scan: ScanController,
) : ViewModel() {
    private val transient = MutableStateFlow(Triple(false, null as UiText?, null as UiText?))
    private val detail = MutableStateFlow<String?>(null)
    private val rule = MutableStateFlow<ManifestRule?>(null)

    val state: StateFlow<ManifestScreenState> = combine(repo.observeActive(), transient, rule, detail) { m, t, r, dt ->
        ManifestScreenState(m?.let(::toUi), t.first, t.second, t.third, r, dt)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ManifestScreenState())

    init {
        viewModelScope.launch { ImportIntentBus.uris.collect { uri -> ImportIntentBus.consume(); import(uri) } }
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            transient.value = Triple(true, null, null); rule.value = null; detail.value = null
            scan.pause() // hasil scan lama tidak berlaku untuk manifest baru
            try {
                val m = repo.import(uri)
                transient.value = Triple(false, null, uiText(R.string.manifest_info_imported, m.label))
            } catch (e: ManifestRejectedException) {
                transient.value = Triple(false, uiText(R.string.manifest_rejected_generic), null); rule.value = e.rule; detail.value = e.message
            } catch (e: Exception) {
                transient.value = Triple(false, uiText(R.string.manifest_import_error, e.message ?: e.javaClass.simpleName), null)
            }
        }
    }

    fun dismissError() { transient.value = Triple(false, null, transient.value.third); rule.value = null; detail.value = null }
    fun dismissInfo() { transient.value = Triple(false, transient.value.second, null) }

    private fun toUi(m: ManifestEntity): ManifestUi {
        val days = (System.currentTimeMillis() - m.createdAt) / 86_400_000L
        val level = when { days > 30 -> AgeLevel.BLOCK; days > 7 -> AgeLevel.WARN; else -> AgeLevel.OK }
        val d = uiPlural(R.plurals.manifest_days, days.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(), days)
        val text = when (level) {
            AgeLevel.OK -> d
            AgeLevel.WARN -> uiText(R.string.manifest_age_warn, d)
            AgeLevel.BLOCK -> uiText(R.string.manifest_age_block, d)
        }
        val fmt = SimpleDateFormat("d MMM yyyy HH:mm", Locale.getDefault())
        return ManifestUi(m.label, fmt.format(Date(m.createdAt)), days, level, text, uiPlural(R.plurals.manifest_entries, m.entryCount, String.format(Locale.getDefault(), "%,d", m.entryCount)), m.partialSpec)
    }
}
