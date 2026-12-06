package dev.amrakshay.aaher.domain

/**
 * CSV, written by hand, to RFC 4180.
 *
 * The format is small enough that a library would be a dependency bought for
 * four lines of escaping, and the escaping is exactly the part worth having a
 * test on: a giver's name with a comma in it, or the Devanagari that will be
 * read off an envelope, must survive the trip into a spreadsheet unchanged.
 */
object Csv {

    /**
     * Excel on Windows opens a UTF-8 file as the system code page unless it
     * finds a byte-order mark, which turns "कुलकर्णी" into mojibake. Every other
     * reader tolerates the mark. The couple will open this on whatever laptop is
     * in the house, so the mark goes in.
     */
    const val BOM = "\uFEFF"

    fun field(value: Any?): String {
        val text = value?.toString() ?: return ""
        val needsQuotes = text.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuotes) return text
        return '"' + text.replace("\"", "\"\"") + '"'
    }

    fun row(values: List<Any?>): String = values.joinToString(",") { field(it) }

    /** Rows joined with CRLF, as the spec says, and a trailing newline. */
    fun document(header: List<String>, rows: List<List<Any?>>): String =
        buildString {
            append(BOM)
            append(row(header))
            append("\r\n")
            rows.forEach {
                append(row(it))
                append("\r\n")
            }
        }
}
