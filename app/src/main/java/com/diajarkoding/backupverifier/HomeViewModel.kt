package com.diajarkoding.backupverifier

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diajarkoding.backupverifier.core.data.manifest.ManifestRepository
import com.diajarkoding.backupverifier.core.work.ScanController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@Immutable
data class HomeUi(val permissionOk: Boolean = false, val permissionText: String = "", val manifestText: String = "Belum ada manifest", val hasManifest: Boolean = false, val legacyBlocked: Boolean = false, val loaded: Boolean = false)

@HiltViewModel
class HomeViewModel @Inject constructor(manifests: ManifestRepository, private val scan: ScanController) : ViewModel() {
    private val tick = MutableStateFlow(0)

    val state: StateFlow<HomeUi> = combine(manifests.observeActive(), tick) { m, _ ->
        val pre = scan.precondition()
        HomeUi(
            permissionOk = pre == null,
            permissionText = pre ?: "Akses storage siap",
            loaded = true,
            hasManifest = m != null,
            legacyBlocked = scan.legacyBlocked(),
            manifestText = m?.let { "${it.label} (${it.entryCount} entri)" } ?: "Belum ada manifest",
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUi())

    fun refresh() { tick.value++ }
}
