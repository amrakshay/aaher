package dev.amrakshay.aaher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SharpnessTest {

    private fun flat(w: Int, h: Int, value: Int) = IntArray(w * h) { value }

    /** Hard black/white stripes: as sharp as an image gets. */
    private fun stripes(w: Int, h: Int) = IntArray(w * h) { i -> if ((i % w) % 2 == 0) 0 else 255 }

    /** A gentle gradient: no edges, which is what a blurred photo looks like. */
    private fun gradient(w: Int, h: Int) = IntArray(w * h) { i -> (i % w) * 255 / w }

    @Test
    fun `a blank image has no detail at all`() {
        assertEquals(0f, Sharpness.laplacianVariance(flat(40, 40, 128), 40, 40), 0.001f)
    }

    @Test
    fun `a smooth gradient scores far below a sharp edge pattern`() {
        val blurry = Sharpness.laplacianVariance(gradient(40, 40), 40, 40)
        val sharp = Sharpness.laplacianVariance(stripes(40, 40), 40, 40)
        assertTrue("sharp=$sharp should beat blurry=$blurry", sharp > blurry * 100)
    }

    @Test
    fun `the suspect threshold separates the two`() {
        assertTrue(Sharpness.isSuspect(Sharpness.laplacianVariance(gradient(40, 40), 40, 40)))
        assertFalse(Sharpness.isSuspect(Sharpness.laplacianVariance(stripes(40, 40), 40, 40)))
    }

    @Test
    fun `noise counts as detail, so a noisy photo is never flagged blurry`() {
        // Worth stating: this check cannot tell a sharp photo from a grainy one.
        // It only catches smooth, detail-free images. That is the failure mode
        // it is for, and the operator can always Keep anyway.
        val rng = Random(7)
        val noise = IntArray(40 * 40) { rng.nextInt(256) }
        assertFalse(Sharpness.isSuspect(Sharpness.laplacianVariance(noise, 40, 40)))
    }

    @Test
    fun `an image too small to have an interior scores zero rather than crashing`() {
        assertEquals(0f, Sharpness.laplacianVariance(flat(2, 2, 10), 2, 2), 0.001f)
        assertEquals(0f, Sharpness.laplacianVariance(IntArray(0), 0, 0), 0.001f)
    }

    @Test
    fun `a missing score is not suspect`() {
        // Null means the check could not run, not that the photo is bad.
        assertFalse(Sharpness.isSuspect(null))
    }
}
