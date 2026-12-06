package dev.amrakshay.aaher.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Everything the UI is allowed to touch.
 *
 * Deliberately not an interface with an implementation behind it: there is one
 * implementation, it will never be swapped, and an interface here would exist
 * only to be mocked in tests that are better written against the real database.
 */
class AaherRepository(
    private val db: AaherDatabase,
    val photos: PhotoStore,
    private val allocator: SerialAllocator = SerialAllocator(db),
) {

    fun observeFunctions(): Flow<List<FunctionEntity>> = db.functions().observeAll()

    fun observeTotals(): Flow<List<FunctionTotals>> = db.entries().observeTotals()

    fun observeEntries(functionId: Long): Flow<List<EntryEntity>> =
        db.entries().observeByFunction(functionId)

    suspend fun function(id: Long): FunctionEntity? = db.functions().byId(id)

    suspend fun createFunction(
        name: String,
        prefix: String,
        dateEpochDay: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long = db.functions().insert(
        FunctionEntity(
            name = name.trim(),
            prefix = prefix.trim().uppercase(),
            dateEpochDay = dateEpochDay,
            createdAtEpochMillis = nowMillis,
        ),
    )

    suspend fun countFor(functionId: Long): Int =
        db.entries().listByFunction(functionId).size

    /**
     * The number the next kept envelope will get — for the viewfinder's hint.
     *
     * Only a hint: nothing is reserved, and the authoritative number is the one
     * [keep] returns. Showing a stale hint is harmless; reserving a number that
     * a Cancel then abandons is not.
     */
    suspend fun nextSerialHint(functionId: Long): Int =
        (db.entries().maxSerial(functionId) ?: 0) + 1

    /**
     * Commits a staged shot: takes the next serial, moves the photo to its final
     * name, writes the row. Returns the entry as stored.
     *
     * The blur check runs here rather than on the capture thread, so the review
     * screen is never waiting on it.
     */
    suspend fun keep(
        function: FunctionEntity,
        staged: File?,
        kind: EntryKind,
        giverName: String? = null,
        nowMillis: Long = System.currentTimeMillis(),
    ): EntryEntity = withContext(Dispatchers.IO) {
        val sharpness = staged?.let { runCatching { PhotoAnalysis.sharpnessOf(it) }.getOrNull() }

        // The serial is taken first, inside the allocator's transaction, and the
        // photo is renamed to match. If the rename failed we would rather have a
        // row with a missing photo than a photo with no number: the number is
        // what is written on the envelope.
        val placeholder = EntryEntity(
            functionId = function.id,
            serial = 0,
            kind = kind,
            photoPath = null,
            capturedAtEpochMillis = nowMillis,
            giverName = giverName,
            sharpness = sharpness,
        )
        val stored = allocator.allocate(placeholder)

        val path = staged?.let {
            runCatching { photos.commit(it, function, stored.serial) }.getOrNull()
        }
        if (path != null) {
            val withPhoto = stored.copy(photoPath = path)
            db.entries().update(withPhoto)
            withPhoto
        } else {
            stored
        }
    }

    /** Throws away a shot nobody kept. Takes no number and writes no row. */
    suspend fun discard(staged: File?) = withContext(Dispatchers.IO) {
        staged?.let { photos.discard(it) }
        Unit
    }

    /**
     * Undoes the most recent entry of a function: deletes the row, gives the
     * number back and removes the photo. Returns the entry undone, or null if
     * there was nothing to undo.
     */
    suspend fun undoLast(function: FunctionEntity): EntryEntity? = withContext(Dispatchers.IO) {
        val last = db.entries().lastEntry(function.id) ?: return@withContext null
        val released = allocator.release(function.id, last.id) ?: return@withContext null
        photos.deleteFor(function, released.serial)
        released
    }

    suspend fun setAmount(entry: EntryEntity, amountPaise: Long?) =
        db.entries().update(entry.copy(amountPaise = amountPaise))

    suspend fun setName(entry: EntryEntity, name: String?) =
        db.entries().update(entry.copy(giverName = name?.trim()?.ifEmpty { null }))

    companion object {
        @Volatile
        private var instance: AaherRepository? = null

        fun get(context: Context): AaherRepository =
            instance ?: synchronized(this) {
                instance ?: AaherRepository(
                    db = AaherDatabase.get(context),
                    photos = PhotoStore(context.applicationContext),
                ).also { instance = it }
            }
    }
}
