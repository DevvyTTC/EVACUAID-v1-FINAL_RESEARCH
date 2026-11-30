package com.application.optimizedevacuaid.util

import android.content.Context
import java.io.File
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object CacheManager {

    data class Result(val bytesFreed: Long, val failures: Int)

    fun clearAppCache(context: Context): Result {
        var bytesFreed = 0L
        var failures = 0
        try {
            for (root in listOfNotNull(context.cacheDir, context.externalCacheDir).distinctBy { it.canonicalPath }) {
                val boundary = root.canonicalFile.toPath()
                fun remove(file: File) {
                    if (!file.canonicalFile.toPath().startsWith(boundary)) { failures++; return }
                    if (file.isDirectory) file.listFiles()?.forEach(::remove)
                    val size = if (file.isFile) file.length() else 0L
                    if (file.delete()) bytesFreed += size else failures++
                }
                // MapView's tile workers may still be shutting down after navigation.
                // Never delete a potentially open osmdroid SQLite cache underneath them.
                root.listFiles()?.filterNot { it.name == "osmdroid" }?.forEach(::remove)
            }
        } catch (e: Exception) {
            failures++
        }
        return Result(bytesFreed, failures)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceAtMost(units.size - 1)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return String.format(Locale.US, "%.1f %s", value, units[digitGroups])
    }
}
