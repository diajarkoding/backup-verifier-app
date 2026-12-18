package com.diajarkoding.backupverifier.benchmark

import android.content.Intent
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

private const val PKG = "com.diajarkoding.backupverifier"

/**
 * Prasyarat (disiapkan manual, lihat docs/laporan-F6.md): izin storage sudah diberikan, manifest `media.bvm` sudah
 * diimpor, dan scan penuh sudah selesai. Tes ini TIDAK menghapus atau mengubah file apa pun.
 */
@OptIn(androidx.benchmark.macro.ExperimentalMacrobenchmarkApi::class)
class Benchmarks {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun startupCold() = rule.measureRepeated(
        packageName = PKG, metrics = listOf(StartupTimingMetric()), iterations = 10,
        startupMode = StartupMode.COLD, compilationMode = CompilationMode.Ignore(),
    ) {
        pressHome()
        startActivityAndWait()
    }

    @Test fun startupColdNoProfile() = rule.measureRepeated(
        packageName = PKG, metrics = listOf(StartupTimingMetric()), iterations = 10,
        startupMode = StartupMode.COLD, compilationMode = CompilationMode.None(),
    ) {
        pressHome()
        startActivityAndWait()
    }

    /** Daftar "Belum aman" (puluhan ribu baris, Paging): fling berulang = beribu baris. */
    @Test fun scrollUnsafeList() = rule.measureRepeated(
        packageName = PKG, metrics = listOf(FrameTimingMetric()), iterations = 5,
        startupMode = StartupMode.WARM, compilationMode = CompilationMode.Ignore(),
        setupBlock = {
            pressHome()
            startActivityAndWait()
            val card = device.wait(Until.findObject(By.textContains("Not safe yet")), 10_000)
                ?: error("kartu 'Not safe yet' tidak ditemukan; scan belum dijalankan?")
            card.click()
            device.wait(Until.hasObject(By.scrollable(true)), 10_000)
        },
    ) {
        // Tab alasan juga "scrollable"; ambil yang tertinggi (daftar baris). Cari ulang tiap fling: Paging menyusun ulang node.
        fun list() = device.findObjects(By.scrollable(true)).maxByOrNull { it.visibleBounds.height() } ?: error("daftar tidak ditemukan")
        repeat(12) { list().apply { setGestureMargin(device.displayWidth / 5) }.fling(Direction.DOWN); device.waitForIdle() }
        repeat(12) { list().apply { setGestureMargin(device.displayWidth / 5) }.fling(Direction.UP); device.waitForIdle() }
    }
}
