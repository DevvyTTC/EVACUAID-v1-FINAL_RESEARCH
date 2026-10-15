package com.application.optimizedevacuaid.util

import android.content.Context
import java.io.File
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object CacheManager {

    fun clearAppCache(context: Context): Long {
        var bytesFreed = 0L
        try {
            val cacheDir = context.cacheDir
            if (cacheDir != null && cacheDir.exists()) {
                bytesFreed += getFolderSize(cacheDir)
                deleteContents(cacheDir)
            }
            val externalCacheDir = context.externalCacheDir
            if (externalCacheDir != null && externalCacheDir.exists()) {
                bytesFreed += getFolderSize(externalCacheDir)
                deleteContents(externalCacheDir)
            }
            // Clear OSMDroid Tile Cache if present
            val osmdroidCache = File(context.cacheDir, "osmdroid")
            if (osmdroidCache.exists()) {
                bytesFreed += getFolderSize(osmdroidCache)
                deleteContents(osmdroidCache)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return bytesFreed
    }

    private fun deleteContents(file: File) {
        val files = file.listFiles() ?: return
        for (f in files) {
            if (f.isDirectory) {
                deleteContents(f)
            }
            f.delete()
        }
    }

    private fun getFolderSize(folder: File): Long {
        var length = 0L
        val files = folder.listFiles() ?: return 0L
        for (file in files) {
            length += if (file.isFile) file.length() else getFolderSize(file)
        }
        return length
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceAtMost(units.size - 1)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return String.format(Locale.US, "%.1f %s", value, units[digitGroups])
    }
}
