package dev.amrakshay.aaher.domain

import dev.amrakshay.aaher.data.EntryEntity
import dev.amrakshay.aaher.data.EntryKind

/**
 * The four ways of looking at a function's entries.
 *
 * Pure functions over a list, with no database and no Compose, because these are
 * the rules that decide whether a blurry photo gets re-shot while the envelope
 * is still in the tray — and that is worth a test rather than a query.
 */
enum class EntryFilter {
    /** Everything, newest number first. */
    ALL,

    /** Envelopes nobody has written an amount against yet. */
    PENDING,

    /** Loose cash, which is rare and worth being able to isolate. */
    CASH,

    /**
     * Photos the blur check doubted and nobody has confirmed since. The backstop
     * for a warning that was tapped past in a hurry.
     */
    CHECK_PHOTOS,
}

data class FilterCounts(
    val all: Int = 0,
    val pending: Int = 0,
    val cash: Int = 0,
    val checkPhotos: Int = 0,
) {
    fun of(filter: EntryFilter): Int = when (filter) {
        EntryFilter.ALL -> all
        EntryFilter.PENDING -> pending
        EntryFilter.CASH -> cash
        EntryFilter.CHECK_PHOTOS -> checkPhotos
    }
}

object EntryFilters {

    /**
     * A photo worth a second look: the capture check doubted it and no human has
     * said otherwise since.
     *
     * A retake clears [EntryEntity.photoChecked] again, so a bad retake comes
     * back into the list rather than being silently accepted.
     */
    fun needsCheck(entry: EntryEntity): Boolean =
        !entry.photoChecked && Sharpness.isSuspect(entry.sharpness)

    fun matches(entry: EntryEntity, filter: EntryFilter): Boolean = when (filter) {
        EntryFilter.ALL -> true
        EntryFilter.PENDING -> entry.amountPaise == null
        EntryFilter.CASH -> entry.kind == EntryKind.CASH
        EntryFilter.CHECK_PHOTOS -> needsCheck(entry)
    }

    fun apply(entries: List<EntryEntity>, filter: EntryFilter): List<EntryEntity> =
        entries.filter { matches(it, filter) }

    fun counts(entries: List<EntryEntity>): FilterCounts = FilterCounts(
        all = entries.size,
        pending = entries.count { matches(it, EntryFilter.PENDING) },
        cash = entries.count { matches(it, EntryFilter.CASH) },
        checkPhotos = entries.count { matches(it, EntryFilter.CHECK_PHOTOS) },
    )

    /**
     * The total shown above the list.
     *
     * Entries with no amount are **left out**, not counted as zero: a total that
     * silently includes unopened envelopes as nothing is a total that will not
     * match the money on the table.
     */
    fun totalPaise(entries: List<EntryEntity>): Long =
        entries.sumOf { it.amountPaise ?: 0L }
}
