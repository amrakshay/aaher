package dev.amrakshay.aaher.domain

import kotlin.math.pow

/**
 * WCAG contrast ratios, over plain `0xRRGGBB` values.
 *
 * This app is used standing in a courtyard in December sun, by someone who is
 * not looking at the screen for more than a second at a time. Contrast is a
 * functional requirement here, not an accessibility checkbox — and it is the
 * kind of thing that rots silently the next time someone "tunes" a colour.
 * Putting the maths here lets a test assert the palette, so a change that makes
 * text unreadable fails the build instead of being discovered at a wedding.
 *
 * The numbers it produces are not a substitute for holding a phone outdoors:
 * they say a pairing is not obviously bad, not that it is readable in sunlight.
 * See docs/PLAN.md §7, M5.
 */
object Contrast {

    /** 4.5:1 — WCAG AA for body text. */
    const val AA_BODY = 4.5

    /** 3:1 — AA for text at 18pt-and-up, and for the edges of controls. */
    const val AA_LARGE = 3.0

    fun relativeLuminance(rgb: Int): Double {
        fun channel(value: Int): Double {
            val c = value / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        val r = channel((rgb shr 16) and 0xFF)
        val g = channel((rgb shr 8) and 0xFF)
        val b = channel(rgb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun ratio(a: Int, b: Int): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        val lighter = maxOf(la, lb)
        val darker = minOf(la, lb)
        return (lighter + 0.05) / (darker + 0.05)
    }

    /**
     * What a half-transparent white caption actually looks like over a
     * photograph — the capture screen's case, where the "background" is
     * whatever the camera is pointed at.
     */
    fun over(foreground: Int, background: Int, alpha: Double): Int {
        fun mix(shift: Int): Int {
            val f = (foreground shr shift) and 0xFF
            val b = (background shr shift) and 0xFF
            return (f * alpha + b * (1 - alpha)).toInt().coerceIn(0, 255)
        }
        return (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }
}
