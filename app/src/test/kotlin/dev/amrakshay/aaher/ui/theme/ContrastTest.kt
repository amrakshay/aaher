package dev.amrakshay.aaher.ui.theme

import dev.amrakshay.aaher.domain.Contrast
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The palette, checked.
 *
 * This app is read at arm's length, outdoors, by someone who glances at it for
 * a second between two guests. These assertions do not prove the screen is
 * readable in December sun — only a phone outdoors proves that — but they stop
 * a future colour change from making it quietly worse.
 */
class ContrastTest {

    private fun assertAtLeast(minimum: Double, foreground: Int, background: Int, what: String) {
        val ratio = Contrast.ratio(foreground, background)
        assertTrue(
            "$what: %.2f:1, wanted at least %.1f:1".format(ratio, minimum),
            ratio >= minimum,
        )
    }

    @Test
    fun `body text on the app background`() {
        assertAtLeast(Contrast.AA_BODY, Palette.INK, Palette.CREAM, "ink on cream")
        assertAtLeast(Contrast.AA_BODY, Palette.INK, Palette.WHITE, "ink on a card")
    }

    @Test
    fun `text on the dark theme`() {
        assertAtLeast(Contrast.AA_BODY, Palette.CREAM, Palette.DARK_BACKGROUND, "cream on dark")
        assertAtLeast(Contrast.AA_BODY, Palette.CREAM, Palette.DARK_SURFACE, "cream on a dark card")
    }

    @Test
    fun `the primary button's label`() {
        // Every destructive-ish confirmation and the export button use this.
        assertAtLeast(Contrast.AA_BODY, Palette.WHITE, Palette.MAROON, "white on maroon")
    }

    @Test
    fun `maroon text on the app background`() {
        // "Add amount", the chips, the back arrows.
        assertAtLeast(Contrast.AA_BODY, Palette.MAROON, Palette.CREAM, "maroon on cream")
        assertAtLeast(Contrast.AA_BODY, Palette.MAROON, Palette.WHITE, "maroon on a card")
    }

    @Test
    fun `the blur warning is readable, dark on marigold`() {
        // The warning is drawn as dark text on a marigold slab precisely
        // because white on marigold is not readable; this is the test that
        // would catch someone "simplifying" it back to white.
        assertAtLeast(Contrast.AA_BODY, Palette.BARK, Palette.MARIGOLD, "dark on marigold")
        assertTrue(
            "white on marigold must stay rejected",
            Contrast.ratio(Palette.WHITE, Palette.MARIGOLD) < Contrast.AA_BODY,
        )
    }

    @Test
    fun `a selected chip`() {
        // Chips are named in the theme rather than left to Material, whose own
        // secondaryContainer is lavender. Having chosen the colours, the app
        // owns their contrast too.
        assertAtLeast(Contrast.AA_BODY, Palette.BARK, Palette.MARIGOLD_PALE, "chip, light")
        assertAtLeast(Contrast.AA_BODY, Palette.CREAM, Palette.DARK_CHIP, "chip, dark")
    }

    @Test
    fun `the capture overlay survives a white envelope under a tent light`() {
        // The viewfinder's number sits on a black scrim over whatever the
        // camera sees. The worst case is a bright scene, and that is the one
        // worth asserting: this is the only screen used outdoors.
        //
        // The scrim started at 35% and this test is why it is not: 35% gave
        // 2.7:1 over a white envelope, which is a caption you cannot read at
        // arm's length in sun. AA_BODY, not AA_LARGE, because "NEXT NUMBER" is
        // 11sp.
        val scrimmed = Contrast.over(Palette.SCRIM_BLACK, Palette.BRIGHT_SCENE, alpha = 0.55)
        assertAtLeast(Contrast.AA_BODY, Palette.WHITE, scrimmed, "white on the viewfinder scrim")
    }

    @Test
    fun `the control labels at the foot of the viewfinder`() {
        // They sit in the bottom of a gradient that reaches 70% black, and they
        // are 10sp, so they need the body threshold too.
        val footer = Contrast.over(Palette.SCRIM_BLACK, Palette.BRIGHT_SCENE, alpha = 0.70)
        assertAtLeast(Contrast.AA_BODY, Palette.WHITE, footer, "white on the footer gradient")
    }

    @Test
    fun `the review screen's number is readable whatever was photographed`() {
        // Review dims the whole frame to 90% black before drawing the number.
        val dimmed = Contrast.over(Palette.SCRIM_BLACK, Palette.BRIGHT_SCENE, alpha = 0.90)
        assertAtLeast(Contrast.AA_BODY, Palette.WHITE, dimmed, "white on the review scrim")
    }
}
