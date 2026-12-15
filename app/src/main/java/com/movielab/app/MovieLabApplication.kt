package com.movielab.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import java.io.File

class MovieLabApplication : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .diskCache {
                DiskCache.Builder()
                    .directory(File(filesDir, "movie-poster-cache"))
                    .maxSizeBytes(300L * 1024L * 1024L)
                    .build()
            }
            .build()
    }
}
