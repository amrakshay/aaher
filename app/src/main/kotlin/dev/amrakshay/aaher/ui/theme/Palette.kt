package dev.amrakshay.aaher.ui.theme

/**
 * The palette, as plain `0xRRGGBB` numbers.
 *
 * Kept apart from [AaherTheme] so a test can assert the contrast of every
 * pairing the app actually draws, without an Android runtime. Marigold and deep
 * maroon are haldi and wedding-sari colours rather than default Material blue —
 * but the capture screen is used outdoors, so every pairing has to earn its
 * place against [dev.amrakshay.aaher.domain.Contrast].
 */
internal object Palette {
    const val MARIGOLD = 0xE8A317
    const val MARIGOLD_DARK = 0xC8860A
    const val MAROON = 0x7A1F2B
    const val MAROON_LIGHT = 0x9B3443
    const val CREAM = 0xFFF8ED
    const val INK = 0x1A1512
    const val WHITE = 0xFFFFFF

    /** Selected chips. Material's own secondaryContainer is lavender. */
    const val MARIGOLD_PALE = 0xF6E2B4
    const val BARK = 0x4A3708

    const val DARK_BACKGROUND = 0x14110E
    const val DARK_SURFACE = 0x1F1B16
    const val DARK_CHIP = 0x4A2A1A

    /** The capture screen's own: white on whatever the camera sees. */
    const val SCRIM_BLACK = 0x000000

    /** A white envelope under a tent light — the worst case the overlay faces. */
    const val BRIGHT_SCENE = 0xF2F2F2
}
