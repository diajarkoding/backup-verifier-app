package com.diajarkoding.backupverifier.tests

import java.io.File
import org.json.JSONArray

/** Membuat dataset sisi HP dari assets/dataset.json. Generator HARUS identik dengan tools/make_scenario_dataset.py. */
object DatasetFactory {
    fun blob(seed: Long, n: Int): ByteArray {
        var x = seed * -7046029254386353131L + 0x1234567L // 0x9E3779B97F4A7C15 (bertanda)
        if (x == 0L) x = 1
        val out = ByteArray(n)
        for (i in 0 until n) {
            x = x xor (x shl 13); x = x xor (x ushr 7); x = x xor (x shl 17)
            out[i] = ((x ushr 24) and 0xFF).toByte()
        }
        return out
    }

    fun build(spec: String, root: File) {
        root.deleteRecursively(); root.mkdirs()
        val arr = JSONArray(spec)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            var data = blob(o.getLong("seed"), o.getInt("size"))
            if (!o.isNull("flip")) data[o.getInt("flip")] = (data[o.getInt("flip")].toInt() xor 0xFF).toByte()
            data += o.getString("append").toByteArray()
            File(root, o.getString("rel")).also { it.parentFile!!.mkdirs() }.writeBytes(data)
        }
    }
}
