package dev.amrakshay.aaher.domain

import dev.amrakshay.aaher.data.EntryEntity
import dev.amrakshay.aaher.data.EntryKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EntryFiltersTest {

    private fun entry(
        serial: Int,
        kind: EntryKind = EntryKind.ENVELOPE,
        amountPaise: Long? = null,
        sharpness: Float? = 400f,
        photoChecked: Boolean = false,
    ) = EntryEntity(
        id = serial.toLong(),
        functionId = 1,
        serial = serial,
        kind = kind,
        photoPath = "2026-12-14_wedding/W-$serial.jpg",
        capturedAtEpochMillis = 0,
        amountPaise = amountPaise,
        sharpness = sharpness,
        photoChecked = photoChecked,
    )

    private val entries = listOf(
        entry(1, amountPaise = 510_000),
        entry(2, kind = EntryKind.CASH, amountPaise = 200_000),
        entry(3),                                   // no amount
        entry(4, sharpness = 40f),                  // blurry, unchecked, no amount
        entry(5, sharpness = 40f, photoChecked = true, amountPaise = 100_000),
    )

    @Test
    fun `pending means no amount, not a zero amount`() {
        val pending = EntryFilters.apply(entries, EntryFilter.PENDING)
        assertEquals(listOf(3, 4), pending.map { it.serial })

        // An envelope someone opened and found empty is not pending.
        val zero = entry(9, amountPaise = 0)
        assertFalse(EntryFilters.matches(zero, EntryFilter.PENDING))
    }

    @Test
    fun `check photos only catches the blurry ones nobody has confirmed`() {
        val check = EntryFilters.apply(entries, EntryFilter.CHECK_PHOTOS)
        assertEquals(listOf(4), check.map { it.serial })
    }

    @Test
    fun `a photo marked fine leaves the check list`() {
        val blurry = entry(7, sharpness = 40f)
        assertTrue(EntryFilters.needsCheck(blurry))
        assertFalse(EntryFilters.needsCheck(blurry.copy(photoChecked = true)))
    }

    @Test
    fun `an entry with no sharpness score is not suspect`() {
        // Cash that was never photographed, or a decode that failed: unknown is
        // not the same as bad, and flagging it would train the operator to
        // ignore the flag.
        assertFalse(EntryFilters.needsCheck(entry(8, sharpness = null)))
    }

    @Test
    fun `cash is isolated`() {
        assertEquals(listOf(2), EntryFilters.apply(entries, EntryFilter.CASH).map { it.serial })
    }

    @Test
    fun `all returns everything, untouched and in order`() {
        assertEquals(
            entries.map { it.serial },
            EntryFilters.apply(entries, EntryFilter.ALL).map { it.serial },
        )
    }

    @Test
    fun `counts match the filters they label`() {
        val counts = EntryFilters.counts(entries)
        assertEquals(5, counts.all)
        assertEquals(2, counts.pending)
        assertEquals(1, counts.cash)
        assertEquals(1, counts.checkPhotos)

        EntryFilter.entries.forEach { filter ->
            assertEquals(
                "count for $filter",
                EntryFilters.apply(entries, filter).size,
                counts.of(filter),
            )
        }
    }

    @Test
    fun `the total leaves out what nobody has opened`() {
        // 5100 + 2000 + 1000 rupees; the two pending envelopes contribute
        // nothing rather than counting as zero.
        assertEquals(810_000L, EntryFilters.totalPaise(entries))
    }

    @Test
    fun `an empty function totals nothing and counts nothing`() {
        assertEquals(0L, EntryFilters.totalPaise(emptyList()))
        assertEquals(FilterCounts(), EntryFilters.counts(emptyList()))
    }
}
