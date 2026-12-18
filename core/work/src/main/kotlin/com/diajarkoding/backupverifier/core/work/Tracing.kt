package com.diajarkoding.backupverifier.core.work

import android.os.Trace

/** Penanda trace untuk Perfetto/Macrobenchmark. Hanya untuk blok SINKRON (begin/end harus di thread yang sama). */
internal inline fun <T> traced(name: String, block: () -> T): T {
    Trace.beginSection(name)
    try { return block() } finally { Trace.endSection() }
}
