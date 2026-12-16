package com.rhythmx.app

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.rhythmx.app.data.RhythmXApi
import java.io.File

/**
 * Configures a high-throughput shared Coil ImageLoader backed by RhythmX's shared OkHttp connection
 * pool, hardware bitmaps on Android 9+, 25% heap memory cache, and 128 MB disk cache.
 */
class RhythmXApplication : Application(), ImageLoaderFactory {
  override fun onCreate() {
    super.onCreate()
    // Warm singleton API/OkHttp client cleanly once per process
    RhythmXApi.sharedInstance(this)
  }

  override fun newImageLoader(): ImageLoader =
    ImageLoader.Builder(this)
      .okHttpClient { RhythmXApi.sharedArtworkOkHttpClient(this) }
      .allowHardware(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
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
      .crossfade(100)
      .build()
}
