package dev.amrakshay.aaher.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every non-ASCII character the UI draws, checked against a list of glyphs that
 * have actually been seen rendering on the oldest Android this app supports.
 *
 * This exists because of a real defect: the export button was labelled with
 * U+2913 (⤓), which renders on a modern phone and draws an empty tofu box on
 * Android 7, where the system font has no such glyph. Nothing in the build said
 * so — the emulator the app was developed against had the glyph, and that is the
 * whole problem with checking this by eye.
 *
 * Adding a glyph here is a claim that it was looked at on an API 24 device. If
 * it has not been, use a plainer character; the Arrows and Latin-1 blocks are
 * safe nearly everywhere, and the decorative corners of Unicode are not.
 */
class GlyphsTest {

    private val devanagari = 'ऀ'..'ॿ'

    /** Each of these was read off an API 24 screen; see docs/compatibility.md. */
    private val allowed = setOf(
        '—', '–',      // em and en dash, in the running text
        '…',           // ellipsis
        '·',           // the separator in "HH · 41 · 6 Dec"
        '§',           // doc cross-references in comments
        '₹',           // rupee
        '→', '←', '↓', '↩', '‹',  // navigation and the export button
        '⟳',           // retake
        '✓', '✕',      // keep and cancel
        '⚠',           // the blurry-photo warning
        '⌫',           // the amount keypad's backspace
        '⬤',           // the capture dot
        '＋',          // the new-function plus
    )

    @Test
    fun `every glyph the UI draws exists on the oldest supported Android`() {
        val offenders = mutableListOf<String>()

        File("src/main/kotlin").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                file.readLines().forEachIndexed { index, line ->
                    line.forEach { ch ->
                        val ok = ch.code < 128 || ch in devanagari || ch in allowed
                        if (!ok) {
                            offenders += "${file.path}:${index + 1}  " +
                                "U+%04X '%s'".format(ch.code, ch)
                        }
                    }
                }
            }

        assertTrue(
            "glyphs not known to render on API 24 — check one on an old device " +
                "and add it to GlyphsTest.allowed, or use a plainer character:\n" +
                offenders.distinct().joinToString("\n"),
            offenders.isEmpty(),
        )
    }
}
