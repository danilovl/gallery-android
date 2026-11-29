package danilovl.gallery.data

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.Instant
import java.time.ZoneId

class PhotoRepository(context: Context) {

    private val resolver = context.applicationContext.contentResolver

    /** Blocking query; call from a background dispatcher. Result is not sorted. */
    fun loadPhotos(zone: ZoneId = ZoneId.systemDefault()): List<Photo> {
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DATE_MODIFIED
        )

        val cursor = resolver.query(COLLECTION, projection, null, null, null) ?: return emptyList()
        return cursor.use {
            val idCol = it.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val takenCol = it.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val addedCol = it.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val modifiedCol = it.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)

            val photos = ArrayList<Photo>(it.count)
            while (it.moveToNext()) {
                val taken = it.getLong(takenCol)
                val millis = when {
                    taken > 0L -> taken
                    else -> it.getLong(modifiedCol).takeIf { m -> m > 0L }?.times(1000L)
                        ?: (it.getLong(addedCol) * 1000L)
                }
                val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
                photos.add(Photo(id = it.getLong(idCol), dateTaken = millis, date = date))
            }
            photos
        }
    }

    /** Emits whenever the image collection changes (new photo taken, photo deleted, …). */
    fun changes(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(COLLECTION, true, observer)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }

    private companion object {
        val COLLECTION = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    }
}
