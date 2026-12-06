package dev.amrakshay.aaher.domain

/**
 * The state behind the amount keypad: a string of digits, in **whole rupees**.
 *
 * The app draws its own keypad rather than using the system keyboard, so the
 * digits are large and in the same place every time, and so nothing else can be
 * typed into a money field. That makes the entry rules — what a digit does, what
 * backspace does, what the digits mean — ordinary pure functions, which is where
 * they belong: paise are what the database stores, and the conversion should be
 * in one place with a test on it.
 *
 * Paise are not typed. Gift amounts at a wedding are whole rupees (₹5,100,
 * ₹11,000, ₹21,000), and a decimal point on this keypad would cost every user a
 * mis-tap to save a case that does not happen.
 */
object AmountEntry {

    /** ₹9,99,99,999 is already absurd for one envelope; it is a guard, not a limit. */
    const val MAX_DIGITS = 8

    fun push(digits: String, digit: Char): String {
        if (!digit.isDigit()) return digits
        // A leading zero means nothing and makes "0500" look like a real amount.
        if (digits.isEmpty() && digit == '0') return digits
        if (digits.length >= MAX_DIGITS) return digits
        return digits + digit
    }

    fun backspace(digits: String): String = digits.dropLast(1)

    /** Null when nothing has been typed: the amount stays pending, never zero. */
    fun toPaise(digits: String): Long? =
        digits.ifEmpty { null }?.toLong()?.let(Money::rupeesToPaise)

    /** What an existing amount looks like when the screen opens on it. */
    fun fromPaise(paise: Long?): String = when {
        paise == null -> ""
        // A stored amount with paise in it cannot be re-typed on a rupee keypad;
        // showing the rupees is better than clearing the field, and saving only
        // happens if the operator actually types.
        else -> (paise / Money.PAISE_PER_RUPEE).toString()
    }

    /** "11,000", or "0" while nothing has been typed yet. */
    fun display(digits: String): String =
        if (digits.isEmpty()) "0" else Money.groupIndian(digits.toLong())
}
