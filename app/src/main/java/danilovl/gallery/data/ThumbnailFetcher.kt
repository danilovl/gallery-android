package danilovl.gallery.data

import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import coil3.size.pxOrElse

/** Coil model that loads the system-cached MediaStore thumbnail instead of decoding the full image. */
data class MediaThumbnail(val uri: Uri)

/** Grid model: a cheap system thumbnail on API 29+, the original image (downsampled by Coil) below. */
fun thumbnailModel(photo: Photo): Any =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaThumbnail(photo.uri) else photo.uri

/** Memory cache key shared by the grid and the viewer (used as the viewer's instant placeholder). */
fun thumbnailCacheKey(photo: Photo): String = "thumb:${photo.id}"

@RequiresApi(Build.VERSION_CODES.Q)
class ThumbnailFetcher(
    private val data: MediaThumbnail,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val width = options.size.width.pxOrElse { DEFAULT_SIZE }
        val height = options.size.height.pxOrElse { DEFAULT_SIZE }
        val bitmap = options.context.contentResolver.loadThumbnail(
            data.uri,
            android.util.Size(width, height),
            null
        )
        return ImageFetchResult(
            image = bitmap.asImage(),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    class Factory : Fetcher.Factory<MediaThumbnail> {
        override fun create(data: MediaThumbnail, options: Options, imageLoader: ImageLoader): Fetcher? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ThumbnailFetcher(data, options) else null
    }

    private companion object {
        const val DEFAULT_SIZE = 384
    }
}

class ThumbnailKeyer : Keyer<MediaThumbnail> {
    override fun key(data: MediaThumbnail, options: Options): String = "mt:${data.uri}"
}
