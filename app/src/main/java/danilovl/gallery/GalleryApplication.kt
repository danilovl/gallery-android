package danilovl.gallery

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import danilovl.gallery.data.PhotoRepository
import danilovl.gallery.data.ThumbnailFetcher
import danilovl.gallery.data.ThumbnailKeyer
import danilovl.gallery.util.LocaleHelper

class GalleryApplication : Application(), SingletonImageLoader.Factory {

    /** Manual DI container: the app is small enough that Hilt would be overkill. */
    val photoRepository: PhotoRepository by lazy { PhotoRepository(this) }

    override fun onCreate() {
        super.onCreate()
        LocaleHelper.migrateLegacySetting(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(ThumbnailKeyer())
                add(ThumbnailFetcher.Factory())
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .build()
}
