package danilovl.gallery

import android.app.Application
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import danilovl.gallery.data.PhotoRepository
import danilovl.gallery.data.ShowcaseStore
import danilovl.gallery.data.ThumbnailFetcher
import danilovl.gallery.data.ThumbnailKeyer
import danilovl.gallery.util.LocaleHelper

class GalleryApplication : Application(), SingletonImageLoader.Factory {

    /** Manual DI container: the app is small enough that Hilt would be overkill. */
    val photoRepository: PhotoRepository by lazy { PhotoRepository(this) }
    val showcaseStore: ShowcaseStore by lazy { ShowcaseStore(this) }

    override fun onCreate() {
        super.onCreate()
        LocaleHelper.migrateLegacySetting(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(ThumbnailKeyer())
                // System thumbnails exist only on API 29+; below that the grid loads the original image.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(ThumbnailFetcher.Factory())
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .build()
}
