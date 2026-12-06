package dev.amrakshay.aaher.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import dev.amrakshay.aaher.domain.Sharpness
import java.io.File

/**
 * The Android side of the blur check: decode small, convert to grayscale, hand
 * the numbers to [Sharpness], which is pure and tested.
 */
object PhotoAnalysis {

    /**
     * Decoding the full image would cost tens of milliseconds and allocate a few
     * megabytes on the capture path. A thumbnail is enough: camera shake and a
     * missed focus are both visible at this size.
     */
    private const val SAMPLE_WIDTH = 240

    fun sharpnessOf(file: File): Float? {
        val bitmap = decodeSmall(file) ?: return null
        return try {
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

            // Rec. 601 luma, in integer arithmetic.
            val gray = IntArray(w * h) { i ->
                val p = pixels[i]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                (r * 299 + g * 587 + b * 114) / 1000
            }
            Sharpness.laplacianVariance(gray, w, h)
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeSmall(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= SAMPLE_WIDTH) sample *= 2

        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, options)
    }
}
