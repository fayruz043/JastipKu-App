package com.jastipresu.ui.performance

import android.content.Context
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import okio.Path.Companion.toOkioPath

/**
 * Configures a single shared Coil [ImageLoader] tuned for smooth list scrolling:
 * - Bounded 20% memory cache & 50 MB disk cache for instant avatar/receipt hits
 * - RGB_565 decoding when alpha isn't needed (~50% bitmap RAM reduction)
 * - Short 120ms crossfade instead of heavy 300ms transitions
 */
object JastipKuImageLoader {
    @Volatile
    private var installed = false

    fun ensureInstalled(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            val appContext = context.applicationContext
            Coil.setImageLoader {
                create(appContext)
            }
            installed = true
        }
    }

    fun create(appContext: Context): ImageLoader {
        val diskCacheDir = appContext.cacheDir.resolve("coil_image_cache").apply {
            if (!exists()) mkdirs()
        }
        return ImageLoader.Builder(appContext)
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(diskCacheDir.toOkioPath())
                    .maxSizeBytes(50L * 1024L * 1024L)
                    .build()
            }
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .respectCacheHeaders(false)
            .allowRgb565(true)
            .crossfade(120)
            .build()
    }
}
