package dev.amrakshay.aaher.data

import dev.amrakshay.aaher.domain.Csv
import dev.amrakshay.aaher.domain.EntryFilters
import dev.amrakshay.aaher.domain.Money
import dev.amrakshay.aaher.domain.displayNumber
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** One function and everything captured in it, in serial order. */
data class FunctionWithEntries(
    val function: FunctionEntity,
    val entries: List<EntryEntity>,
)

/**
 * The way the data gets off the phone.
 *
 * One ZIP: a CSV of every entry, and the photo folders exactly as they are on
 * disk. Nothing is deleted by exporting — the export is a copy, so running it
 * twice, or running it halfway through a function, costs nothing but a file.
 *
 * The CSV is the point. It opens in any spreadsheet, it is readable in twenty
 * years, and it carries both the rupees a human reads and the integer paise the
 * app actually stored, so a total computed from the CSV can be checked against
 * the one the app showed.
 */
object Exporter {

    val HEADER = listOf(
        "function",
        "function_date",
        "number",
        "serial",
        "kind",
        "amount_rupees",
        "amount_paise",
        "giver_name",
        "note",
        "photo",
        "captured_at",
        "retakes",
        "photo_flagged",
    )

    private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    fun csvText(data: List<FunctionWithEntries>, zone: ZoneId = ZoneId.systemDefault()): String {
        val rows = data.flatMap { (function, entries) ->
            entries.sortedBy { it.serial }.map { entry ->
                listOf(
                    function.name,
                    LocalDate.ofEpochDay(function.dateEpochDay).format(DATE),
                    displayNumber(function.prefix, entry.serial),
                    entry.serial,
                    entry.kind.name.lowercase(),
                    // Empty, not zero: an envelope nobody opened is not an
                    // envelope with nothing in it, and a spreadsheet summing
                    // this column must not be told otherwise.
                    entry.amountPaise?.let { rupees(it) } ?: "",
                    entry.amountPaise ?: "",
                    entry.giverName ?: "",
                    entry.note ?: "",
                    entry.photoPath ?: "",
                    Instant.ofEpochMilli(entry.capturedAtEpochMillis)
                        .atZone(zone)
                        .format(STAMP),
                    entry.retakeCount,
                    if (EntryFilters.needsCheck(entry)) "yes" else "",
                )
            }
        }
        return Csv.document(HEADER, rows)
    }

    /** Plain and ungrouped — "5100", "5100.50" — because a spreadsheet reads it. */
    private fun rupees(paise: Long): String {
        val whole = paise / Money.PAISE_PER_RUPEE
        val rest = paise % Money.PAISE_PER_RUPEE
        return if (rest == 0L) whole.toString() else "$whole.${rest.toString().padStart(2, '0')}"
    }

    fun fileName(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val stamp = Instant.ofEpochMilli(nowMillis)
            .atZone(zone)
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm"))
        return "aaher-$stamp.zip"
    }

    /**
     * Writes the ZIP and returns it.
     *
     * [photoRoot] is the folder the photos live in; every function folder inside
     * it is copied in whole, replaced versions (`W-12_prev1.jpg`) included. They
     * were kept precisely so that a retake which came out worse could be
     * recovered, and dropping them silently at the one moment the data leaves
     * the phone would defeat that.
     */
    fun writeZip(
        data: List<FunctionWithEntries>,
        photoRoot: File,
        destination: File,
        nowMillis: Long,
    ): File {
        destination.parentFile?.mkdirs()

        ZipOutputStream(destination.outputStream().buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("aaher.csv"))
            zip.write(csvText(data).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            val store = PhotoStore(photoRoot)
            data.forEach { (function, _) ->
                val folder = File(photoRoot, store.folderName(function))
                folder.listFiles().orEmpty().sortedBy { it.name }.forEach { photo ->
                    if (!photo.isFile) return@forEach
                    zip.putNextEntry(ZipEntry("photos/${folder.name}/${photo.name}"))
                    photo.inputStream().buffered().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }

            zip.putNextEntry(ZipEntry("README.txt"))
            zip.write(readme(data, nowMillis).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return destination
    }

    /**
     * A plain note inside the ZIP, for whoever opens it in a year with no idea
     * what wrote it.
     */
    private fun readme(data: List<FunctionWithEntries>, nowMillis: Long): String {
        val stamp = Instant.ofEpochMilli(nowMillis)
            .atZone(ZoneId.systemDefault())
            .format(STAMP)
        val lines = data.map { (function, entries) ->
            val pending = entries.count { it.amountPaise == null }
            val total = EntryFilters.totalPaise(entries)
            val count = if (entries.size == 1) "1 entry" else "${entries.size} entries"
            "  ${function.name} (${function.prefix}) — $count, " +
                Money.format(total) +
                if (pending > 0) {
                    ", $pending ${if (pending == 1) "amount" else "amounts"} not filled in"
                } else {
                    ""
                }
        }
        return buildString {
            appendLine("aaher export — $stamp")
            appendLine()
            appendLine("aaher.csv    every entry, one row each. Amounts are blank where nobody")
            appendLine("             filled one in; amount_paise is the exact integer the app")
            appendLine("             stored, amount_rupees is the same number for reading.")
            appendLine("photos/      the envelope photos, by function. A file ending _prev1 is a")
            appendLine("             photo that a retake replaced, kept in case it was better.")
            appendLine()
            lines.forEach { appendLine(it) }
        }
    }
}
