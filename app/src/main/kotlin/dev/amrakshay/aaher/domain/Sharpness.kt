package dev.amrakshay.aaher.domain

/**
 * How sharp a photo is, as the variance of its Laplacian.
 *
 * A blurred image has little high-frequency detail, so the second derivative is
 * small nearly everywhere and its variance is low. A sharp one has edges, and
 * the variance is high. It is a crude measure and it is the right one here: it
 * costs a few milliseconds, needs no model, and only has to answer "is this
 * worth a second look" while the envelope is still in the operator's hand.
 *
 * It is deliberately a pure function over a grayscale array so it can be tested
 * without an Android bitmap.
 */
object Sharpness {

    /**
     * Below this, the review screen says "Looks blurry — retake?".
     *
     * Tuned to nag rather than block: the operator can always Keep anyway, and a
     * false warning costs one glance, while a missed blurry photo costs a name
     * nobody can read weeks later. **This number is a guess until it has been
     * checked against real envelope photos in hall lighting** (docs/PLAN.md §7,
     * M5).
     */
    const val SUSPECT_BELOW = 120f

    fun isSuspect(variance: Float?): Boolean = variance != null && variance < SUSPECT_BELOW

    /**
     * Laplacian variance of a grayscale image, 0..255 per pixel, row-major.
     *
     * Uses the 4-neighbour kernel
     * ```
     *      0  1  0
     *      1 -4  1
     *      0  1  0
     *  ```
     * and skips the border, where the kernel does not fit. Returns 0 for an
     * image too small to have an interior.
     */
    fun laplacianVariance(gray: IntArray, width: Int, height: Int): Float {
        require(gray.size == width * height) {
            "expected ${width * height} pixels, got ${gray.size}"
        }
        if (width < 3 || height < 3) return 0f

        var sum = 0.0
        var sumSq = 0.0
        var n = 0

        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val i = row + x
                val lap = (
                    gray[i - 1] + gray[i + 1] +
                        gray[i - width] + gray[i + width] -
                        4 * gray[i]
                    ).toDouble()
                sum += lap
                sumSq += lap * lap
                n++
            }
        }

        if (n == 0) return 0f
        val mean = sum / n
        return ((sumSq / n) - mean * mean).toFloat()
    }
}
