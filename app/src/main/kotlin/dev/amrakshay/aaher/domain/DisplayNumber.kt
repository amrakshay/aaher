package dev.amrakshay.aaher.domain

/**
 * The number the operator writes on the envelope.
 *
 * It is derived, never stored: the database holds the function's prefix and the
 * entry's serial separately, so a prefix typo can be corrected after the fact
 * without rewriting every row. See docs/PLAN.md §4.
 */
fun displayNumber(prefix: String, serial: Int): String = "$prefix-$serial"

/**
 * Prefixes go on envelopes in pen, under time pressure, so they are kept short
 * and unambiguous. Letters and digits only: a prefix with a space or a dash in
 * it makes the written number ambiguous to read back later.
 */
fun isValidPrefix(prefix: String): Boolean =
    prefix.isNotEmpty() && prefix.length <= 2 && prefix.all { it.isLetterOrDigit() }
