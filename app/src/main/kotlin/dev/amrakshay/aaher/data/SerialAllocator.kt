package dev.amrakshay.aaher.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction

/**
 * Hands out the next number for a function and writes the row, atomically.
 *
 * ### Why this is its own class
 *
 * Every other bug in this app is recoverable. A photo can be retaken, an amount
 * can be typed again, a name can be read off the picture. A **duplicate serial
 * cannot**: by the time anyone notices, two different envelopes have `W-57`
 * written on them in pen, and there is no way to tell which amount belonged to
 * which guest.
 *
 * So allocation has three layers, not one:
 *
 * 1. `MAX(serial) + 1` and the insert happen **inside one transaction**, so no
 *    other writer can read the same maximum in between.
 * 2. The `(functionId, serial)` unique index makes a duplicate a hard failure
 *    rather than a silent second row, even if layer 1 were ever wrong.
 * 3. A constraint violation is **retried** rather than surfaced. A lost race is
 *    not an error the operator should ever see; they tapped the shutter once and
 *    they should get one number.
 *
 * ### Why allocation happens on Keep, not on the shutter
 *
 * The shutter writes a staging photo and allocates nothing. The number is only
 * taken when the operator chooses **Keep** on the review screen. That is what
 * makes **Cancel** safe: an abandoned shot cannot consume a number, so the app's
 * numbering and the pile of physical envelopes cannot drift apart. See
 * docs/SPEC.md decision 7.
 */
class SerialAllocator(private val db: AaherDatabase) {

    /**
     * Inserts [entry] with the next free serial for its function and returns the
     * row as written, serial and row id filled in.
     *
     * The `serial` field of [entry] is ignored — the allocator decides it.
     */
    suspend fun allocate(entry: EntryEntity): EntryEntity {
        require(entry.functionId != 0L) { "entry must name a function" }

        var lastFailure: SQLiteConstraintException? = null
        repeat(MAX_ATTEMPTS) {
            try {
                return db.withTransaction {
                    val next = (db.entries().maxSerial(entry.functionId) ?: 0) + 1
                    val row = entry.copy(serial = next)
                    val id = db.entries().insert(row)
                    row.copy(id = id)
                }
            } catch (e: SQLiteConstraintException) {
                // Someone else took that number between our read and our write.
                // Go round again and read the new maximum.
                lastFailure = e
            }
        }
        throw IllegalStateException(
            "could not allocate a serial for function ${entry.functionId} " +
                "after $MAX_ATTEMPTS attempts",
            lastFailure,
        )
    }

    /**
     * Gives the last entry's number back, for Undo.
     *
     * Only ever the most recent entry: releasing one from the middle would leave
     * a hole that the next allocation would not fill, and the physical envelope
     * for that number is already written on.
     *
     * Returns the deleted entry, or null if the function is empty or [entryId]
     * is not its most recent.
     */
    suspend fun release(functionId: Long, entryId: Long): EntryEntity? =
        db.withTransaction {
            val last = db.entries().lastEntry(functionId) ?: return@withTransaction null
            if (last.id != entryId) return@withTransaction null
            db.entries().delete(last)
            last
        }

    private companion object {
        /**
         * Three is plenty: one phone, one operator, and the only way to race is
         * a double tap. More attempts would hide a real bug rather than survive
         * contention.
         */
        const val MAX_ATTEMPTS = 3
    }
}
