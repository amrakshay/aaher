package dev.amrakshay.aaher.ui.entries

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Loads an envelope photo, downsampled, off the main thread.
 *
 * Written by hand rather than pulled in with an image library: the app shows one
 * list of local JPEGs and nothing else, and an image loader would bring a cache,
 * a disk layer and a network stack into an app whose whole point is that it has
 * no network. [android.graphics.BitmapFactory]'s `inSampleSize` is the part of
 * such a library that is actually needed here — decoding a 12-megapixel photo to
 * fill a 56dp square is how a list of 200 envelopes runs out of memory.
 */
@Composable
fun rememberPhoto(file: File?, targetPx: Int): State<ImageBitmap?> =
    produceState<ImageBitmap?>(initialValue = null, file, targetPx) {
        value = withContext(Dispatchers.IO) {
            if (file == null || !file.exists()) return@withContext null
            runCatching { decodeDownsampled(file, targetPx) }.getOrNull()
        }
    }

private fun decodeDownsampled(file: File, targetPx: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while (
        bounds.outWidth / (sample * 2) >= targetPx &&
        bounds.outHeight / (sample * 2) >= targetPx
    ) {
        sample *= 2
    }

    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeFile(file.path, options)?.asImageBitmap()
}
