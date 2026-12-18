package com.diajarkoding.backupverifier.feature.manifest

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diajarkoding.backupverifier.core.data.db.ManifestEntity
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
    val ageText: String, val entryCountText: String, val partialSpec: String,
)

enum class AgeLevel { OK, WARN, BLOCK }

@Immutable
data class ManifestScreenState(val manifest: ManifestUi? = null, val importing: Boolean = false, val error: String? = null, val info: String? = null, val rejectedRule: ManifestRule? = null)

@HiltViewModel
class ManifestViewModel @Inject constructor(
    private val repo: ManifestRepository,
    private val scan: ScanController,
) : ViewModel() {
    private val transient = MutableStateFlow(Triple(false, null as String?, null as String?))
    private val rule = MutableStateFlow<ManifestRule?>(null)
    private val fmt = SimpleDateFormat("d MMM yyyy HH:mm", Locale.forLanguageTag("id-ID"))

    val state: StateFlow<ManifestScreenState> = combine(repo.observeActive(), transient, rule) { m, t, r ->
        ManifestScreenState(m?.let(::toUi), t.first, t.second, t.third, r)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ManifestScreenState())

    init {
        viewModelScope.launch { ImportIntentBus.uris.collect { uri -> ImportIntentBus.consume(); import(uri) } }
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            transient.value = Triple(true, null, null); rule.value = null
            scan.pause() // hasil scan lama tidak berlaku untuk manifest baru
            try {
                val m = repo.import(uri)
                transient.value = Triple(false, null, "Manifest '${m.label}' diimpor. Hasil scan lama dihapus.")
            } catch (e: ManifestRejectedException) {
                transient.value = Triple(false, e.message, null); rule.value = e.rule
            } catch (e: Exception) {
                transient.value = Triple(false, "Gagal mengimpor: ${e.message}", null)
            }
        }
    }

    fun dismissError() { transient.value = Triple(false, null, transient.value.third); rule.value = null }
    fun dismissInfo() { transient.value = Triple(false, transient.value.second, null) }

    private fun toUi(m: ManifestEntity): ManifestUi {
        val days = (System.currentTimeMillis() - m.createdAt) / 86_400_000L
        val level = when { days > 30 -> AgeLevel.BLOCK; days > 7 -> AgeLevel.WARN; else -> AgeLevel.OK }
        val text = when (level) {
            AgeLevel.OK -> "$days hari"
            AgeLevel.WARN -> "$days hari - sudah lama, sebaiknya buat manifest baru"
            AgeLevel.BLOCK -> "$days hari - TERLALU LAMA: penghapusan diblokir"
        }
        return ManifestUi(m.label, fmt.format(Date(m.createdAt)), days, level, text, String.format(Locale.forLanguageTag("id-ID"), "%,d entri", m.entryCount), m.partialSpec)
    }
}
