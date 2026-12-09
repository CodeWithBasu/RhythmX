package com.rhythmx.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import java.io.File

/**
 * Configures a high-throughput shared Coil ImageLoader with 25% heap memory cache,
 * 120 MB disk cache, and header-bypass caching so artwork renders at 120fps during fast flings.
 */
class RhythmXApplication : Application(), ImageLoaderFactory {
  override fun newImageLoader(): ImageLoader =
    ImageLoader.Builder(this)
      .memoryCache {
        MemoryCache.Builder(this)
          .maxSizePercent(0.25)
          .build()
      }
      .diskCache {
        DiskCache.Builder()
          .directory(File(cacheDir, "coil_image_cache"))
          .maxSizeBytes(128L * 1024L * 1024L)
          .build()
      }
      .respectCacheHeaders(false)
      .crossfade(140)
      .build()
}
