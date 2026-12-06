package dev.amrakshay.aaher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.zip.ZipFile

/**
 * The export is the one artefact that outlives the app, so what it contains and
 * what it says is worth pinning down.
 */
class ExporterTest {

    @get:Rule val temp = TemporaryFolder()

    private val zone = ZoneId.of("Asia/Kolkata")

    /**
     * Derived, never hand-written: an epoch-millis constant typed out by hand
     * is off by hours often enough that it tests the test rather than the code.
     */
    private val captured = ZonedDateTime.of(2026, 12, 14, 10, 30, 0, 0, zone)
        .toInstant()
        .toEpochMilli()

    private val wedding = FunctionEntity(
        id = 1,
        name = "Wedding",
        prefix = "W",
        dateEpochDay = LocalDate.of(2026, 12, 14).toEpochDay(),
        createdAtEpochMillis = 0,
    )

    private fun entry(
        serial: Int,
        amountPaise: Long? = null,
        name: String? = null,
        kind: EntryKind = EntryKind.ENVELOPE,
        sharpness: Float? = 400f,
        retakeCount: Int = 0,
    ) = EntryEntity(
        id = serial.toLong(),
        functionId = 1,
        serial = serial,
        kind = kind,
        photoPath = "2026-12-14_wedding/W-$serial.jpg",
        capturedAtEpochMillis = captured,
        amountPaise = amountPaise,
        giverName = name,
        sharpness = sharpness,
        retakeCount = retakeCount,
    )

    private fun csv(vararg entries: EntryEntity) =
        Exporter.csvText(listOf(FunctionWithEntries(wedding, entries.toList())), zone)

    @Test
    fun `the header is the documented one`() {
        val first = csv().removePrefix("﻿").substringBefore("\r\n")
        assertEquals(Exporter.HEADER.joinToString(","), first)
    }

    @Test
    fun `an amount is written twice, as exact paise and as readable rupees`() {
        val row = csv(entry(1, amountPaise = 510_050)).lines()[1]
        assertTrue("rupees with paise", row.contains(",5100.50,"))
        assertTrue("exact integer", row.contains(",510050,"))
    }

    @Test
    fun `whole rupees get no decimal tail`() {
        assertTrue(csv(entry(1, amountPaise = 510_000)).contains(",5100,510000,"))
    }

    @Test
    fun `a pending amount is blank in both columns, never zero`() {
        // A spreadsheet summing this column must not be told that an unopened
        // envelope contained nothing.
        val row = csv(entry(1)).lines()[1]
        val columns = row.split(",")
        assertEquals("", columns[Exporter.HEADER.indexOf("amount_rupees")])
        assertEquals("", columns[Exporter.HEADER.indexOf("amount_paise")])
    }

    @Test
    fun `a name with a comma survives as one field`() {
        assertTrue(csv(entry(1, name = "Kulkarni, kaka")).contains("\"Kulkarni, kaka\""))
    }

    @Test
    fun `a blurry unchecked photo is flagged in its own column`() {
        assertTrue(csv(entry(1, sharpness = 20f)).trimEnd().endsWith(",0,yes"))
        assertTrue(csv(entry(1, sharpness = 900f)).trimEnd().endsWith(",0,"))
    }

    @Test
    fun `rows come out in serial order whatever order they arrive in`() {
        val numbers = csv(entry(3), entry(1), entry(2))
            .lines()
            .drop(1)
            .filter { it.isNotBlank() }
            .map { it.split(",")[3] }
        assertEquals(listOf("1", "2", "3"), numbers)
    }

    @Test
    fun `the capture time is written in local time, not UTC`() {
        assertTrue(csv(entry(1)).contains("2026-12-14 10:30:00"))
    }

    @Test
    fun `the file name carries the moment it was made`() {
        assertEquals("aaher-2026-12-14-1030.zip", Exporter.fileName(captured, zone))
    }

    @Test
    fun `the zip holds the csv, the photos and a note`() {
        val root = temp.newFolder("photos")
        val folder = File(root, "2026-12-14_wedding").apply { mkdirs() }
        File(folder, "W-1.jpg").writeText("one")
        File(folder, "W-1_prev1.jpg").writeText("replaced")

        val out = Exporter.writeZip(
            data = listOf(FunctionWithEntries(wedding, listOf(entry(1, amountPaise = 100)))),
            photoRoot = root,
            destination = File(temp.newFolder("out"), "export.zip"),
            nowMillis = captured,
        )

        ZipFile(out).use { zip ->
            val names = zip.entries().toList().map { it.name }.sorted()
            assertEquals(
                listOf(
                    "README.txt",
                    "aaher.csv",
                    "photos/2026-12-14_wedding/W-1.jpg",
                    "photos/2026-12-14_wedding/W-1_prev1.jpg",
                ),
                names,
            )
            val csv = zip.getInputStream(zip.getEntry("aaher.csv")).reader().readText()
            assertTrue(csv.startsWith("﻿"))
            assertTrue(csv.contains("W-1"))
        }
    }

    @Test
    fun `exporting leaves every photo where it was`() {
        val root = temp.newFolder("photos")
        val folder = File(root, "2026-12-14_wedding").apply { mkdirs() }
        val photo = File(folder, "W-1.jpg").apply { writeText("one") }

        Exporter.writeZip(
            data = listOf(FunctionWithEntries(wedding, listOf(entry(1)))),
            photoRoot = root,
            destination = File(temp.newFolder("out2"), "export.zip"),
            nowMillis = 0,
        )

        assertTrue("the export copies, it never moves", photo.exists())
        assertEquals("one", photo.readText())
    }

    @Test
    fun `a function with no photos still exports its rows`() {
        val out = Exporter.writeZip(
            data = listOf(FunctionWithEntries(wedding, listOf(entry(1, kind = EntryKind.CASH)))),
            photoRoot = temp.newFolder("empty"),
            destination = File(temp.newFolder("out3"), "export.zip"),
            nowMillis = 0,
        )

        ZipFile(out).use { zip ->
            val csv = zip.getInputStream(zip.getEntry("aaher.csv")).reader().readText()
            assertTrue(csv.contains("cash"))
        }
    }
}
