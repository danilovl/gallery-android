package danilovl.gallery.data

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import java.time.LocalDate

/**
 * A single image from MediaStore.
 *
 * [date] is the local calendar date of [dateTaken], computed once when the library is loaded,
 * so UI code never has to convert timestamps while composing.
 */
@Immutable
data class Photo(
    val id: Long,
    val dateTaken: Long,
    val date: LocalDate
) {
    val uri: Uri
        get() = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
}
