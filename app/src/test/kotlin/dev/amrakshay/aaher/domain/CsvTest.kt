package dev.amrakshay.aaher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvTest {

    @Test
    fun `ordinary values are written as they are`() {
        assertEquals("Wedding", Csv.field("Wedding"))
        assertEquals("5100", Csv.field(5100))
        assertEquals("", Csv.field(null))
    }

    @Test
    fun `a comma in a name does not become a new column`() {
        assertEquals("\"Kulkarni, kaka\"", Csv.field("Kulkarni, kaka"))
    }

    @Test
    fun `a quote in a name is doubled, not dropped`() {
        assertEquals("\"Deshmukh \"\"mama\"\"\"", Csv.field("Deshmukh \"mama\""))
    }

    @Test
    fun `a newline inside a field is quoted rather than breaking the row`() {
        assertEquals("\"two\nlines\"", Csv.field("two\nlines"))
    }

    @Test
    fun `Devanagari passes through untouched`() {
        // It is only bytes to the CSV layer; the mark on the document is what
        // makes a spreadsheet read those bytes as UTF-8.
        assertEquals("कुलकर्णी", Csv.field("कुलकर्णी"))
    }

    @Test
    fun `the document carries the mark, the header and CRLF rows`() {
        val doc = Csv.document(listOf("a", "b"), listOf(listOf(1, "x"), listOf(2, "y, z")))

        assertTrue(doc.startsWith(Csv.BOM))
        assertEquals(
            Csv.BOM + "a,b\r\n1,x\r\n2,\"y, z\"\r\n",
            doc,
        )
    }

    @Test
    fun `a document with no rows is still a valid file with a header`() {
        assertEquals(Csv.BOM + "a,b\r\n", Csv.document(listOf("a", "b"), emptyList()))
    }
}
