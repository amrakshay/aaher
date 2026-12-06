package dev.amrakshay.aaher.domain

/**
 * Money, in paise.
 *
 * Amounts are integers everywhere: `Long` paise in the database, in the UI state
 * and in the export. Never `Double`, never a formatted string. A wedding's gift
 * total is a number people will check against a bank deposit, and floating-point
 * rupees drift by a paisa every few hundred additions.
 *
 * Formatting is Indian grouping — ₹4,86,500, not ₹486,500 — and is written out
 * here rather than taken from `NumberFormat`, because the grouping the app shows
 * should not depend on which locale the phone happens to be set to.
 */
object Money {

    const val PAISE_PER_RUPEE = 100L

    fun rupeesToPaise(rupees: Long): Long = rupees * PAISE_PER_RUPEE

    /**
     * Parses what someone typed into the amount field.
     *
     * Accepts "5100", "5,100", "5100.50", " ₹5100 ". Returns null for anything
     * else — an unparseable amount must leave the field pending, never become a
     * silent zero.
     */
    fun parse(input: String): Long? {
        val cleaned = input.trim().removePrefix("₹").trim().replace(",", "")
        if (cleaned.isEmpty()) return null

        val parts = cleaned.split('.')
        if (parts.size > 2) return null

        val rupees = parts[0].ifEmpty { "0" }
        if (!rupees.all { it.isDigit() }) return null

        val paise = when {
            parts.size == 1 -> 0L
            parts[1].isEmpty() -> 0L
            parts[1].length > 2 -> return null
            !parts[1].all { it.isDigit() } -> return null
            // "5100.5" is five rupees fifty paise, not five paise.
            else -> parts[1].padEnd(2, '0').toLong()
        }

        return runCatching { rupees.toLong() * PAISE_PER_RUPEE + paise }.getOrNull()
    }

    /**
     * "₹ 4,86,500" — or "₹ 4,86,500.50" when there are paise to show.
     *
     * Whole rupees are the overwhelming case at a wedding, so they are not
     * padded with ".00": a column of totals is easier to scan without it.
     */
    fun format(paise: Long, withSymbol: Boolean = true): String {
        val negative = paise < 0
        val abs = if (negative) -paise else paise
        val rupees = abs / PAISE_PER_RUPEE
        val remainder = abs % PAISE_PER_RUPEE

        val body = buildString {
            append(groupIndian(rupees))
            if (remainder != 0L) append('.').append(remainder.toString().padStart(2, '0'))
        }

        return buildString {
            if (withSymbol) append("₹ ")
            if (negative) append('-')
            append(body)
        }
    }

    /**
     * Indian digit grouping: the last three digits, then twos.
     * 1234567 -> "12,34,567".
     */
    fun groupIndian(value: Long): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits

        val last3 = digits.takeLast(3)
        val rest = digits.dropLast(3)

        val grouped = StringBuilder()
        var i = rest.length
        while (i > 0) {
            val start = maxOf(0, i - 2)
            if (grouped.isNotEmpty()) grouped.insert(0, ',')
            grouped.insert(0, rest.substring(start, i))
            i = start
        }
        return "$grouped,$last3"
    }
}
