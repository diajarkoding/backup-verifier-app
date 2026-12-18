package com.diajarkoding.backupverifier.tests

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.diajarkoding.backupverifier.core.model.UnsafeReason
import com.diajarkoding.backupverifier.core.designsystem.asUiText
import com.diajarkoding.backupverifier.feature.results.ReasonTab
import com.diajarkoding.backupverifier.feature.results.ReasonTabs
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Regresi crash di Realme X: tab kosong (state awal sebelum data Room tiba) membuat PrimaryScrollableTabRow melempar IndexOutOfBounds. */
class ReasonTabsTest {
    @get:Rule val rule = createComposeRule()

    @Test fun tab_kosong_tidak_crash() {
        rule.setContent { ReasonTabs(persistentListOf(), UnsafeReason.NOT_IN_MANIFEST) {} }
        rule.waitForIdle()
    }

    @Test fun tab_terisi_menampilkan_jumlah_dan_bisa_dipilih() {
        var picked: UnsafeReason? = null
        val tabs = UnsafeReason.entries.mapIndexed { i, r -> ReasonTab(r, "Alasan$i".asUiText(), "$i", i.toLong()) }.toImmutableList()
        rule.setContent { ReasonTabs(tabs, UnsafeReason.NOT_IN_MANIFEST) { picked = it } }
        rule.onNodeWithText("Alasan1 (1)").performClick()
        assertEquals(UnsafeReason.MISMATCH, picked)
    }
}
