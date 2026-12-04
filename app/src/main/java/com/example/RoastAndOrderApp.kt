package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

class RoastAndOrderApp : Application(), ImageLoaderFactory {
  override fun newImageLoader(): ImageLoader =
    ImageLoader.Builder(this)
      .memoryCache {
        MemoryCache.Builder(this)
          .maxSizePercent(0.22)
          .build()
      }
      .diskCache {
        DiskCache.Builder()
          .directory(cacheDir.resolve("coil_image_cache"))
          .maxSizeBytes(40L * 1024L * 1024L)
          .build()
      }
      .allowRgb565(true)
      .crossfade(false)
      .respectCacheHeaders(false)
      .build()
}
